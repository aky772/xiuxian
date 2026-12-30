package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class XuanYueScreen extends Screen {
   private final CompoundTag state;
   private int left;
   private int top;

   private String key(String name) {
      return DungeonKind.byId(this.state.getString("Dungeon")).key(name);
   }

   private XuanYueScreen(CompoundTag tag) {
      super(Component.translatable(DungeonKind.byId(tag.getString("Dungeon")).key("title")));
      this.state = tag;
   }

   static void show(CompoundTag tag) {
      if (tag.getBoolean("Entered")) {
         Minecraft.getInstance().setScreen(null);
      } else {
         Minecraft.getInstance().setScreen(new XuanYueScreen(tag));
      }
   }

   @Override
   protected void init() {
      this.left = (this.width - 300) / 2;
      this.top = (this.height - 220) / 2;
      Button expedition = Button.builder(
            Component.translatable(this.state.getBoolean("Preparing") ? "xuanyue.xiuxian.preparing" : "xuanyue.xiuxian.expedition"), b -> {
               b.active = false;
               Cultivation.CHANNEL.sendToServer(new XuanYueContent.Action(2));
            }
         )
         .bounds(this.left + 15, this.top + 177, 120, 20)
         .build();
      expedition.active = this.state.getBoolean("Eligible") && !this.state.getBoolean("Preparing");
      this.addRenderableWidget(expedition);
      Button legacy = Button.builder(Component.translatable("xuanyue.xiuxian.legacy"), b -> {
         b.active = false;
         Cultivation.CHANNEL.sendToServer(new XuanYueContent.Action(0));
      }).bounds(this.left + 140, this.top + 177, 70, 20).build();
      legacy.active = this.state.getBoolean("Eligible") && !this.state.getBoolean("Preparing");
      this.addRenderableWidget(legacy);
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.cancel"), b -> this.onClose()).bounds(this.left + 215, this.top + 177, 70, 20).build()
      );
   }

   @Override
   public void onClose() {
      Cultivation.CHANNEL.sendToServer(new XuanYueContent.Action(1));
      super.onClose();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private int text(GuiGraphics g, Component value, int y, int color) {
      for (FormattedCharSequence line : this.font.split(value, 258)) {
         g.drawString(this.font, line, this.left + 21, this.top + y, color, false);
         y += 12;
      }

      return y + 7;
   }

   @Override
   public void render(GuiGraphics g, int x, int y, float partial) {
      this.renderBackground(g);
      g.fill(this.left - 2, this.top - 2, this.left + 302, this.top + 222, -5335452);
      g.fill(this.left, this.top, this.left + 300, this.top + 220, -15194838);
      g.drawCenteredString(this.font, this.title, this.width / 2, this.top + 16, -1517653);
      int row = 42;
      row = this.text(g, Component.translatable(this.key("route")), row, -1974831);
      row = this.text(g, Component.translatable(this.key("party"), this.state.getString("Party")), row, -6762284);
      row = this.text(g, Component.translatable(this.key("rules")), row, -3881028);
      int row2 = this.text(
         g,
         Component.translatable(
            !this.state.getBoolean("Eligible")
               ? this.key("need_foundation")
               : (this.state.getBoolean("Preparing") ? this.key("build_progress") : this.key("progress")),
            this.state.getInt("Progress")
         ),
         row,
         -2178934
      );
      int next = this.state.getInt("Next");
      this.text(
         g,
         Component.translatable(
            next > 0 ? "xuanyue.xiuxian.expedition_info" : "xuanyue.xiuxian.expedition_max",
            this.state.getInt("Points"),
            Component.translatable("foundation_expedition.xiuxian.rank." + this.state.getInt("Rank")),
            next,
            this.state.getInt("DailyClears")
         ),
         row2,
         -1184898
      );
      super.render(g, x, y, partial);
   }
}
