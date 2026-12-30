package dev.xiuxian;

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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SwordImmortalBoss extends Monster {
   private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(SwordImmortalBoss.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(SwordImmortalBoss.class, EntityDataSerializers.INT);
   private final ServerBossEvent bar = new ServerBossEvent(
      Component.translatable("entity.xiuxian.qinglan_sword_immortal"), BossBarColor.BLUE, BossBarOverlay.PROGRESS
   );
   private BlockPos home = BlockPos.ZERO;
   private BlockPos seal = BlockPos.ZERO;
   private boolean bound;
   private int castTicks;
   private int cooldown = 60;
   private int pattern;
   private int meleeCooldown;
   private Vec3 marked = Vec3.ZERO;

   public SwordImmortalBoss(EntityType<? extends Monster> type, Level l) {
      super(type, l);
      this.xpReward = 80;
      this.setPersistenceRequired();
   }

   public static Builder attributes() {
      return Monster.createMonsterAttributes()
         .add(Attributes.MAX_HEALTH, 1000.0)
         .add(Attributes.ATTACK_DAMAGE, 24.0)
         .add(Attributes.ARMOR, 12.0)
         .add(Attributes.ARMOR_TOUGHNESS, 6.0)
         .add(Attributes.MOVEMENT_SPEED, 0.24)
         .add(Attributes.FOLLOW_RANGE, 28.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(ATTACK, 0);
      this.entityData.define(TIER, 8);
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 28.0F));
      this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::validTarget));
   }

   public int attack() {
      return this.entityData.get(ATTACK);
   }

   public int tier() {
      return this.entityData.get(TIER);
   }

   void initialize(BlockPos home, BlockPos seal, int tier) {
      this.home = home.immutable();
      this.seal = seal.immutable();
      this.bound = true;
      this.entityData.set(TIER, Math.max(7, Math.min(8, tier)));
      this.applyStats(true);
   }

   private void applyStats(boolean heal) {
      float hp = this.getHealth();
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.tier() == 7 ? 900.0 : 1000.0);
      this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(this.tier() == 7 ? 22.0 : 24.0);
      this.setHealth(heal ? this.getMaxHealth() : Math.min(hp, this.getMaxHealth()));
   }

   boolean validTarget(LivingEntity e) {
      if (e instanceof Player p
         && p.isAlive()
         && !p.isCreative()
         && !p.isSpectator()
         && this.level().getDifficulty() != Difficulty.PEACEFUL
         && (!this.bound || p.distanceToSqr(this.home.getCenter()) < 676.0)) {
         return true;
      }

      return false;
   }

   boolean canDamage(LivingEntity e) {
      return e.isAlive()
         && e != this
         && !(e instanceof SwordImmortalBoss)
         && !(e instanceof QinglanMob)
         && !(e instanceof SectMember)
         && !(e instanceof TamableAnimal)
         && !this.isAlliedTo(e)
         && (!(e instanceof Player p) || !p.isCreative() && !p.isSpectator());
   }

   @Override
   public void checkDespawn() {
   }

   @Override
   protected void customServerAiStep() {
      super.customServerAiStep();
      if (this.level() instanceof ServerLevel l) {
         this.bar.setProgress(this.getHealth() / this.getMaxHealth());

         for (ServerPlayer p : l.players()) {
            if (p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < 784.0) {
               this.bar.addPlayer(p);
            } else {
               this.bar.removePlayer(p);
            }
         }

         if (this.bound && this.distanceToSqr(this.home.getCenter()) > 784.0) {
            this.getNavigation().stop();
            this.setPos((double)this.home.getX() + 0.5, (double)this.home.getY(), (double)this.home.getZ() + 0.5);
            this.setTarget(null);
            this.cancelCast();
         } else {
            LivingEntity target = this.getTarget();
            if (!this.validTarget(target)) {
               this.setTarget(null);
               this.getNavigation().stop();
               this.cancelCast();
            } else {
               this.getLookControl().setLookAt(target, 30.0F, 30.0F);
               if (this.attack() > 0) {
                  this.getNavigation().stop();
                  this.advanceCast();
               } else {
                  if (this.meleeCooldown > 0) {
                     this.meleeCooldown--;
                  }

                  if (this.distanceToSqr(target) < 6.0 && this.meleeCooldown == 0 && this.hasLineOfSight(target)) {
                     this.doHurtTarget(target);
                     this.swing(InteractionHand.MAIN_HAND);
                     this.meleeCooldown = 35;
                  }

                  if (this.cooldown > 0) {
                     this.cooldown--;
                  }

                  if (this.cooldown == 0 && this.distanceToSqr(target) < 576.0 && this.hasLineOfSight(target)) {
                     this.beginCast();
                  } else if (this.distanceToSqr(target) > 64.0) {
                     this.getNavigation().moveTo(target, 0.8);
                  } else {
                     this.getNavigation().stop();
                  }
               }
            }
         }
      }
   }

   boolean beginCast() {
      LivingEntity target = this.getTarget();
      if (this.attack() <= 0 && target != null && target.isAlive()) {
         this.pattern = this.pattern % 3 + 1;
         this.entityData.set(ATTACK, this.pattern);
         this.castTicks = 0;
         this.marked = target.position();
         this.playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.0F, this.pattern == 3 ? 0.8F : 1.3F);
         return true;
      } else {
         return false;
      }
   }

   private void cancelCast() {
      this.entityData.set(ATTACK, 0);
      this.castTicks = 0;
      this.cooldown = Math.max(this.cooldown, 40);
   }

   void advanceCast() {
      if (this.level() instanceof ServerLevel l && this.attack() != 0) {
         this.castTicks++;
         LivingEntity target = this.getTarget();
         if (this.attack() == 3) {
            if (this.castTicks <= 44 && this.castTicks % 2 == 0) {
               for (int i = 0; i < 20; i++) {
                  double angle = (double)i * Math.PI / 10.0;
                  l.sendParticles(
                     ParticleTypes.END_ROD,
                     this.marked.x + Math.cos(angle) * 2.4,
                     this.marked.y + 0.12,
                     this.marked.z + Math.sin(angle) * 2.4,
                     1,
                     0.0,
                     0.0,
                     0.0,
                     0.0
                  );
               }
            }

            if (this.castTicks == 44) {
               for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(this.marked, this.marked).inflate(2.4, 3.0, 2.4), this::canDamage)) {
                  if (e.position().subtract(this.marked).horizontalDistanceSqr() <= 5.76 && this.hasLineOfSight(e)) {
                     e.hurt(this.damageSources().indirectMagic(this, this), this.tier() == 7 ? 32.0F : 36.0F);
                  }
               }

               l.sendParticles(ParticleTypes.CRIT, this.marked.x, this.marked.y + 1.0, this.marked.z, 45, 1.8, 1.0, 1.8, 0.1);
               this.playSound(SoundEvents.TRIDENT_THUNDER, 0.7F, 1.5F);
            }
         } else if (target != null && target.isAlive() && this.hasLineOfSight(target)) {
            if (this.attack() == 1 && (this.castTicks == 28 || this.castTicks == 40 || this.castTicks == 52)) {
               this.launch(target, 0.0F, this.tier() == 7 ? 26.0F : 28.0F);
            }

            if (this.attack() == 2 && this.castTicks == 36) {
               for (int angle : new int[]{-24, -12, 0, 12, 24}) {
                  this.launch(target, (float)angle, this.tier() == 7 ? 20.0F : 22.0F);
               }
            }

            if (this.castTicks < 28 && this.castTicks % 4 == 0) {
               l.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getEyeY(), this.getZ(), 5, 0.4, 0.3, 0.4, 0.02);
            }
         }

         if (this.castTicks >= 64) {
            this.entityData.set(ATTACK, 0);
            this.cooldown = (double)this.getHealth() <= (double)this.getMaxHealth() * 0.5 ? 35 : 60;
         }
      }
   }

   void launch(LivingEntity target, float angle, float damage) {
      ImmortalSwordProjectile shot = SwordImmortalEncounter.SWORD.get().create(this.level());
      if (shot != null) {
         shot.setOwner(this);
         shot.damage = damage;
         shot.setPos(this.getX(), this.getEyeY() - 0.2, this.getZ());
         Vec3 d = target.getBoundingBox().getCenter().subtract(shot.position()).normalize().yRot((float)Math.toRadians((double)angle));
         shot.shoot(d.x, d.y, d.z, 1.05F, 0.0F);
         this.level().addFreshEntity(shot);
      }
   }

   @Override
   public void die(DamageSource source) {
      super.die(source);
      if (this.dead && this.bound && this.level() instanceof ServerLevel l) {
         RuinBosses.Ledger ledger = RuinBosses.ledger(l);
         ledger.entries.put(RuinBosses.key(l, this.seal), new RuinBosses.Entry(this.getUUID(), true));
         ledger.setDirty();
      }

      if (this.dead) {
         this.bar.removeAllPlayers();
      }
   }

   @Override
   public void stopSeenByPlayer(ServerPlayer p) {
      super.stopSeenByPlayer(p);
      this.bar.removePlayer(p);
   }

   @Override
   public void remove(RemovalReason r) {
      this.bar.removeAllPlayers();
      super.remove(r);
   }

   @Override
   public void addAdditionalSaveData(CompoundTag t) {
      super.addAdditionalSaveData(t);
      t.putLong("Home", this.home.asLong());
      t.putLong("Seal", this.seal.asLong());
      t.putBoolean("Bound", this.bound);
      t.putInt("Tier", this.tier());
      t.putInt("Pattern", this.pattern);
      t.putInt("Cooldown", Math.max(40, this.cooldown));
   }

   @Override
   public void readAdditionalSaveData(CompoundTag t) {
      super.readAdditionalSaveData(t);
      this.home = BlockPos.of(t.getLong("Home"));
      this.seal = BlockPos.of(t.getLong("Seal"));
      this.bound = t.getBoolean("Bound");
      this.entityData.set(TIER, Math.max(7, Math.min(8, t.getInt("Tier"))));
      this.pattern = t.getInt("Pattern");
      this.cooldown = Math.max(40, t.getInt("Cooldown"));
      this.applyStats(false);
   }
}
