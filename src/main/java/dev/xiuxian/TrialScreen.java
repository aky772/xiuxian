package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class TrialScreen extends Screen {
   private final CompoundTag data;
   private int x;
   private int y;

   public static void open(CompoundTag data) {
      Minecraft.getInstance().setScreen(new TrialScreen(data));
   }

   public TrialScreen(CompoundTag data) {
      super(Component.translatable("trial.xiuxian.title"));
      this.data = data;
   }

   private void action(String id) {
      Cultivation.CHANNEL.sendToServer(new SwordTrials.Action(id));
      this.onClose();
   }

   @Override
   protected void init() {
      this.x = (this.width - 280) / 2;
      this.y = (this.height - 190) / 2;
      Button b = Button.builder(
            Component.translatable(this.data.getBoolean("Running") ? "trial.xiuxian.next" : "trial.xiuxian.enter"),
            v -> this.action(this.data.getBoolean("Running") ? "next" : "enter")
         )
         .bounds(this.x + 15, this.y + 130, 250, 20)
         .build();
      b.active = this.data.getBoolean("Running")
         ? !this.data.getBoolean("Fighting") && this.data.getInt("Passed") < this.data.getInt("Limit")
         : this.data.getBoolean("Allowed");
      this.addRenderableWidget(b);
      this.addRenderableWidget(Button.builder(Component.translatable(this.data.getBoolean("Running") ? "trial.xiuxian.exit" : "gui.cancel"), v -> {
         if (this.data.getBoolean("Running")) {
            this.action("exit");
         } else {
            this.onClose();
         }
      }).bounds(this.x + 15, this.y + 158, 250, 20).build());
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void render(GuiGraphics g, int mx, int my, float partial) {
      this.renderBackground(g);
      g.fill(this.x - 1, this.y - 1, this.x + 281, this.y + 191, -7159865);
      g.fill(this.x, this.y, this.x + 280, this.y + 190, -15459546);
      g.drawCenteredString(this.font, this.title, this.x + 140, this.y + 13, -2559507);
      int line = this.y + 40;

      for (FormattedCharSequence text : this.font
         .split(Component.translatable("trial.xiuxian.description", this.data.getString("Manual"), this.data.getInt("Practice")), 250)) {
         g.drawString(this.font, text, this.x + 15, line, -2826273, false);
         line += 12;
      }

      g.drawString(
         this.font,
         Component.translatable(
            this.data.getBoolean("Running") ? "trial.xiuxian.status" : (this.data.getBoolean("Allowed") ? "trial.xiuxian.ready" : "trial.xiuxian.requirement"),
            this.data.getInt("Passed")
         ),
         this.x + 15,
         this.y + 104,
         -1916019,
         false
      );
      super.render(g, mx, my, partial);
   }
}
