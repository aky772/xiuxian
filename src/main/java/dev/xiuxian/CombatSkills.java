package dev.xiuxian;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;

public final class CombatSkills {
   public static final List<CombatSkills.Skill> ALL;
   private static final Map<String, CombatSkills.Skill> BY_ID;

   public static CombatSkills.Skill byId(String id) {
      return BY_ID.get(id);
   }

   static void network() {
      Cultivation.CHANNEL
         .messageBuilder(CombatSkills.CastSkill.class, 20, NetworkDirection.PLAY_TO_SERVER)
         .encoder((m, b) -> b.writeUtf(m.id, 96))
         .decoder(b -> new CombatSkills.CastSkill(b.readUtf(96)))
         .consumerMainThread((m, c) -> {
            ServerPlayer p = c.get().getSender();
            if (p != null) {
               // Legacy clients cannot bypass the equipped slots.
            }

            c.get().setPacketHandled(true);
         })
         .add();
   }

   public static CombatSkills.Skill page(ManualDefinition manual, int page) {
      return manual == null ? null : BY_ID.get("manual:" + manual.family() + ":" + page);
   }

   static boolean pageAvailable(ServerPlayer p, ManualDefinition manual, int page) {
      return ManualSkillPages.eligible(p, manual, page) && (SpellManuals.learned(p, manual.id()) & 1 << page) != 0;
   }

   static boolean cast(ServerPlayer p, String id) {
      CombatSkills.Skill skill = BY_ID.get(id);
      ManualDefinition manual = CultivationFoundation.active(p);
      if (skill!=null && TrainingBar.basic(skill) && p.isAlive() && !p.isSpectator()) return TrainingBar.cast(p,skill);
      if (QiTraining.active(p) || skill == null || !p.isAlive() || p.isSpectator() || !skill.activeFor(manual)) {
         return false;
      } else if (skill.legacy()) {
         return SwordCombat.cast(p, skill.art);
      } else if (!pageAvailable(p, manual, skill.page)) {
         ManualSkillPages.Page definition = ManualSkillPages.find(manual, skill.page);
         if (definition != null && definition.foundation()) {
            p.displayClientMessage(
               !manual.foundation()
                  ? Component.translatable("foundation_manual.xiuxian.need_chapter")
                  : (
                     !FoundationBreakthrough.founded(p)
                        ? Component.translatable("foundation_manual.xiuxian.need_foundation")
                        : (
                           RealmProgression.layer(p) < definition.layer()
                              ? Component.translatable("foundation_manual.xiuxian.need_layer", definition.layer())
                              : Component.translatable("combat.xiuxian.need_learn")
                        )
                  ),
               true
            );
            return false;
         } else {
            int required = skill.page == 0 ? 1 : 6;
            p.displayClientMessage(
               manual.coverage() < required
                  ? Component.translatable("manual.xiuxian.missing_page")
                  : (
                     Cultivation.progress(p).level() < required
                        ? Component.translatable("combat.xiuxian.need_layer", required)
                        : Component.translatable("combat.xiuxian.need_learn")
                  ),
               true
            );
            return false;
         }
      } else if (skill.page >= 2) {
         return FoundationCombat.cast(p, skill.page);
      } else {
         return manual.sword() ? SwordCombat.cast(p, skill.art) : SpellManuals.cast(p, skill.page);
      }
   }

   private CombatSkills() {
   }

   static {
      ArrayList<CombatSkills.Skill> list = new ArrayList<>();

      for (ManualDefinition manual : ManualDefinition.BASE) {
         for (ManualSkillPages.Page definition : ManualSkillPages.catalogue(manual)) {
            int page = definition.index();
            list.add(
               new CombatSkills.Skill(
                  "manual:" + manual.family() + ":" + page,
                  manual.family(),
                  page,
                  manual.sword() && page < 2 ? SwordPages.art(manual, page) : "",
                  manual.sword()
               )
            );
         }
      }

      for (SwordArt art : SwordArt.ALL) {
         list.add(new CombatSkills.Skill("legacy:" + art.id(), "", -1, art.id(), true));
      }

      ALL = List.copyOf(list);
      LinkedHashMap<String, CombatSkills.Skill> map = new LinkedHashMap<>();

      for (CombatSkills.Skill skill : ALL) {
         if (map.put(skill.id, skill) != null) {
            throw new IllegalStateException("Duplicate combat skill: " + skill.id);
         }
      }

      BY_ID = Map.copyOf(map);
   }

   public static record CastSkill(String id) {
   }

   public static record Skill(String id, String family, int page, String art, boolean sword) {
      public boolean legacy() {
         return this.family.isEmpty();
      }

      public String translation() {
         return this.id.equals("legacy:recall") ? "key.xiuxian.sword_recall" : "key.xiuxian.skill." + this.id.replace(':', '.');
      }

      public String category() {
         return this.legacy()
            ? "key.categories.xiuxian.legacy"
            : (
               this.page >= 2
                  ? (this.sword ? "key.categories.xiuxian.foundation_sword" : "key.categories.xiuxian.foundation_spell")
                  : (this.sword ? "key.categories.xiuxian.sword_skills" : "key.categories.xiuxian.spell_skills")
            );
      }

      public boolean activeFor(ManualDefinition manual) {
         return manual != null && (this.legacy() ? manual.sword() : manual.family().equals(this.family));
      }

      public boolean overlaps(CombatSkills.Skill other) {
         if (!this.legacy() && !other.legacy()) {
            return this.family.equals(other.family);
         } else if (this.legacy() && other.legacy()) {
            return true;
         } else {
            return this.legacy() ? other.sword : this.sword;
         }
      }
   }
}
