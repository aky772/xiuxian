package dev.xiuxian;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class RealmProgression {
   private static final double LEGACY_BASE_HOURS = 37.5;

   static int base(double hours) {
      double scaled = (double)Cultivation.legacyProgressBase() * hours / 37.5;
      return (int)Math.max(1L, Math.min(238609294L, Math.round(scaled)));
   }

   static int rescale(int points, int previousBase, int currentBase, int layer) {
      if (layer == 0) {
         return 0;
      } else {
         long bounded = Math.min((long)Math.max(0, points), (long)Math.max(1, previousBase) * (long)layer);
         return (int)Math.min((long)currentBase * (long)layer, bounded * (long)currentBase / (long)Math.max(1, previousBase));
      }
   }

   public static int foundationBase() {
      return base(FoundationBreakthrough.FOUNDATION_HOURS.get()*2.5);
   }

   public static CultivationProgress progress(Player player) {
      CompoundTag tag = CultivationFoundation.data(player);
      int layer = Math.max(1, Math.min(9, tag.getInt("FoundationLayer")));
      int oldBase = tag.contains("FoundationProgressBase") ? tag.getInt("FoundationProgressBase") : foundationBase();
      return new CultivationProgress(layer, rescale(tag.getInt("FoundationProgress"), oldBase, foundationBase(), layer));
   }

   static void save(Player player, CultivationProgress progress) {
      CompoundTag tag = CultivationFoundation.data(player);
      tag.putInt("FoundationLayer", progress.level());
      tag.putInt("FoundationProgress", progress.points());
      tag.putInt("FoundationProgressBase", foundationBase());
      CultivationFoundation.save(player, tag);
   }

   public static int layer(Player player) {
      return FoundationBreakthrough.founded(player) ? progress(player).level() : 0;
   }

   static double extra(Player player, double perLayer) {
      int core = GoldenCore.active(player) ? GoldenCore.progress(player).level() : 0;
      return (Math.max(0, layer(player) - 1) + core) * perLayer;
   }

   static void advance(ServerPlayer player, int amount) {
      CultivationProgress before = progress(player);
      CultivationProgress after = before.advance(amount, foundationBase(), Math.min(RealmPills.ceiling(player,before.level()),CultivationFoundation.coverage(player)));
      if (!after.equals(before)) {
         save(player, after);
      }

      float oldMaximum = player.getMaxHealth();
      Cultivation.applyAttributes(player);
      if (after.level() > before.level()) {
         ManualPractice.promote(player, after.level() - before.level());
         player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + Math.max(0.0F, player.getMaxHealth() - oldMaximum)));
         player.sendSystemMessage(Component.translatable("foundation.xiuxian.layer_up", after.level()));
      }
   }

   public static double recovery(Player player) {
      return FoundationBreakthrough.founded(player)
         ? FoundationBreakthrough.RECOVERY.get() * (1.0 + extra(player, FoundationBreakthrough.RECOVERY_PER_LAYER.get()))
         : 1.0;
   }

   private RealmProgression() {
   }
}
