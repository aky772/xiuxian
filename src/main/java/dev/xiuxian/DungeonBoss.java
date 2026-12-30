package dev.xiuxian;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public final class DungeonBoss extends Monster {
   private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(DungeonBoss.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> CAST_AGE = SynchedEntityData.defineId(DungeonBoss.class, EntityDataSerializers.INT);
   public final DungeonKind dungeon;
   private final ServerBossEvent bar;
   private int room = -1;
   private int pattern;
   private int cooldown = 55;
   private int meleeCooldown;
   private int idle;
   private float castDamage;
   private boolean enraged;
   private BlockPos home = BlockPos.ZERO;
   private BoundingBox arena;
   Vec3 mark = Vec3.ZERO;
   Vec3 direction = new Vec3(0.0, 0.0, 1.0);
   final Set<UUID> waveHits = new HashSet<>();

   public DungeonBoss(EntityType<? extends Monster> type, Level level, DungeonKind kind) {
      super(type, level);
      this.dungeon = kind;
      this.bar = new ServerBossEvent(
         this.getType().getDescription().copy().append(" · ").append(Component.translatable("realm.xiuxian.foundation_8")),
         this.color(),
         BossBarOverlay.PROGRESS
      );
      this.xpReward = 90;
      this.setPersistenceRequired();
      this.applyStats(true);
   }

   static Builder attributes() {
      return Monster.createMonsterAttributes()
         .add(Attributes.MAX_HEALTH, 1000.0)
         .add(Attributes.ATTACK_DAMAGE, 24.0)
         .add(Attributes.ARMOR, 12.0)
         .add(Attributes.ARMOR_TOUGHNESS, 6.0)
         .add(Attributes.MOVEMENT_SPEED, 0.24)
         .add(Attributes.FOLLOW_RANGE, 48.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
   }

   private BossBarColor color() {
      return this.dungeon == DungeonKind.XUANYUE
         ? BossBarColor.YELLOW
         : (this.dungeon == DungeonKind.CANG_LAN ? BossBarColor.BLUE : (this.dungeon == DungeonKind.CHI_XIAO ? BossBarColor.RED : BossBarColor.WHITE));
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(ATTACK, 0);
      this.entityData.define(CAST_AGE, 0);
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 32.0F));
   }

   public int attack() {
      return this.entityData.get(ATTACK);
   }

   public int castAge() {
      return this.entityData.get(CAST_AGE);
   }

   int roomId() {
      return this.room;
   }

   BlockPos home() {
      return this.home;
   }

   private void applyStats(boolean heal) {
      float hp = this.getHealth();
      this.getAttribute(Attributes.MAX_HEALTH)
         .setBaseValue(
            this.dungeon == DungeonKind.XUANYUE
               ? 1024.0
               : (this.dungeon == DungeonKind.CANG_LAN ? 960.0 : (this.dungeon == DungeonKind.CHI_XIAO ? 980.0 : 1000.0))
         );
      this.getAttribute(Attributes.ATTACK_DAMAGE)
         .setBaseValue(
            this.dungeon == DungeonKind.XUANYUE ? 25.0 : (this.dungeon == DungeonKind.CANG_LAN ? 20.0 : (this.dungeon == DungeonKind.CHI_XIAO ? 22.0 : 24.0))
         );
      this.getAttribute(Attributes.ARMOR).setBaseValue(this.dungeon == DungeonKind.XUANYUE ? 18.0 : (this.dungeon == DungeonKind.CANG_LAN ? 10.0 : 12.0));
      this.getAttribute(Attributes.MOVEMENT_SPEED)
         .setBaseValue(this.dungeon == DungeonKind.XUANYUE ? 0.22 : (this.dungeon == DungeonKind.WAN_JIAN ? 0.28 : 0.24));
      this.setHealth(heal ? this.getMaxHealth() : Math.min(hp, this.getMaxHealth()));
   }

   void initialize(XuanYueData.Room room, XuanYueLayout layout) {
      this.room = room.id;
      this.home = room.origin().offset(layout.bossSpawn);
      this.arena = DungeonBosses.arena(room, layout);
      this.applyStats(true);
   }

   boolean participant(LivingEntity e) {
      if (!(e instanceof Player p)
         || p.level() != this.level()
         || !p.isAlive()
         || p.isCreative()
         || p.isSpectator()
         || this.level().getDifficulty() == Difficulty.PEACEFUL) {
         return false;
      }

      if (this.room < 0) {
         return this.distanceToSqr(p) < 1024.0;
      } else {
         if (this.level() instanceof ServerLevel l && this.arena != null && this.arena.isInside(p.blockPosition())) {
            XuanYueData.Room r = XuanYueData.get(l).rooms.get(this.room);
            return r != null && r.kind == this.dungeon && r.members.contains(p.getUUID()) && !r.bossDefeated;
         }

         return false;
      }
   }

   boolean canDamage(LivingEntity e) {
      if (e != this && e.isAlive() && !(e instanceof DungeonBoss) && !(e instanceof QinglanMob) && !(e instanceof SectMember) && !(e instanceof TamableAnimal)) {
         return this.room >= 0 ? this.participant(e) : !(e instanceof Player) || this.participant(e);
      } else {
         return false;
      }
   }

   @Override
   public boolean canBreatheUnderwater() {
      return this.dungeon == DungeonKind.CANG_LAN || super.canBreatheUnderwater();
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
      if (this.level() instanceof ServerLevel l) {
         if (this.room >= 0) {
            XuanYueData.Room r = XuanYueData.get(l).rooms.get(this.room);
            if (r == null || r.kind != this.dungeon || r.bossDefeated) {
               this.discard();
               return;
            }

            if (r.resetBoss) {
               this.resetEncounter();
            }
         }

         this.bar.setProgress(this.getHealth() / this.getMaxHealth());

         for (ServerPlayer p : l.players()) {
            if (p.isAlive() && this.distanceToSqr(p) < 2304.0 && (this.room < 0 || XuanYueData.get(l).rooms.get(this.room).members.contains(p.getUUID()))) {
               this.bar.addPlayer(p);
            } else {
               this.bar.removePlayer(p);
            }
         }

         if (this.arena != null && !this.arena.isInside(this.blockPosition())) {
            this.setPos((double)this.home.getX() + 0.5, (double)this.home.getY(), (double)this.home.getZ() + 0.5);
            this.cancelCast();
         }

         ServerPlayer target = l.players().stream().filter(this::participant).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
         this.setTarget(target);
         if (target == null) {
            this.getNavigation().stop();
            this.cancelCast();
            if (++this.idle >= 100) {
               this.resetEncounter();
            }
         } else {
            this.idle = 0;
            if (!this.enraged && (double)this.getHealth() <= (double)this.getMaxHealth() * 0.5) {
               this.enraged = true;
               this.bar.setColor(BossBarColor.PURPLE);
               this.notice("enraged");
            }

            this.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.attack() > 0) {
               this.getNavigation().stop();
               this.advanceCast();
            } else {
               if (this.meleeCooldown > 0) {
                  this.meleeCooldown--;
               }

               if (this.distanceToSqr(target) < 7.0 && this.meleeCooldown == 0 && this.hasLineOfSight(target)) {
                  this.doHurtTarget(target);
                  this.swing(InteractionHand.MAIN_HAND);
                  this.meleeCooldown = 35;
               }

               if (this.cooldown > 0) {
                  this.cooldown--;
               }

               if (this.cooldown == 0 && this.hasLineOfSight(target)) {
                  this.beginCast();
               } else if (this.distanceToSqr(target) > (double)(this.dungeon == DungeonKind.XUANYUE ? 12 : 64)) {
                  this.getNavigation().moveTo(target, 0.9);
               } else {
                  this.getNavigation().stop();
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
         this.entityData.set(CAST_AGE, 0);
         this.castDamage = 0.0F;
         this.waveHits.clear();
         this.mark = target.position();
         Vec3 d = this.mark.subtract(this.position()).multiply(1.0, 0.0, 1.0);
         this.direction = d.lengthSqr() < 0.001 ? new Vec3(0.0, 0.0, 1.0) : d.normalize();
         this.playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.0F, 1.0F);
         this.notice(this.dungeon.id + "_" + this.pattern);
         return true;
      } else {
         return false;
      }
   }

   void advanceCast() {
      if (this.attack() != 0 && this.level() instanceof ServerLevel l) {
         this.entityData.set(CAST_AGE, this.castAge() + 1);
         DungeonBossCombat.tick(this, l);
         if (this.castAge() >= 80) {
            this.entityData.set(ATTACK, 0);
            this.entityData.set(CAST_AGE, 0);
            this.cooldown = !this.enraged && !((double)this.getHealth() <= (double)this.getMaxHealth() * 0.5) ? 60 : 35;
         }
      }
   }

   private void cancelCast() {
      this.entityData.set(ATTACK, 0);
      this.entityData.set(CAST_AGE, 0);
      this.castDamage = 0.0F;
      this.cooldown = Math.max(this.cooldown, 40);
   }

   void resetEncounter() {
      this.getNavigation().stop();
      this.setTarget(null);
      this.cancelCast();
      this.setHealth(this.getMaxHealth());
      this.setAbsorptionAmount(0.0F);
      this.enraged = false;
      this.pattern = 0;
      this.idle = 0;
      this.bar.setColor(this.color());
      if (this.room >= 0 && this.level() instanceof ServerLevel l) {
         XuanYueData.Room r = XuanYueData.get(l).rooms.get(this.room);
         if (r != null && r.resetBoss) {
            r.resetBoss = false;
            XuanYueData.get(l).setDirty();
         }

         if (!this.home.equals(BlockPos.ZERO)) {
            this.setPos((double)this.home.getX() + 0.5, (double)this.home.getY(), (double)this.home.getZ() + 0.5);
         }
      }

      this.clearProjectiles();
   }

   private void notice(String id) {
      if (this.level() instanceof ServerLevel l) {
         for (ServerPlayer p : l.players()) {
            if (this.distanceToSqr(p) < 2304.0 && (this.room < 0 || XuanYueData.get(l).rooms.get(this.room).members.contains(p.getUUID()))) {
               p.displayClientMessage(Component.translatable("dungeon_boss.xiuxian." + id), true);
            }
         }
      }
   }

   float damage(float amount) {
      return amount * (!this.enraged && !((double)this.getHealth() <= (double)this.getMaxHealth() * 0.5) ? 1.0F : 1.15F);
   }

   boolean hurtTarget(LivingEntity target, float amount, int effect) {
      if (this.canDamage(target) && this.hasLineOfSight(target)) {
         if (this.dungeon == DungeonKind.CHI_XIAO && target.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            amount *= 0.6F;
         }

         boolean hit = target.hurt(this.damageSources().indirectMagic(this, this), this.damage(amount));
         if (hit) {
            this.effect(target, effect);
         }

         return hit;
      } else {
         return false;
      }
   }

   void effect(LivingEntity target, int effect) {
      if (effect == 1 && !target.hasEffect(MobEffects.FIRE_RESISTANCE)) {
         target.setSecondsOnFire(3);
      }

      if (effect == 2) {
         target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
      }

      if (effect == 3) {
         target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
         if (this.dungeon == DungeonKind.WAN_JIAN) {
            target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze(), target.getTicksFrozen() + 80));
         }
      }
   }

   void launch(LivingEntity target, float angle, float damage, int effect) {
      DungeonBossProjectile shot = DungeonBosses.PROJECTILE.get().create(this.level());
      if (shot != null) {
         shot.setOwner(this);
         shot.configure(this.dungeon, this.damage(damage), effect);
         shot.setPos(this.getX(), this.getEyeY() - 0.2, this.getZ());
         Vec3 d = target.getBoundingBox().getCenter().subtract(shot.position()).normalize().yRot((float)Math.toRadians((double)angle));
         shot.shoot(d.x, d.y, d.z, 1.1F, 0.0F);
         this.level().addFreshEntity(shot);
      }
   }

   @Override
   public boolean hurt(DamageSource source, float amount) {
      if (this.room >= 0 && source.getEntity() instanceof Player p && !this.participant(p)) {
         return false;
      } else {
         float before = this.getHealth();
         boolean hit = super.hurt(source, amount);
         if (hit && this.dungeon == DungeonKind.CANG_LAN && this.attack() == 3 && this.castAge() < 40) {
            this.castDamage = this.castDamage + Math.max(0.0F, before - this.getHealth());
            if (this.castDamage >= 45.0F) {
               this.cancelCast();
               this.notice("interrupted");
            }
         }

         return hit;
      }
   }

   private void clearProjectiles() {
      if (this.level() instanceof ServerLevel l) {
         for (DungeonBossProjectile p : l.getEntitiesOfClass(DungeonBossProjectile.class, this.getBoundingBox().inflate(100.0), e -> e.getOwner() == this)) {
            p.discard();
         }
      }
   }

   @Override
   public void die(DamageSource source) {
      super.die(source);
      if (this.dead) {
         DungeonBosses.defeated(this);
         this.clearProjectiles();
         this.bar.removeAllPlayers();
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
   public void addAdditionalSaveData(CompoundTag t) {
      super.addAdditionalSaveData(t);
      t.putInt("BossRoom", this.room);
      t.putLong("BossHome", this.home.asLong());
      t.putBoolean("Enraged", this.enraged);
      t.putInt("Pattern", this.pattern);
      if (this.arena != null) {
         t.putIntArray("BossArena", new int[]{this.arena.minX(), this.arena.minY(), this.arena.minZ(), this.arena.maxX(), this.arena.maxY(), this.arena.maxZ()});
      }
   }

   @Override
   public void readAdditionalSaveData(CompoundTag t) {
      super.readAdditionalSaveData(t);
      this.room = t.contains("BossRoom") ? t.getInt("BossRoom") : -1;
      this.home = BlockPos.of(t.getLong("BossHome"));
      int[] b = t.getIntArray("BossArena");
      this.arena = b.length == 6 ? new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]) : null;
      this.enraged = t.getBoolean("Enraged");
      this.pattern = Math.max(0, Math.min(3, t.getInt("Pattern")));
      this.cancelCast();
      this.applyStats(false);
      if (this.enraged) {
         this.bar.setColor(BossBarColor.PURPLE);
      }
   }
}
