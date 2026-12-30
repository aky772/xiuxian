package dev.xiuxian;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;

public final class ClientSkillState {
   public static ManualDefinition activeManual() {
      CultivationFoundation.State state = ClientState.foundation;
      return state == null ? null : ManualDefinition.find(state.active());
   }

   public static Set<String> learnedSwordArts() {
      CultivationFoundation.State state = ClientState.foundation;
      return (Set<String>)(state != null && state.swordArts() != null && !state.swordArts().isEmpty()
         ? new HashSet<>(Arrays.asList(state.swordArts().split(",")))
         : Set.of());
   }

   public static List<CombatSkills.Skill> knownSkills() {
      ManualDefinition manual = activeManual();
      if (manual == null) {
         return List.of();
      } else {
         ArrayList<CombatSkills.Skill> out = new ArrayList<>();
         int learned = SpellManuals.client == null ? 0 : SpellManuals.client.learned();

         for (int page = 0; page < 4; page++) {
            if ((learned & 1 << page) != 0) {
               CombatSkills.Skill skill = CombatSkills.page(manual, page);
               if (skill != null) {
                  out.add(skill);
               }
            }
         }

         if (manual.sword()) {
            Set<String> arts = learnedSwordArts();
            CombatSkills.Skill recall = CombatSkills.byId("legacy:recall");
            if (recall != null) {
               out.add(recall);
            }

            for (SwordArt art : SwordArt.ALL) {
               if (!art.id().equals("recall") && arts.contains(art.id())) {
                  CombatSkills.Skill skill = CombatSkills.byId("legacy:" + art.id());
                  if (skill != null) {
                     out.add(skill);
                  }
               }
            }
         }

         return List.copyOf(out);
      }
   }

   public static boolean usable(CombatSkills.Skill skill) {
      ManualDefinition manual = activeManual();
      if (skill == null || manual == null || !skill.activeFor(manual) || ClientState.foundation == null) {
         return false;
      } else if (!skill.legacy()) {
         int page = skill.page();
         int learned = SpellManuals.client == null ? 0 : SpellManuals.client.learned();
         if ((learned & 1 << page) == 0) {
            return false;
         } else {
            ManualSkillPages.Page definition = ManualSkillPages.find(manual, page);
            if (definition == null) {
               return false;
            } else {
               return definition.foundation()
                  ? manual.foundation() && FoundationBreakthrough.client.founded() && FoundationBreakthrough.client.layer() >= definition.layer()
                  : manual.coverage() >= definition.layer() && ClientState.level >= definition.layer();
            }
         }
      } else {
         return !manual.sword() ? false : skill.art().equals("recall") || learnedSwordArts().contains(skill.art());
      }
   }

   public static Component status(CombatSkills.Skill skill) {
      ManualDefinition manual = activeManual();
      if (skill == null) {
         return Component.empty();
      } else if (manual == null) {
         return Component.translatable("skillbar.xiuxian.status.no_manual");
      } else if (skill.legacy()) {
         if (!manual.sword()) {
            return Component.translatable("skillbar.xiuxian.status.need_sword");
         } else {
            return !skill.art().equals("recall") && !learnedSwordArts().contains(skill.art())
               ? Component.translatable("skillbar.xiuxian.status.need_art")
               : Component.translatable("skillbar.xiuxian.status.ready");
         }
      } else if (!manual.family().equals(skill.family())) {
         return Component.translatable("skillbar.xiuxian.status.inactive");
      } else {
         ManualSkillPages.Page definition = ManualSkillPages.find(manual, skill.page());
         if (definition == null) {
            return Component.empty();
         } else {
            if (definition.foundation()) {
               if (!manual.foundation()) {
                  return Component.translatable("skillbar.xiuxian.status.need_foundation_book");
               }

               if (!FoundationBreakthrough.client.founded()) {
                  return Component.translatable("skillbar.xiuxian.status.need_foundation");
               }

               if (FoundationBreakthrough.client.layer() < definition.layer()) {
                  return Component.translatable("skillbar.xiuxian.status.need_layer", definition.layer());
               }
            } else if (manual.coverage() < definition.layer() || ClientState.level < definition.layer()) {
               return Component.translatable("skillbar.xiuxian.status.need_layer", definition.layer());
            }

            int learned = SpellManuals.client == null ? 0 : SpellManuals.client.learned();
            return (learned & 1 << skill.page()) == 0
               ? Component.translatable("skillbar.xiuxian.status.need_learn")
               : Component.translatable("skillbar.xiuxian.status.ready");
         }
      }
   }

   public static String name(CombatSkills.Skill skill) {
      if (skill == null) {
         return "";
      } else {
         ManualDefinition manual = ManualDefinition.find(skill.family());
         if (manual != null) {
            return SpellManuals.name(manual, skill.page());
         } else {
            SwordArt art = SwordArt.find(skill.art());
            return art == null ? "" : art.name();
         }
      }
   }

   public static int manaCost(CombatSkills.Skill skill) {
      if (skill == null) {
         return 0;
      } else if (skill.legacy()) {
         SwordArt art = SwordArt.find(skill.art());
         return art == null ? 0 : art.cost();
      } else if (skill.page() >= 2) {
         FoundationSkills.Definition definition = FoundationSkills.find(skill.family(), skill.page());
         return definition == null ? 0 : definition.mana();
      } else if (skill.sword()) {
         ManualDefinition manual = ManualDefinition.find(skill.family());
         SwordArt art = manual == null ? null : SwordArt.find(SwordPages.art(manual, skill.page()));
         return art == null ? 0 : art.cost();
      } else {
         return skill.page() == 0 ? 8 : 22;
      }
   }

   public static double cooldownSeconds(CombatSkills.Skill skill) {
      if (skill == null) {
         return 0.0;
      } else if (skill.legacy()) {
         SwordArt art = SwordArt.find(skill.art());
         return art == null ? 0.0 : (double)art.cooldown() / 20.0;
      } else if (skill.page() >= 2) {
         FoundationSkills.Definition definition = FoundationSkills.find(skill.family(), skill.page());
         return definition == null ? 0.0 : (double)definition.cooldown() / 20.0;
      } else if (skill.sword()) {
         ManualDefinition manual = ManualDefinition.find(skill.family());
         SwordArt art = manual == null ? null : SwordArt.find(SwordPages.art(manual, skill.page()));
         return art == null ? 0.0 : (double)art.cooldown() / 20.0;
      } else {
         return skill.page() == 0 ? 1.25 : 5.0;
      }
   }

   public static ItemStack icon(CombatSkills.Skill skill) {
      if (skill == null) {
         return ItemStack.EMPTY;
      } else if (skill.legacy()) {
         RegistryObject<Item> art = SwordItems.BOOKS.get(skill.art());
         return art == null ? ItemStack.EMPTY : new ItemStack(art.get());
      } else {
         ManualDefinition manual = ManualDefinition.find(skill.family());
         RegistryObject<Item> item = manual == null ? null : FoundationItems.MANUALS.get(manual.id());
         return item == null ? ItemStack.EMPTY : new ItemStack(item.get());
      }
   }

   private ClientSkillState() {
   }
}
