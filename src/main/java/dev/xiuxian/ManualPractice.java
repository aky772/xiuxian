package dev.xiuxian;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class ManualPractice {
   public static final int MAX_RANK = 9;

   public static int rank(Player p) {
      return Math.max(0, Math.min(9, CultivationFoundation.data(p).getInt("ManualRank")));
   }

   public static double points(Player p) {
      return Math.max(0.0, CultivationFoundation.data(p).getDouble("ManualPractice"));
   }

   public static int required(Player p) {
      return rank(p) == 9 ? 0 : Cultivation.MANUAL_PRACTICE_BASE.get() * (rank(p) + 1);
   }

   public static double power(Player p) {
      return 1.0 + (double)rank(p) * Cultivation.MANUAL_POWER_PER_RANK.get();
   }

   public static void reset(CompoundTag tag) {
      tag.putInt("ManualRank", 0);
      tag.putDouble("ManualPractice", 0.0);
   }

   public static void train(ServerPlayer p, double gain) {
      ManualDefinition manual = CultivationFoundation.active(p);
      if (manual != null && Double.isFinite(gain) && !(gain <= 0.0)) {
         int rank = rank(p);

         double total;
         for (total = points(p) + gain; rank < 9 && total >= (double)(Cultivation.MANUAL_PRACTICE_BASE.get() * (rank + 1)); rank++) {
            total -= (double)(Cultivation.MANUAL_PRACTICE_BASE.get() * (rank + 1));
         }

         CompoundTag tag = CultivationFoundation.data(p);
         tag.putInt("ManualRank", rank);
         tag.putDouble("ManualPractice", rank == 9 ? 0.0 : total);
         CultivationFoundation.save(p, tag);
      }
   }

   public static void promote(ServerPlayer p, int layers) {
      ManualDefinition manual = CultivationFoundation.active(p);
      if (manual != null && layers > 0) {
         CompoundTag tag = CultivationFoundation.data(p);
         int next = Math.min(9, rank(p) + layers);
         tag.putInt("ManualRank", next);
         if (next == 9) {
            tag.putDouble("ManualPractice", 0.0);
         }

         CultivationFoundation.save(p, tag);
      }
   }
}
