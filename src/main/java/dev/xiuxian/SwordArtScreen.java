package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public class SwordArtScreen extends Screen {
   private final SwordBookNetwork.Open state;
   private final SwordArt art;
   private int left;
   private int top;

   public SwordArtScreen(SwordBookNetwork.Open state) {
      super(Component.literal(SwordArt.find(state.id()).name()));
      this.state = state;
      this.art = SwordArt.find(state.id());
   }

   public static void open(SwordBookNetwork.Open state) {
      if (SwordArt.find(state.id()) != null) {
         Minecraft.getInstance().setScreen(new SwordArtScreen(state));
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   protected void init() {
      this.left = this.width / 2 - 150;
      this.top = this.height / 2 - 120;
      Button button = Button.builder(Component.translatable(this.state.known() ? "screen.xiuxian.art_known" : "screen.xiuxian.learn_art"), b -> {
         b.active = false;
         Cultivation.CHANNEL.sendToServer(new SwordBookNetwork.Learn(this.state.id(), this.state.hand()));
      }).bounds(this.left + 78, this.top + 208, 144, 20).build();
      button.active = !this.state.known() && this.state.initiated();
      this.addRenderableWidget(button);
   }

   private void text(GuiGraphics g, Component value, int x, int y, int color) {
      for (FormattedCharSequence line : this.font.split(value, 260)) {
         g.drawString(this.font, line, x, y, color, false);
         y += 12;
      }
   }

   @Override
   public void render(GuiGraphics g, int x, int y, float partial) {
      this.renderBackground(g);
      g.fill(this.left - 2, this.top - 2, this.left + 302, this.top + 242, -9346228);
      g.fill(this.left, this.top, this.left + 300, this.top + 240, -1648715);
      g.renderItem(new ItemStack(SwordItems.BOOKS.get(this.art.id()).get()), this.left + 20, this.top + 18);
      g.drawCenteredString(this.font, this.title, this.width / 2, this.top + 22, -11977428);
      this.text(g, Component.translatable("sword_art.xiuxian." + this.art.id()), this.left + 20, this.top + 51, -11977428);
      this.text(g, Component.translatable("screen.xiuxian.art_requirements"), this.left + 20, this.top + 98, -9873605);
      this.text(
         g,
         Component.translatable("combat.xiuxian.legacy_controls", CombatSkillKeys.legacyKey(this.art.id()), CombatSkillKeys.legacyKey("recall")),
         this.left + 20,
         this.top + 132,
         -12362920
      );
      g.drawString(
         this.font,
         Component.translatable("screen.xiuxian.art_cost", this.art.cost(), (double)this.art.cooldown() / 20.0),
         this.left + 20,
         this.top + 169,
         -9873605,
         false
      );
      g.drawCenteredString(
         this.font,
         Component.translatable(this.state.initiated() ? "screen.xiuxian.book_retained" : "message.xiuxian.need_initiation"),
         this.width / 2,
         this.top + 190,
         -9873605
      );
      super.render(g, x, y, partial);
   }
}
