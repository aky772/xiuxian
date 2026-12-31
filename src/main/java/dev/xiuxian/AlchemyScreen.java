package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;

public class AlchemyScreen extends AbstractContainerScreen<AlchemyMenu> {
   public AlchemyScreen(AlchemyMenu m, Inventory i, Component t) {
      super(m, i, t);
      this.imageHeight = 206;
      this.inventoryLabelY = 112;
   }

   @Override
   protected void init() {
      super.init();
      this.addRenderableWidget(
         JadeButton.of(
               Component.translatable("screen.xiuxian.start_alchemy"), b -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0)
            )
            .bounds(this.leftPos + 45, this.topPos + 94, 90, 20)
            .build()
      );
   }

   @Override
   protected void renderBg(GuiGraphics g, float partial, int x, int y) {
      g.fill(this.leftPos - 1, this.topPos - 1, this.leftPos + 177, this.topPos + 207, -4621239);
      g.fill(this.leftPos, this.topPos, this.leftPos + 176, this.topPos + 206, -1979216);

      for (Slot s : this.menu.slots) {
         g.fill(this.leftPos + s.x - 1, this.topPos + s.y - 1, this.leftPos + s.x + 17, this.topPos + s.y + 17, -8824511);
         g.fill(this.leftPos + s.x, this.topPos + s.y, this.leftPos + s.x + 16, this.topPos + s.y + 16, -4873334);
      }

      g.fill(
         this.leftPos + 40, this.topPos + 82, this.leftPos + 40 + 100 * this.menu.data.get(0) / Math.max(1, this.menu.data.get(2)), this.topPos + 87, -4361923
      );
   }

   @Override
   protected void renderLabels(GuiGraphics g, int x, int y) {
      g.drawString(this.font, this.title, 8, 6, -11257047, false);
      if (this.menu.container.getItem(0).is(FoundationContent.FORMULA.get())) {
         g.drawString(this.font, Component.translatable("foundation.xiuxian.recipe_hint"), 8, 113, -11257047, false);
      }

      var special=RealmPills.recipe(this.menu.container);
      if(special!=null)g.drawString(font,special.title+" ×1 · 主药"+special.main+" "+special.a.block.get().getName().getString()+"/"+special.b.block.get().getName().getString()+"各"+special.count,6,114,0x274435,false);
      Alchemy.Formula f = Alchemy.formulas()
         .stream()
         .filter(v -> this.menu.container.getItem(0).is(Alchemy.item(v.id() + "_formula")))
         .findFirst()
         .orElse(null);
      if (f != null) {
         boolean main = f.id().equals("qi_gathering")
            ? this.menu.container.getItem(1).getItem() instanceof BlockItem && this.menu.container.getItem(1).getItem() instanceof QiHerbItem
            : this.menu.container.getItem(1).is(f.main());
         boolean ready = main
            && this.menu.container.getItem(1).getCount() >= f.mainCount()
            && this.menu.container.getItem(2).is(f.auxiliary())
            && this.menu.container.getItem(2).getCount() >= f.auxiliaryCount()
            && this.menu.container.getItem(3).getCount() >= f.stones();
         g.drawString(
            this.font,
            Component.translatable("screen.xiuxian.alchemy_needs", f.mainCount(), f.auxiliaryCount(), f.stones()),
            8,
            113,
            ready ? -13475525 : -5884619,
            false
         );
      }
   }

   @Override
   public void render(GuiGraphics g, int x, int y, float p) {
      this.renderBackground(g);
      super.render(g, x, y, p);
      this.renderTooltip(g, x, y);
   }
}
