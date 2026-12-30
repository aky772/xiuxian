package dev.xiuxian;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.HolderSet.Named;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureEntityInfo;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public final class SectVillageGameTests {
   private static JsonObject manifest() {
      try {
         JsonObject var1;
         try (InputStream input = SectVillageGameTests.class.getResourceAsStream("/data/xiuxian/sect_generation_manifest.json")) {
            if (input == null) {
               throw new IllegalStateException("Missing generation manifest");
            }

            var1 = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
         }

         return var1;
      } catch (IOException var5) {
         throw new UncheckedIOException(var5);
      }
   }

   private static BlockPos position(CompoundTag block) {
      ListTag p = block.getList("pos", 3);
      return new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2));
   }

   private static void village(GameTestHelper h, String biome) {
      String id = manifest().getAsJsonArray(biome).get(0).getAsString();
      StructureTemplate template = h.getLevel().getStructureManager().get(new ResourceLocation(id)).orElseThrow();
      CompoundTag raw = template.save(new CompoundTag());
      ListTag blocks = raw.getList("blocks", 10);
      CompoundTag anchorBlock = null;
      CompoundTag coreBlock = null;
      int plates = 0;

      for (Tag value : blocks) {
         CompoundTag block = (CompoundTag)value;
         CompoundTag forge = block.getCompound("nbt").getCompound("ForgeData");
         if (forge.getBoolean("SectAnchor")) {
            anchorBlock = block;
         }

         if (forge.contains("SectLocalOres")) {
            coreBlock = block;
         }

         if (forge.getBoolean("SectAnchor") || forge.getBoolean("SectDefenseChoice")) {
            plates++;
         }
      }

      h.assertTrue(anchorBlock != null && coreBlock != null && plates == 2, "Exactly one main altar and one attached formation: " + biome);
      BlockPos origin = new BlockPos(8, 1, 8);
      BlockPos worldOrigin = h.absolutePos(origin);
      StructurePlaceSettings settings = new StructurePlaceSettings().addProcessor(SectVillageProcessor.INSTANCE);

      for (long local : coreBlock.getCompound("nbt").getCompound("ForgeData").getLongArray("SectLocalOres")) {
         h.setBlock(origin.offset(BlockPos.of(local)), Blocks.STONE);
      }

      h.assertTrue(template.placeInWorld(h.getLevel(), worldOrigin, worldOrigin, settings, RandomSource.create(42L), 3), "Template placed: " + biome);
      BlockPos anchor = worldOrigin.offset(position(anchorBlock));
      BlockPos core = worldOrigin.offset(position(coreBlock));
      FormationEntity plate = (FormationEntity)h.getLevel().getBlockEntity(anchor);
      h.assertTrue(plate != null, "Anchor block entity");
      SectLifecycle.register(h.getLevel(), plate);
      SectData.Sect s = SectAccess.plate(plate);
      h.assertTrue(s != null && s.initialized, "Sect initialized from structural metadata");
      SectData data = SectData.get(h.getLevel());
      int stations = 0;

      for (BlockPos pos : BlockPos.betweenClosed(anchor.offset(-4, 0, -4), anchor.offset(4, 0, 12))) {
         BlockEntity entity = h.getLevel().getBlockEntity(pos);
         if (entity != null) {
            SectLifecycle.register(h.getLevel(), entity);
            if (entity instanceof FurnaceEntity
               || entity instanceof ForgingTableEntity
               || entity instanceof TalismanTableEntity
               || entity instanceof SpiritKitchenEntity) {
               stations++;
            }
         }
      }

      h.assertTrue(stations == 4, "Four stations present");
      h.assertTrue(plate.scale() == 1 && plate.active() && plate.energy() == 0.0, "Four cardinal flags and infinite NPC power");
      BlockPos defense = BlockPos.of(plate.getPersistentData().getLong("SectDefense"));
      h.assertTrue(((FormationEntity)h.getLevel().getBlockEntity(defense)).active(), "Attached defense works without online player owner");
      VeinBlocks.CoreEntity coreEntity = (VeinBlocks.CoreEntity)h.getLevel().getBlockEntity(core);
      h.assertTrue(coreEntity != null && coreEntity.generated.getList("cores", 10).getCompound(0).getInt("tier") == 2, "Bound medium core");
      coreEntity.onLoad();
      SectLifecycle.tick(h.getLevel());
      SectLifecycle.register(h.getLevel(), plate);
      h.runAfterDelay(
         25L,
         () -> {
            try {
               h.assertTrue(s.npcs.size() == 4, "Master, deacon and two guards after first spawn service pulse");
               SectLifecycle.register(h.getLevel(), plate);
               SectLifecycle.tick(h.getLevel());
               h.assertTrue(s.npcs.size() == 4, "Repeated registration does not duplicate NPCs");
               h.assertTrue(Math.abs(SpiritVeins.get(h.getLevel()).multiplierAt(anchor) - 1.5) < 1.0E-5, "Medium vein peak");
               h.assertTrue(
                  s.npcs.values().stream().filter(uuid -> h.getLevel().getEntity(uuid) instanceof SectCultivator).count() == 4L,
                  "Four persistent key NPCs alive"
               );
               h.succeed();
            } finally {
               for (LivingEntity npc : h.getLevel()
                  .getEntitiesOfClass(
                     LivingEntity.class,
                     new AABB(worldOrigin, worldOrigin.offset(template.getSize().getX(), template.getSize().getY(), template.getSize().getZ()))
                  )) {
                  if (npc instanceof SectMember) {
                     npc.discard();
                  }
               }

               Iterator var19x = List.copyOf(s.properties.entrySet()).iterator();

               while (true) {
                  if (!var19x.hasNext()) {
                     h.getLevel().removeBlock(core, false);
                     s.initialized = false;
                     break;
                  } else {
                     Entry<BlockPos, SectData.PropertyKind> entry = (Entry<BlockPos, SectData.PropertyKind>)var19x.next();
                     if (entry.getValue() == SectData.PropertyKind.PLATE && h.getLevel().getBlockEntity(entry.getKey()) instanceof FormationEntity field) {
                        field.setEnabled(false);
                     }

                     data.destroyed(h.getLevel(), entry.getKey());
                  }
               }
            }
         }
      );
   }

   @GameTest(
      batch = "sect_generation",
      template = "sect_arena",
      timeoutTicks = 200
   )
   public static void plainsAltar(GameTestHelper h) {
      village(h, "plains");
   }

   @GameTest(
      batch = "sect_generation",
      template = "sect_arena",
      timeoutTicks = 200
   )
   public static void desertAltar(GameTestHelper h) {
      village(h, "desert");
   }

   @GameTest(
      batch = "sect_generation",
      template = "sect_arena",
      timeoutTicks = 200
   )
   public static void savannaAltar(GameTestHelper h) {
      village(h, "savanna");
   }

   @GameTest(
      batch = "sect_generation",
      template = "sect_arena",
      timeoutTicks = 200
   )
   public static void snowyAltar(GameTestHelper h) {
      village(h, "snowy");
   }

   @GameTest(
      batch = "sect_generation",
      template = "sect_arena",
      timeoutTicks = 200
   )
   public static void taigaAltar(GameTestHelper h) {
      village(h, "taiga");
   }

   @GameTest(
      batch = "sect_generation",
      template = "formation_arena"
   )
   public static void everyCenterCandidateHasReservedAltarAndProcessors(GameTestHelper h) {
      int count = 0;
      JsonObject all = manifest();

      for (String biome : all.keySet()) {
         StructureTemplatePool pool = h.getLevel()
            .registryAccess()
            .registryOrThrow(Registries.TEMPLATE_POOL)
            .get(new ResourceLocation("minecraft:village/" + biome + "/town_centers"));
         h.assertTrue(pool != null, "Town center pool exists");
         List<StructurePoolElement> choices = pool.getShuffledTemplates(RandomSource.create(7L));
         h.assertTrue(
            !choices.isEmpty() && choices.stream().allMatch(element -> element instanceof SectStartElement),
            "Every weighted center candidate is a sect start, not a chance insertion"
         );

         for (JsonElement value : all.getAsJsonArray(biome)) {
            StructureTemplate template = h.getLevel().getStructureManager().get(new ResourceLocation(value.getAsString())).orElseThrow();
            CompoundTag raw = template.save(new CompoundTag());

            for (Tag entry : raw.getList("palette", 10)) {
               CompoundTag state = (CompoundTag)entry;
               String id = state.getString("Name");
               if (id.startsWith("xiuxian:")) {
                  Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
                  h.assertTrue(block != null, "Generated block registered");

                  for (String property : state.getCompound("Properties").getAllKeys()) {
                     h.assertTrue(block.getStateDefinition().getProperty(property) != null, "Generated block property legal: " + id + "/" + property);
                  }
               }
            }

            int anchors = 0;

            for (Tag block : raw.getList("blocks", 10)) {
               if (((CompoundTag)block).getCompound("nbt").getCompound("ForgeData").getBoolean("SectAnchor")) {
                  anchors++;
               }
            }

            h.assertTrue(anchors == 1, "Exactly one anchor per center variant");
            count++;
         }
      }

      h.assertTrue(count == 32, "All pinned vanilla center variants converted");
      h.succeed();
   }

   @GameTest(
      batch = "sect_generation",
      template = "formation_arena"
   )
   public static void entityProcessorReplacesOnlyVillageResidents(GameTestHelper h) {
      BlockPos origin = h.absolutePos(SectGameTests.CENTER);
      StructurePlaceSettings settings = new StructurePlaceSettings();
      CompoundTag tag = new CompoundTag();
      tag.putString("id", "minecraft:villager");
      StructureEntityInfo info = new StructureEntityInfo(origin.getCenter(), origin, tag);
      StructureEntityInfo converted = SectVillageProcessor.INSTANCE.processEntity(h.getLevel(), origin, info, info, settings, null);
      h.assertTrue(
         converted.nbt.getString("id").equals("xiuxian:sect_disciple") && converted.nbt.getCompound("SectContext").hasUUID("Id"),
         "Villager gains humanoid type and stable sect context"
      );
      tag.putString("id", "minecraft:iron_golem");
      h.assertTrue(SectVillageProcessor.INSTANCE.processEntity(h.getLevel(), origin, info, info, settings, null) == null, "Preset golem suppressed");
      tag.putString("id", "minecraft:cow");
      h.assertTrue(SectVillageProcessor.INSTANCE.processEntity(h.getLevel(), origin, info, info, settings, null) == info, "Other template animals unaffected");
      h.succeed();
   }

   @GameTest(
      batch = "sect_generation",
      template = "formation_arena",
      timeoutTicks = 200
   )
   public static void realJigsawStartsReserveAltarAtGroundLevel(GameTestHelper h) {
      ServerLevel level = h.getLevel();
      ChunkGenerator generator = level.getChunkSource().getGenerator();
      RandomState random = level.getChunkSource().randomState();

      for (String biome : List.of("plains", "desert", "savanna", "snowy", "taiga")) {
         Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("minecraft:village_" + biome));
         StructureStart start = structure.generate(
            level.registryAccess(),
            generator,
            generator.getBiomeSource(),
            random,
            level.getStructureManager(),
            42L,
            new ChunkPos(500, 500),
            0,
            level,
            b -> true
         );
         h.assertTrue(start.isValid() && start.getPieces().size() > 1, "Real jigsaw builds village plus reserved altar: " + biome);
         PoolElementStructurePiece root = (PoolElementStructurePiece)start.getPieces().get(0);
         h.assertTrue(root.getElement() instanceof SectStartElement, "Root uses mandatory altar element");
         BoundingBox box = root.getBoundingBox();
         int x = (box.minX() + box.maxX()) / 2;
         int z = (box.minZ() + box.maxZ()) / 2;
         int surface = generator.getBaseHeight(x, z, Types.WORLD_SURFACE_WG, level, random);
         h.assertTrue(
            Math.abs(root.getPosition().getY() + 15 - surface) <= 1,
            "Shifted template floor matches surface: " + biome + " root=" + root.getPosition() + " surface=" + surface
         );
      }

      h.assertTrue(
         SectVillageProcessor.corePosition(level, new BlockPos(0, level.getMinBuildHeight() - 12, 0)).getY() > level.getMinBuildHeight(),
         "Shallow worlds clamp core into legal height"
      );
      h.succeed();
   }

   @GameTest(
      batch = "sect_natural",
      template = "formation_arena",
      timeoutTicks = 200
   )
   public static void naturalVillageBindsAllPiecesToOneSect(GameTestHelper h) {
      ServerLevel level = h.getLevel();
      Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
      Named<Structure> villages = registry.getTag(StructureTags.VILLAGE).orElseThrow();
      Pair<BlockPos, Holder<Structure>> located = level.getChunkSource()
         .getGenerator()
         .findNearestMapStructure(level, villages, new BlockPos(10000, 64, 10000), 40, false);
      h.assertTrue(located != null, "Locate real generated village");
      ChunkPos chunk = new ChunkPos((BlockPos)located.getFirst());
      ChunkAccess access = level.getChunkSource().getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS, true);
      StructureStart start = access.getStartForStructure((Structure)((Holder)located.getSecond()).value());
      h.assertTrue(start != null && start.isValid(), "Natural village structure start");
      HashSet<Long> chunks = new HashSet<>();

      for (StructurePiece piece : start.getPieces()) {
         BoundingBox box = piece.getBoundingBox();

         for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
               chunks.add(ChunkPos.asLong(x, z));
            }
         }
      }

      for (long id : chunks) {
         ChunkPos pos = new ChunkPos(id);
         level.setChunkForced(pos.x, pos.z, true);
         level.getChunk(pos.x, pos.z);
      }

      for (int i = 0; i < 8; i++) {
         SectLifecycle.processLoads(level);
      }

      SectLifecycle.tick(level);
      SectContext context = SectContext.create(level.getSeed(), level.dimension().location().toString(), chunk);
      h.runAfterDelay(
         45L,
         () -> {
            try {
               SectData.Sect sect = SectData.get(level).find(context.id());
               h.assertTrue(sect != null && sect.initialized, "One canonical sect bound to actual village start chunk");
               h.assertTrue(sect.npcs.size() == 4, "Natural village has four key NPCs");
               FormationEntity plate = (FormationEntity)level.getBlockEntity(sect.anchor);
               h.assertTrue(plate != null && plate.active() && plate.scale() == 1, "Naturally placed altar retains all flags");
               h.assertTrue(
                  sect.properties.values().stream().filter(kind -> kind == SectData.PropertyKind.WORKSTATION).count() >= 4L,
                  "Natural village registers converted workstations"
               );
               List<LivingEntity> people = level.getEntitiesOfClass(
                  LivingEntity.class,
                  new AABB(
                     (double)start.getBoundingBox().minX(),
                     (double)start.getBoundingBox().minY(),
                     (double)start.getBoundingBox().minZ(),
                     (double)(start.getBoundingBox().maxX() + 1),
                     (double)(start.getBoundingBox().maxY() + 1),
                     (double)(start.getBoundingBox().maxZ() + 1)
                  )
               );
               h.assertTrue(people.stream().filter(e -> e instanceof SectMember).count() >= 4L, "Natural humanoid residents loaded");
               h.assertTrue(
                  people.stream().filter(e -> e instanceof SectMember).allMatch(e -> context.id().equals(((SectMember)e).sectId())),
                  "All village pieces share one sect identity"
               );
               h.assertTrue(
                  sect.properties
                     .entrySet()
                     .stream()
                     .filter(e -> e.getValue() == SectData.PropertyKind.CORE)
                     .anyMatch(e -> level.getBlockState(e.getKey()).is(VeinBlocks.CORE.get())),
                  "Natural village has in-bounds medium core"
               );
               LogUtils.getLogger()
                  .info(
                     "SECT_NATURAL_VALIDATION start={} sect={} keyNPCs={} properties={} generator={}",
                     new Object[]{
                        chunk, sect.context.id(), sect.npcs.size(), sect.properties.size(), level.getChunkSource().getGenerator().getClass().getSimpleName()
                     }
                  );
               h.succeed();
            } finally {
               for (long idx : chunks) {
                  ChunkPos posx = new ChunkPos(idx);
                  level.setChunkForced(posx.x, posx.z, false);
               }
            }
         }
      );
   }
}
