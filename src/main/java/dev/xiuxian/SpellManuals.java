package dev.xiuxian;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

public final class SpellManuals {
   public static SpellManuals.State client;

   public static int learned(Player p, String id) {
      return ManualDefinition.find(id) == null
         ? 0
         : CultivationFoundation.data(p).getInt("SpellPages_" + ManualDefinition.find(id).family()) & ManualSkillPages.mask(ManualDefinition.find(id));
   }

   public static String element(ManualDefinition manual, int page) {
      return manual.elements().get(page == 1 && manual.elements().size() > 1 ? 1 : 0);
   }

   public static String name(ManualDefinition m, int page) {
      if (page >= 2) {
         FoundationSkills.Definition def = FoundationSkills.find(m.family(), page);
         return def == null ? "" : def.name();
      } else if (m.sword()) {
         if(m.family().equals("basic_sword"))return page==0?"刺剑":"扫斩";
         if(m.family().equals("piercing_sword"))return "突刺";
         return SwordArt.find(SwordPages.art(m, page)).name();
      } else {
         if (m.family().equals("scarlet_fire") && page < 2) return page == 0 ? "小火球" : "烈焰束";
         if (page<2 && m.family().equals("greenwood"))return page==0?"木刺术":"蓝花种子";
         if (page<2 && m.family().equals("thick_earth"))return page==0?"地动":"岩枪";
         if(page<2 && m.family().equals("dark_water"))return page==0?"水流弹":"漩涡";
         if(page<2 && m.family().equals("metal_origin"))return page==0?"金刺术":"金芒护体";
         String def = element(m, page);

         return switch (def) {
            case "金" -> page == 0 ? "金刃术" : "金针雨";
            case "木" -> page == 0 ? "木刺术" : "荆棘术";
            case "水" -> page == 0 ? "水箭术" : "涌浪术";
            case "火" -> page == 0 ? "火弹术" : "炎环术";
            case "土" -> page == 0 ? "碎岩术" : "岩甲术";
            case "冰" -> page == 0 ? "冰锥术" : "霜环术";
            case "雷" -> page == 0 ? "雷矢术" : "连雷术";
            default -> page == 0 ? "风刃术" : "风障术";
         };
      }
   }

   public static void network() {
      Cultivation.CHANNEL.messageBuilder(SpellManuals.State.class, 7, NetworkDirection.PLAY_TO_CLIENT).encoder((m, b) -> {
         b.writeVarInt(m.rank);
         b.writeDouble(m.points);
         b.writeVarInt(m.required);
         b.writeVarInt(m.learned);
         b.writeVarInt(m.selected);
      }).decoder(b -> new SpellManuals.State(b.readVarInt(), b.readDouble(), b.readVarInt(), b.readVarInt(), b.readVarInt())).consumerMainThread((m, c) -> {
         client = m;
         c.get().setPacketHandled(true);
      }).add();
      Cultivation.CHANNEL
         .messageBuilder(SpellManuals.Open.class, 8, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> {
            b.writeUtf(m.id, 64);
            b.writeEnum(m.hand);
            b.writeBoolean(m.active);
            b.writeBoolean(m.compatible);
            b.writeVarInt(m.layer);
            b.writeVarInt(m.learned);
            b.writeVarInt(m.rank);
            b.writeBoolean(m.founded);
            b.writeVarInt(m.foundationLayer);
         })
         .decoder(
            b -> new SpellManuals.Open(
                  b.readUtf(64),
                  b.readEnum(InteractionHand.class),
                  b.readBoolean(),
                  b.readBoolean(),
                  b.readVarInt(),
                  b.readVarInt(),
                  b.readVarInt(),
                  b.readBoolean(),
                  b.readVarInt()
               )
         )
         .consumerMainThread((m, c) -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SpellManualScreen.open(m));
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL.messageBuilder(SpellManuals.BookAction.class, 9, NetworkDirection.PLAY_TO_SERVER).encoder((m, b) -> {
         b.writeUtf(m.id, 64);
         b.writeEnum(m.hand);
         b.writeVarInt(m.action);
      }).decoder(b -> new SpellManuals.BookAction(b.readUtf(64), b.readEnum(InteractionHand.class), b.readVarInt())).consumerMainThread((m, c) -> {
         ServerPlayer p = c.get().getSender();
         if (p != null) {
            bookAction(p, m);
         }

         c.get().setPacketHandled(true);
      }).add();
      Cultivation.CHANNEL
         .messageBuilder(SpellManuals.Cast.class, 10, NetworkDirection.PLAY_TO_SERVER)
         .encoder((m, b) -> b.writeBoolean(m.cycle))
         .decoder(b -> new SpellManuals.Cast(b.readBoolean()))
         .consumerMainThread((m, c) -> {
            ServerPlayer p = c.get().getSender();
            if (p != null) {
               if (m.cycle) {
                  cycle(p);
               } else {
                  if(FoundationBreakthrough.founded(p))cast(p);
               }
            }

            c.get().setPacketHandled(true);
         })
         .add();
   }

