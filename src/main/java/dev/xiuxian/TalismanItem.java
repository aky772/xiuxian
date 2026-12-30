package dev.xiuxian;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

public final class TalismanItem extends Item {
   public final TalismanKind kind;

   public TalismanItem(TalismanKind kind) {
      super(new Properties().stacksTo(16));
      this.kind = kind;
   }

   @Override
   public Component getName(ItemStack stack) {
      return (Component)(Talismans.enhanced(stack) ? Component.translatable("talisman.xiuxian.enhanced", super.getName(stack)) : super.getName(stack));
   }

   private boolean allowed(Player player) {
      if (player.getCooldowns().isOnCooldown(this)) {
         return false;
      } else if (!Cultivation.initiated(player)) {
         player.displayClientMessage(Component.translatable("talisman.xiuxian.mortal_use"), true);
         return false;
      } else {
         return true;
      }
   }

   static void consumed(Player player, ItemStack stack) {
      if (!player.getAbilities().instabuild) {
         stack.shrink(1);
      }

      for (RegistryObject<Item> item : Talismans.ITEMS.values()) {
         player.getCooldowns().addCooldown(item.get(), 20);
      }
   }

   @Override
   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (level.isClientSide) {
         return InteractionResultHolder.sidedSuccess(stack, true);
      } else {
         if (player instanceof ServerPlayer server && this.allowed(player) && this.kind != TalismanKind.ROCK) {
            if (this.kind != TalismanKind.FIRE && this.kind != TalismanKind.ICE && this.kind != TalismanKind.THUNDER) {
               TalismanEffects.activate(server, this.kind, Talismans.enhanced(stack));
            } else {
               TalismanProjectile projectile = new TalismanProjectile(Talismans.PROJECTILE.get(), level);
               projectile.setOwner(player);
               projectile.setItem(stack.copyWithCount(1));
               projectile.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
               projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 0.0F);
               level.addFreshEntity(projectile);
            }

            consumed(player, stack);
            return InteractionResultHolder.consume(stack);
         }

         return InteractionResultHolder.fail(stack);
      }
   }

   @Override
   public InteractionResult useOn(UseOnContext context) {
      Player player = context.getPlayer();
      if (player == null) {
         return InteractionResult.PASS;
      } else if (this.kind != TalismanKind.ROCK) {
         return this.use(context.getLevel(), player, context.getHand()).getResult();
      } else if (context.getLevel().isClientSide) {
         return InteractionResult.SUCCESS;
      } else {
         if (player instanceof ServerPlayer server && this.allowed(player)) {
            boolean enhanced = Talismans.enhanced(context.getItemInHand());
            if (!TalismanEffects.breakRocks(server, context.getClickedPos())) {
               return InteractionResult.FAIL;
            }

            if (enhanced) {
               server.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 600, 0));
            }

            consumed(player, context.getItemInHand());
            return InteractionResult.CONSUME;
         }

         return InteractionResult.FAIL;
      }
   }
}
