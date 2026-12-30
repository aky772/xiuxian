package dev.xiuxian;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;

public final class AncientSoul extends Monster {
   private static final EntityDataAccessor<Integer> STYLE = SynchedEntityData.defineId(AncientSoul.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(AncientSoul.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> CASTING = SynchedEntityData.defineId(AncientSoul.class, EntityDataSerializers.BOOLEAN);
   private final ServerBossEvent bar = new ServerBossEvent(
      Component.translatable("entity.xiuxian.ancient_cultivator_soul"), BossBarColor.BLUE, BossBarOverlay.PROGRESS
   );
   private BlockPos home = BlockPos.ZERO;
   private boolean natural;
   private int windup;
   private int cooldown = 40;
   private int secondSword;

   public AncientSoul(EntityType<? extends Monster> type, Level level) {
      super(type, level);
      this.xpReward = 50;
      this.setPersistenceRequired();
      this.setNoGravity(true);
      this.moveControl = new FlyingMoveControl(this, 20, true);
      this.setPathfindingMalus(BlockPathTypes.WATER, 0.0F);
      this.setPathfindingMalus(BlockPathTypes.WATER_BORDER, 0.0F);
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(STYLE, 0);
      this.entityData.define(TIER, 7);
      this.entityData.define(CASTING, false);
   }

   @Override
   protected PathNavigation createNavigation(Level l) {
      FlyingPathNavigation nav = new FlyingPathNavigation(this, l);
      nav.setCanFloat(true);
      nav.setCanPassDoors(true);
      return nav;
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 32.0F));
      this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, e -> this.validTarget(e)));
   }

   public static Builder attributes() {
      return Monster.createMonsterAttributes()
         .add(Attributes.MAX_HEALTH, 900.0)
         .add(Attributes.ATTACK_DAMAGE, 18.0)
         .add(Attributes.ARMOR, 10.0)
         .add(Attributes.ARMOR_TOUGHNESS, 4.0)
         .add(Attributes.MOVEMENT_SPEED, 0.25)
         .add(Attributes.FLYING_SPEED, 0.25)
         .add(Attributes.FOLLOW_RANGE, 32.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
   }

   public int style() {
      return this.entityData.get(STYLE);
   }

   public int tier() {
      return this.entityData.get(TIER);
   }

   public boolean casting() {
      return this.entityData.get(CASTING);
   }

   public BlockPos home() {
      return this.home;
   }

   boolean natural() {
      return this.natural;
   }

   void initialize(BlockPos home, int style, int tier) {
      this.home = home.immutable();
      this.natural = true;
      this.entityData.set(STYLE, Math.max(0, Math.min(2, style)));
      this.entityData.set(TIER, Math.max(7, Math.min(8, tier)));
      this.applyStats(true);
   }

   void applyStats(boolean heal) {
      float old = this.getHealth();
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue((double)(this.tier() == 7 ? 900 : 1000) * RuinBosses.HEALTH_SCALE.get());
      this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((double)(this.tier() == 7 ? 18 : 20) * RuinBosses.DAMAGE_SCALE.get());
      this.getAttribute(Attributes.ARMOR).setBaseValue(this.tier() == 7 ? 10.0 : 12.0);
      this.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(this.tier() == 7 ? 4.0 : 6.0);
      this.setHealth(heal ? this.getMaxHealth() : Math.min(old, this.getMaxHealth()));
   }

   boolean validTarget(LivingEntity e) {
      if (e instanceof Player p
         && p.isAlive()
         && !p.isCreative()
         && !p.isSpectator()
         && this.level().getDifficulty() != Difficulty.PEACEFUL
         && (!this.natural || p.position().distanceToSqr(this.home.getCenter()) <= 1024.0)) {
         return true;
      }

      return false;
   }

   boolean canDamage(LivingEntity e) {
      return e != this
         && e.isAlive()
         && !(e instanceof AncientSoul)
         && !(e instanceof SectMember)
         && !(e instanceof TamableAnimal)
         && (!(e instanceof Player p) || !p.isCreative() && !p.isSpectator());
   }

   @Override
   public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData group, CompoundTag tag) {
      SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, group, tag);
      if (!this.natural) {
         this.home = this.blockPosition();
         this.applyStats(true);
      }

      return result;
   }

   @Override
   public boolean canBreatheUnderwater() {
      return true;
   }

   @Override
   public boolean isSensitiveToWater() {
      return false;
   }

   @Override
   public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
      return false;
   }

   @Override
   public void checkDespawn() {
   }

   @Override
   protected void customServerAiStep() {
      super.customServerAiStep();
      if (this.level() instanceof ServerLevel level) {
         this.bar.setProgress(this.getHealth() / this.getMaxHealth());
         if (this.tickCount % 20 == 0) {
            this.bar.setName(Component.translatable("soul.xiuxian.boss_title", this.tier(), Component.translatable("soul.xiuxian.style_" + this.style())));
            this.bar.setColor(this.style() == 0 ? BossBarColor.RED : (this.style() == 1 ? BossBarColor.BLUE : BossBarColor.PURPLE));

            for (ServerPlayer player : level.players()) {
               if (player.isAlive() && player.distanceToSqr(this) < 1024.0) {
                  this.bar.addPlayer(player);
               }
            }

            for (ServerPlayer playerx : List.copyOf(this.bar.getPlayers())) {
               if (!playerx.isAlive() || playerx.level() != level || playerx.distanceToSqr(this) > 1600.0) {
                  this.bar.removePlayer(playerx);
               }
            }
         }

         LivingEntity target = this.getTarget();
         if (target != null && !this.validTarget(target)) {
            this.setTarget(null);
            target = null;
            this.windup = 0;
            this.secondSword = 0;
            this.entityData.set(CASTING, false);
         }

         if (target == null) {
            this.windup = 0;
            this.secondSword = 0;
            this.entityData.set(CASTING, false);
            if (this.natural && this.position().distanceToSqr(this.home.getCenter()) > 9.0) {
               this.getNavigation().moveTo((double)this.home.getX() + 0.5, (double)(this.home.getY() + 1), (double)this.home.getZ() + 0.5, 1.0);
            }
         } else {
            this.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.secondSword > 0 && --this.secondSword == 0 && this.hasLineOfSight(target)) {
               this.launch(target, 2);
            }

            if (this.windup > 0) {
               this.getNavigation().stop();
               level.sendParticles(
                  this.style() == 0 ? ParticleTypes.FLAME : (this.style() == 1 ? ParticleTypes.ENCHANT : ParticleTypes.SNOWFLAKE),
                  this.getX(),
                  this.getY() + 1.5,
                  this.getZ(),
                  5,
                  0.6,
                  0.5,
                  0.6,
                  0.02
               );
               this.advanceCast();
            } else {
               if (this.distanceToSqr(target) > 49.0) {
                  this.getNavigation().moveTo(target, 1.0);
               } else {
                  this.getNavigation().stop();
               }

               if (this.tickCount % 30 == 0 && this.distanceToSqr(target) < 9.0 && this.hasLineOfSight(target)) {
                  this.doHurtTarget(target);
               }

               if (this.cooldown > 0) {
                  this.cooldown--;
               }

               if (this.cooldown == 0 && this.distanceToSqr(target) < 784.0 && this.hasLineOfSight(target)) {
                  this.beginCast();
               }
            }
         }
      }
   }

   boolean beginCast() {
      if (this.windup <= 0 && this.getTarget() != null && this.validTarget(this.getTarget()) && this.hasLineOfSight(this.getTarget())) {
         this.windup = 24;
         this.entityData.set(CASTING, true);
         this.playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.0F, this.style() == 1 ? 1.3F : 0.8F);
         return true;
      } else {
         return false;
      }
   }

   void advanceCast() {
      if (this.windup > 0 && --this.windup == 0) {
         this.entityData.set(CASTING, false);
         LivingEntity target = this.getTarget();
         if (target != null && this.validTarget(target) && this.hasLineOfSight(target)) {
            this.launch(target, this.style() == 1 ? 2 : (this.style() == 0 ? 0 : 1));
            if (this.style() == 1) {
               this.secondSword = 14;
            }
         }

         this.cooldown = (double)this.getHealth() < (double)this.getMaxHealth() * 0.5 ? 65 : 85;
      }
   }

   void launch(LivingEntity target, int kind) {
      if (this.level() instanceof ServerLevel level) {
         SoulProjectile shot = new SoulProjectile(RuinBosses.PROJECTILE.get(), level);
         shot.setOwner(this);
         shot.configure(kind, this.tier(), target);
         shot.setPos(this.getX(), this.getEyeY() - 0.1, this.getZ());
         Vec3 delta = target.getBoundingBox().getCenter().subtract(shot.position());
         shot.shoot(delta.x, delta.y, delta.z, kind == 2 ? 1.25F : 1.1F, 0.0F);
         level.addFreshEntity(shot);
      }
   }

   @Override
   public void startSeenByPlayer(ServerPlayer p) {
      super.startSeenByPlayer(p);
      if (p.distanceToSqr(this) < 1024.0) {
         this.bar.addPlayer(p);
      }
   }

   @Override
   public void stopSeenByPlayer(ServerPlayer p) {
      super.stopSeenByPlayer(p);
      this.bar.removePlayer(p);
   }

   @Override
   public void remove(RemovalReason reason) {
      this.bar.removeAllPlayers();
      super.remove(reason);
   }

   @Override
   public void die(DamageSource source) {
      super.die(source);
      if (this.dead && this.level() instanceof ServerLevel l) {
         RuinBosses.defeated(this);

         for (SoulProjectile shot : l.getEntitiesOfClass(SoulProjectile.class, this.getBoundingBox().inflate(100.0), s -> s.getOwner() == this)) {
            shot.discard();
         }

         this.bar.removeAllPlayers();
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag t) {
      super.addAdditionalSaveData(t);
      t.putLong("SoulHome", this.home.asLong());
      t.putBoolean("NaturalSoul", this.natural);
      t.putInt("SoulStyle", this.style());
      t.putInt("SoulTier", this.tier());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag t) {
      super.readAdditionalSaveData(t);
      this.home = BlockPos.of(t.getLong("SoulHome"));
      this.natural = t.getBoolean("NaturalSoul");
      this.entityData.set(STYLE, Math.max(0, Math.min(2, t.getInt("SoulStyle"))));
      this.entityData.set(TIER, Math.max(7, Math.min(8, t.getInt("SoulTier"))));
      this.windup = 0;
      this.entityData.set(CASTING, false);
      this.applyStats(false);
   }
}