   public static void sync(ServerPlayer p) {
      ManualDefinition m = CultivationFoundation.active(p);
      CompoundTag tag = CultivationFoundation.data(p);
      Cultivation.CHANNEL
         .send(
            PacketDistributor.PLAYER.with(() -> p),
            new SpellManuals.State(
               ManualPractice.rank(p),
               ManualPractice.points(p),
               ManualPractice.required(p),
               m == null ? 0 : learned(p, m.id()),
               tag.getInt("SelectedSpell") & 1
            )
         );
   }

   public static void open(ServerPlayer p, String id, InteractionHand hand) {
      ManualDefinition m = ManualDefinition.find(id);
      if (m != null) {
         ManualDefinition active = CultivationFoundation.active(p);
         Cultivation.CHANNEL
            .send(
               PacketDistributor.PLAYER.with(() -> p),
               new SpellManuals.Open(
                  id,
                  hand,
                  active != null && active.id().equals(id),
                  Cultivation.initiated(p)
                     && (!m.foundation() || FoundationBreakthrough.founded(p))
                     && (!m.foundation() || m.sword() || CultivationFoundation.roots(p).containsAll(m.elements())),
                  Cultivation.progress(p).level(),
                  learned(p, id),
                  ManualPractice.rank(p),
                  FoundationBreakthrough.founded(p),
                  RealmProgression.layer(p)
               )
            );
      }
   }

   public static boolean bookAction(ServerPlayer p, SpellManuals.BookAction action) {
      ManualDefinition m = ManualDefinition.find(action.id);
      if (m != null && p.isAlive() && !p.isSpectator() && p.getItemInHand(action.hand).is(FoundationItems.MANUALS.get(action.id).get())) {
         boolean accepted = false;
         if (action.action == 0) {
            accepted = CultivationFoundation.learn(p, action.id);
         } else if (action.action >= 1 && action.action <= m.skillPageCount()) {
            ManualDefinition active = CultivationFoundation.active(p);
            int page = action.action - 1;
            if (active != null && active.id().equals(action.id) && ManualSkillPages.eligible(p, m, page)) {
               CompoundTag tag = CultivationFoundation.data(p);
               tag.putInt("SpellPages_" + m.family(), learned(p, action.id) | 1 << page);
               if (page < 2) {
                  tag.putInt("SelectedSpell", page);
                  if (m.sword()) {
                     tag.putString("SwordArt", SwordPages.art(m, page));
                  }
               }

               CultivationFoundation.save(p, tag);
               accepted = true;
            }
         }

         Cultivation.sync(p);
         open(p, action.id, action.hand);
         return accepted;
      } else {
         return false;
      }
   }

   static void cycle(ServerPlayer p) {
      ManualDefinition m = CultivationFoundation.active(p);
      if (m != null && !m.sword()) {
         CompoundTag tag = CultivationFoundation.data(p);
         int next = 1 - (tag.getInt("SelectedSpell") & 1);
         if ((learned(p, m.id()) & 1 << next) == 0) {
            next = 1 - next;
         }

         tag.putInt("SelectedSpell", next);
         CultivationFoundation.save(p, tag);
         p.displayClientMessage(Component.translatable("spell.xiuxian.selected", name(m, next)), true);
         sync(p);
      }
   }

   public static boolean cast(ServerPlayer p) {
      return cast(p, CultivationFoundation.data(p).getInt("SelectedSpell") & 1);
   }

