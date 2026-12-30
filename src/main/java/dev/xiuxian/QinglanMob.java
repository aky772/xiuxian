package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class QinglanMob extends Monster {
   private static final EntityDataAccessor<Boolean> CASTING = SynchedEntityData.defineId(QinglanMob.class, EntityDataSerializers.BOOLEAN);
   public final QinglanMob.Kind kind;
   private BlockPos home = BlockPos.ZERO;
   private boolean bound;
   private int windup;
   private int pounceTicks;
   private int cooldown = 45;

   public QinglanMob(EntityType<? extends Monster> type, Level level, QinglanMob.Kind kind) {
      super(type, level);
      this.kind = kind;
      this.xpReward = 12 + kind.realm;
      this.setPersistenceRequired();
      this.refreshDimensions();
      this.applyStats(true);
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(CASTING, false);
   }

   @Override
   public EntityDimensions getDimensions(Pose pose) {
      return this.kind == QinglanMob.Kind.WOLF
         ? EntityDimensions.scalable(0.9F, 1.05F)
         : (this.kind == QinglanMob.Kind.GOLEM ? EntityDimensions.scalable(1.05F, 2.1F) : super.getDimensions(pose));
   }

   @Override
   protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
      return dimensions.height * 0.85F;
   }

   public boolean casting() {
      return this.entityData.get(CASTING);
   }

   public BlockPos home() {
      return this.home;
   }

   boolean bound() {
      return this.bound;
   }

   void bind(BlockPos home) {
      this.home = home.immutable();
      this.bound = true;
      this.restrictTo(home, 24);
   }

   public static Builder attributes() {
      return Monster.createMonsterAttributes()
         .add(Attributes.MAX_HEALTH, 180.0)
         .add(Attributes.ATTACK_DAMAGE, 10.0)
         .add(Attributes.ARMOR, 4.0)
         .add(Attributes.MOVEMENT_SPEED, 0.28)
         .add(Attributes.FOLLOW_RANGE, 24.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.1);
   }

   void applyStats(boolean heal) {
      float previous = this.getHealth();
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.kind.health * QinglanEncounters.HEALTH.get());
      this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(this.kind.attack * QinglanEncounters.DAMAGE.get());
      this.getAttribute(Attributes.ARMOR).setBaseValue(this.kind.armor);
      this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(this.kind == QinglanMob.Kind.WOLF ? 0.32 : (this.kind == QinglanMob.Kind.GOLEM ? 0.22 : 0.27));
      this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(this.kind == QinglanMob.Kind.GOLEM ? 0.7 : 0.1);
      this.setHealth(heal ? this.getMaxHealth() : Math.min(previous, this.getMaxHealth()));
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector
         .addGoal(
            1,
            new MeleeAttackGoal(this, 1.0, false) {
               @Override
               public boolean canUse() {
                  return !QinglanMob.this.casting()
                     && (!QinglanMob.this.ranged() || QinglanMob.this.getTarget() != null && QinglanMob.this.distanceToSqr(QinglanMob.this.getTarget()) < 25.0)
                     && super.canUse();
               }

               @Override
               public boolean canContinueToUse() {
                  return !QinglanMob.this.casting()
                     && (!QinglanMob.this.ranged() || QinglanMob.this.getTarget() != null && QinglanMob.this.distanceToSqr(QinglanMob.this.getTarget()) < 25.0)
                     && super.canContinueToUse();
               }
            }
         );
      this.goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 1.0));
      this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 24.0F));
      this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::validTarget));
   }

   boolean validTarget(LivingEntity target) {
      if (target instanceof Player p
         && p.isAlive()
         && !p.isCreative()
         && !p.isSpectator()
         && this.level().getDifficulty() != Difficulty.PEACEFUL
         && (!this.bound || p.position().distanceToSqr(this.home.getCenter()) <= 576.0)) {
         return true;
      }

      return false;
   }

   @Override
   public void checkDespawn() {
   }

   @Override
   public boolean doHurtTarget(Entity target) {
      if (this.windup > 0) {
         return false;
      } else {
         this.swing(InteractionHand.MAIN_HAND);
         return super.doHurtTarget(target);
      }
   }

   @Override
   protected void customServerAiStep() {
      super.customServerAiStep();
      if (this.level() instanceof ServerLevel server) {
         LivingEntity target = this.getTarget();
         if (target != null && !this.validTarget(target)) {
            this.setTarget(null);
            target = null;
         }

         if (target == null) {
            this.windup = 0;
            this.pounceTicks = 0;
            this.entityData.set(CASTING, false);
         } else {
            if (this.pounceTicks > 0) {
               this.pounceTicks--;
               if (this.distanceToSqr(target) < 6.25 && this.hasLineOfSight(target)) {
                  this.skillDamage(target);
                  this.pounceTicks = 0;
               }
            }

            if (this.windup > 0) {
               this.getNavigation().stop();
               this.getLookControl().setLookAt(target, 30.0F, 30.0F);
               server.sendParticles(
                  this.kind == QinglanMob.Kind.GOLEM ? ParticleTypes.POOF : ParticleTypes.ENCHANT,
                  this.getX(),
                  this.getY() + 0.8,
                  this.getZ(),
                  3,
                  0.35,
                  0.3,
                  0.35,
                  0.02
               );
               this.advanceSkill();
            } else {
               if (this.cooldown > 0) {
                  this.cooldown--;
               }

               boolean ranged = this.ranged();
               double distance = this.distanceToSqr(target);
               if (ranged) {
                  if (distance > 144.0) {
                     this.getNavigation().moveTo(target, 1.0);
                  } else if (distance < 16.0) {
                     Vec3 away = this.position().subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize().scale(3.0);
                     this.getNavigation().moveTo(this.getX() + away.x, this.getY(), this.getZ() + away.z, 1.0);
                  } else {
                     this.getNavigation().stop();
                  }
               }

               if (this.cooldown == 0 && this.hasLineOfSight(target) && distance < (ranged ? 400.0 : (this.kind == QinglanMob.Kind.WOLF ? 49.0 : 12.25))) {
                  this.beginSkill();
               }
            }
         }
      }
   }

   private boolean ranged() {
      return this.kind == QinglanMob.Kind.TALISMAN || this.kind == QinglanMob.Kind.SWORD;
   }

   boolean beginSkill() {
      if (this.windup <= 0 && this.getTarget() != null && this.validTarget(this.getTarget()) && this.hasLineOfSight(this.getTarget())) {
         this.windup = this.kind == QinglanMob.Kind.WOLF ? 12 : 20;
         this.entityData.set(CASTING, true);
         this.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.6F, this.kind == QinglanMob.Kind.GOLEM ? 0.6F : 1.2F);
         return true;
      } else {
         return false;
      }
   }

   void advanceSkill() {
      if (this.windup > 0 && --this.windup == 0) {
         this.entityData.set(CASTING, false);
         LivingEntity target = this.getTarget();
         this.cooldown = this.kind == QinglanMob.Kind.WOLF ? 80 : 100;
         if (target != null && this.validTarget(target) && this.hasLineOfSight(target)) {
            if (this.kind == QinglanMob.Kind.WOLF) {
               Vec3 dash = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.9);
               this.setDeltaMovement(dash.add(0.0, 0.15, 0.0));
               this.hurtMarked = true;
               this.pounceTicks = 8;
            } else if (this.kind == QinglanMob.Kind.GOLEM) {
               ((ServerLevel)this.level()).sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 0.2, this.getZ(), 20, 2.0, 0.2, 2.0, 0.04);

               for (Player player : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(2.8), this::validTarget)) {
                  if (this.distanceToSqr(player) <= 7.839999999999999 && this.hasLineOfSight(player)) {
                     this.skillDamage(player);
                  }
               }
            } else {
               this.launchProjectile(target);
            }
         }
      }
   }

   void launchProjectile(LivingEntity target) {
      QinglanProjectile shot = new QinglanProjectile(QinglanEncounters.PROJECTILE.get(), this.level());
      shot.setOwner(this);
      shot.configure(this.kind == QinglanMob.Kind.SWORD, target);
      shot.setPos(this.getX(), this.getEyeY() - 0.1, this.getZ());
      Vec3 delta = target.getBoundingBox().getCenter().subtract(shot.position());
      shot.shoot(delta.x, delta.y, delta.z, 1.25F, 0.0F);
      this.level().addFreshEntity(shot);
   }

   boolean skillDamage(LivingEntity target) {
      return target.hurt(this.damageSources().mobAttack(this), (float)(this.kind.skill * QinglanEncounters.DAMAGE.get()));
   }

   @Override
   public void die(DamageSource source) {
      super.die(source);
      if (this.dead && this.level() instanceof ServerLevel server && this.bound) {
         QinglanEncounters.killed(server, this.home, this.getUUID());
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      tag.putBoolean("QinglanBound", this.bound);
      tag.putLong("QinglanHome", this.home.asLong());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      this.home = BlockPos.of(tag.getLong("QinglanHome"));
      this.bound = tag.getBoolean("QinglanBound");
      if (this.bound) {
         this.restrictTo(this.home, 24);
      }

      this.windup = 0;
      this.entityData.set(CASTING, false);
      this.applyStats(false);
   }

   public static enum Kind {
      WOLF("qinglan_grove_wolf", 3, 180.0, 10.0, 4.0, 14.0),
      GOLEM("qinglan_stone_sentinel", 4, 300.0, 12.0, 14.0, 18.0),
      TALISMAN("qinglan_talisman_guard", 5, 240.0, 10.0, 8.0, 18.0),
      SWORD("qinglan_sword_sentinel", 6, 320.0, 14.0, 10.0, 22.0);

      public final String id;
      public final int realm;
      public final double health;
      public final double attack;
      public final double armor;
      public final double skill;

      private Kind(String id, int realm, double health, double attack, double armor, double skill) {
         this.id = id;
         this.realm = realm;
         this.health = health;
         this.attack = attack;
         this.armor = armor;
         this.skill = skill;
      }
   }
}
