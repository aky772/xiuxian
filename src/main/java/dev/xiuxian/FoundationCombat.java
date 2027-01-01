package dev.xiuxian;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class FoundationCombat {
   private static final UUID ARMOR = UUID.fromString("e830854b-cf9f-4a43-9935-66e817f96a54");
   private static final int MAX_TARGETS = 6;

   static boolean cast(ServerPlayer p, int page) {
      ManualDefinition manual = CultivationFoundation.active(p);
      FoundationSkills.Definition def = manual == null ? null : FoundationSkills.find(manual.family(), page);
      if (def == null || !p.isAlive() || p.isSpectator() || !CombatSkills.pageAvailable(p, manual, page)) {
         return false;
      } else if (manual.sword() && !SwordCombat.swordReady(p)) {
         SwordCombat.message(p, "need_sword_manual");
         return false;
      } else {
         CompoundTag tag = CultivationFoundation.data(p);
         long now = p.level().getGameTime();
         String cooldown = "FoundationUntil_" + def.id();
         String global = manual.sword() ? "SwordGlobalUntil" : "SpellGlobalUntil";
         if (now >= tag.getLong(cooldown) && now >= tag.getLong(global)) {
            LivingEntity target = needsTarget(def) ? SwordCombat.target(p) : null;
            if (needsTarget(def) && target == null) {
               SwordCombat.message(p, "no_sword_target");
               return false;
            } else if (def.kind() == FoundationSkills.Kind.RETURN && SwordCombat.current(p) == null) {
               p.displayClientMessage(Component.translatable("combat.xiuxian.need_projection"), true);
               return false;
            } else if (def.kind() != FoundationSkills.Kind.RECOVER
               || !(CultivationFoundation.mana(p) >= CultivationFoundation.maxMana(p))
               || def.potency() > 0 && !(p.getHealth() >= p.getMaxHealth())) {
               if (def.mana() > 0 && !CultivationFoundation.spendMana(p, (double)def.mana())) {
                  SwordCombat.message(p, "not_enough_mana");
                  return false;
               } else {
                  tag = CultivationFoundation.data(p);
                  tag.putLong(cooldown, now + (long)def.cooldown());
                  tag.putLong(global, now + (long)(manual.sword() ? 8 : 10));
                  CultivationFoundation.save(p, tag);
                  boolean effective=false;
                  switch (def.kind()) {
                     case SWORD:
                        launch(p, target, def);
                        break;
                     case RETURN:
                        FlyingSword sword = SwordCombat.current(p);
                        sword.art = "return_strike";
                        sword.returning = true;
                        sword.returnDamage = true;
                        sword.power = sword.power * (double)def.value();
                        sword.rewarded=false;
                        sword.foundationSkill = def.id();
                        break;
                     case SWORD_AREA:
                        effective=swordArea(p, def);
                        break;
                     case MAGIC:
                        effective=magicHit(p, target, def);
                        break;
                     case AREA:
                     case ROOT:
                     case PULL:
                     case CHAIN:
                        Vec3 center = target.position();

                        for (LivingEntity enemy : enemies(p, center, (double)def.radius(), def.kind() == FoundationSkills.Kind.CHAIN ? 5 : 6)) {
                           effective |= magicHit(p, enemy, def, center);
                        }
                        break;
                     case PUSH:
                        for (LivingEntity enemy : enemies(p, p.position(), (double)def.radius(), 6)) {
                           effective |= magicHit(p, enemy, def);
                        }
                        break;
                     case LINE:
                        effective=line(p, def);
                        break;
                     case GUARD:
                        effective=true;
                        guard(p, def);
                        break;
                     case DASH:
                        effective=true;
                        Vec3 v = new Vec3(p.getLookAngle().x, 0.0, p.getLookAngle().z);
                        if (v.lengthSqr() < 0.001) {
                           v = new Vec3(0.0, 0.0, 1.0);
                        }

                        p.setDeltaMovement(v.normalize().scale(1.2).add(0.0, 0.12, 0.0));
                        p.hurtMarked = true;
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, def.duration(), def.potency()));
                        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, def.duration(), 0));
                        break;
                     case HEAL:
                     case CLEANSE:
                        effective=true;
                        for (ServerPlayer ally : allies(p, (double)def.radius())) {
                           if (def.kind() == FoundationSkills.Kind.CLEANSE) {
                              ally.removeEffect(MobEffects.POISON);
                              ally.removeEffect(MobEffects.WITHER);
                              ally.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                              ally.clearFire();
                           }

                           ally.heal(Math.min(16.0F, def.value() * (float)ManualPractice.power(p)));
                           ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, def.duration(), def.potency()));
                           p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, ally.getX(), ally.getY() + 1.0, ally.getZ(), 8, 0.3, 0.5, 0.3, 0.0);
                        }
                        break;
                     case RECOVER:
                        effective=true;
                        CultivationFoundation.restoreMana(p, (double)(def.value() + (float)(RealmProgression.layer(p) * 2)));
                        if (def.potency() > 0) {
                           p.heal(6.0F);
                        } else {
                           p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, def.duration(), 0));
                        }
                        break;
                     case SURGE:
                        effective=true;
                        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, def.duration(), 0));
                        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, def.duration(), 0));
                  }

                  QiTraining.gain(p,def.id(),def.mana(),effective?4:1);
                  SpellEffects.shield(p.serverLevel(), p.position().add(0.0, 0.4, 0.0), element(def));
                  p.displayClientMessage(Component.translatable("spell.xiuxian.cast", def.name()), true);
                  Cultivation.sync(p);
                  return true;
               }
            } else {
               p.displayClientMessage(Component.translatable("foundation_skill.xiuxian.full"), true);
               return false;
            }
         } else {
            SwordCombat.message(p, "art_cooldown");
            return false;
         }
      }
   }

   private static boolean needsTarget(FoundationSkills.Definition d) {
      return switch (d.kind()) {
         case SWORD, MAGIC, AREA, ROOT, PULL, CHAIN -> true;
         default -> false;
      };
   }

   private static String element(FoundationSkills.Definition d) {
      return d.element().equals("光") ? "金" : d.element();
   }

   static float magicDamage(ServerPlayer p, FoundationSkills.Definition def) {
      ManualDefinition m = CultivationFoundation.active(p);
      return (float)(
         (ArtDamage.bonus(p,true)+(double)def.value() + (double)RealmProgression.layer(p) * 0.8) * SpiritRoots.damage(p,element(def))
            * ManualPractice.power(p)
            * (m == null ? 1.0 : 1.0 + (double)m.qualityTier() * 0.1)
            * FoundationBreakthrough.power(p)
      );
   }

   private static List<LivingEntity> enemies(ServerPlayer p, Vec3 center, double radius, int max) {
      return p.serverLevel()
         .getEntitiesOfClass(
            LivingEntity.class,
            new AABB(center, center).inflate(radius),
            e -> SwordCombat.validTarget(p, e) && e.position().distanceToSqr(center) <= radius * radius && p.distanceToSqr(e) <= 1024.0 && p.hasLineOfSight(e)
         )
         .stream()
         .sorted(WaterArts.order(center))
         .limit((long)max)
         .toList();
   }

   private static List<ServerPlayer> allies(ServerPlayer p, double radius) {
      ArrayList<ServerPlayer> out = new ArrayList<>();
      out.add(p);
      XuanYueData.Room room = XuanYueDungeon.room(p);

      for (ServerPlayer other : p.serverLevel().players()) {
         if (other != p
            && other.isAlive()
            && !other.isSpectator()
            && p.distanceToSqr(other) <= radius * radius
            && (p.isAlliedTo(other) || room != null && XuanYueDungeon.room(other) != null && room.id == XuanYueDungeon.room(other).id)) {
            out.add(other);
         }
      }

      return out;
   }

   private static void launch(ServerPlayer p, LivingEntity target, FoundationSkills.Definition def) {
      FlyingSword old = SwordCombat.current(p);
      if (old != null) {
         old.discard();
      }

      FlyingSword sword = new FlyingSword(SwordItems.FLYING.get(), p.level());
      sword.setOwner(p);
      sword.setItem(p.getMainHandItem().copyWithCount(1));
      sword.setPos(p.getEyePosition().add(p.getLookAngle().scale(0.6)));
      sword.target = target;
      sword.art = def.art();
      sword.power = (double)def.value();
      sword.foundationSkill = def.id();
      CompoundTag tag = CultivationFoundation.data(p);
      if (tag.getLong("SwordChargedUntil") > p.level().getGameTime()) {
         sword.power *= 1.5;
         tag.remove("SwordChargedUntil");
      }

      tag.putUUID("SwordProjection", sword.getUUID());
      CultivationFoundation.save(p, tag);
      p.serverLevel().addFreshEntity(sword);
   }

   static FoundationSkills.Definition definition(FlyingSword sword) {
      if (sword.foundationSkill.isEmpty()) {
         return null;
      } else {
         for (FoundationSkills.Definition def : FoundationSkills.ALL) {
            if (def.id().equals(sword.foundationSkill)) {
               return def;
            }
         }

         return null;
      }
   }

   static void swordHit(ServerPlayer p, LivingEntity target, FlyingSword sword) {
      FoundationSkills.Definition def = definition(sword);
      if (def == null) {
         SwordCombat.strike(p, target, sword.art, sword.power);
      } else {
         float before = target.getHealth() + target.getAbsorptionAmount();
         double power = sword.power;
         if (def.debuff() == FoundationSkills.Debuff.EXECUTE && (double)target.getHealth() < (double)target.getMaxHealth() * 0.4) {
            power *= 1.25;
         }

         SwordCombat.strike(p, target, sword.art, power,element(def));
         if (target.getHealth() + target.getAbsorptionAmount() < before) {
            rewardSword(p,sword,def);
            debuff(p, target, def, target.position());
         }
      }
   }

   static void arrived(ServerPlayer p, FlyingSword sword) {
      FoundationSkills.Definition def = definition(sword);
      if (def != null && def.kind() == FoundationSkills.Kind.RETURN) {
         if(swordArea(p, def)) rewardSword(p,sword,def);
      }
   }

   private static void rewardSword(ServerPlayer p,FlyingSword sword,FoundationSkills.Definition def) {
      if(!sword.rewarded){
         sword.rewarded=true;
         QiTraining.gain(p,def.id(),def.mana(),3);
      }
   }

   private static boolean swordArea(ServerPlayer p, FoundationSkills.Definition def) {
      boolean hit=false;
      for (LivingEntity target : enemies(p, p.position(), (double)def.radius(), 6)) {
         float before = target.getHealth() + target.getAbsorptionAmount();
         SwordCombat.strike(p, target, "sweep", (double)def.value(),element(def));
         if (target.getHealth() + target.getAbsorptionAmount() < before) {
            hit=true;
            debuff(p, target, def, p.position());
         }
      }
      return hit;
   }

   static boolean magicHit(ServerPlayer p, LivingEntity target, FoundationSkills.Definition def) {
      return magicHit(p, target, def, p.position());
   }

   private static boolean magicHit(ServerPlayer p, LivingEntity target, FoundationSkills.Definition def, Vec3 center) {
      if (!SwordCombat.validTarget(p, target) || !p.hasLineOfSight(target) || p.distanceToSqr(target) > 1024.0) {
         return false;
      } else if (!ArtDamage.spell(p,target,magicDamage(p, def),element(def))) {
         return false;
      } else {
         p.setLastHurtMob(target);
         debuff(p, target, def, center);
         SpellEffects.hit(p.serverLevel(), p.getEyePosition(), target.getBoundingBox().getCenter(), element(def));
         return true;
      }
   }

   private static void debuff(ServerPlayer p, LivingEntity target, FoundationSkills.Definition d, Vec3 center) {
      if (d.kind() == FoundationSkills.Kind.ROOT) {
         target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, d.duration(), 4));
      }

      if (d.kind() == FoundationSkills.Kind.PULL) {
         target.knockback(0.45, target.getX() - center.x, target.getZ() - center.z);
      }

      if (d.kind() == FoundationSkills.Kind.PUSH) {
         target.knockback(0.6, p.getX() - target.getX(), p.getZ() - target.getZ());
      }

      switch (d.debuff()) {
         case SLOW:
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, d.duration(), 1));
            break;
         case FREEZE:
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, d.duration(), 2));
            target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze(), target.getTicksFrozen() + 80));
            break;
         case BURN:
            target.setSecondsOnFire(4);
            break;
         case POISON:
            target.addEffect(new MobEffectInstance(MobEffects.POISON, d.duration(), 0));
            break;
         case ARMOR_BREAK:
            AttributeInstance a = target.getAttribute(Attributes.ARMOR);
            if (a != null) {
               a.removeModifier(ARMOR);
               a.addTransientModifier(new AttributeModifier(ARMOR, "xiuxian.foundation_armor_break", -6.0, Operation.ADDITION));
               target.getPersistentData().putLong("xiuxian_foundation_armor_until", p.level().getGameTime() + (long)d.duration());
            }
            break;
         case LIFESTEAL:
            p.heal(4.0F);
      }
   }

   private static boolean line(ServerPlayer p, FoundationSkills.Definition def) {
      boolean hit=false;
      Vec3 start = p.getEyePosition();
      Vec3 end = start.add(p.getLookAngle().scale(24.0));
      end = p.level().clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, p)).getLocation();
      Vec3 direction = end.subtract(start);
      double distance = direction.length();
      if (!(distance < 0.001)) {
         direction = direction.normalize();
         int count = 0;

         for (LivingEntity target : p.level()
            .getEntitiesOfClass(
               LivingEntity.class, new AABB(start, end).inflate((double)def.radius()), e -> SwordCombat.validTarget(p, e) && p.hasLineOfSight(e)
            )) {
            Vec3 offset = target.getBoundingBox().getCenter().subtract(start);
            double along = offset.dot(direction);
            if (along >= 0.0 && along <= distance && offset.subtract(direction.scale(along)).length() <= (double)def.radius() && count++ < 6) {
               hit |= magicHit(p, target, def);
            }
         }

         SpellEffects.hit(p.serverLevel(), start, end, element(def));
      }
      return hit;
   }

   private static void guard(ServerPlayer p, FoundationSkills.Definition d) {
      int shield = Math.max(0, Math.min(2, Math.round(d.value() / 4.0F) - 1));
      p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, d.duration(), shield));
      p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, d.duration(), d.potency()));
      if (d.potency() > 0) {
         p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, d.duration(), 0));
      }

      if (d.element().equals("冰")) {
         p.clearFire();
         p.setTicksFrozen(0);
         p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0));
      }

      if (d.element().equals("木")) {
         p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0));
      }
   }

   @SubscribeEvent
   public static void expire(LivingTickEvent event) {
      LivingEntity e = event.getEntity();
      long until = e.getPersistentData().getLong("xiuxian_foundation_armor_until");
      if (!e.level().isClientSide && until > 0L && e.level().getGameTime() >= until) {
         AttributeInstance a = e.getAttribute(Attributes.ARMOR);
         if (a != null) {
            a.removeModifier(ARMOR);
         }

         e.getPersistentData().remove("xiuxian_foundation_armor_until");
      }
   }

   private FoundationCombat() {
   }
}
