package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class SpiritKitchenScreen extends AbstractContainerScreen<SpiritKitchenMenu> {
   public SpiritKitchenScreen(SpiritKitchenMenu menu, Inventory inventory, Component title) {
      super(menu, inventory, title);
      this.imageHeight = 186;
      this.inventoryLabelY = 93;
   }

   @Override
   protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
      graphics.fill(this.leftPos - 2, this.topPos - 2, this.leftPos + 178, this.topPos + 188, -11127256);
      graphics.fill(this.leftPos, this.topPos, this.leftPos + 176, this.topPos + 186, -2901101);
      graphics.fill(this.leftPos + 4, this.topPos + 4, this.leftPos + 172, this.topPos + 92, -1386835);

      for (Slot slot : this.menu.slots) {
         graphics.fill(this.leftPos + slot.x - 1, this.topPos + slot.y - 1, this.leftPos + slot.x + 17, this.topPos + slot.y + 17, -11058897);
         graphics.fill(this.leftPos + slot.x, this.topPos + slot.y, this.leftPos + slot.x + 16, this.topPos + slot.y + 16, -5597060);
      }

      graphics.fill(this.leftPos + 63, this.topPos + 61, this.leftPos + 129, this.topPos + 68, -9284029);
      graphics.fill(this.leftPos + 63, this.topPos + 61, this.leftPos + 63 + 66 * this.menu.data.get(0) / 800, this.topPos + 68, -1468346);
      int burn = this.menu.data.get(2) > 0 ? 18 * this.menu.data.get(1) / this.menu.data.get(2) : 0;
      graphics.fill(this.leftPos + 42, this.topPos + 63 + 18 - burn, this.leftPos + 47, this.topPos + 81, this.menu.data.get(3) == 1 ? -8986656 : -1206977);
   }

   @Override
   protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
      graphics.drawString(this.font, this.title, 8, 6, -11455455, false);
      graphics.drawString(this.font, Component.translatable("screen.xiuxian.kitchen_inputs"), 8, 19, -11455455, false);
      graphics.drawString(this.font, Component.translatable("screen.xiuxian.kitchen_fuel"), 7, 82, -11455455, false);
   }

   @Override
   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.renderBackground(graphics);
      super.render(graphics, mouseX, mouseY, partialTick);
      this.renderTooltip(graphics, mouseX, mouseY);
   }
}
