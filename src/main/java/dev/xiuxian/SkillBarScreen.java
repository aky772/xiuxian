package dev.xiuxian;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class SkillBarScreen extends JadeScreen {
   private static final int WIDTH = 380;
   private static final int HEIGHT = 348;
   private static final int SLOT_Y = 47;
   private static final int SLOT_STEP = 37;
   private static final int LIST_Y = 134;
   private static final int ROW_STEP = 22;
   private static final int FOOTER_Y = 318;
   private float scale = 1.0F;
   private int left;
   private int top;
   private int selected;
   private int version;
   @Override public void tick(){
      super.tick();
      int next=TrainingBar.client.hashCode();
      if(version!=next){version=next;populate();}
   }

   public SkillBarScreen() {
      super(Component.translatable("screen.xiuxian.skill_bar"));
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private String family() {
      ManualDefinition manual = ClientSkillState.activeManual();
      return manual == null ? null : manual.family();
   }

   @Override
   protected void init() {
      super.init();
      populate();
   }

   private void populate() {
      this.clearWidgets();
      this.scale = Math.min(1.0F, Math.min(((float)this.width - 12.0F) / 380.0F, ((float)this.height - 12.0F) / 348.0F));
      this.left = (int)(((float)this.width - 380.0F * this.scale) / 2.0F);
      this.top = (int)(((float)this.height - 348.0F * this.scale) / 2.0F);
      String family = this.family();
      List<CombatSkills.Skill> known = ClientSkillState.knownSkills();
      int columns = known.size() <= 4 ? 1 : known.size()>16?3:2;
      int gap = 8;
      int columnWidth = (340 - (columns - 1) * gap) / columns;

      for (int i = 0; i < known.size() && i < 24; i++) {
         CombatSkills.Skill skill = known.get(i);
         int row = i / columns;
         int column = i % columns;
         int x = 20 + column * (columnWidth + gap);
         int y = 134 + row * 22;
         int assigned = family == null ? -1 : CombatSkillKeys.slotFor(family,skill.id());
         String label = ClientSkillState.name(skill)+" "+TrainingBar.client.getInt(skill.id())+"%";
         if (assigned >= 0) {
            label = label + "  [" + Component.translatable("skillbar.xiuxian.assigned", assigned + 1).getString() + "]";
         }

         action(Component.literal(label),left+(int)(x*scale),top+(int)(y*scale),
            (int)(columnWidth*scale),(int)(18*scale),()->{
               if(ClientSkillState.usable(skill)) {
                  CombatSkillKeys.send(1,this.selected,skill.id());
                  populate();
               }
            });
      }
      action(Component.translatable("skillbar.xiuxian.reset"),left+(int)(20*scale),top+(int)(318*scale),
          (int)(165*scale),(int)(20*scale),()->{
             String current=family();
             if(current!=null) {
                CombatSkillKeys.send(2,0,"");
                populate();
             }
          }).active=family!=null;
      action(Component.translatable("gui.back"),left+(int)(195*scale),top+(int)(318*scale),
          (int)(165*scale),(int)(20*scale),this::onClose);
   }

   @Override
   void drawPanel(GuiGraphics g) {
      if(ui.opacity()<.02f) return;
      ManualDefinition manual = ClientSkillState.activeManual();
      String family = manual == null ? null : manual.family();
      g.pose().pushPose();
      g.pose().translate((float)this.left, (float)this.top, 0.0F);
      g.pose().scale(this.scale, this.scale, 1.0F);
      ui.frame(0,0,380,348);
      g.drawCenteredString(this.font, this.title, 190, 8, ui.ink(JadeUi.JADE));
      if (manual == null && ClientSkillState.knownSkills().isEmpty()) {
         g.drawCenteredString(this.font, Component.translatable("skillbar.xiuxian.no_manual"), 190, 160, ui.ink(JadeUi.GOLD));
      } else {
         g.drawString(this.font, Component.translatable("skillbar.xiuxian.active_manual", manual==null?"—":manual.name()), 20, 22, ui.ink(JadeUi.IVORY), false);
         g.drawString(this.font, Component.translatable("skillbar.xiuxian.instruction"), 20, 34, ui.ink(JadeUi.MUTED), false);
         String[] layout = CombatSkillKeys.layout();

         for (int i = 0; i < CombatSkillKeys.count(); i++) {
            int x = 190-CombatSkillKeys.count()*37/2 + i*37;
            boolean active = i == this.selected;
            g.fill(x - 1, 46, x + 35, 90, active ? ui.ink(JadeUi.GOLD) : ui.ink(0x47675f));
            g.fill(x, 47, x + 34, 89, ui.ink(0x102122));
            g.drawString(this.font, String.valueOf(i + 1), x + 3, 49, active ? ui.ink(JadeUi.GOLD) : ui.ink(JadeUi.MUTED), false);
            String key = CombatSkillKeys.slotKeyShort(i);
            g.drawCenteredString(this.font, key, x + 17, 77, active ? ui.ink(JadeUi.GOLD) : ui.ink(JadeUi.JADE));
            String id = layout[i];
            if (!id.isEmpty()) {
               CombatSkills.Skill skill = CombatSkills.byId(id);
               if (skill != null) {
                  ItemStack icon = ClientSkillState.icon(skill);
                  if (!icon.isEmpty() && ui.opacity()>.50f) {
                     g.renderItem(icon, x + 9, 56);
                  }

                  if (!ClientSkillState.usable(skill)) {
                     g.fill(x + 9, 56, x + 25, 72, (int)(ui.opacity()*150)<<24|0x102121);
                  }
               }
            }
         }

         String id = layout[this.selected];
         int infoY = 95;
         if (id.isEmpty()) {
            g.drawString(this.font, Component.translatable("skillbar.xiuxian.empty_slot", this.selected + 1), 20, infoY, ui.ink(JadeUi.GOLD), false);
         } else {
            CombatSkills.Skill skill = CombatSkills.byId(id);
            if (skill != null) {
               boolean usable = ClientSkillState.usable(skill);
               g.drawString(
                  this.font, Component.translatable("skillbar.xiuxian.slot_info", this.selected + 1, ClientSkillState.name(skill)), 20, infoY, ui.ink(JadeUi.IVORY), false
               );
               String detail = ClientSkillState.status(skill).getString()
                  + " · "
                  + Component.translatable(
                        "skillbar.xiuxian.skill_info",
                        ClientSkillState.manaCost(skill),
                        String.format(Locale.ROOT, "%.2f", ClientSkillState.cooldownSeconds(skill))
                     )
                     .getString();
               g.drawString(this.font, detail, 20, infoY + 11, usable ? ui.ink(JadeUi.JADE) : ui.ink(JadeUi.GOLD), false);
            }
         }

         g.drawString(this.font, Component.translatable("skillbar.xiuxian.known_header", this.selected + 1), 20, 119, ui.ink(JadeUi.JADE), false);
         if (ClientSkillState.knownSkills().isEmpty()) {
            g.drawString(this.font, Component.translatable("skillbar.xiuxian.no_skills"), 20, 138, ui.ink(JadeUi.MUTED), false);
         }
      }

      g.pose().popPose();

   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (acceptsInput() && this.scale > 0.0F) {
         int x = (int)((mouseX - (double)this.left) / (double)this.scale);
         int y = (int)((mouseY - (double)this.top) / (double)this.scale);
         if (y >= 47 && y <= 89) {
            for (int i = 0; i < CombatSkillKeys.count(); i++) {
               int sx = 190-CombatSkillKeys.count()*37/2 + i*37;
               if (x >= sx && x <= sx + 34) {
                  this.selected = i;
                  String family = this.family();
                  if (button == 1) {
                     CombatSkillKeys.send(1,i,"");
                     populate();
                  }

                  return true;
               }
            }
         }
      }

      return super.mouseClicked(mouseX, mouseY, button);
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) {
         leave(new ClientSetup.StatusScreen());
      }
   }
}
