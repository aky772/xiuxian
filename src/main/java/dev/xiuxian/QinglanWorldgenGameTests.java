package dev.xiuxian;

import com.mojang.brigadier.ParseResults;
import java.util.HashSet;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_qinglan_worldgen")
@PrefixGameTestTemplate(false)
public final class QinglanWorldgenGameTests {
   static final ResourceLocation ID = new ResourceLocation("xiuxian", "qinglan_retreat");

   static NoiseBasedChunkGenerator normal(GameTestHelper h) {
      return (NoiseBasedChunkGenerator)WorldPresets.getNormalOverworld(h.getLevel().registryAccess()).generator();
   }

   static StructureSet set(GameTestHelper h) {
      return h.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(ID);
   }

   static RandomState random(GameTestHelper h, NoiseBasedChunkGenerator generator, long seed) {
      return RandomState.create(generator.generatorSettings().value(), h.getLevel().registryAccess().lookupOrThrow(Registries.NOISE), seed);
   }

   static ChunkGeneratorStructureState state(GameTestHelper h, NoiseBasedChunkGenerator generator, long seed) {
      return ChunkGeneratorStructureState.createForNormal(
         random(h, generator, seed), seed, generator.getBiomeSource(), h.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
      );
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 300
   )
   public static void oneSeededSiteAndStablePositions(GameTestHelper h) {
      NoiseBasedChunkGenerator generator = normal(h);
      StructureSet set = set(h);
      h.assertTrue(
         set != null && set.structures().size() == 1 && set.placement() instanceof ConcentricRingsStructurePlacement, "Independent native structure set loads"
      );
      ConcentricRingsStructurePlacement placement = (ConcentricRingsStructurePlacement)set.placement();
      h.assertTrue(placement.count() == 1, "Exactly one candidate in the entire ring placement");
      HashSet<ChunkPos> results = new HashSet<>();

      for (long seed : new long[]{0L, 1L, 20261106L}) {
         ChunkGeneratorStructureState a = state(h, generator, seed);
         List<ChunkPos> first = a.getRingPositionsFor(placement);
         List<ChunkPos> second = state(h, generator, seed).getRingPositionsFor(placement);
         h.assertTrue(first != null && first.size() == 1 && first.equals(second), "A seed produces exactly one stable coordinate");
         ChunkPos pos = first.get(0);
         results.add(pos);
         h.assertTrue(
            placement.isStructureChunk(a, pos.x, pos.z) && !placement.isStructureChunk(a, pos.x + 500, pos.z + 500),
            "Exploring farther cannot repeat the site in another region"
         );
      }

      h.assertTrue(results.size() > 1, "Different world seeds can select different sites");
      h.succeed();
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 300
   )
   public static void normalTerrainGeneratesAndStartReloads(GameTestHelper h) {
      NoiseBasedChunkGenerator generator = normal(h);
      long seed = 20261106L;
      StructureSet set = set(h);
      ConcentricRingsStructurePlacement placement = (ConcentricRingsStructurePlacement)set.placement();
      ChunkPos chunk = state(h, generator, seed).getRingPositionsFor(placement).get(0);
      ServerLevel l = h.getLevel();
      Structure structure = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ID);
      StructureStart start = structure.generate(
         l.registryAccess(),
         generator,
         generator.getBiomeSource(),
         random(h, generator, seed),
         l.getStructureManager(),
         seed,
         chunk,
         0,
         l,
         structure.biomes()::contains
      );
      h.assertTrue(
         start.isValid() && start.getPieces().size() == 1 && start.getPieces().get(0) instanceof QinglanWorldgen.RetreatPiece,
         "Actual normal-terrain generation builds the exploration piece"
      );
      QinglanWorldgen.RetreatPiece piece = (QinglanWorldgen.RetreatPiece)start.getPieces().get(0);
      h.assertTrue(piece.template().getSize().equals(new Vec3i(83, 30, 125)), "Full exploration template selected");
      h.assertTrue(
         piece.templatePosition().getY() >= generator.getSeaLevel() && piece.templatePosition().getY() + 30 < l.getMaxBuildHeight(),
         "Terrain-dependent platform is above sea and within height bounds"
      );
      StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(l);
      CompoundTag saved = start.createTag(context, chunk);
      StructureStart restored = StructureStart.loadStaticStart(context, saved, seed);
      h.assertTrue(
         restored != null
            && restored.isValid()
            && restored.getPieces().size() == 1
            && restored.getPieces().get(0).getBoundingBox().equals(piece.getBoundingBox()),
         "Native structure start and piece survive NBT reload"
      );
      h.succeed();
   }

   @GameTest(
      template = "large_arena",
      timeoutTicks = 300
   )
   public static void naturalPiecePlacesByChunksWithEncounters(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      BlockPos origin = h.absolutePos(new BlockPos(4, 5, 4));
      QinglanWorldgen.RetreatPiece piece = new QinglanWorldgen.RetreatPiece(l.getStructureManager(), origin);
      BlockPos outside = origin.offset(-1, 3, 3);
      l.setBlockAndUpdate(outside, Blocks.BEDROCK.defaultBlockState());
      int minX = origin.getX() >> 4;
      int maxX = origin.getX() + 82 >> 4;
      int minZ = origin.getZ() >> 4;
      int maxZ = origin.getZ() + 124 >> 4;
      boolean reloaded = false;

      for (int x = minX; x <= maxX; x++) {
         for (int z = minZ; z <= maxZ; z++) {
            BoundingBox clip = new BoundingBox(x * 16, l.getMinBuildHeight(), z * 16, x * 16 + 15, l.getMaxBuildHeight() - 1, z * 16 + 15);
            piece.postProcess(l, l.structureManager(), l.getChunkSource().getGenerator(), RandomSource.create(42L), clip, new ChunkPos(x, z), origin);
            if (!reloaded) {
               piece = new QinglanWorldgen.RetreatPiece(l.getStructureManager(), piece.createTag(StructurePieceSerializationContext.fromLevel(l)));
               reloaded = true;
            }
         }
      }

      int patrols = 0;
      int caches = 0;
      int bossSeals = 0;

      for (BlockPos p : BlockPos.betweenClosed(origin, origin.offset(82, 29, 124))) {
         if (l.getBlockEntity(p) instanceof QinglanEncounters.SealEntity seal) {
            h.assertTrue(seal.natural, "Patrol marker remains natural");
            patrols++;
         }

         if (l.getBlockEntity(p) instanceof SwordImmortalEncounter.SealEntity seal) {
            h.assertTrue(seal.natural, "Boss seal remains natural");
            bossSeals++;
         }

         if (l.getBlockEntity(p) instanceof BarrelBlockEntity barrel && barrel.saveWithoutMetadata().contains("LootTable")) {
            caches++;
         }
      }

      h.assertTrue(patrols == 7 && bossSeals == 1 && caches == 4, "Native chunk placement preserves all encounters and one-time cache tables");
      h.assertTrue(l.getBlockState(outside).is(Blocks.BEDROCK), "Placement respects the footprint");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void locateIdIsIndependentOfVanillaTemples(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      Registry<Structure> registry = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
      h.assertTrue(registry.get(ID) instanceof QinglanWorldgen.Retreat, "Qinglan has its own structure ID");
      h.assertTrue(
         registry.get(new ResourceLocation("minecraft:desert_pyramid")) instanceof ChineseTemples.Desert
            && registry.get(new ResourceLocation("minecraft:jungle_pyramid")) instanceof ChineseTemples.Jungle,
         "Previously converted vanilla temples remain their own structures"
      );
      ParseResults<CommandSourceStack> parsed = l.getServer()
         .getCommands()
         .getDispatcher()
         .parse("locate structure xiuxian:qinglan_retreat", l.getServer().createCommandSourceStack());
      h.assertTrue(parsed.getExceptions().isEmpty() && !parsed.getReader().canRead(), "Vanilla locate command accepts the independent Qinglan ID");
      h.succeed();
   }
}
