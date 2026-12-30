package dev.xiuxian;

import java.util.Iterator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class ForgingScreen extends AbstractContainerScreen<ForgingMenu> {
   private Button startButton;

   public ForgingScreen(ForgingMenu menu, Inventory inventory, Component title) {
      super(menu, inventory, title);
      this.imageHeight = 210;
      this.inventoryLabelY = 117;
   }

   @Override
   protected void init() {
      super.init();
      this.startButton = this.addRenderableWidget(
         Button.builder(
               Component.translatable("screen.xiuxian.forging_start"), button -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0)
            )
            .bounds(this.leftPos + 48, this.topPos + 96, 80, 20)
            .build()
      );
   }

   @Override
   protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
      graphics.fill(this.leftPos - 2, this.topPos - 2, this.leftPos + 178, this.topPos + this.imageHeight + 2, -11978708);
      graphics.fill(this.leftPos, this.topPos, this.leftPos + 176, this.topPos + this.imageHeight, -4611715);
      graphics.fill(this.leftPos + 4, this.topPos + 4, this.leftPos + 172, this.topPos + 122, -2834019);

      for (Slot slot : this.menu.slots) {
         graphics.fill(this.leftPos + slot.x - 1, this.topPos + slot.y - 1, this.leftPos + slot.x + 17, this.topPos + slot.y + 17, -12174800);
         graphics.fill(this.leftPos + slot.x, this.topPos + slot.y, this.leftPos + slot.x + 16, this.topPos + slot.y + 16, -6715539);
      }

      graphics.fill(this.leftPos + 8, this.topPos + 86, this.leftPos + 98, this.topPos + 91, -10991558);
      int filled = 90 * this.menu.progress() / this.menu.totalTicks();
      graphics.fill(this.leftPos + 8, this.topPos + 86, this.leftPos + 8 + filled, this.topPos + 91, -10245734);
      this.startButton.active = this.menu.preview().valid();
   }

   @Override
   protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
      graphics.drawString(this.font, this.title, 8, 6, -13293281, false);
      graphics.drawString(this.font, Component.translatable("screen.xiuxian.forging_skill", this.menu.skillLevel()), 105, 6, -11838921, false);
      graphics.drawCenteredString(this.font, Component.translatable("screen.xiuxian.forging_input_equipment"), 25, 21, -11978197);
      graphics.drawCenteredString(this.font, Component.translatable("screen.xiuxian.forging_input_stone"), 61, 21, -11978197);
      graphics.drawCenteredString(this.font, Component.translatable("screen.xiuxian.forging_input_material"), 97, 21, -11978197);
      graphics.drawCenteredString(this.font, Component.translatable("screen.xiuxian.forging_output"), 151, 21, -11978197);
      ForgingRules.Preview preview = this.menu.preview();
      Component summary = preview.valid()
         ? Component.translatable("screen.xiuxian.forging_preview_tier", ForgingRules.qualityName(preview.tier()))
         : Component.translatable(
            "screen.xiuxian.forging_preview_invalid",
            Component.translatable("forging.xiuxian.error." + preview.error(), ForgingSkill.requiredLevel(preview.tier()))
         );
      graphics.drawString(this.font, summary, 8, 51, preview.valid() ? -13475250 : -7454926, false);
      if (preview.valid()) {
         String material = ForgingRules.materialId(this.menu.container.getItem(2));
         Component effect = Component.translatable(ForgingRules.effectKey(material, preview.slot()));
         Iterator existing = this.font.split(effect, 160).iterator();
         if (existing.hasNext()) {
            FormattedCharSequence line = (FormattedCharSequence)existing.next();
            graphics.drawString(this.font, line, 8, 62, -12174030, false);
         }

         if (!preview.existing().isEmpty()) {
            String existingx = String.join("、", preview.existing().stream().map(id -> ForgedItemData.materialName(id).getString()).toList());
            graphics.drawString(this.font, Component.translatable("screen.xiuxian.forging_existing", existingx), 8, 73, -9875659, false);
         }
      }

      if (this.menu.progress() > 0) {
         graphics.drawString(
            this.font,
            Component.translatable("screen.xiuxian.forging_progress", this.menu.progress() / 20, this.menu.totalTicks() / 20),
            101,
            83,
            -14194854,
            false
         );
      }
   }

   @Override
   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.renderBackground(graphics);
      super.render(graphics, mouseX, mouseY, partialTick);
      this.renderTooltip(graphics, mouseX, mouseY);
   }
}
