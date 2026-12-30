package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

public final class SkillBarHud {
   private static final int SLOT = 18;
   private static final int GAP = 2;

   public static void render(GuiGraphics g, int screenWidth, int screenHeight) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && !mc.options.hideGui && mc.screen == null && !mc.player.isSpectator()) {
         String family = CombatSkillKeys.activeFamily();
         if (family != null) {
            String[] layout = CombatSkillKeys.loadout().layout(family);
            boolean any = false;

            for (String id : layout) {
               if (!id.isEmpty()) {
                  any = true;
                  break;
               }
            }

            if (any) {
               int total = 178;
               int startX = (screenWidth - total) / 2;
               int startY = screenHeight - 64;

               for (int i = 0; i < 9; i++) {
                  int x = startX + i * 20;
                  String idx = layout[i];
                  boolean filled = !idx.isEmpty();
                  g.fill(x - 1, startY - 1, x + 18 + 1, startY + 18 + 1, filled ? 0xe2b99c68 : 0x9049756b);
                  g.fill(x, startY, x + 18, startY + 18, 0xc4102827);
                  if (filled) {
                     CombatSkills.Skill skill = CombatSkills.byId(idx);
                     if (skill != null) {
                        ItemStack icon = ClientSkillState.icon(skill);
                        if (!icon.isEmpty()) {
                           g.renderItem(icon, x + 1, startY + 1);
                        }

                        if (!ClientSkillState.usable(skill)) {
                           g.fill(x + 1, startY + 1, x + 18 - 1, startY + 18 - 1, -1717555152);
                        }

                        String key = CombatSkillKeys.slotKeyShort(i);
                        if (!key.equals("-")) {
                           g.fill(x + 1, startY + 18 - 8, x + 18 - 1, startY + 18 - 1, 0xcd0b191b);
                           g.drawCenteredString(mc.font, key, x + 9, startY + 18 - 8, 0xfff1d39b);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private SkillBarHud() {
   }
}
