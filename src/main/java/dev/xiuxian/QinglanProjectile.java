package dev.xiuxian;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class QinglanProjectile extends ThrowableItemProjectile {
   private boolean sword;

   public QinglanProjectile(EntityType<? extends QinglanProjectile> type, Level level) {
      super(type, level);
   }

   @Override
   protected Item getDefaultItem() {
      return Talismans.PAPER.get();
   }

   void configure(boolean sword, LivingEntity target) {
      this.sword = sword;
      this.setItem(sword ? SoulProjectile.sword() : TalismanKind.ICE.output(false));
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
   public void tick() {
      Vec3 speed = this.getDeltaMovement();
      super.tick();
      if (this.isInWater() && !this.isRemoved()) {
         this.setDeltaMovement(speed);
      }

      if (!this.level().isClientSide && (this.tickCount >= 60 || this.getOwner() == null || !this.getOwner().isAlive())) {
         this.discard();
      }
   }

   private boolean valid(LivingEntity e) {
      return e != this.getOwner()
         && e.isAlive()
         && !(e instanceof QinglanMob)
         && !(e instanceof SectMember)
         && !(e instanceof TamableAnimal)
         && (!(e instanceof Player p) || !p.isCreative() && !p.isSpectator());
   }

   @Override
   protected boolean canHitEntity(Entity e) {
      return super.canHitEntity(e) && (!(e instanceof LivingEntity living) || this.valid(living));
   }

   boolean damage(LivingEntity target) {
      if (this.getOwner() instanceof QinglanMob owner && owner.isAlive() && this.valid(target)) {
         boolean hit = target.hurt(
            this.sword ? this.damageSources().mobAttack(owner) : this.damageSources().indirectMagic(this, owner),
            (float)(owner.kind.skill * QinglanEncounters.DAMAGE.get())
         );
         if (hit && !this.sword) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0));
         }

         return hit;
      }

      return false;
   }

   @Override
   protected void onHit(HitResult hit) {
      super.onHit(hit);
      if (!this.level().isClientSide) {
         if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity living) {
            this.damage(living);
         }

         if (this.level() instanceof ServerLevel server) {
            server.sendParticles(this.sword ? ParticleTypes.CRIT : ParticleTypes.SNOWFLAKE, this.getX(), this.getY(), this.getZ(), 10, 0.2, 0.2, 0.2, 0.01);
         }

         this.discard();
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      tag.putBoolean("Sword", this.sword);
      tag.putInt("Age", this.tickCount);
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      this.sword = tag.getBoolean("Sword");
      this.tickCount = tag.getInt("Age");
   }
}
