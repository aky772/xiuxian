package dev.xiuxian;

import com.mojang.serialization.Codec;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureEntityInfo;

public final class SectVillageProcessor extends StructureProcessor {
   public static final SectVillageProcessor INSTANCE = new SectVillageProcessor();
   public static final Codec<SectVillageProcessor> CODEC = Codec.unit(INSTANCE);

   @Override
   protected StructureProcessorType<?> getType() {
      return SectContent.PROCESSOR.get();
   }

   static long mix(long n) {
      n = (n ^ n >>> 30) * -4658895280553007687L;
      n = (n ^ n >>> 27) * -7723592293110705685L;
      return n ^ n >>> 31;
   }

   static boolean plot(long seed, BlockPos pos) {
      return Math.floorMod(mix(seed ^ pos.asLong()), 100) < 35;
   }

   private SectContext context(LevelReader reader, BlockPos origin, BlockPos pos) {
      ServerLevel server = reader instanceof WorldGenRegion region ? region.getLevel() : (reader instanceof ServerLevel level ? level : null);
      if (server == null) {
         throw new IllegalStateException("Sect village processing requires a server world");
      } else {
         StructureManager manager = reader instanceof WorldGenRegion regionx ? server.structureManager().forWorldGenRegion(regionx) : server.structureManager();
         HashSet<Structure> villages = new HashSet<>();
         server.registryAccess().registryOrThrow(Registries.STRUCTURE).getTagOrEmpty(StructureTags.VILLAGE).forEach(h -> villages.add(h.value()));
         List<StructureStart> starts = manager.startsForStructure(new ChunkPos(pos), villages::contains);
         StructureStart start = starts.stream().filter(s -> s.getPieces().stream().anyMatch(piece -> {
               if (piece instanceof PoolElementStructurePiece p && p.getPosition().equals(origin)) {
                  return true;
               }

               return false;
            })).findFirst().orElse(null);
         ChunkPos chunk = start != null ? start.getChunkPos() : new ChunkPos(origin);
         return SectContext.create(server.getSeed(), server.dimension().location().toString(), chunk);
      }
   }

   static Block replacement(Block block) {
      if (block == Blocks.BREWING_STAND) {
         return Xiuxian.FURNACE.get();
      } else if (block == Blocks.BLAST_FURNACE || block instanceof AnvilBlock) {
         return ForgingContent.BASIC_FORGING_TABLE.get();
      } else if (block != Blocks.CARTOGRAPHY_TABLE && block != Blocks.LECTERN) {
         return block == Blocks.SMOKER ? SpiritualFarming.KITCHEN.get() : null;
      } else {
         return Talismans.TABLE.get();
      }
   }

   static BlockPos corePosition(LevelReader level, BlockPos raw) {
      return new BlockPos(raw.getX(), Math.max(level.getMinBuildHeight() + 1, raw.getY()), raw.getZ());
   }

   private CompoundTag metadata(CompoundTag input, SectContext context) {
      CompoundTag result = input == null ? new CompoundTag() : input.copy();
      CompoundTag forge = result.getCompound("ForgeData");
      forge.put("SectContext", context.save());
      result.put("ForgeData", forge);
      return result;
   }

