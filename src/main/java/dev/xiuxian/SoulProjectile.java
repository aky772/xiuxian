package dev.xiuxian;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class SoulProjectile extends ThrowableItemProjectile {
   private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SoulProjectile.class, EntityDataSerializers.INT);
   private int tier = 7;
   private UUID target;

   public SoulProjectile(EntityType<? extends SoulProjectile> t, Level l) {
      super(t, l);
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(KIND, 0);
   }

   int kind() {
      return this.entityData.get(KIND);
   }

   @Override
   protected Item getDefaultItem() {
      return Items.FIRE_CHARGE;
   }

   static ItemStack sword() {
      return new ItemStack(ForgingContent.BLANKS.get("spirit_gold_sword").get());
   }

   void configure(int kind, int tier, LivingEntity target) {
      this.entityData.set(KIND, Math.max(0, Math.min(2, kind)));
      this.tier = tier;
      this.target = target.getUUID();
      this.setItem(kind == 2 ? sword() : new ItemStack(kind == 0 ? Items.FIRE_CHARGE : Items.PRISMARINE_CRYSTALS));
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
      Vec3 velocity = this.getDeltaMovement();
      super.tick();
      if (this.isInWater() && !this.isRemoved()) {
         this.setDeltaMovement(velocity);
      }

      if (this.level() instanceof ServerLevel l) {
         if (this.tickCount < 80 && this.getOwner() != null && this.getOwner().isAlive()) {
            if (this.kind() == 2 && this.tickCount <= 12 && this.target != null && l.getEntity(this.target) instanceof LivingEntity e) {
               Vec3 desired = e.getBoundingBox().getCenter().subtract(this.position()).normalize().scale(1.25);
               this.setDeltaMovement(this.getDeltaMovement().scale(0.85).add(desired.scale(0.15)));
            }

            l.sendParticles(
               this.kind() == 0 ? ParticleTypes.FLAME : (this.kind() == 1 ? ParticleTypes.SNOWFLAKE : ParticleTypes.END_ROD),
               this.getX(),
               this.getY(),
               this.getZ(),
               2,
               0.04,
               0.04,
               0.04,
               0.0
            );
         } else {
            this.discard();
         }
      }
   }

   @Override
   protected boolean canHitEntity(Entity e) {
      return super.canHitEntity(e) && (!(e instanceof LivingEntity living) || this.getOwner() instanceof AncientSoul soul && soul.canDamage(living));
   }

   boolean damage(LivingEntity target) {
      if (this.getOwner() instanceof AncientSoul owner && owner.isAlive() && owner.canDamage(target)) {
         float amount = (float)(
            (double)(this.kind() == 2 ? (this.tier == 7 ? 26 : 28) : (this.kind() == 0 ? (this.tier == 7 ? 22 : 24) : (this.tier == 7 ? 20 : 22)))
               * RuinBosses.DAMAGE_SCALE.get()
         );
         boolean hit = target.hurt(this.kind() == 2 ? this.damageSources().mobAttack(owner) : this.damageSources().indirectMagic(this, owner), amount);
         if (hit && this.kind() == 0) {
            target.setSecondsOnFire(4);
         }

         if (hit && this.kind() == 1) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze(), target.getTicksFrozen() + 100));
         }

         return hit;
      }

      return false;
   }

   @Override
   protected void onHit(HitResult hit) {
      super.onHit(hit);
      if (this.level() instanceof ServerLevel l) {
         label36: {
            if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity target) {
               this.damage(target);
               break label36;
            }

            if (this.kind() == 0) {
               for (LivingEntity e : l.getEntitiesOfClass(
                  LivingEntity.class, new AABB(hit.getLocation(), hit.getLocation()).inflate(1.6), ex -> ex.distanceToSqr(hit.getLocation()) <= 2.56
               )) {
                  this.damage(e);
               }
            }
         }

         l.sendParticles(
            this.kind() == 0 ? ParticleTypes.FLAME : (this.kind() == 1 ? ParticleTypes.SNOWFLAKE : ParticleTypes.CRIT),
            this.getX(),
            this.getY(),
            this.getZ(),
            16,
            0.4,
            0.4,
            0.4,
            0.02
         );
         this.discard();
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag t) {
      super.addAdditionalSaveData(t);
      t.putInt("Kind", this.kind());
      t.putInt("Tier", this.tier);
      t.putInt("Age", this.tickCount);
      if (this.target != null) {
         t.putUUID("Target", this.target);
      }
   }

   @Override
   public void readAdditionalSaveData(CompoundTag t) {
      super.readAdditionalSaveData(t);
      this.entityData.set(KIND, Math.max(0, Math.min(2, t.getInt("Kind"))));
      this.tier = Math.max(7, Math.min(8, t.getInt("Tier")));
      this.tickCount = Math.max(0, t.getInt("Age"));
      this.target = t.hasUUID("Target") ? t.getUUID("Target") : null;
   }
}
