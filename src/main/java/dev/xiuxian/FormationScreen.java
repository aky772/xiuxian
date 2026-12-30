package dev.xiuxian;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class FormationScreen extends AbstractContainerScreen<FormationMenu> {
   private Button toggle;

   public FormationScreen(FormationMenu menu, Inventory inventory, Component title) {
      super(menu, inventory, title);
      this.imageWidth = 186;
      this.imageHeight = 248;
      this.inventoryLabelY = 155;
   }

   @Override
   protected void init() {
      super.init();
      this.toggle = this.addRenderableWidget(
         Button.builder(Component.translatable("formation.xiuxian.enable"), b -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0))
            .bounds(this.leftPos + 43, this.topPos + 140, 100, 20)
            .build()
      );
   }

   @Override
   protected void containerTick() {
      super.containerTick();
      this.toggle.active = (this.menu.data.get(0) & 512) == 0 || this.minecraft.player.hasPermissions(2);
      this.toggle.setMessage(Component.translatable((this.menu.data.get(0) & 256) != 0 ? "formation.xiuxian.disable" : "formation.xiuxian.enable"));
   }

   @Override
   protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
      g.fill(this.leftPos - 2, this.topPos - 2, this.leftPos + 188, this.topPos + 250, -12362143);
      g.fill(this.leftPos, this.topPos, this.leftPos + 186, this.topPos + 248, -3812925);

      for (Slot slot : this.menu.slots) {
         int x = this.leftPos + slot.x;
         int y = this.topPos + slot.y;
         g.fill(x - 1, y - 1, x + 17, y + 17, -12824760);
         g.fill(x, y, x + 16, y + 16, -7430767);
      }
   }

   private void line(GuiGraphics g, Component text, int y) {
      float scale = Math.min(1.0F, 170.0F / (float)Math.max(1, this.font.width(text)));
      g.pose().pushPose();
      g.pose().translate(8.0F, (float)y, 0.0F);
      g.pose().scale(scale, scale, 1.0F);
      g.drawString(this.font, text, 0, 0, -13613762, false);
      g.pose().popPose();
   }

   @Override
   protected void renderLabels(GuiGraphics g, int x, int y) {
      g.drawString(this.font, this.title, 8, 8, -13613762, false);
      g.drawString(this.font, Component.translatable("formation.xiuxian.token_slot"), 19, 23, -13613762, false);
      g.drawString(this.font, Component.translatable("formation.xiuxian.fuel_slot"), 124, 23, -13613762, false);
      FormationKind kind = FormationKind.from(this.menu.container.getItem(0));
      this.line(g, (Component)(kind == null ? Component.translatable("formation.xiuxian.no_token") : Formations.TOKENS.get(kind).get().getDescription()), 58);
      int status = this.menu.data.get(0) & 0xFF;
      FormationEntity.Status[] values = FormationEntity.Status.values();
      String key = status < values.length ? values[status].name().toLowerCase(Locale.ROOT) : "off";
      this.line(g, Component.translatable("formation.xiuxian.status." + key), 73);
      this.line(g, Component.translatable("formation.xiuxian.scale." + this.menu.data.get(1)), 88);
      g.drawString(
         this.font,
         (this.menu.data.get(0) & 512) != 0
            ? Component.translatable("sect.xiuxian.infinite_energy")
            : Component.translatable(
               "formation.xiuxian.energy", String.format(Locale.ROOT, "%.2f", (double)this.menu.data.get(2) + (double)this.menu.data.get(3) / 100.0)
            ),
         8,
         103,
         -13613762,
         false
      );
      g.drawString(
         this.font,
         Component.translatable("formation.xiuxian.upkeep", String.format(Locale.ROOT, "%.3f", (double)this.menu.data.get(4) / 1000.0)),
         8,
         119,
         -13613762,
         false
      );
   }

   @Override
   public void render(GuiGraphics g, int x, int y, float partial) {
      this.renderBackground(g);
      super.render(g, x, y, partial);
      this.renderTooltip(g, x, y);
   }
}
