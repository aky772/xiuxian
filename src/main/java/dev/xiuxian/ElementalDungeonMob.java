package dev.xiuxian;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ElementalDungeonMob extends XuanYueMob {
   public final DungeonKind dungeon;

   public ElementalDungeonMob(EntityType<? extends ElementalDungeonMob> t, Level l, QinglanMob.Kind kind, DungeonKind dungeon) {
      super(t, l, kind);
      this.dungeon = dungeon;
   }

   @Override
   public boolean canBreatheUnderwater() {
      return this.dungeon == DungeonKind.CANG_LAN || super.canBreatheUnderwater();
   }

   @Override
   void launchProjectile(LivingEntity target) {
      ElementalDungeonProjectile shot = new ElementalDungeonProjectile(DungeonExtensions.PROJECTILE.get(), this.level());
      shot.setOwner(this);
      shot.configure(this.dungeon, this.kind == QinglanMob.Kind.SWORD);
      shot.setPos(this.getX(), this.getEyeY() - 0.1, this.getZ());
      Vec3 d = target.getBoundingBox().getCenter().subtract(shot.position());
      shot.shoot(d.x, d.y, d.z, 1.15F, 0.0F);
      this.level().addFreshEntity(shot);
   }

   @Override
   boolean skillDamage(LivingEntity target) {
      boolean hit = super.skillDamage(target);
      if (hit) {
         this.element(target);
      }

      return hit;
   }

   void element(LivingEntity target) {
      if (this.dungeon == DungeonKind.CANG_LAN) {
         target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
      } else if (this.dungeon == DungeonKind.CHI_XIAO) {
         if (this.kind == QinglanMob.Kind.TALISMAN) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
         } else {
            target.setSecondsOnFire(2);
         }
      } else if (this.dungeon == DungeonKind.WAN_JIAN) {
         target.knockback(0.25, this.getX() - target.getX(), this.getZ() - target.getZ());
      }
   }

   @Override
   protected void customServerAiStep() {
      super.customServerAiStep();
      if (this.level() instanceof ServerLevel l && this.dungeon != null) {
         if (this.tickCount % 12 == 0) {
            l.sendParticles(
               FxParticles.element(this.dungeon == DungeonKind.CANG_LAN ? "水" : (this.dungeon == DungeonKind.CHI_XIAO ? "火" : "风")),
               this.getX(),
               this.getY() + 0.7,
               this.getZ(),
               1,
               0.15,
               0.3,
               0.15,
               0.005
            );
         }

         if (this.kind == QinglanMob.Kind.TALISMAN && this.tickCount % 140 == 0 && this.getTarget() != null) {
            for (ElementalDungeonMob ally : l.getEntitiesOfClass(
               ElementalDungeonMob.class, this.getBoundingBox().inflate(6.0), e -> e != this && e.dungeon == this.dungeon && e.isAlive()
            )) {
               if (this.dungeon == DungeonKind.CANG_LAN && ally.getHealth() < ally.getMaxHealth()) {
                  ally.heal(8.0F);
                  l.sendParticles(ElementalDungeonMob.ParticleTypesHolder.HEAL, ally.getX(), ally.getY() + 1.0, ally.getZ(), 8, 0.3, 0.5, 0.3, 0.0);
                  break;
               }

               if (this.dungeon == DungeonKind.WAN_JIAN) {
                  ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 0));
                  break;
               }
            }
         }
      }
   }

   private static final class ParticleTypesHolder {
      static final SimpleParticleType HEAL = ParticleTypes.HAPPY_VILLAGER;
   }
}