   @Override
   public StructureBlockInfo processBlock(
      LevelReader level, BlockPos origin, BlockPos pivot, StructureBlockInfo original, StructureBlockInfo current, StructurePlaceSettings settings
   ) {
      BlockState state = current.state();
      boolean oreCell = original.state().is(CultivationResources.ORE.get());
      Block target = replacement(original.state().getBlock());
      boolean tagged = current.nbt() != null && current.nbt().getCompound("ForgeData").getBoolean("SectGenerated");
      boolean farm = original.state().is(Blocks.FARMLAND);
      boolean crop = original.state().getBlock() instanceof CropBlock;
      if (oreCell) {
         return !level.getBlockState(current.pos()).is(BlockTags.BASE_STONE_OVERWORLD)
            ? null
            : new StructureBlockInfo(
               current.pos(), (current.pos().getY() < 0 ? CultivationResources.DEEP_ORE : CultivationResources.ORE).get().defaultBlockState(), null
            );
      } else if (target == null && !tagged && !farm && !crop) {
         return current;
      } else {
         if (tagged) {
            state = original.state();
         }

         int surfaceY = current.pos().getY() + 12;
         if (tagged && original.state().is(VeinBlocks.CORE.get())) {
            current = new StructureBlockInfo(corePosition(level, current.pos()), current.state(), current.nbt());
         }

         SectContext context = this.context(level, origin, current.pos());
         if (target != null) {
            BlockState next = target.defaultBlockState();
            if (next.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
               next = next.setValue(BlockStateProperties.HORIZONTAL_FACING, state.getValue(BlockStateProperties.HORIZONTAL_FACING));
            }

            return new StructureBlockInfo(current.pos(), next, this.metadata(null, context));
         } else if (farm && plot(context.seed(), current.pos())) {
            return new StructureBlockInfo(current.pos(), SectContent.SOIL.get().defaultBlockState(), this.metadata(null, context));
         } else if (crop && plot(context.seed(), current.pos().below())) {
            int pick = Math.floorMod(mix(context.seed() ^ current.pos().asLong() ^ 14461L), 16);
            BlockState next;
            if(pick==0 && Math.floorMod(mix(current.pos().asLong()),2)==0){
               next=FoundationContent.PLANT.get().defaultBlockState().setValue(FoundationContent.FruitPlant.AGE,3);
            } else if (pick < 8) {
               next = Xiuxian.HERBS
                  .get(HerbKind.values()[pick])
                  .get()
                  .defaultBlockState()
                  .setValue(QiHerb.AGE, Integer.valueOf(1 + Math.floorMod(mix(current.pos().asLong()), 2)));
            } else {
               next = SpiritualFarming.CROPS
                  .get(FoodPlantKind.values()[pick - 8])
                  .get()
                  .defaultBlockState()
                  .setValue(FoodPlantBlock.AGE, Integer.valueOf(1 + Math.floorMod(mix(current.pos().asLong()), 3)));
            }

            return new StructureBlockInfo(current.pos(), next, null);
         } else if (tagged) {
            CompoundTag nbt = this.metadata(current.nbt(), context);
            CompoundTag forge = nbt.getCompound("ForgeData");
            if (forge.getBoolean("SectDefenseChoice")) {
               ListTag items = new ListTag();
               CompoundTag item = new CompoundTag();
               item.putByte("Slot", (byte)0);
               item.putByte("Count", (byte)1);
               item.putString("id", "xiuxian:" + ((context.seed() & 1L) == 0L ? FormationKind.GUARDIAN.id : FormationKind.ASSAULT.id));
               items.add(item);
               nbt.put("Items", items);
            }

            if (forge.getBoolean("SectAnchor")) {
               long[] locals = forge.getLongArray("SectLocalFlags");
               long[] flags = new long[locals.length];

               for (int i = 0; i < locals.length; i++) {
                  flags[i] = StructureTemplate.calculateRelativePosition(settings, BlockPos.of(locals[i])).offset(origin).asLong();
               }

               forge.putLongArray("SectFlags", flags);
               forge.putLong(
                  "SectDefense", StructureTemplate.calculateRelativePosition(settings, BlockPos.of(forge.getLong("SectLocalDefense"))).offset(origin).asLong()
               );
               forge.putLong(
                  "SectCore",
                  corePosition(level, StructureTemplate.calculateRelativePosition(settings, BlockPos.of(forge.getLong("SectLocalCore"))).offset(origin))
                     .asLong()
               );
            }

            if (state.is(VeinBlocks.CORE.get())) {
               CompoundTag core = new CompoundTag();
               core.putLong("pos", current.pos().asLong());
               core.putInt("tier", 2);
               core.putInt("surface", surfaceY);
               ListTag ores = new ListTag();

               for (long local : forge.getLongArray("SectLocalOres")) {
                  CompoundTag ore = new CompoundTag();
                  ore.putLong("pos", StructureTemplate.calculateRelativePosition(settings, BlockPos.of(local)).offset(origin).asLong());
                  ore.putInt("seconds", 0);
                  ores.add(ore);
               }

               core.put("ores", ores);
               ListTag cores = new ListTag();
               cores.add(core);
               CompoundTag vein = new CompoundTag();
               vein.put("cores", cores);
               nbt.put("vein", vein);
            }

            return new StructureBlockInfo(current.pos(), state, nbt);
         } else {
            return current;
         }
      }
   }

   @Override
   public StructureEntityInfo processEntity(
      LevelReader level,
      BlockPos origin,
      StructureEntityInfo original,
      StructureEntityInfo current,
      StructurePlaceSettings settings,
      StructureTemplate template
   ) {
      String id = current.nbt.getString("id");
      if (id.equals("minecraft:iron_golem")) {
         return null;
      } else if (!id.equals("minecraft:villager") && !id.equals("minecraft:zombie_villager")) {
         return current;
      } else {
         CompoundTag tag = current.nbt.copy();
         tag.putString("id", "xiuxian:sect_disciple");
         tag.put("SectContext", this.context(level, origin, current.blockPos).save());
         tag.putInt("SectRealm", 0);
         return new StructureEntityInfo(current.pos, current.blockPos, tag);
      }
   }
}
