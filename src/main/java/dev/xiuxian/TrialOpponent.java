package dev.xiuxian;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.AbstractArrow.Pickup;
import net.minecraft.world.level.Level;

public final class TrialOpponent extends Monster {
   private int windup;

   public TrialOpponent(EntityType<? extends Monster> type, Level level) {
      super(type, level);
      this.xpReward = 0;
      this.setPersistenceRequired();
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, false));
      this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 32.0F));
   }

   @Override
   protected void customServerAiStep() {
      super.customServerAiStep();
      if (this.level() instanceof ServerLevel l && this.getTarget() != null && this.getTarget().isAlive()) {
         int layer = this.getPersistentData().getInt("TrialLayer");
         if (layer >= 4 && this.tickCount % 100 == 0) {
            this.windup = 25;
            this.playSound(SoundEvents.TRIDENT_RETURN, 1.0F, 0.8F);
         }

         if (this.windup > 0) {
            this.getNavigation().stop();
            l.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.6, this.getZ(), 5, 0.4, 0.3, 0.4, 0.1);
            if (--this.windup == 0) {
               Arrow a = new Arrow(l, this);
               a.setBaseDamage(2.0 + (double)layer * 0.3);
               a.pickup = Pickup.DISALLOWED;
               a.getPersistentData().putUUID("TrialOwner", this.getPersistentData().getUUID("TrialOwner"));
               a.shoot(this.getTarget().getX() - this.getX(), this.getTarget().getEyeY() - a.getY(), this.getTarget().getZ() - this.getZ(), 1.4F, 0.0F);
               l.addFreshEntity(a);
            }
         }
      }
   }

   @Override
   protected void dropAllDeathLoot(DamageSource source) {
   }

   public static Builder attributes() {
      return Monster.createMonsterAttributes()
         .add(Attributes.MAX_HEALTH, 80.0)
         .add(Attributes.ATTACK_DAMAGE, 8.0)
         .add(Attributes.MOVEMENT_SPEED, 0.27)
         .add(Attributes.FOLLOW_RANGE, 40.0);
   }
}
