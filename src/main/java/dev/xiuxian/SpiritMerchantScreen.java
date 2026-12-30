package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class SpiritMerchantScreen extends Screen {
   private CompoundTag data;
   private int left;
   private int top;
   private int w;
   private int h;
   private int page;

   public SpiritMerchantScreen(CompoundTag data) {
      super(Component.translatable("merchant.xiuxian.title"));
      this.data = data;
   }

   static void show(CompoundTag data) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.screen instanceof SpiritMerchantScreen screen && screen.data.getInt("Npc") == data.getInt("Npc")) {
         screen.data = data;
         screen.rebuildWidgets();
         return;
      }

      mc.setScreen(new SpiritMerchantScreen(data));
   }

   private int perPage() {
      return Math.max(2, (this.h - 78) / 31);
   }

   @Override
   protected void init() {
      this.w = Math.min(360, this.width - 12);
      this.h = Math.min(266, this.height - 12);
      this.left = (this.width - this.w) / 2;
      this.top = (this.height - this.h) / 2;
      ListTag rows = this.data.getList("Rows", 10);
      int per = this.perPage();
      int pages = Math.max(1, (rows.size() + per - 1) / per);
      this.page = Math.max(0, Math.min(this.page, pages - 1));

      for (int i = 0; i < per && this.page * per + i < rows.size(); i++) {
         CompoundTag row = rows.getCompound(this.page * per + i);
         this.addRenderableWidget(
            Button.builder(
                  Component.translatable("merchant.xiuxian.buy", row.getInt("Price")),
                  clicked -> Cultivation.CHANNEL.sendToServer(new SectNetwork.Action(this.data.getInt("Npc"), "merchant:buy:" + row.getInt("Index")))
               )
               .bounds(this.left + this.w - 112, this.top + 46 + i * 31, 100, 20)
               .build()
         );
      }

      this.addRenderableWidget(Button.builder(Component.literal("<"), clicked -> {
         this.page--;
         this.rebuildWidgets();
      }).bounds(this.left + 12, this.top + this.h - 28, 34, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal(">"), clicked -> {
         this.page++;
         this.rebuildWidgets();
      }).bounds(this.left + 50, this.top + this.h - 28, 34, 20).build());
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.done"), clicked -> this.onClose()).bounds(this.left + this.w - 98, this.top + this.h - 28, 86, 20).build()
      );
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
      this.renderBackground(g);
      g.fill(this.left - 2, this.top - 2, this.left + this.w + 2, this.top + this.h + 2, -5928101);
      g.fill(this.left, this.top, this.left + this.w, this.top + this.h, -14402762);
      g.drawString(this.font, Component.translatable("merchant.xiuxian.title"), this.left + 12, this.top + 10, -1645877, false);
      g.drawString(this.font, Component.translatable("merchant.xiuxian.subtitle", this.data.getString("Name")), this.left + 12, this.top + 24, -7037526, false);
      ListTag rows = this.data.getList("Rows", 10);
      int per = this.perPage();

      for (int i = 0; i < per && this.page * per + i < rows.size(); i++) {
         CompoundTag row = rows.getCompound(this.page * per + i);
         int y = 46 + i * 31;
         ItemStack stack = ItemStack.of(row.getCompound("Item"));
         g.fill(this.left + 8, this.top + y - 3, this.left + this.w - 8, this.top + y + 27, -13158006);
         g.renderItem(stack, this.left + 12, this.top + y);
         g.renderItemDecorations(this.font, stack, this.left + 12, this.top + y);
         g.drawString(this.font, stack.getHoverName(), this.left + 34, this.top + y, -1645877, false);
         g.drawString(this.font, Component.translatable("merchant.xiuxian.price", row.getInt("Price")), this.left + 34, this.top + y + 12, -1184898, false);
      }

      g.drawString(
         this.font,
         Component.translatable("sect.xiuxian.page", this.page + 1, Math.max(1, (rows.size() + per - 1) / per)),
         this.left + 94,
         this.top + this.h - 23,
         -7037526,
         false
      );
      super.render(g, mouseX, mouseY, partial);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
