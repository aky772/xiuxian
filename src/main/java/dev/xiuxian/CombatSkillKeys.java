package dev.xiuxian;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.fml.loading.FMLPaths;

public final class CombatSkillKeys {
   private static final KeyMapping[] SLOT_KEYS = new KeyMapping[9];
   private static SkillLoadout loadout;

   static void register(RegisterKeyMappingsEvent event) {
      for (KeyMapping key : SLOT_KEYS) {
         event.register(key);
      }
   }

   static synchronized SkillLoadout loadout() {
      if (loadout == null) {
         Path file = FMLPaths.CONFIGDIR.get().resolve("xiuxian-skill-bar.json");
         loadout = new SkillLoadout(file);
      }

      return loadout;
   }

   static String activeFamily() {
      ManualDefinition manual = ClientSkillState.activeManual();
      return manual == null ? null : manual.family();
   }

   static String skillAt(int slot) {
      String family = activeFamily();
      return family == null ? "" : loadout().layout(family)[slot];
   }

   static int slotFor(String family, String skillId) {
      return family != null && skillId != null && !skillId.isEmpty() ? loadout().slotOf(family, skillId) : -1;
   }

   static int slotFor(ManualDefinition manual, int page) {
      CombatSkills.Skill skill = CombatSkills.page(manual, page);
      return skill == null ? -1 : slotFor(manual.family(), skill.id());
   }

   static Component notEquipped() {
      return Component.translatable("skillbar.xiuxian.not_equipped");
   }

   static Component keyFor(ManualDefinition manual, int page) {
      int slot = slotFor(manual, page);
      return slot < 0 ? notEquipped() : slotKey(slot);
   }

   static Component slotKey(int slot) {
      return SLOT_KEYS[slot].getTranslatedKeyMessage();
   }

   static boolean slotBound(int slot) {
      return SLOT_KEYS[slot].getKey().getValue() != InputConstants.UNKNOWN.getValue();
   }

   static String slotKeyShort(int slot) {
      return slotBound(slot) ? SLOT_KEYS[slot].getTranslatedKeyMessage().getString() : "-";
   }

   static Component legacyKey(String art) {
      return legacyKey(activeFamily(), art);
   }

   static Component legacyKey(String family, String art) {
      int slot = slotFor(family, "legacy:" + art);
      return slot < 0 ? notEquipped() : slotKey(slot);
   }

   static void tick() {
      Minecraft mc = Minecraft.getInstance();

      for (int slot = 0; slot < 9; slot++) {
         while (SLOT_KEYS[slot].consumeClick()) {
            if (mc.player != null && mc.screen == null && mc.player.isAlive() && !mc.player.isSpectator()) {
               String id = skillAt(slot);
               if (!id.isEmpty() && CombatSkills.byId(id) != null) {
                  Cultivation.CHANNEL.sendToServer(new CombatSkills.CastSkill(id));
               }
            }
         }
      }
   }

   private CombatSkillKeys() {
   }

   static {
      for (int i = 0; i < 9; i++) {
         SLOT_KEYS[i] = new KeyMapping("key.xiuxian.skill_slot." + (i + 1), Type.KEYSYM, SkillLoadout.DEFAULT_SLOT_KEYS[i], "key.categories.xiuxian.skill_bar");
      }
   }
}
