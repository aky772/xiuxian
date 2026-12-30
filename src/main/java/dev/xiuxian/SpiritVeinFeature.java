package dev.xiuxian;

import java.util.ArrayList;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class SpiritVeinFeature extends Feature<NoneFeatureConfiguration> {
   private final int minimum;
   private final int maximum;

   public SpiritVeinFeature(int minimum, int maximum) {
      super(NoneFeatureConfiguration.CODEC);
      this.minimum = minimum;
      this.maximum = maximum;
   }

   private static boolean replaceable(WorldGenLevel level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      return state.is(BlockTags.STONE_ORE_REPLACEABLES) || state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
   }

   @Override
   public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
      WorldGenLevel level = context.level();
      int target = this.minimum + context.random().nextInt(this.maximum - this.minimum + 1);
      int placed = 0;
      ArrayList<BlockPos> ores = new ArrayList<>();
      ArrayList<BlockPos> frontier = new ArrayList<>();
      HashSet<BlockPos> visited = new HashSet<>();
      frontier.add(context.origin());

      while (placed < target && !frontier.isEmpty() && visited.size() < target * 12) {
         BlockPos pos = frontier.remove(context.random().nextInt(frontier.size()));
         if (visited.add(pos) && level.ensureCanWrite(pos) && replaceable(level, pos)) {
            boolean deep = level.getBlockState(pos).is(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
            level.setBlock(pos, (deep ? CultivationResources.DEEP_ORE : CultivationResources.ORE).get().defaultBlockState(), 2);
            ores.add(pos.immutable());
            placed++;

            for (Direction direction : Direction.values()) {
               BlockPos next = pos.relative(direction);
               if (!visited.contains(next)) {
                  frontier.add(next);
               }
            }
         }
      }

      if (this.minimum > 2 && placed > 1) {
         BlockPos core = ores.remove(0);
         level.setBlock(core, VeinBlocks.CORE.get().defaultBlockState(), 2);
         if (level.getBlockEntity(core) instanceof VeinBlocks.CoreEntity entity) {
            CompoundTag tag = new CompoundTag();
            ListTag list = new ListTag();
            CompoundTag c = new CompoundTag();
            c.putLong("pos", core.asLong());
            c.putInt("tier", this.minimum < 20 ? 1 : (this.minimum < 50 ? 2 : 3));
            c.putInt("surface", level.getHeight(Types.WORLD_SURFACE_WG, core.getX(), core.getZ()));
            ListTag entries = new ListTag();

            for (BlockPos ore : ores) {
               CompoundTag o = new CompoundTag();
               o.putLong("pos", ore.asLong());
               entries.add(o);
            }

            c.put("ores", entries);
            list.add(c);
            tag.put("cores", list);
            entity.generated = tag;
            entity.setChanged();
         }
      }

      return placed > 0;
   }
}