   static boolean cast(ServerPlayer p,int page) {
      return castBook(p,page,CultivationFoundation.active(p));
   }
   static boolean castBook(ServerPlayer p,int page,ManualDefinition m) {
      if (page >= 2) {
         return FoundationCombat.cast(p, page);
      } else if (page < 0) {
         return false;
      } else {
         if (m != null && !m.sword() && p.isAlive() && !p.isSpectator()) {
            CompoundTag tag = CultivationFoundation.data(p);
            int required = TrainingBar.BOOKS.contains(m.family()) || page==0 ? 1 : 6;
            if (m.coverage() >= required && Cultivation.progress(p).level() >= required && ((learned(p, m.id()) & 1 << page) != 0 || (TrainingBar.BOOKS.contains(m.family()) && TrainingBar.allowed(p,CombatSkills.page(m,page))))) {
               long now = p.level().getGameTime();
               String element = element(m, page);
               String cooldown = "SpellUntil_" + element + "_" + page;
               if (now >= tag.getLong(cooldown) && now >= tag.getLong("SpellGlobalUntil")) {
                  if(m.family().equals("metal_origin"))return MetalArts.cast(p,m,page);
                  if(m.family().equals("dark_water"))return WaterArts.start(p,m,page);
                  if(m.family().equals("greenwood")||m.family().equals("thick_earth"))
                     return NatureArts.start(p,m,page);
                  boolean scarlet = m.family().equals("scarlet_fire");
                  if (scarlet && page == 1) return FireArts.charge(p,m);
                  LivingEntity target = scarlet ? null : SwordCombat.target(p);
                  boolean defense = page == 1 && (element.equals("土") || element.equals("风"));
                  if (!scarlet && !defense && target == null && !QiTraining.active(p)) {
                     p.displayClientMessage(Component.translatable("message.xiuxian.no_sword_target"), true);
                     return false;
                  } else if (!CultivationFoundation.spendMana(p, page == 0 ? 8.0 : 22.0)) {
                     p.displayClientMessage(Component.translatable("message.xiuxian.not_enough_mana"), true);
                     return false;
                  } else {
                     tag = CultivationFoundation.data(p);
                     tag.putLong(cooldown, now + (long)(page == 0 ? 25 : 100));
                     tag.putLong("SpellGlobalUntil", now + 10L);
                     tag.putLong("Untilmanual:"+m.family()+":"+page,tag.getLong(cooldown));
                     CultivationFoundation.save(p, tag);
                     if (scarlet) return FireArts.launch(p,m);
                     double power = ManualPractice.power(p);
                     boolean effective=false;
                     if (defense) {
                        effective=true;
                        p.addEffect(
                           new MobEffectInstance(
                              element.equals("土") ? MobEffects.DAMAGE_RESISTANCE : MobEffects.ABSORPTION, (int)(100.0 * power), element.equals("土") ? 0 : 1
                           )
                        );
                        SpellEffects.shield(p.serverLevel(), p.position().add(0.0, 1.0, 0.0), element);
                     } else if (target == null) {
                        SpellEffects.hit(p.serverLevel(),p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(6)),element);
                     } else if (page == 0) {
                        effective=hit(p, target, element, damageFor(p,0,m));
                     } else {
                        int count = 0;

                        for (LivingEntity e : p.level()
                           .getEntitiesOfClass(
                              LivingEntity.class,
                              target.getBoundingBox().inflate(4.0),
                              ex -> SwordCombat.validTarget(p, ex) && p.hasLineOfSight(ex) && p.distanceToSqr(ex) <= 900.0
                           ).stream().sorted(WaterArts.order(target.position())).toList()) {
                           if (count++ == 5) {
                              break;
                           }

                           effective |= hit(p, e, element, damageFor(p,1,m));
                        }
                     }

                     QiTraining.gain(p,element+page,page==0?8:22,effective?4:1);
                     p.displayClientMessage(Component.translatable("spell.xiuxian.cast", name(m, page)), true);
                     sync(p);
                     return true;
                  }
               } else {
                  p.displayClientMessage(Component.translatable("message.xiuxian.art_cooldown"), true);
                  return false;
               }
            } else {
               p.displayClientMessage(Component.translatable("spell.xiuxian.need_page"), true);
               return false;
            }
         } else {
            return false;
         }
      }
   }

   static float damage(ServerPlayer player, int page) {
      return damageFor(player,page,CultivationFoundation.active(player));
   }
   static float damageFor(ServerPlayer player,int page,ManualDefinition manual){
      double quality = manual == null ? 1.0 : 1.0 + (double)manual.qualityTier() * 0.1;
      double base = (page == 0 ? Cultivation.SPELL_PRIMARY_DAMAGE.get() : Cultivation.SPELL_SECONDARY_DAMAGE.get())
         + Cultivation.progress(player).level() * (page == 0 ? 0.6 : 0.9);
      return (float)((base+ArtDamage.bonus(player,true)) * (manual==null?1:SpiritRoots.damage(player,element(manual,page))) * (manual==null?1:QiTraining.multiplier(player,element(manual,page)+page)) * (QiTraining.active(player)?1:ManualPractice.power(player)) * quality * FoundationBreakthrough.power(player));
   }

   static boolean hit(ServerPlayer p, LivingEntity target, String element, float damage) {
      if (SwordCombat.validTarget(p, target) && p.hasLineOfSight(target) && ArtDamage.spell(p,target,damage,element)) {
         p.setLastHurtMob(target);
         if (element.equals("火")) {
            target.setSecondsOnFire(2);
         }

         if (element.equals("木") || element.equals("冰") || element.equals("水")) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, element.equals("冰") ? 60 : 40, element.equals("木") ? 2 : 1));
         }

         if (element.equals("风")) {
            target.knockback(0.5, p.getX() - target.getX(), p.getZ() - target.getZ());
         }

         SpellEffects.hit(p.serverLevel(), p.getEyePosition(), target.getBoundingBox().getCenter(), element);
         return true;
      } else {
         return false;
      }
   }

   public static record BookAction(String id, InteractionHand hand, int action) {
   }

   public static record Cast(boolean cycle) {
   }

   public static record Open(
      String id, InteractionHand hand, boolean active, boolean compatible, int layer, int learned, int rank, boolean founded, int foundationLayer
   ) {
   }

   public static record State(int rank, double points, int required, int learned, int selected) {
   }
}
