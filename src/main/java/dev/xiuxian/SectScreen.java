package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public final class SectScreen extends Screen {
   private CompoundTag data;
   private int left;
   private int top;
   private int w;
   private int h;
   private int page;

   public SectScreen(CompoundTag data) {
      super(Component.translatable("sect.xiuxian.title"));
      this.data = data;
   }

   static void show(CompoundTag data) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.screen instanceof SectScreen screen && screen.data.getInt("Npc") == data.getInt("Npc")) {
         boolean same = screen.data.getBoolean("Market") == data.getBoolean("Market");
         screen.data = data;
         if (!same) {
            screen.page = 0;
         }

         screen.rebuildWidgets();
         return;
      }

      mc.setScreen(new SectScreen(data));
   }

   private void action(String action) {
      Cultivation.CHANNEL.sendToServer(new SectNetwork.Action(this.data.getInt("Npc"), action));
   }

   private void button(Component text, int x, int y, int width, Runnable run) {
      this.addRenderableWidget(Button.builder(text, b -> run.run()).bounds(this.left + x, this.top + y, width, 20).build());
   }

   @Override
   protected void init() {
      this.w = Math.min(390, this.width - 12);
      this.h = Math.min(282, this.height - 12);
      this.left = (this.width - this.w) / 2;
      this.top = (this.height - this.h) / 2;
      if (this.data.getBoolean("Market")) {
         ListTag rows = this.data.getList("Rows", 10);
         int count = Math.max(2, (this.h - 85) / 32);
         this.page = Math.max(0, Math.min(this.page, Math.max(0, (rows.size() - 1) / count)));

         for (int i = 0; i < count && this.page * count + i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(this.page * count + i);
            int y = 45 + i * 32;
            MutableComponent label = Component.translatable("sect.xiuxian.buy", row.getInt("Price"));
            Button b = Button.builder(label, clicked -> this.action("trade:" + row.getString("Id")))
               .bounds(this.left + this.w - 110, this.top + y, 98, 20)
               .build();
            b.active = row.getInt("Remaining") > 0;
            this.addRenderableWidget(b);
         }

         this.button(Component.literal("<"), 12, this.h - 28, 35, () -> {
            this.page--;
            this.rebuildWidgets();
         });
         this.button(Component.literal(">"), 52, this.h - 28, 35, () -> {
            this.page++;
            this.rebuildWidgets();
         });
         this.button(Component.translatable("sect.xiuxian.back"), this.w - 95, this.h - 28, 83, () -> this.action("back"));
      } else {
         if (this.data.getBoolean("Deacon")) {
            this.button(
               Component.translatable(this.data.getBoolean("Current") ? "sect.xiuxian.leave" : "sect.xiuxian.join", this.data.getInt("Fee")),
               20,
               128,
               this.w - 40,
               () -> this.action(this.data.getBoolean("Current") ? "leave" : "join")
            );
            if (this.data.getBoolean("Current")) {
               boolean trial = this.data.getBoolean("Trial");
               boolean quests = this.data.getBoolean("Quests");
               int count = 1 + (trial ? 1 : 0) + (quests ? 1 : 0);
               int gap = 4;
               int width = (this.w - 40 - gap * (count - 1)) / count;
               int x = 20;
               this.button(Component.translatable("sect.xiuxian.claim", this.data.getInt("Unclaimed")), x, 151, width, () -> this.action("claim"));
               x += width + gap;
               if (quests) {
                  this.button(Component.translatable("sect.xiuxian.quests"), x, 151, width, () -> this.action("quests"));
                  x += width + gap;
               }

               if (trial) {
                  this.button(Component.translatable("sect.xiuxian.trial"), x, 151, width, () -> this.action("trial"));
               }
            }
         }

         boolean trader = this.data.getBoolean("Trader");
         boolean recycler = this.data.getBoolean("Recycler");
         int bottom = this.h - 57;
         int controls = (trader ? 1 : 0) + (recycler ? 1 : 0);
         if (controls > 0) {
            int widthx = controls == 1 ? this.w - 40 : (this.w - 44) / 2;
            int xx = 20;
            if (trader) {
               this.button(Component.translatable("sect.xiuxian.exchange"), xx, bottom, widthx, () -> this.action("market"));
               xx += widthx + 4;
            }

            if (recycler) {
               this.button(Component.translatable("sect.xiuxian.recycle"), xx, bottom, widthx, () -> this.action("recycle"));
            }
         }

         this.button(Component.translatable("gui.done"), 20, this.h - 30, this.w - 40, this::onClose);
      }
   }

   private void text(GuiGraphics g, Component value, int x, int y, int max) {
      for (FormattedCharSequence line : this.font.split(value, max)) {
         g.drawString(this.font, line, this.left + x, this.top + y, -1645877, false);
         y += 11;
      }
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
      this.renderBackground(g);
      g.fill(this.left - 2, this.top - 2, this.left + this.w + 2, this.top + this.h + 2, -5928101);
      g.fill(this.left, this.top, this.left + this.w, this.top + this.h, -14402762);
      this.text(
         g,
         this.data.getInt("Relation") >= 50
            ? Component.translatable("sect.xiuxian.friendly_welcome", this.data.getString("Name"))
            : Component.literal(this.data.getString("Name")),
         12,
         12,
         this.w - 24
      );
      this.text(
         g,
         Component.translatable("sect.xiuxian.location_contribution", this.data.getInt("X"), this.data.getInt("Z"), this.data.getInt("Contribution")),
         12,
         27,
         this.w - 24
      );
      if (this.data.getBoolean("Market")) {
         ListTag rows = this.data.getList("Rows", 10);
         int count = Math.max(2, (this.h - 85) / 32);

         for (int i = 0; i < count && this.page * count + i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(this.page * count + i);
            ItemStack stack = ItemStack.of(row.getCompound("Item"));
            int y = 45 + i * 32;
            g.renderItem(stack, this.left + 12, this.top + y);
            g.renderItemDecorations(this.font, stack, this.left + 12, this.top + y);
            this.text(g, stack.getHoverName(), 34, y, this.w - 150);
            this.text(g, Component.translatable("sect.xiuxian.stock", row.getInt("Remaining")), 34, y + 12, this.w - 150);
         }
      } else {
         this.text(g, Component.translatable("sect.xiuxian.manual", this.data.getString("Manual")), 20, 48, this.w - 40);
         this.text(
            g,
            Component.translatable(this.data.getBoolean("Compatible") ? "sect.xiuxian.compatible" : "sect.xiuxian.incompatible", this.data.getString("Roots")),
            20,
            78,
            this.w - 40
         );
         this.text(
            g,
            Component.translatable(
               "sect.xiuxian.identity",
               this.data.getString("CurrentName").isEmpty()
                  ? Component.translatable("sect.xiuxian.wanderer")
                  : Component.literal(this.data.getString("CurrentName")),
               Component.translatable(
                  "sect.xiuxian.standing." + (this.data.getInt("Relation") >= 50 ? "friendly" : (this.data.getInt("Relation") < 0 ? "suspicious" : "normal"))
               ),
               this.data.getInt("Relation")
            ),
            20,
            108,
            this.w - 40
         );
      }

      super.render(g, mouseX, mouseY, partial);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
