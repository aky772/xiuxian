package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class SectRecycleScreen extends Screen {
   private static final int PAGE_SIZE = 5;
   private CompoundTag data;
   private int left;
   private int top;
   private int w;
   private int h;
   private int page;

   public SectRecycleScreen(CompoundTag data) {
      super(Component.translatable("sect.xiuxian.recycle"));
      this.data = data;
   }

   static void show(CompoundTag data) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.screen instanceof SectRecycleScreen screen && screen.data.getInt("Npc") == data.getInt("Npc")) {
         screen.data = data;
         screen.rebuildWidgets();
         return;
      }

      mc.setScreen(new SectRecycleScreen(data));
   }

   private void act(String action) {
      Cultivation.CHANNEL.sendToServer(new SectNetwork.Action(this.data.getInt("Npc"), action));
   }

   @Override
   protected void init() {
      this.w = Math.min(390, this.width - 12);
      this.h = Math.min(278, this.height - 12);
      this.left = (this.width - this.w) / 2;
      this.top = (this.height - this.h) / 2;
      ListTag rows = this.data.getList("Rows", 10);
      int pages = Math.max(1, (rows.size() + 5 - 1) / 5);
      this.page = Math.max(0, Math.min(this.page, pages - 1));

      for (int i = 0; i < 5 && this.page * 5 + i < rows.size(); i++) {
         CompoundTag row = rows.getCompound(this.page * 5 + i);
         Button button = Button.builder(Component.translatable("sect.xiuxian.recycle.button"), clicked -> this.act("recycle:" + row.getString("Id")))
            .bounds(this.left + this.w - 94, this.top + 50 + i * 40, 82, 20)
            .build();
         button.active = row.getInt("Remaining") > 0 && row.getInt("Have") > 0;
         this.addRenderableWidget(button);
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
         Button.builder(Component.translatable("sect.xiuxian.back"), clicked -> this.act("recycle_back"))
            .bounds(this.left + this.w - 98, this.top + this.h - 28, 86, 20)
            .build()
      );
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
      this.renderBackground(g);
      g.fill(this.left - 2, this.top - 2, this.left + this.w + 2, this.top + this.h + 2, -5928101);
      g.fill(this.left, this.top, this.left + this.w, this.top + this.h, -14402762);
      g.drawString(this.font, Component.translatable("sect.xiuxian.recycle.title"), this.left + 12, this.top + 10, -1645877, false);
      g.drawString(
         this.font,
         Component.translatable("sect.xiuxian.recycle.subtitle", this.data.getInt("Contribution"), this.data.getInt("Quota")),
         this.left + 12,
         this.top + 24,
         -7037526,
         false
      );
      ListTag rows = this.data.getList("Rows", 10);

      for (int i = 0; i < 5 && this.page * 5 + i < rows.size(); i++) {
         CompoundTag row = rows.getCompound(this.page * 5 + i);
         int y = 50 + i * 40;
         ItemStack stack = ItemStack.of(row.getCompound("Item"));
         g.fill(this.left + 8, this.top + y - 5, this.left + this.w - 8, this.top + y + 34, -13158006);
         g.renderItem(stack, this.left + 14, this.top + y + 1);
         g.renderItemDecorations(this.font, stack, this.left + 14, this.top + y + 1);
         g.drawString(this.font, stack.getHoverName(), this.left + 36, this.top + y, -1645877, false);
         g.drawString(this.font, Component.translatable("sect.xiuxian.recycle.have", row.getInt("Have")), this.left + 36, this.top + y + 11, -7037526, false);
         g.drawString(this.font, Component.translatable("sect.xiuxian.recycle.value", row.getInt("Value")), this.left + 36, this.top + y + 22, -1184898, false);
         g.drawString(
            this.font,
            Component.translatable("sect.xiuxian.recycle.remaining", row.getInt("Remaining")),
            this.left + this.w - 124,
            this.top + y + 28,
            -7037526,
            false
         );
      }

      g.drawString(
         this.font,
         Component.translatable("sect.xiuxian.page", this.page + 1, Math.max(1, (rows.size() + 5 - 1) / 5)),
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
