package dev.xiuxian;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties.Builder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;

public final class SpiritFoodItem extends Item {
   private static final int DURATION = 6000;
   private final SpiritFoodKind kind;

   public SpiritFoodItem(SpiritFoodKind kind) {
      super(
         new Properties()
            .stacksTo(kind.container == null ? 64 : 1)
            .food(new Builder().nutrition(kind.nutrition).saturationMod(kind.saturation).alwaysEat().build())
      );
      this.kind = kind;
   }

   @Override
   public int getUseDuration(ItemStack stack) {
      return this.kind == SpiritFoodKind.DRINK ? 16 : 32;
   }

   @Override
   public UseAnim getUseAnimation(ItemStack stack) {
      return this.kind == SpiritFoodKind.DRINK ? UseAnim.DRINK : UseAnim.EAT;
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
      ItemStack result = super.finishUsingItem(stack, level, entity);
      if (!level.isClientSide && entity instanceof ServerPlayer player) {
         switch (this.kind) {
            case RICE:
               player.addEffect(new MobEffectInstance(SpiritualFarming.MANA_REGEN.get(), 6000));
               break;
            case BREAD:
               player.addEffect(new MobEffectInstance(CultivationResources.NOURISHMENT.get(), 6000));
               break;
            case STEAK:
               player.addEffect(new MobEffectInstance(SpiritualFarming.ATTACK.get(), 6000));
               player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6000));
               break;
            case STEW:
               player.addEffect(new MobEffectInstance(SpiritualFarming.VITALITY.get(), 6000));
               break;
            case POTATO:
               player.addEffect(new MobEffectInstance(SpiritualFarming.DEFENSE.get(), 6000));
               player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 6000));
               break;
            case SOUP:
               player.addEffect(new MobEffectInstance(SpiritualFarming.SPEED.get(), 6000));
               player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 6000));
               break;
            case DRINK:
               player.heal(6.0F);
               CultivationFoundation.restoreMana(player, 30.0);
               break;
            case CAKE:
               player.addEffect(new MobEffectInstance(SpiritualFarming.STARLIGHT.get(), 6000));
               player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 6000));
         }

         if (this.kind.container != null && !player.getAbilities().instabuild) {
            ItemStack container = new ItemStack(this.kind.container);
            if (result.isEmpty()) {
               return container;
            }

            if (!player.getInventory().add(container)) {
               player.drop(container, false);
            }
         }

         return result;
      } else {
         return result;
      }
   }
}
