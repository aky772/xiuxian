package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public class SpellManualScreen extends Screen {
   private final SpellManuals.Open state;
   private int page;
   private int left;
   private int top;

   public SpellManualScreen(SpellManuals.Open state, int page) {
      super(Component.literal(ManualDefinition.find(state.id()).name()));
      this.state = state;
      this.page = Math.min(page, this.manual().skillPageCount());
   }

   private ManualDefinition manual() {
      return ManualDefinition.find(this.state.id());
   }

   public static void open(SpellManuals.Open state) {
      if (ManualDefinition.find(state.id()) != null) {
         int var10000;
         label14: {
            if (Minecraft.getInstance().screen instanceof SpellManualScreen old && old.state.id().equals(state.id())) {
               var10000 = old.page;
               break label14;
            }

            var10000 = 0;
         }

         int page = var10000;
         Minecraft.getInstance().setScreen(new SpellManualScreen(state, page));
      }
   }

   private boolean meets(ManualSkillPages.Page p) {
      return p.foundation()
         ? this.state.founded() && this.state.foundationLayer() >= p.layer()
         : this.state.layer() >= p.layer() && this.manual().coverage() >= p.layer();
   }

   @Override
   protected void init() {
      this.clearWidgets();
      this.left = this.width / 2 - 150;
      this.top = this.height / 2 - 120;
      boolean learned = this.page == 0 ? this.state.active() : (this.state.learned() & 1 << this.page - 1) != 0;
      Button button = Button.builder(
            Component.translatable(
               learned
                  ? (this.page == 0 ? "spell.xiuxian.active" : "spell.xiuxian.learned")
                  : (this.page == 0 ? "spell.xiuxian.activate" : "spell.xiuxian.study")
            ),
            b -> {
               b.active = false;
               Cultivation.CHANNEL.sendToServer(new SpellManuals.BookAction(this.state.id(), this.state.hand(), this.page));
            }
         )
         .bounds(this.left + 80, this.top + 205, 140, 20)
         .build();
      button.active = !learned
         && this.state.compatible()
         && (this.page == 0 || this.state.active() && this.meets(ManualSkillPages.find(this.manual(), this.page - 1)));
      this.addRenderableWidget(button);
      this.addRenderableWidget(Button.builder(Component.literal("‹"), b -> {
         this.page = Math.max(0, this.page - 1);
         this.init();
      }).bounds(this.left + 20, this.top + 205, 35, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("›"), b -> {
         this.page = Math.min(this.manual().skillPageCount(), this.page + 1);
         this.init();
      }).bounds(this.left + 245, this.top + 205, 35, 20).build());
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private void text(GuiGraphics g, Component value, int y) {
      for (FormattedCharSequence line : this.font.split(value, 260)) {
         g.drawString(this.font, line, this.left + 20, this.top + y, -11451346, false);
         y += 12;
      }
   }

   @Override
   public void render(GuiGraphics g, int x, int y, float partial) {
      this.renderBackground(g);
      g.fill(this.left - 2, this.top - 2, this.left + 302, this.top + 242, -8617887);
      g.fill(this.left, this.top, this.left + 300, this.top + 240, -1910346);
      g.renderItem(new ItemStack(FoundationItems.MANUALS.get(this.state.id()).get()), this.left + 20, this.top + 17);
      g.drawCenteredString(this.font, this.title, this.width / 2, this.top + 21, -11451346);
      ManualDefinition m = this.manual();
      if (this.page == 0) {
         this.text(g, Component.translatable(m.foundation() ? "foundation_manual.xiuxian.practice_page" : "spell.xiuxian.practice_page", m.coverage()), 52);
         this.text(g, Component.translatable("spell.xiuxian.reset_notice"), 105);
         this.text(g, Component.translatable("spell.xiuxian.keep_book"), 157);
      } else {
         ManualSkillPages.Page p = ManualSkillPages.find(m, this.page - 1);
         g.drawCenteredString(this.font, Component.literal(p.name()), this.width / 2, this.top + 53, -11451346);
         this.text(
            g,
            Component.translatable(
               p.foundation()
                  ? "foundation_manual.xiuxian.page_requirement"
                  : (m.coverage() < p.layer() ? "manual.xiuxian.missing_page" : "spell.xiuxian.page_requirement"),
               p.layer()
            ),
            78
         );
         if (p.foundation()) {
            FoundationSkills.Definition def = FoundationSkills.find(m.family(), p.index());
            this.text(g, Component.translatable(def.textKey() + ".description"), 100);
            g.drawString(
               this.font,
               Component.translatable("foundation_skill.xiuxian.cost", def.mana(), (double)def.cooldown() / 20.0),
               this.left + 20,
               this.top + 130,
               -9873605,
               false
            );
         } else {
            this.text(
               g,
               Component.translatable(
                  m.sword()
                     ? "sword_art.xiuxian." + SwordPages.art(m, p.index())
                     : "spell.xiuxian.effect_" + SpellManuals.element(m, p.index()) + "_" + p.index()
               ),
               104
            );
         }

         this.text(
            g,
            Component.translatable(
               m.sword() ? "combat.xiuxian.page_sword" : "combat.xiuxian.page_spell",
               CombatSkillKeys.keyFor(m, p.index()),
               CombatSkillKeys.legacyKey(m.family(), "recall")
            ),
            145
         );
      }

      MutableComponent footer = Component.translatable(
         this.state.compatible()
            ? "spell.xiuxian.book_rank"
            : (
               m.foundation() && !this.state.founded()
                  ? "foundation_manual.xiuxian.need_foundation"
                  : (this.state.layer() == 0 ? "message.xiuxian.need_initiation" : "message.xiuxian.manual_root_mismatch")
            ),
         this.state.rank()
      );
      g.drawCenteredString(this.font, footer, this.width / 2, this.top + 184, -9939148);
      super.render(g, x, y, partial);
   }
}
