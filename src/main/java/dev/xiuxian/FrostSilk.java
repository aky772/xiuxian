package dev.xiuxian;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

public class FrostSilk extends ThrowableItemProjectile {
   public FrostSilk(EntityType<? extends ThrowableItemProjectile> type, Level level) {
      super(type, level);
      this.setNoGravity(true);
   }

   @Override
   protected Item getDefaultItem() {
      return Items.SNOWBALL;
   }

   @Override
   public boolean isPickable() {
      return true;
   }

   @Override
   public boolean hurt(DamageSource source, float amount) {
      if (!this.level().isClientSide) {
         this.discard();
      }

      return true;
   }

   @Override
   public void tick() {
      super.tick();
      if (this.tickCount > 80) {
         this.discard();
      }
   }

   @Override
   protected void onHitEntity(EntityHitResult hit) {
      if (!this.level().isClientSide && hit.getEntity() instanceof LivingEntity living && living != this.getOwner()) {
         living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
         this.discard();
      }
   }

   @Override
   protected void onHitBlock(BlockHitResult hit) {
      if (!this.level().isClientSide) {
         this.discard();
      }
   }
}
