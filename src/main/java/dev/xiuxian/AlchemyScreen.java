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
      this.addRenderableWidget(JadeButton.of(Component.literal("切换丹方"),b->{
         int current=menu.recipes.get(1);
         for(int step=1;step<=6;step++){int next=(current+step)%6;
            if(next==5||(menu.recipes.get(0)&(1<<next))!=0){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,1+next);break;}
         }
      }).bounds(leftPos+6,topPos+23,68,20).build());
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
         if(!s.isActive())continue;
         g.fill(this.leftPos + s.x - 1, this.topPos + s.y - 1, this.leftPos + s.x + 17, this.topPos + s.y + 17, -8824511);
         g.fill(this.leftPos + s.x, this.topPos + s.y, this.leftPos + s.x + 16, this.topPos + s.y + 16, -4873334);
      }

      g.fill(
         this.leftPos + 40, this.topPos + 84, this.leftPos + 40 + 100 * this.menu.data.get(0) / Math.max(1, this.menu.data.get(2)), this.topPos + 87, -4361923
      );
   }

   @Override
   protected void renderLabels(GuiGraphics g, int x, int y) {
      g.drawString(this.font, this.title, 8, 6, -11257047, false);
      int i=menu.recipes.get(1);
      var f=i<4?Alchemy.formulas().get(i):null;
      var special=RealmPills.recipe(menu.container);
      String label=f!=null?f.result().getDescription().getString():i==4?"筑基丹":special==null?"筑基三丹":special.title;
      g.drawString(font,label,8,69,0x24453c,false);
      g.drawString(font,"15秒 · "+menu.recipes.get(2)+"%",101,6,0x24453c,false);
      String hint;
      if(f!=null)hint=(i==0?"一阶草药":f.main().getDescription().getString())+"×"+f.mainCount()+" "+f.auxiliary().getDescription().getString()+"×"+f.auxiliaryCount()+" 灵石×"+f.stones();
      else if(i==4)hint="凝元果2 二阶灵石2 青木芝4 石髓花4";
      else hint=special==null?"筑基三丹放主药 · 其他丹方右键学习":"主药"+special.main+" "+special.a.block.get().getName().getString()+"、"+special.b.block.get().getName().getString()+"各"+special.count;
      new JadeUi(g,font,1).label(Component.literal(hint),7,114,162,0x274435,false);
      g.drawString(font,"煤 ×1",7,95,0x24453c,false);
   }

   @Override
   public void render(GuiGraphics g, int x, int y, float p) {
      this.renderBackground(g);
      super.render(g, x, y, p);
      this.renderTooltip(g, x, y);
   }
}
