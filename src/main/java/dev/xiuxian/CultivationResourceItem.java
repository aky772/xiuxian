package dev.xiuxian;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult.Type;

public class CultivationResourceItem extends Item {
   private final CultivationResourceItem.Kind kind;

   public CultivationResourceItem(CultivationResourceItem.Kind kind) {
      super(new Properties());
      this.kind = kind;
   }

   private boolean ready(Player player) {
      if (player.level().isClientSide) {
         return true;
      } else if (!Cultivation.initiated(player)) {
         if (!player.level().isClientSide) {
            player.displayClientMessage(Component.translatable("message.xiuxian.need_initiation"), true);
         }

         return false;
      } else if (CultivationFoundation.blocked(player)) {
         if (!player.level().isClientSide) {
            player.displayClientMessage(
               Component.translatable(Cultivation.currentProgress(player).level() == 9 ? "screen.xiuxian.progress_full" : "screen.xiuxian.manual_gate"), true
            );
         }

         return false;
      } else {
         return true;
      }
   }

   @Override
   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (kind==Kind.PILL && player instanceof ServerPlayer server && QiTraining.gate(server)){
         if(Cultivation.progress(server).level()==3 && !server.isSpectator() && server.isAlive()){
            stack.shrink(1);
            QiTraining.promote(server,3);
         }else GateMenu.open(server);
         return InteractionResultHolder.success(stack);
      }
      if (!this.ready(player)) {
         return InteractionResultHolder.fail(stack);
      } else if (this.kind == CultivationResourceItem.Kind.PILL) {
         player.startUsingItem(hand);
         return InteractionResultHolder.consume(stack);
      } else if (getPlayerPOVHitResult(level, player, Fluid.NONE).getType() != Type.MISS) {
         return InteractionResultHolder.pass(stack);
      } else {
         if (player instanceof ServerPlayer server) {
            int amount = this.kind == CultivationResourceItem.Kind.STONE ? Cultivation.STONE_POINTS.get() : Cultivation.STONE_2_POINTS.get();
            if (Cultivation.addProgress(server, amount)) {
               if (!player.getAbilities().instabuild) {
                  stack.shrink(1);
               }

               player.getCooldowns().addCooldown(this, 10);
            }
         }

         return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
      }
   }

   @Override
   public int getUseDuration(ItemStack stack) {
      return this.kind == CultivationResourceItem.Kind.PILL ? 32 : 0;
   }

   @Override
   public UseAnim getUseAnimation(ItemStack stack) {
      return this.kind == CultivationResourceItem.Kind.PILL ? UseAnim.EAT : UseAnim.NONE;
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
      if (entity instanceof ServerPlayer player && this.ready(player)) {
         CultivationProgress before = Cultivation.currentProgress(player);
         int base = Cultivation.currentProgressBase(player);
         if (Cultivation.addProgress(player, Cultivation.PILL_POINTS.get())) {
            if (!player.getAbilities().instabuild) {
               stack.shrink(1);
            }

            CultivationProgress after = Cultivation.currentProgress(player);
            long gained = (long)after.points()
               - (long)before.points()
               + (long)base * (long)(after.level() * (after.level() - 1) - before.level() * (before.level() - 1)) / 2L;
            Component progress = after.level() == 9 && after.full(base)
               ? Component.translatable("screen.xiuxian.progress_full")
               : Component.literal(after.points() + " / " + after.required(base));
            player.displayClientMessage(
               Component.translatable(
                  GoldenCore.active(player) ? "core.xiuxian.pill_progress" : FoundationBreakthrough.founded(player) ? "foundation.xiuxian.pill_progress" : "message.xiuxian.pill_progress",
                  gained,
                  after.level(),
                  progress
               ),
               false
            );
         }
      }

      return stack;
   }

   public static enum Kind {
      STONE,
      STONE_2,
      PILL;
   }
}
