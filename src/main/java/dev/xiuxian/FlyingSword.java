package dev.xiuxian;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public class FlyingSword extends ThrowableItemProjectile {
   private static final EntityDataAccessor<Boolean> GUARDING = SynchedEntityData.defineId(FlyingSword.class, EntityDataSerializers.BOOLEAN);
   String foundationSkill = "";
   LivingEntity target;
   String art = "drive";
   boolean returning;
   boolean returnDamage;
   int hits;
   int nextHit;
   double power = 1.0;

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(GUARDING, false);
   }

   public boolean isGuarding() {
      return this.entityData.get(GUARDING);
   }

   public FlyingSword(EntityType<? extends ThrowableItemProjectile> type, Level level) {
      super(type, level);
      this.setNoGravity(true);
   }

   @Override
   protected Item getDefaultItem() {
      return Items.IRON_SWORD;
   }

   @Override
   public void tick() {
      if (this.level().isClientSide) {
         super.tick();
      } else {
         if (this.getOwner() instanceof ServerPlayer owner
            && SwordCombat.swordReady(owner)
            && owner.getMainHandItem().is(this.getItem().getItem())
            && SwordCombat.isCurrent(owner, this)
            && this.tickCount <= 240
            && !(this.distanceToSqr(owner) > 1600.0)) {
            this.entityData.set(GUARDING, this.art.equals("guard"));
            if (this.art.equals("guard")) {
               if ((double)this.tickCount > 100.0 * ManualPractice.power(owner)) {
                  this.discard();
                  return;
               } else {
                  if (this.tickCount % 20 == 0 && !CultivationFoundation.spendMana(owner, 4.0)) {
                     this.discard();
                  } else {
                     this.tickCount++;
                     double angle = (double)this.tickCount * 0.25;
                     this.setPos(owner.getX() + Math.cos(angle) * 1.2, owner.getY() + 1.0, owner.getZ() + Math.sin(angle) * 1.2);
                     SwordEffects.guard(owner.serverLevel(), owner.position().add(0.0, 1.0, 0.0), this.tickCount);
                  }

                  return;
               }
            } else {
               if (this.target == null || !this.target.isAlive() || this.distanceToSqr(this.target) > 1600.0) {
                  this.returning = true;
               }

               if (this.returning) {
                  Vec3 to = owner.getEyePosition().subtract(this.position());
                  if (to.length() < 1.0) {
                     FoundationCombat.arrived(owner, this);
                     this.discard();
                     return;
                  }

                  this.setDeltaMovement(to.normalize().scale(SwordCombat.returnSpeed(owner)));
               } else {
                  Vec3 to = this.target.getBoundingBox().getCenter().subtract(this.position());
                  if (!this.art.equals("pierce") || this.tickCount == 0) {
                     this.setDeltaMovement(to.normalize().scale(SwordCombat.flightSpeed(owner, this.art)));
                  }

                  if (this.art.equals("pierce") && this.tickCount > 25) {
                     this.returning = true;
                  }
               }

               Vec3 trailStart = this.position();
               super.tick();
               if (!this.isRemoved()) {
                  SwordEffects.trail(owner.serverLevel(), trailStart, this.position());
                  return;
               }

               return;
            }
         }

         this.discard();
      }
   }

   boolean rewarded;

   @Override
   protected void onHitEntity(EntityHitResult hit) {
      if (this.getOwner() instanceof ServerPlayer owner
         && hit.getEntity() instanceof LivingEntity victim
         && SwordCombat.validTarget(owner, victim)
         && (!this.returning || this.returnDamage)
         && this.tickCount >= this.nextHit
         && (this.returning || victim == this.target || this.art.equals("pierce"))) {
         if (this.returning) {
            this.returnDamage = false;
         } else {
            this.hits++;
         }

         if (this.foundationSkill.isEmpty()) {
            if (SwordCombat.strike(owner, victim, this.art, this.power) && !rewarded && !art.equals("guard")) {
               rewarded=true;
               SwordArt skill=SwordArt.find(art);
               if(skill!=null) QiTraining.gain(owner,art,art.equals("return_strike")?12:skill.cost(),3);
            }
         } else {
            FoundationCombat.swordHit(owner, victim, this);
         }

         this.nextHit = this.tickCount + 12;
         if (!this.returning && (this.art.equals("combo") || this.art.equals("shadows")) && this.hits < 3) {
            this.setPos(this.position().add(owner.getLookAngle().scale(-1.5)));
         } else {
            this.returning = true;
         }
      }
   }

   @Override
   protected void onHitBlock(BlockHitResult hit) {
      this.returning = true;
      this.returnDamage = false;
   }
}
