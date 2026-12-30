package dev.xiuxian;

import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

final class TempleShell {
   static void build(TempleShell.Placer p, boolean jungle) {
      int width = jungle ? 12 : 21;
      int depth = jungle ? 15 : 21;
      int height = jungle ? 9 : 14;

      for (int x = 0; x < width; x++) {
         for (int y = 1; y <= height; y++) {
            for (int z = 0; z < depth; z++) {
               p.put(Blocks.AIR.defaultBlockState(), x, y, z);
            }
         }
      }

      int x0 = jungle ? 1 : 3;
      int x1 = jungle ? 10 : 17;
      int z0 = jungle ? 3 : 5;
      int z1 = jungle ? 13 : 18;
      int beam = jungle ? 3 : 5;
      BlockState stone = (jungle ? Blocks.MOSSY_STONE_BRICKS : Blocks.CUT_SANDSTONE).defaultBlockState();
      BlockState wall = (jungle ? Blocks.WHITE_TERRACOTTA : Blocks.SMOOTH_SANDSTONE).defaultBlockState();

      for (int x = x0; x <= x1; x++) {
         for (int z = z0; z <= z1; z++) {
            if (x == x0 || x == x1 || z == z0 || z == z1) {
               boolean door = z == z0 && Math.abs((double)x - (double)(x0 + x1) / 2.0) < 1.6;

               for (int y = 1; y < beam; y++) {
                  if (!door) {
                     p.put(y == 1 ? stone : wall, x, y, z);
                  }
               }

               p.put(Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, x != x0 && x != x1 ? Axis.X : Axis.Z), x, beam, z);
            }
         }
      }

      for (int x : new int[]{x0, x1}) {
         for (int zx : new int[]{z0, z1, (z0 + z1) / 2}) {
            for (int yx = 1; yx <= beam; yx++) {
               p.put(ChineseArchitecture.COLUMN.get().defaultBlockState(), x, yx, zx);
            }
         }
      }

      for (int x : new int[]{x0, x1}) {
         for (int zx = z0 + 2; zx < z1; zx += 3) {
            p.put(ChineseArchitecture.WINDOW.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST), x, 2, zx);
         }
      }

      roof(p, jungle ? 0 : 1, jungle ? 2 : 3, jungle ? 11 : 19, jungle ? 14 : 20, beam + 1, jungle);
      int cx = (x0 + x1) / 2;

      for (int x = cx - 1; x <= cx + 1; x++) {
         p.put(Blocks.STONE_BRICK_SLAB.defaultBlockState(), x, 1, z1 - 1);
      }

      for (int x : new int[]{x0 + 1, x1 - 1}) {
         p.put(ChineseArchitecture.LAMP.get().defaultBlockState(), x, 1, z0 - 1);
      }

      if (!jungle) {
         for (int x : new int[]{6, 14}) {
            for (int yx = 1; yx <= 3; yx++) {
               p.put(Blocks.CHISELED_SANDSTONE.defaultBlockState(), x, yx, 1);
            }
         }

         for (int x = 6; x <= 14; x++) {
            p.put(Blocks.CUT_SANDSTONE.defaultBlockState(), x, 4, 1);
         }

         roof(p, 5, 0, 15, 2, 5, false);
      }
   }

   static void roof(TempleShell.Placer p, int x0, int z0, int x1, int z1, int base, boolean ruined) {
      int center = (x0 + x1) / 2;

      for (int x = x0; x <= x1; x++) {
         for (int z = z0; z <= z1; z++) {
            int distance = Math.min(x - x0, x1 - x);
            int y = base + (distance + 1) / 2;
            if (!ruined || Math.abs(x - center) <= 1 || (x * 31 + z * 17) % 29 != 0) {
               BlockState state = x != center && ((x1 - x0) % 2 != 1 || x != center + 1)
                  ? ChineseArchitecture.STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, x < center ? Direction.EAST : Direction.WEST)
                  : ChineseArchitecture.RIDGE.get().defaultBlockState();
               p.put(state, x, y, z);
               if ((z == z0 || z == z1) && x > x0 + 1 && x < x1 - 1) {
                  for (int under = base; under < y; under++) {
                     p.put(Blocks.DARK_OAK_PLANKS.defaultBlockState(), x, under, z);
                  }
               }
            }
         }
      }

      for (int x : new int[]{x0, x1}) {
         for (int zx : new int[]{z0, z1}) {
            p.put(
               ChineseArchitecture.EAVES
                  .get()
                  .defaultBlockState()
                  .setValue(
                     HorizontalDirectionalBlock.FACING, zx == z0 ? (x == x0 ? Direction.NORTH : Direction.EAST) : (x == x0 ? Direction.WEST : Direction.SOUTH)
                  ),
               x,
               base,
               zx
            );
         }
      }
   }

   private TempleShell() {
   }

   @FunctionalInterface
   interface Placer {
      void put(BlockState var1, int var2, int var3, int var4);
   }
}
