package dev.xiuxian;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.NetworkDirection;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class SwordCombat {
   private static final UUID ARMOR_PENALTY = UUID.fromString("a717b960-428d-4ea8-9271-d93c8d9c00f4");

   public static void network() {
      Cultivation.CHANNEL
         .messageBuilder(SwordCombat.Action.class, 3, NetworkDirection.PLAY_TO_SERVER)
         .encoder((m, b) -> b.writeUtf(m.action, 32))
         .decoder(b -> new SwordCombat.Action(b.readUtf(32)))
         .consumerMainThread((m, c) -> {
            ServerPlayer p = c.get().getSender();
            if (p != null) {
               if (m.action.equals("cycle")) {
                  cycle(p);
               } else if (m.action.equals("cast")) {
                  if(FoundationBreakthrough.founded(p))cast(p);
               } else if (m.action.equals("recall")) {
                  recall(p, false);
               }
            }

            c.get().setPacketHandled(true);
         })
         .add();
   }

   static List<String> known(ServerPlayer p) {
      return CultivationFoundation.data(p).getList("SwordArts", 8).stream().map(Tag::getAsString).filter(id -> SwordArt.find(id) != null).toList();
   }

   static List<String> available(ServerPlayer p) {
      ArrayList<String> result = new ArrayList<>(known(p));
      ManualDefinition manual = CultivationFoundation.active(p);
      if (manual != null && manual.sword()) {
         if (!result.contains("recall")) {
            result.add("recall");
         }

         for (int page = 0; page < 2; page++) {
            if ((SpellManuals.learned(p, manual.id()) & 1 << page) != 0
               && Cultivation.progress(p).level() >= (page == 0 ? 1 : 6)
               && manual.coverage() >= (page == 0 ? 1 : 6)) {
               String art = SwordPages.art(manual, page);
               if (!result.contains(art)) {
                  result.add(art);
               }
            }
         }
      }

      return result;
   }

   static boolean learn(ServerPlayer p, String id) {
      CompoundTag tag = CultivationFoundation.data(p);
      ListTag list = tag.getList("SwordArts", 8);
      if (known(p).contains(id)) {
         return false;
      } else {
         list.add(StringTag.valueOf(id));
         tag.put("SwordArts", list);
         tag.putString("SwordArt", id);
         CultivationFoundation.save(p, tag);
         return true;
      }
   }

   public static boolean swordReady(ServerPlayer p) {
      ManualDefinition m = CultivationFoundation.active(p);
      return p.isAlive() && !p.isSpectator() && m != null && m.sword() && p.getMainHandItem().getItem() instanceof SwordItem;
   }

   static boolean isCurrent(ServerPlayer p, FlyingSword sword) {
      CompoundTag tag = CultivationFoundation.data(p);
      return tag.hasUUID("SwordProjection") && tag.getUUID("SwordProjection").equals(sword.getUUID());
   }

   static FlyingSword current(ServerPlayer p) {
      CompoundTag tag = CultivationFoundation.data(p);
      if (!tag.hasUUID("SwordProjection")) {
         return null;
      } else {
         return p.serverLevel().getEntity(tag.getUUID("SwordProjection")) instanceof FlyingSword sword ? sword : null;
      }
   }

   static String manual(ServerPlayer p) {
      ManualDefinition m = CultivationFoundation.active(p);
      return m == null ? "" : m.family();
   }

   static double flightSpeed(ServerPlayer p, String art) {
      double speed = manual(p).equals("breeze_sword")
         ? 1.35
         : (manual(p).equals("radiant_sword") ? 1.6 : (manual(p).equals("stone_sword") ? 0.85 : 1.1));
      return (art.equals("pierce") ? speed * 1.5 : speed) * ForgingEffects.flightSpeed(p.getMainHandItem(), art, false, p.isInWater());
   }

   static double returnSpeed(ServerPlayer p) {
      return 1.1 * ForgingEffects.flightSpeed(p.getMainHandItem(), "recall", true, p.isInWater());
   }

   static boolean validTarget(ServerPlayer p, LivingEntity target) {
      return target != p
         && target.isAlive()
         && !target.isAlliedTo(p)
         && (!(target instanceof TamableAnimal pet) || !pet.isOwnedBy(p))
         && (!(target instanceof ServerPlayer other) || p.canHarmPlayer(other));
   }

   static LivingEntity target(ServerPlayer p) {
      Vec3 start = p.getEyePosition();
      Vec3 end = start.add(p.getLookAngle().scale(24.0));
      BlockHitResult block = p.level().clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, p));
      double nearest = block.getLocation().distanceToSqr(start);
      LivingEntity selected = null;

      for (LivingEntity entity : p.level()
         .getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(p.getLookAngle().scale(24.0)).inflate(1.0), e -> validTarget(p, e))) {
         Optional<Vec3> hit = entity.getBoundingBox().inflate(0.25).clip(start, end);
         if (hit.isPresent() && hit.get().distanceToSqr(start) < nearest) {
            nearest = hit.get().distanceToSqr(start);
            selected = entity;
         }
      }

      return selected;
   }

   static void message(ServerPlayer p, String key) {
      p.displayClientMessage(Component.translatable("message.xiuxian." + key), true);
   }

   static void cycle(ServerPlayer p) {
      List<String> ids = available(p).stream().filter(id -> !id.equals("recall")).toList();
      if (ids.isEmpty()) {
         message(p, "no_sword_art");
      } else {
         CompoundTag tag = CultivationFoundation.data(p);
         int next = (ids.indexOf(tag.getString("SwordArt")) + 1) % ids.size();
         tag.putString("SwordArt", ids.get(next));
         CultivationFoundation.save(p, tag);
         p.displayClientMessage(Component.translatable("message.xiuxian.art_selected", SwordArt.find(ids.get(next)).name()), true);
      }
   }

   public static boolean cast(ServerPlayer p) {
      return cast(p, CultivationFoundation.data(p).getString("SwordArt"));
   }

   static boolean cast(ServerPlayer p, String id) {
      if (!swordReady(p)) {
         message(p, "need_sword_manual");
         return false;
      } else {
         CompoundTag tag = CultivationFoundation.data(p);
         SwordArt art = SwordArt.find(id);
         if (art == null || !available(p).contains(art.id())) {
            message(p, "no_sword_art");
            return false;
         } else if (art.id().equals("recall")) {
            return recall(p, false);
         } else if (art.id().equals("return_strike")) {
            return recall(p, true);
         } else {
            long now = p.level().getGameTime();
            if (now >= tag.getLong("SwordGlobalUntil") && now >= tag.getLong("SwordUntil_" + art.id())) {
               LivingEntity target = target(p);
               boolean projectile = List.of("drive", "pierce", "combo", "armor_break", "shadows").contains(art.id());
               if (projectile && target == null && !QiTraining.active(p)) {
                  message(p, "no_sword_target");
                  return false;
               } else if (art.id().equals("step") && !p.onGround()) {
                  message(p, "step_ground");
                  return false;
               } else {
                  Projectile incoming = null;
                  if (art.id().equals("intercept")) {
                     incoming = p.level()
                        .getEntitiesOfClass(
                           Projectile.class,
                           p.getBoundingBox().inflate(6.0),
                           ex -> !(ex instanceof FlyingSword)
                                 && ex.getOwner() != p
                                 && ex.getDeltaMovement().dot(p.position().subtract(ex.position())) > 0.0
                                 && p.hasLineOfSight(ex)
                        )
                        .stream()
                        .min(Comparator.comparingDouble(p::distanceToSqr))
                        .orElse(null);
                     if (incoming == null) {
                        message(p, "no_projectile");
                        return false;
                     }
                  }

                  double cost = (double)art.cost() * (manual(p).equals("river_sword") ? 0.8 : (manual(p).equals("radiant_sword") ? 1.2 : 1.0));
                  if (!CultivationFoundation.spendMana(p, cost)) {
                     message(p, "not_enough_mana");
                     return false;
                  } else {
                     tag = CultivationFoundation.data(p);
                     tag.putLong("SwordGlobalUntil", now + 8L);
                     tag.putLong("SwordUntil_" + art.id(), now + (long)art.cooldown());
                     CultivationFoundation.save(p, tag);
                     boolean effective=false;
                     if (projectile && target==null) {
                        SwordEffects.hit(p.serverLevel(),p.getEyePosition().add(p.getLookAngle().scale(3)));
                     } else if (projectile || art.id().equals("guard")) {
                        FlyingSword old = current(p);
                        if (old != null) {
                           old.discard();
                        }

                        FlyingSword sword = new FlyingSword(SwordItems.FLYING.get(), p.level());
                        sword.setOwner(p);
                        sword.setItem(p.getMainHandItem().copyWithCount(1));
                        sword.setPos(p.getEyePosition().add(p.getLookAngle().scale(0.6)));
                        sword.target = target;
                        sword.art = art.id();
                        tag = CultivationFoundation.data(p);
                        if (projectile && tag.getLong("SwordChargedUntil") > now) {
                           sword.power = 1.5;
                           tag.remove("SwordChargedUntil");
                        }

                        tag.putUUID("SwordProjection", sword.getUUID());
                        CultivationFoundation.save(p, tag);
                        p.serverLevel().addFreshEntity(sword);
                     } else if (art.id().equals("sweep")) {
                        int count = 0;

                        for (LivingEntity e : p.level()
                           .getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4.0), ex -> validTarget(p, ex) && p.hasLineOfSight(ex))) {
                           if (e.position().subtract(p.position()).normalize().dot(p.getLookAngle()) > 0.25 && count++ < 5) {
                              effective |= strike(p, e, "sweep", 1.0);
                           }
                        }
                     } else if (art.id().equals("step")) {
                        Vec3 horizontal = new Vec3(p.getLookAngle().x, 0.0, p.getLookAngle().z).normalize().scale(1.1);
                        p.setDeltaMovement(horizontal.add(0.0, 0.08, 0.0));
                        p.hurtMarked = true;
                     } else if (art.id().equals("intercept")) {
                        incoming.discard();
                        SwordEffects.hit(p.serverLevel(), p.position().add(0.0, 1.0, 0.0));
                     } else if (art.id().equals("charge")) {
                        tag = CultivationFoundation.data(p);
                        tag.putLong("SwordPreparingUntil", now + 30L);
                        tag.putInt("SwordPrepareHurt", p.getLastHurtByMobTimestamp());
                        CultivationFoundation.save(p, tag);
                     }

                     QiTraining.gain(p,art.id(),art.cost(),projectile || (art.id().equals("sweep") && !effective)?1:4);
                     p.displayClientMessage(Component.translatable("message.xiuxian.art_cast", art.name()), true);
                     return true;
                  }
               }
            } else {
               message(p, "art_cooldown");
               return false;
            }
         }
      }
   }

   static boolean recall(ServerPlayer p, boolean strike) {
      FlyingSword sword = current(p);
      if (!swordReady(p)) {
         return false;
      } else if (sword == null) {
         if (strike) {
            p.displayClientMessage(Component.translatable("combat.xiuxian.need_projection"), true);
         }

         return false;
      } else {
         String id = strike ? "return_strike" : "recall";
         if (!available(p).contains(id)) {
            return false;
         } else {
            CompoundTag tag = CultivationFoundation.data(p);
            long now = p.level().getGameTime();
            if (now < tag.getLong("SwordUntil_" + id)) {
               return false;
            } else {
               double cost = (double)(strike ? 12 : 1) * (manual(p).equals("returning_sword") ? 0.6 : 1.0);
               if (!strike && ForgingEffects.has(p.getMainHandItem(), "eagle_talon")) {
                  cost = Math.max(0.0, cost - 1.0);
               }

               if (cost > 0.0 && !CultivationFoundation.spendMana(p, cost)) {
                  return false;
               } else {
                  sword.art = strike ? "return_strike" : "recall";
                  sword.returning = true;
                  sword.returnDamage = strike;
                  sword.rewarded=false;
                  if (strike) QiTraining.gain(p,id,12,1);
                  tag = CultivationFoundation.data(p);
                  tag.putLong("SwordUntil_" + id, now + (long)(strike ? 60 : 10));
                  CultivationFoundation.save(p, tag);
                  return true;
               }
            }
         }
      }
   }

   static double attackBase(ServerPlayer player, LivingEntity target) {
      AttributeInstance attribute = player.getAttribute(Attributes.ATTACK_DAMAGE);
      double equipped = 0.0;

      for (AttributeModifier modifier : player.getMainHandItem().getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)) {
         if (modifier.getOperation() == Operation.ADDITION && attribute.getModifier(modifier.getId()) != null) {
            equipped += modifier.getAmount();
         }
      }

      double weapon = player.getMainHandItem().getItem() instanceof SwordItem sword ? (double)sword.getDamage() : 0.0;
      double enchantment = (double)EnchantmentHelper.getDamageBonus(player.getMainHandItem(), target.getMobType());
      return ArtDamage.bonus(player,false)+Math.max(0.0, attribute.getValue() - equipped) + (weapon + enchantment) * Cultivation.SWORD_WEAPON_SCALE.get();
   }

   static boolean strike(ServerPlayer p, LivingEntity victim, String art, double power) {
      return strike(p,victim,art,power,"");
   }
   static boolean strike(ServerPlayer p,LivingEntity victim,String art,double power,String element){
      if (validTarget(p, victim) && p.hasLineOfSight(victim) && !(p.distanceToSqr(victim) > 900.0)) {
         double multiplier = switch (art) {
            case "pierce" -> 1.4;
            case "combo" -> 0.65;
            case "sweep" -> 0.8;
            case "shadows" -> 0.45;
            case "return_strike" -> 1.1;
            default -> 1.0;
         };
         String manual = manual(p);
         multiplier *= manual.equals("breeze_sword")
            ? 0.85
            : (manual.equals("lone_sword") ? (art.equals("sweep") ? 0.8 : 1.25) : (manual.equals("river_sword") ? 0.95 : 1.0));
         if (art.equals("return_strike") && manual.equals("returning_sword")) {
            multiplier *= 1.3;
         }

         int armorPenalty = Math.max(
            ForgingEffects.armorPenetration(p.getMainHandItem()), art.equals("armor_break") ? 4 : (manual.equals("piercing_sword") ? 2 : 0)
         );
         if (armorPenalty > 0) {
            AttributeInstance armor = victim.getAttribute(Attributes.ARMOR);
            if (armor != null) {
               armor.removeModifier(ARMOR_PENALTY);
               armor.addTransientModifier(new AttributeModifier(ARMOR_PENALTY, "xiuxian.sword_armor_break", (double)(-armorPenalty), Operation.ADDITION));
               victim.getPersistentData().putLong("xiuxian_armor_until", p.level().getGameTime() + 60L);
            }
         }

         float damage = (float)(
            attackBase(p, victim) * QiTraining.multiplier(p,art)
               * multiplier
               * power
               * ManualPractice.power(p)
               * FoundationBreakthrough.power(p)
               * ForgingEffects.swordDamageMultiplier(p.getMainHandItem(), victim)
         );
         p.getPersistentData().putBoolean("xiuxian_forging_projectile_hit", true);
         boolean hit = victim.hurt(p.damageSources().playerAttack(p), ArtDamage.resolve(p,damage,false,element));
         p.getPersistentData().remove("xiuxian_forging_projectile_hit");
         if (hit) {
            p.setLastHurtMob(victim);
            ForgingEffects.onSwordHit(p, victim);
            SwordEffects.hit(p.serverLevel(), victim.getBoundingBox().getCenter());
         }
         return hit;
      }
      return false;
   }

   @SubscribeEvent
   public static void guard(LivingHurtEvent event) {
      if (event.getEntity() instanceof ServerPlayer p) {
         CompoundTag tag = CultivationFoundation.data(p);
         if (tag.contains("SwordPreparingUntil")) {
            tag.remove("SwordPreparingUntil");
            CultivationFoundation.save(p, tag);
         }

         FlyingSword sword = current(p);
         if (event.getSource().getDirectEntity() != null && sword != null && sword.art.equals("guard") && swordReady(p)) {
            event.setAmount(event.getAmount() * (manual(p).equals("stone_sword") ? 0.55F : 0.7F));
         }
      }
   }

   @SubscribeEvent
   public static void armorExpiry(LivingTickEvent event) {
      LivingEntity e = event.getEntity();
      long until = e.getPersistentData().getLong("xiuxian_armor_until");
      if (!e.level().isClientSide && until > 0L && e.level().getGameTime() >= until) {
         AttributeInstance a = e.getAttribute(Attributes.ARMOR);
         if (a != null) {
            a.removeModifier(ARMOR_PENALTY);
         }

         e.getPersistentData().remove("xiuxian_armor_until");
      }
   }

   @SubscribeEvent
   public static void prepare(PlayerTickEvent event) {
      if (event.phase == Phase.END && event.player instanceof ServerPlayer p) {
         CompoundTag tag = CultivationFoundation.data(p);
         long until = tag.getLong("SwordPreparingUntil");
         if (until != 0L) {
            if (!swordReady(p) || p.getLastHurtByMobTimestamp() != tag.getInt("SwordPrepareHurt")) {
               tag.remove("SwordPreparingUntil");
               CultivationFoundation.save(p, tag);
            } else if (p.level().getGameTime() >= until) {
               tag.remove("SwordPreparingUntil");
               tag.putLong("SwordChargedUntil", p.level().getGameTime() + 100L);
               CultivationFoundation.save(p, tag);
               message(p, "sword_charged");
            }
         }
      }
   }

   public static record Action(String action) {
   }
}
