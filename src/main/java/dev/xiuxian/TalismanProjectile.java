package dev.xiuxian;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class TalismanProjectile extends ThrowableItemProjectile {
   public TalismanProjectile(EntityType<? extends TalismanProjectile> type, Level level) {
      super(type, level);
   }

   @Override
   protected Item getDefaultItem() {
      return Talismans.ITEMS.get(TalismanKind.FIRE).get();
   }

   TalismanKind kind() {
      return this.getItem().getItem() instanceof TalismanItem item ? item.kind : TalismanKind.FIRE;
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
      super.tick();
      if (!this.level().isClientSide) {
         if (this.tickCount >= 100) {
            this.discard();
            return;
         }

         ((ServerLevel)this.level())
            .sendParticles(
               this.kind() == TalismanKind.FIRE
                  ? ParticleTypes.FLAME
                  : (this.kind() == TalismanKind.ICE ? ParticleTypes.SNOWFLAKE : ParticleTypes.ELECTRIC_SPARK),
               this.getX(),
               this.getY(),
               this.getZ(),
               2,
               0.04,
               0.04,
               0.04,
               0.0
            );
      }
   }

   boolean allowed(LivingEntity target) {
      if (target != this.getOwner() && target.isAlive()) {
         if (this.getOwner() instanceof Player player) {
            if (target instanceof TamableAnimal pet && player.getUUID().equals(pet.getOwnerUUID())) {
               return false;
            }

            if (target instanceof Player other && (!this.level().isClientSide && !this.level().getServer().isSingleplayer() || !player.canHarmPlayer(other))) {
               return false;
            }

            if (player.isAlliedTo(target)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean canHitEntity(Entity entity) {
      return super.canHitEntity(entity) && (!(entity instanceof LivingEntity living) || this.allowed(living));
   }

   private DamageSource typedDamage(ResourceKey<DamageType> type) {
      return new DamageSource(this.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), this, this.getOwner());
   }

   void damageTarget(LivingEntity target) {
      if (this.allowed(target)) {
         boolean enhanced = Talismans.enhanced(this.getItem());
         DamageSources sources = this.damageSources();
         DamageSource damage = sources.indirectMagic(this, this.getOwner());
         if (this.kind() == TalismanKind.FIRE) {
            if (target.hurt(this.typedDamage(DamageTypes.IN_FIRE), enhanced ? 10.0F : 8.0F)) {
               target.setSecondsOnFire(enhanced ? 6 : 5);
            }
         } else if (this.kind() == TalismanKind.ICE) {
            if (target.hurt(damage, enhanced ? 8.0F : 6.0F)) {
               target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, enhanced ? 160 : 120, 3));
               target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, enhanced ? 160 : 120, 1));
               target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze(), target.getTicksFrozen() + 140));
            }
         } else if (this.kind() == TalismanKind.THUNDER && target instanceof Enemy) {
            boolean bonus = target.getMobType() == MobType.UNDEAD || target.getMobType() == MobType.WATER || this.level().isRainingAt(target.blockPosition());
            target.hurt(this.typedDamage(DamageTypes.LIGHTNING_BOLT), (float)(enhanced ? 18 : 14) * (bonus ? 1.5F : 1.0F));
         }
      }
   }

   void impact(Vec3 center, LivingEntity direct) {
      if (!this.level().isClientSide) {
         if (this.kind() == TalismanKind.THUNDER) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(this.level());
            if (bolt != null) {
               bolt.moveTo(center);
               bolt.setVisualOnly(true);
               this.level().addFreshEntity(bolt);
            }

            for (LivingEntity target : this.level()
               .getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(3.0), e -> e.distanceToSqr(center) <= 9.0)) {
               this.damageTarget(target);
            }
         } else if (direct != null) {
            this.damageTarget(direct);
         } else if (this.kind() == TalismanKind.FIRE) {
            for (LivingEntity target : this.level()
               .getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(1.5), e -> e.distanceToSqr(center) <= 2.25)) {
               this.damageTarget(target);
            }
         }

         ((ServerLevel)this.level())
            .sendParticles(
               this.kind() == TalismanKind.ICE ? ParticleTypes.SNOWFLAKE : ParticleTypes.CRIT, center.x, center.y, center.z, 20, 0.4, 0.4, 0.4, 0.05
            );
         this.discard();
      }
   }

   @Override
   protected void onHit(HitResult hit) {
      super.onHit(hit);
      if (!this.level().isClientSide) {
         Vec3 var10001;
         LivingEntity var10002;
         label14: {
            var10001 = hit.getLocation();
            if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity living) {
               var10002 = living;
               break label14;
            }

            var10002 = null;
         }

         this.impact(var10001, var10002);
      }
   }
}
