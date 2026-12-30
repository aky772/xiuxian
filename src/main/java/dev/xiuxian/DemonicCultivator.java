package dev.xiuxian;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class DemonicCultivator extends Monster {
   private final boolean elder;

   public DemonicCultivator(EntityType<? extends Monster> type, Level level, boolean elder) {
      super(type, level);
      this.elder = elder;
      this.xpReward = elder ? 20 : 9;
   }

   public boolean elder() {
      return this.elder;
   }

   public static Builder attributes(boolean elder) {
      return Monster.createMonsterAttributes()
         .add(Attributes.MAX_HEALTH, elder ? 82.0 : 44.0)
         .add(Attributes.ATTACK_DAMAGE, elder ? 11.0 : 6.0)
         .add(Attributes.ARMOR, elder ? 5.0 : 2.0)
         .add(Attributes.MOVEMENT_SPEED, elder ? 0.29 : 0.27)
         .add(Attributes.FOLLOW_RANGE, 28.0);
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
      this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
      this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
      this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
      this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
   }

   @Override
   protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
      super.dropCustomDeathLoot(source, looting, recentlyHit);
      this.spawnAtLocation(new ItemStack(CultivationResources.STONE.get(), (this.elder ? 2 : 1) + this.random.nextInt(2) + looting / 2));
      this.spawnAtLocation(
         new ItemStack(DemonicCultivators.DEMONIC_CORE.get(), this.elder ? 1 + this.random.nextInt(2) : (this.random.nextFloat() < 0.5F ? 1 : 0))
      );
      this.spawnAtLocation(new ItemStack(Talismans.PAPER.get(), (this.elder ? 2 : 1) + this.random.nextInt(2)));
      if (this.random.nextFloat() < (this.elder ? 0.25F : 0.1F)) {
         this.spawnAtLocation(new ItemStack(Alchemy.item("healing_pill")));
      }

      if (this.random.nextFloat() < 0.16F) {
         this.spawnAtLocation(new ItemStack(CultivationResources.SPIRIT_COPPER.get()));
      }

      if (this.elder && this.random.nextFloat() < 0.45F) {
         this.spawnAtLocation(new ItemStack(CultivationResources.STONE_2.get()));
      }

      if (this.elder && this.random.nextFloat() < 0.1F) {
         this.spawnAtLocation(new ItemStack(FoundationContent.MARROW.get()));
      }
   }

   @Override
   public boolean removeWhenFarAway(double distance) {
      return true;
   }
}
