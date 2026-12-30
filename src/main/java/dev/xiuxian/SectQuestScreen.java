package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.util.FormattedCharSequence;

public final class SectQuestScreen extends Screen {
   private CompoundTag data;
   private int left;
   private int top;
   private int w;
   private int h;

   public SectQuestScreen(CompoundTag data) {
      super(Component.translatable("sect.xiuxian.quest.title"));
      this.data = data;
   }

   static void show(CompoundTag data) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.screen instanceof SectQuestScreen screen && screen.data.getInt("Npc") == data.getInt("Npc")) {
         screen.data = data;
         screen.rebuildWidgets();
         return;
      }

      mc.setScreen(new SectQuestScreen(data));
   }

   @Override
   protected void init() {
      this.w = Math.min(390, this.width - 12);
      this.h = Math.min(278, this.height - 12);
      this.left = (this.width - this.w) / 2;
      this.top = (this.height - this.h) / 2;
      ListTag rows = this.data.getList("Rows", 10);

      for (int i = 0; i < rows.size() && i < 4; i++) {
         CompoundTag row = rows.getCompound(i);
         int y = 43 + i * 51;
         String state = row.getString("State");
         if (state.equals("available") || state.equals("ready")) {
            String verb = state.equals("available") ? "accept" : "claim";
            Button button = Button.builder(
                  Component.translatable("sect.xiuxian.quest." + verb),
                  clicked -> Cultivation.CHANNEL.sendToServer(new SectNetwork.Action(this.data.getInt("Npc"), "quest:" + verb + ":" + row.getString("Id")))
               )
               .bounds(this.left + this.w - 91, this.top + y + 18, 78, 20)
               .build();
            this.addRenderableWidget(button);
         }
      }

      this.addRenderableWidget(
         Button.builder(
               Component.translatable("sect.xiuxian.back"),
               clicked -> Cultivation.CHANNEL.sendToServer(new SectNetwork.Action(this.data.getInt("Npc"), "quest:back"))
            )
            .bounds(this.left + 12, this.top + this.h - 28, this.w - 24, 20)
            .build()
      );
   }

   private Component component(String value, String fallback) {
      try {
         Component parsed = Serializer.fromJson(value);
         return (Component)(parsed == null ? Component.literal(fallback) : parsed);
      } catch (RuntimeException var4) {
         return Component.literal(fallback);
      }
   }

   private void text(GuiGraphics g, Component value, int x, int y, int max, int color) {
      for (FormattedCharSequence line : this.font.split(value, max)) {
         g.drawString(this.font, line, this.left + x, this.top + y, color, false);
         y += 10;
      }
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
      this.renderBackground(g);
      g.fill(this.left - 2, this.top - 2, this.left + this.w + 2, this.top + this.h + 2, -5928101);
      g.fill(this.left, this.top, this.left + this.w, this.top + this.h, -14402762);
      g.drawString(this.font, Component.translatable("sect.xiuxian.quest.title"), this.left + 12, this.top + 10, -1645877, false);
      g.drawString(
         this.font,
         Component.translatable("sect.xiuxian.quest.limit", this.data.getInt("Claimed"), this.data.getInt("Limit"), this.data.getString("Name")),
         this.left + 12,
         this.top + 24,
         -7037526,
         false
      );
      ListTag rows = this.data.getList("Rows", 10);

      for (int i = 0; i < rows.size() && i < 4; i++) {
         CompoundTag row = rows.getCompound(i);
         int y = 43 + i * 51;
         g.fill(this.left + 8, this.top + y - 3, this.left + this.w - 8, this.top + y + 47, -13158006);
         this.text(g, this.component(row.getString("Title"), row.getString("Id")), 14, y, this.w - 110, -1645877);
         this.text(g, this.component(row.getString("Desc"), ""), 14, y + 12, this.w - 110, -7037526);
         String type = row.getString("Type");
         int have = row.getInt("Have");
         int required = row.getInt("Required");
         Component progress = Component.translatable("sect.xiuxian.quest." + type, this.component(row.getString("Target"), ""), have, required);
         this.text(g, progress, 14, y + 23, this.w - 110, -10263709);
         Component reward = Component.translatable("sect.xiuxian.quest.reward", row.getInt("Contribution"), row.getInt("Relation"));
         this.text(g, reward, 14, y + 34, this.w - 110, -10263709);
         String state = row.getString("State");
         if (state.equals("claimed")) {
            g.drawString(this.font, Component.translatable("sect.xiuxian.quest.claimed"), this.left + this.w - 88, this.top + y + 24, -7037526, false);
         } else if (state.equals("accepted")) {
            g.drawString(this.font, Component.translatable("sect.xiuxian.quest.in_progress"), this.left + this.w - 88, this.top + y + 24, -7037526, false);
         }
      }

      super.render(g, mouseX, mouseY, partial);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
