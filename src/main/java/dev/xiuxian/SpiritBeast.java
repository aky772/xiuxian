package dev.xiuxian;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

public class SpiritBeast extends Monster {
   private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(SpiritBeast.class, EntityDataSerializers.INT);
   public final BeastKind kind;
   private final PeachSeeds petals;
   private int cooldown = 40;
   private int windup;
   private int recovery;
   private Vec3 aimed = Vec3.ZERO;
   private boolean halfHealthAttack;
   private int retreatTicks;
   private int venomCooldown;
   private boolean charging;
   private BlockPos home;
   private Vec3 retreatWater;

   public SpiritBeast(EntityType<? extends Monster> type, Level level, BeastKind kind) {
      super(type, level);
      this.kind = kind;
      petals=kind==BeastKind.PEACH?new PeachSeeds():null;
      if (kind == BeastKind.SPIDER) {
         this.navigation = new WallClimberNavigation(this, level);
      }

      this.xpReward = kind.ordinal() + 2;
      if (kind == BeastKind.EAGLE) {
         this.moveControl = new FlyingMoveControl(this, 20, true);
         this.navigation = new FlyingPathNavigation(this, level);
         this.setNoGravity(true);
      }
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(PHASE, 0);
   }

   public int phase() {
      return this.entityData.get(PHASE);
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 7.0F, 1.2, 1.5, p -> this.kind == BeastKind.RABBIT && this.getTarget() == null));
      this.goalSelector.addGoal(2, new Goal() {
         {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
         }

         @Override
         public boolean canUse() {
            return SpiritBeast.this.getTarget() != null && SpiritBeast.this.getTarget().isAlive();
         }

         @Override
         public void tick() {
            LivingEntity target = SpiritBeast.this.getTarget();
            if (target != null) {
               SpiritBeast.this.getLookControl().setLookAt(target, 30.0F, 30.0F);
               if (SpiritBeast.this.windup > 0 || SpiritBeast.this.recovery > 0) {
                  SpiritBeast.this.getNavigation().stop();
                  if (SpiritBeast.this.kind == BeastKind.EAGLE && SpiritBeast.this.recovery > 0) {
                     SpiritBeast.this.getMoveControl().setWantedPosition(SpiritBeast.this.getX(), target.getY(), SpiritBeast.this.getZ(), 0.6);
                  }
               } else if (SpiritBeast.this.kind == BeastKind.EAGLE) {
                  SpiritBeast.this.getMoveControl().setWantedPosition(target.getX(), target.getY() + 3.0, target.getZ(), 1.0);
               } else {
                  SpiritBeast.this.getNavigation().moveTo(target, 1.1);
               }
            }
         }
      });
      this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
      this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
      this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
      this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
      this.targetSelector
         .addGoal(
            2,
            new NearestAttackableTargetGoal<>(
               this,
               Player.class,
               10,
               true,
               false,
               p -> this.kind != BeastKind.RABBIT && (this.kind != BeastKind.EAGLE || this.home == null || this.home.distToCenterSqr(p.position()) < 900.0)
            )
         );
   }

   @Override
   public void tick() {
      super.tick();
      if(kind==BeastKind.PEACH && level() instanceof net.minecraft.server.level.ServerLevel server)petals.tick(this,server);
      if (!this.level().isClientSide) {
         if (this.venomCooldown > 0) {
            this.venomCooldown--;
         }

         if (this.home == null) {
            this.home = this.blockPosition();
         }

         if (this.kind == BeastKind.EAGLE) {
            this.setNoGravity(this.recovery <= 0);
         }

         LivingEntity target = this.getTarget();
         if (this.kind == BeastKind.EAGLE && this.home != null && target != null && this.home.distToCenterSqr(target.position()) > 900.0) {
            this.setTarget(null);
            target = null;
         }

         if (this.kind == BeastKind.EAGLE && this.home != null && target == null && this.home.distToCenterSqr(this.position()) > 64.0) {
            this.getMoveControl().setWantedPosition((double)this.home.getX() + 0.5, (double)(this.home.getY() + 3), (double)this.home.getZ() + 0.5, 1.0);
         }

         if (target != null && target.isAlive() && !(this.distanceToSqr(target) > 900.0)) {
            if (this.kind == BeastKind.PYTHON && this.getHealth() < this.getMaxHealth() / 2.0F && !this.halfHealthAttack) {
               this.halfHealthAttack = true;
               this.retreatTicks = 60;
               this.windup = 0;
               this.aimed = target.position();
               double nearest = Double.MAX_VALUE;

               for (int x = -6; x <= 6; x++) {
                  for (int z = -6; z <= 6; z++) {
                     for (int y = -2; y <= 0; y++) {
                        BlockPos water = this.blockPosition().offset(x, y, z);
                        if (this.level().getFluidState(water).is(FluidTags.WATER) && water.distToCenterSqr(this.position()) < nearest) {
                           nearest = water.distToCenterSqr(this.position());
                           this.retreatWater = water.getCenter();
                        }
                     }
                  }
               }
            }

            if (this.retreatTicks > 0) {
               this.entityData.set(PHASE, 3);
               this.retreatTicks--;
               if (this.retreatTicks % 10 == 0) {
                  ((ServerLevel)this.level()).sendParticles(ParticleTypes.SPLASH, this.aimed.x, this.aimed.y, this.aimed.z, 12, 1.0, 0.1, 1.0, 0.05);
               }

               if (this.retreatTicks > 25) {
                  Vec3 direction = this.retreatWater == null ? this.position().subtract(target.position()) : this.retreatWater.subtract(this.position());
                  this.setDeltaMovement(new Vec3(direction.x, 0.0, direction.z).normalize().scale(0.2).add(0.0, this.isInWater() ? -0.1 : 0.0, 0.0));
               }

               if (this.retreatTicks == 0) {
                  this.aimed = target.position();
                  this.windup = 24;
               }
            } else if (this.recovery > 0) {
               if (this.charging && this.horizontalCollision) {
                  this.charging = false;
                  this.setDeltaMovement(Vec3.ZERO);
                  this.recovery = 40;
               }

               if (this.kind == BeastKind.KING && this.recovery == 15) {
                  ((ServerLevel)this.level()).sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.1, this.getZ(), 20, 2.0, 0.1, 2.0, 0.02);

                  for (Player victim : this.level()
                     .getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(3.5), p -> p.onGround() && this.hasLineOfSight(p))) {
                     victim.hurt(this.damageSources().mobAttack(this), 6.0F);
                  }
               }

               this.recovery--;
               this.entityData.set(PHASE, 2);
            } else if (this.windup > 0) {
               this.entityData.set(PHASE, 1);
               if (this.windup % 5 == 0) {
                  ((ServerLevel)this.level())
                     .sendParticles(
                        this.kind == BeastKind.LIZARD
                           ? ParticleTypes.ELECTRIC_SPARK
                           : (this.kind == BeastKind.SPIDER ? ParticleTypes.SNOWFLAKE : ParticleTypes.CRIT),
                        this.getX(),
                        this.getY() + (double)this.getBbHeight(),
                        this.getZ(),
                        3,
                        0.2,
                        0.1,
                        0.2,
                        0.01
                     );
               }

               if (--this.windup == 0) {
                  this.releaseAttack(target);
               }
            } else {
               this.entityData.set(PHASE, 0);
               if (this.cooldown > 0) {
                  this.cooldown--;
               }
               double range = switch (this.kind) {
                  case SPIDER -> 12.0;
                  case EAGLE -> 10.0;
                  case LIZARD -> 6.0;
                  case BOAR, KING, CINDER_BOAR -> 8.0;
                  case PYTHON, BONE_SERPENT -> 5.0;
                  default -> 2.4;
               };
               if (this.cooldown == 0 && this.distanceToSqr(target) <= range * range && this.hasLineOfSight(target)) {
                  this.aimed = target.position();
                  this.windup = this.kind == BeastKind.VIPER
                     ? (this.venomCooldown == 0 ? 24 : 8)
                     : (
                        this.kind == BeastKind.KING || this.kind == BeastKind.LIZARD
                           ? 30
                           : (this.kind != BeastKind.BOAR && this.kind != BeastKind.PYTHON ? 16 : 24)
                     );
                  this.getNavigation().stop();
                  this.playSound(
                     this.kind == BeastKind.EAGLE
                        ? SoundEvents.PHANTOM_SWOOP
                        : (this.kind == BeastKind.LIZARD ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.WOLF_GROWL),
                     0.6F,
                     this.kind == BeastKind.KING ? 0.6F : 1.0F
                  );
               }
            }
         } else {
            this.setTarget(null);
            this.windup = 0;
            this.entityData.set(PHASE, 0);
         }
      }
   }

   void releaseAttack(LivingEntity target) {
      this.cooldown = this.kind == BeastKind.RABBIT ? 80 : (this.kind == BeastKind.VIPER ? 25 : 60);
      this.recovery = this.kind == BeastKind.EAGLE ? 40 : (this.kind != BeastKind.BOAR && this.kind != BeastKind.KING ? 15 : 30);
      if (this.kind == BeastKind.SPIDER) {
         FrostSilk silk = new FrostSilk(Beasts.SILK.get(), this.level());
         silk.setOwner(this);
         silk.setPos(this.getX(), this.getEyeY(), this.getZ());
         Vec3 direction = this.aimed.add(0.0, 0.5, 0.0).subtract(silk.position());
         silk.shoot(direction.x, direction.y, direction.z, 0.7F, 0.0F);
         this.level().addFreshEntity(silk);
      } else if (this.kind == BeastKind.LIZARD) {
         for (LivingEntity victim : this.level()
            .getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(6.0), e -> e instanceof Player && e.isAlive() && this.hasLineOfSight(e))) {
            if (victim.position().subtract(this.position()).normalize().dot(this.getLookAngle()) > 0.35) {
               this.strike(victim);
            }
         }
      } else {
         if (this.kind == BeastKind.BOAR
            || this.kind == BeastKind.KING
            || this.kind == BeastKind.WOLF
            || this.kind == BeastKind.EAGLE
            || this.kind == BeastKind.PYTHON
            || this.kind == BeastKind.ASH_HOUND
            || this.kind == BeastKind.BONE_SERPENT
            || this.kind == BeastKind.CINDER_BOAR) {
            this.charging = true;
            Vec3 direction = this.aimed.subtract(this.position());
            if (this.kind != BeastKind.EAGLE) {
               direction = new Vec3(direction.x, 0.0, direction.z);
            }

            this.setDeltaMovement(
               direction.normalize()
                  .scale(this.kind == BeastKind.EAGLE ? 1.15 : (this.kind != BeastKind.WOLF && this.kind != BeastKind.ASH_HOUND ? 1.05 : 0.8))
                  .add(0.0, this.kind != BeastKind.WOLF && this.kind != BeastKind.ASH_HOUND ? 0.0 : 0.2, 0.0)
            );
            this.hurtMarked = true;
         }

         if (this.distanceToSqr(target) < Math.pow((double)(this.getBbWidth() + target.getBbWidth()) + 1.2, 2.0) && this.hasLineOfSight(target)) {
            this.strike(target);
         }

         if (this.kind == BeastKind.RABBIT) {
            this.setTarget(null);
         }
      }
   }

   @Override
   public void aiStep() {
      super.aiStep();
      if (!this.level().isClientSide && this.charging && this.recovery > 0 && this.getDeltaMovement().horizontalDistanceSqr() > 0.08) {
         LivingEntity target = this.getTarget();
         if (target != null
            && this.distanceToSqr(target) < Math.pow((double)(this.getBbWidth() + target.getBbWidth()) * 0.5 + 0.7, 2.0)
            && this.hasLineOfSight(target)) {
            this.strike(target);
            this.charging = false;
            this.setDeltaMovement(Vec3.ZERO);
         }
      }
   }

   private void strike(LivingEntity target) {
      if (target.invulnerableTime <= 0
         && target.hurt(this.damageSources().mobAttack(this), (float)this.getAttributeValue(Attributes.ATTACK_DAMAGE))
         && this.kind == BeastKind.VIPER
         && this.venomCooldown == 0) {
         target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
         this.venomCooldown = 100;
      }
   }

   public static boolean nearWater(ServerLevelAccessor level, BlockPos pos) {
      for (int x = -4; x <= 4; x++) {
         for (int z = -4; z <= 4; z++) {
            if (level.getFluidState(pos.offset(x, -1, z)).is(FluidTags.WATER) || level.getFluidState(pos.offset(x, 0, z)).is(FluidTags.WATER)) {
               return true;
            }
         }
      }

      return false;
   }

   @Override
   protected SoundEvent getAmbientSound() {
      return this.kind == BeastKind.RABBIT
         ? SoundEvents.RABBIT_AMBIENT
         : (
            this.kind == BeastKind.WOLF
               ? SoundEvents.WOLF_GROWL
               : (
                  this.kind == BeastKind.EAGLE
                     ? SoundEvents.PARROT_AMBIENT
                     : (this.kind != BeastKind.BOAR && this.kind != BeastKind.KING ? SoundEvents.SPIDER_AMBIENT : SoundEvents.PIG_AMBIENT)
               )
         );
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource source) {
      return SoundEvents.GENERIC_HURT;
   }

   @Override
   protected SoundEvent getDeathSound() {
      return SoundEvents.GENERIC_DEATH;
   }

   @Override
   public boolean removeWhenFarAway(double distance) {
      return this.kind != BeastKind.KING && this.kind != BeastKind.PYTHON;
   }

   @Override
   public boolean onClimbable() {
      return this.kind == BeastKind.SPIDER && this.horizontalCollision;
   }

   @Override
   public boolean canBreatheUnderwater() {
      return this.kind == BeastKind.PYTHON || this.kind == BeastKind.VIPER;
   }

   @Override
   public int getMaxSpawnClusterSize() {
      return this.kind != BeastKind.WOLF && this.kind != BeastKind.ASH_HOUND ? 1 : 2;
   }

   @Override
   protected float getDamageAfterArmorAbsorb(DamageSource source, float amount) {
      if ((this.kind == BeastKind.BOAR || this.kind == BeastKind.KING) && source.getEntity() != null) {
         Vec3 direction = source.getEntity().position().subtract(this.position()).normalize();
         if (this.recovery > 0 || direction.dot(this.getLookAngle()) < 0.3) {
            return amount;
         }
      }

      return super.getDamageAfterArmorAbsorb(source, amount);
   }

   @Override
   protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
      super.dropCustomDeathLoot(source, looting, recentlyHit);
      if(kind.health>=28 && random.nextFloat()<(kind.health<40?.3f:.4f))
         spawnAtLocation(Souls.forKind(kind));
      if(kind==BeastKind.PEACH){
         drop("peach_branch",1+random.nextInt(2));
         chance("peach_blossom",.15f);
      }
      switch (this.kind) {
         case SPIDER:
            this.drop("frost_silk", 1 + this.random.nextInt(2));
            this.spawnAtLocation(new ItemStack(Items.STRING, 1 + this.random.nextInt(2)));
            if (this.random.nextFloat() < 0.5F) {
               this.spawnAtLocation(new ItemStack(Items.SPIDER_EYE));
            }

            this.chance("frost_gland", 0.35F);
            break;
         case EAGLE:
            this.drop("wind_feather", 1 + this.random.nextInt(2));
            this.chance("eagle_talon", 0.35F);
            break;
         case LIZARD:
            this.drop("thunder_scale", 1 + this.random.nextInt(2));
            this.chance("charged_spine", 0.3F);
            break;
         case BOAR:
            this.spawnAtLocation(new ItemStack(Items.PORKCHOP, 1 + this.random.nextInt(2)));
            this.drop("rockhide_plate", 1);
            this.chance("curved_tusk", 0.35F);
            break;
         case KING:
            this.drop("thick_rock_plate", 2);
            this.drop("king_tusk", 1);
            break;
         case CINDER_BOAR:
            this.spawnAtLocation(new ItemStack(Items.GUNPOWDER, 1 + this.random.nextInt(2)));
            this.drop("cinder_tusk", 1);
            if (this.random.nextFloat() < 0.2F) {
               this.spawnAtLocation(new ItemStack(CultivationResources.STONE.get()));
            }
            break;
         case PYTHON:
            this.drop("jade_scale", 2 + this.random.nextInt(2));
            this.drop("beast_marrow", 1);
            break;
         case BONE_SERPENT:
            this.spawnAtLocation(new ItemStack(Items.BONE, 1 + this.random.nextInt(2)));
            this.drop("bone_scale", 1 + this.random.nextInt(2));
            if (this.random.nextBoolean()) {
               this.spawnAtLocation(new ItemStack(Items.ARROW, 1 + this.random.nextInt(2)));
            }

            if (this.random.nextFloat() < 0.15F) {
               this.spawnAtLocation(new ItemStack(CultivationResources.STONE.get()));
            }
            break;
         case RABBIT:
            this.spawnAtLocation(Items.RABBIT);
            this.drop("spirit_horn", 1);
            break;
         case WOLF:
            this.drop("wolf_pelt", 1);
            this.drop("wolf_brush_hair", 1 + this.random.nextInt(2));
            break;
         case VIPER:
            this.drop("viper_fang", 1);
            break;
         case ASH_HOUND:
            this.spawnAtLocation(new ItemStack(Items.ROTTEN_FLESH, 1 + this.random.nextInt(2)));
            this.drop("ashen_hide", 1);
            if (this.random.nextBoolean()) {
               this.spawnAtLocation(new ItemStack(Items.BONE));
            }

            if (this.random.nextFloat() < 0.15F) {
               this.spawnAtLocation(new ItemStack(CultivationResources.STONE.get()));
            }
            break;
         case MIRE_TOAD:
            this.spawnAtLocation(new ItemStack(Items.SLIME_BALL, 1 + this.random.nextInt(2)));
            this.drop("toad_gall", 1);
            if (this.random.nextFloat() < 0.2F) {
               this.spawnAtLocation(new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.QI).get()));
            }
      }
   }

   private void drop(String id, int count) {
      this.spawnAtLocation(new ItemStack(Beasts.material(id), count));
   }

   private void chance(String id, float chance) {
      if (this.random.nextFloat() < chance) {
         this.drop(id, 1);
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      tag.putBoolean("HalfHealthAttack", this.halfHealthAttack);
      if (this.home != null) {
         tag.putLong("BeastHome", this.home.asLong());
      }
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      this.halfHealthAttack = tag.getBoolean("HalfHealthAttack");
      if (tag.contains("BeastHome")) {
         this.home = BlockPos.of(tag.getLong("BeastHome"));
      }
   }
}
