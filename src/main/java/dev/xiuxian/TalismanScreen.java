package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class TalismanScreen extends AbstractContainerScreen<TalismanMenu> {
   private boolean stone;

   public TalismanScreen(TalismanMenu menu, Inventory inv, Component title) {
      super(menu, inv, title);
      this.imageWidth = 186;
      this.imageHeight = 246;
      this.inventoryLabelY = 153;
   }

   @Override
   protected void init() {
      super.init();
      this.addRenderableWidget(Button.builder(Component.translatable("talisman.xiuxian.mode." + (this.stone ? "stone" : "mana")), b -> {
         this.stone = !this.stone;
         b.setMessage(Component.translatable("talisman.xiuxian.mode." + (this.stone ? "stone" : "mana")));
         this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, this.stone ? 2 : 1);
      }).bounds(this.leftPos + 42, this.topPos + 77, 126, 20).build());
      this.addRenderableWidget(
         Button.builder(Component.translatable("talisman.xiuxian.draw"), b -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0))
            .bounds(this.leftPos + 42, this.topPos + 128, 126, 20)
            .build()
      );
   }

   @Override
   protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
      g.fill(this.leftPos - 2, this.topPos - 2, this.leftPos + 188, this.topPos + 248, -11979482);
      g.fill(this.leftPos, this.topPos, this.leftPos + 186, this.topPos + 246, -2768230);

      for (Slot slot : this.menu.slots) {
         int x = this.leftPos + slot.x;
         int y = this.topPos + slot.y;
         g.fill(x - 1, y - 1, x + 17, y + 17, -11845582);
         g.fill(x, y, x + 16, y + 16, -6450564);
      }

      TalismanKind recipe = TalismanKind.recipe(this.menu.container.getItem(3));
      if (recipe != null && this.menu.container.getItem(5).isEmpty()) {
         ItemStack preview = recipe.output(this.menu.container.getItem(2).is(Talismans.SPIRIT_CINNABAR.get()));
         g.renderFakeItem(preview, this.leftPos + 150, this.topPos + 60);
         g.fill(this.leftPos + 150, this.topPos + 60, this.leftPos + 166, this.topPos + 76, 1356186266);
      }
   }

   @Override
   protected void renderLabels(GuiGraphics g, int x, int y) {
      g.drawString(this.font, this.title, 8, 8, -11979482, false);

      for (int i = 0; i < 5; i++) {
         g.drawString(this.font, Component.translatable("talisman.xiuxian.slot." + i), i == 4 ? 9 : 9 + i * 32, i == 4 ? 67 : 29, -11979482, false);
      }

      TalismanKind recipe = TalismanKind.recipe(this.menu.container.getItem(3));
      if (recipe != null) {
         g.drawString(this.font, recipe.output(this.menu.container.getItem(2).is(Talismans.SPIRIT_CINNABAR.get())).getHoverName(), 8, 19, -11979482, false);
         g.drawString(
            this.font,
            Component.translatable("talisman.xiuxian.cost", recipe.energy, this.menu.data.get(2) == 0 ? 0 : recipe.chance(this.menu.data.get(2))),
            8,
            101,
            -11979482,
            false
         );
      }

      g.drawString(this.font, Component.translatable("talisman.xiuxian.energy", this.menu.data.get(1), this.menu.data.get(0)), 8, 115, -11979482, false);
   }

   @Override
   public void render(GuiGraphics g, int x, int y, float partial) {
      this.renderBackground(g);
      super.render(g, x, y, partial);
      this.renderTooltip(g, x, y);
   }
}
