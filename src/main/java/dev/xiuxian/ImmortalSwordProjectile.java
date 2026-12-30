package dev.xiuxian;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.network.NetworkHooks;

public final class ImmortalSwordProjectile extends ThrowableItemProjectile {
   float damage = 28.0F;

   public ImmortalSwordProjectile(EntityType<? extends ImmortalSwordProjectile> t, Level l) {
      super(t, l);
   }

   @Override
   protected Item getDefaultItem() {
      return ForgingContent.BLANKS.get("spirit_gold_sword").get();
   }

   @Override
   protected float getGravity() {
      return 0.0F;
   }

   @Override
   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }

   @Override
   protected boolean canHitEntity(Entity e) {
      return super.canHitEntity(e) && (!(e instanceof LivingEntity living) || this.getOwner() instanceof SwordImmortalBoss boss && boss.canDamage(living));
   }

   boolean damage(LivingEntity target) {
      if (this.getOwner() instanceof SwordImmortalBoss boss
         && boss.isAlive()
         && boss.canDamage(target)
         && target.hurt(this.damageSources().indirectMagic(this, boss), this.damage)) {
         return true;
      }

      return false;
   }

   @Override
   public void tick() {
      super.tick();
      if (!this.level().isClientSide) {
         if (this.tickCount < 80 && this.getOwner() != null && this.getOwner().isAlive()) {
            if (this.level() instanceof ServerLevel l) {
               l.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 1, 0.02, 0.02, 0.02, 0.0);
            }
         } else {
            this.discard();
         }
      }
   }

   @Override
   protected void onHit(HitResult hit) {
      super.onHit(hit);
      if (!this.level().isClientSide) {
         if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity target) {
            this.damage(target);
         }

         this.discard();
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag t) {
      super.addAdditionalSaveData(t);
      t.putFloat("SwordDamage", this.damage);
      t.putInt("Age", this.tickCount);
   }

   @Override
   public void readAdditionalSaveData(CompoundTag t) {
      super.readAdditionalSaveData(t);
      this.damage = Math.max(0.0F, Math.min(100.0F, t.getFloat("SwordDamage")));
      this.tickCount = Math.max(0, t.getInt("Age"));
   }
}
