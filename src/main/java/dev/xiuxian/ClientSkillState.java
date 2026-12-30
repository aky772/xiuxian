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
      return CombatSkills.ALL.stream().filter(ClientSkillState::usable).toList();
   }
   public static boolean usable(CombatSkills.Skill s){
      return s!=null && TrainingBar.client.contains(s.id());
   }
   public static Component status(CombatSkills.Skill s){
      if(!usable(s))return Component.literal("未激活");
      int progress=TrainingBar.client.getInt(s.id());
      return Component.literal((progress>=80?"已习得":"练习中")+" · "+progress+"%");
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
      if(TrainingBar.basic(skill)&&skill.sword())return skill.family().equals("piercing_sword")?18:skill.page()==0?5:10;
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
      if(TrainingBar.basic(skill)&&skill.sword())return skill.family().equals("piercing_sword")?6:skill.page()==0?1.5:3;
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
