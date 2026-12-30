package dev.xiuxian;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class ForgingMenu extends AbstractContainerMenu {
   final Container container;
   final ContainerData data;

   public ForgingMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
      this(id, inventory, containerAt(inventory, buffer), clientData(buffer), 0);
   }

   private static ContainerData clientData(FriendlyByteBuf buffer) {
      SimpleContainerData data = new SimpleContainerData(3);
      data.set(2, buffer.readVarInt());
      return data;
   }

   private static Container containerAt(Inventory inventory, FriendlyByteBuf buffer) {
      BlockEntity var3 = inventory.player.level().getBlockEntity(buffer.readBlockPos());
      if (var3 instanceof ForgingTableEntity) {
         return (ForgingTableEntity)var3;
      } else {
         throw new IllegalStateException("Forging table is missing");
      }
   }

   public ForgingMenu(int id, Inventory inventory, Container container, ContainerData data, int skillLevel) {
      super(ForgingContent.MENU.get(), id);
      this.container = container;
      this.data = data;
      if (data.getCount() > 2 && skillLevel > 0) {
         data.set(2, skillLevel);
      }

      checkContainerSize(container, 4);
      this.addDataSlots(data);
      this.addSlot(new Slot(container, 0, 17, 34) {
         @Override
         public boolean mayPlace(ItemStack stack) {
            return !ForgingMenu.this.busy() && (ForgingRules.isEquipmentBlank(stack) || ForgedItemData.isInfused(stack));
         }

         @Override
         public boolean mayPickup(Player player) {
            return !ForgingMenu.this.busy();
         }
      });
      this.addSlot(new Slot(container, 1, 53, 34) {
         @Override
         public boolean mayPlace(ItemStack stack) {
            return !ForgingMenu.this.busy() && stack.is(CultivationResources.STONE.get());
         }

         @Override
         public boolean mayPickup(Player player) {
            return !ForgingMenu.this.busy();
         }
      });
      this.addSlot(new Slot(container, 2, 89, 34) {
         @Override
         public boolean mayPlace(ItemStack stack) {
            return !ForgingMenu.this.busy() && !ForgingRules.materialId(stack).isEmpty();
         }

         @Override
         public boolean mayPickup(Player player) {
            return !ForgingMenu.this.busy();
         }
      });
      this.addSlot(new Slot(container, 3, 143, 34) {
         @Override
         public boolean mayPlace(ItemStack stack) {
            return false;
         }
      });

      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 128 + row * 18));
         }
      }

      for (int col = 0; col < 9; col++) {
         this.addSlot(new Slot(inventory, col, 8 + col * 18, 186));
      }
   }

   private boolean busy() {
      if (this.progress() > 0) {
         return true;
      } else {
         if (this.container instanceof ForgingTableEntity table && table.busy()) {
            return true;
         }

         return false;
      }
   }

   public int progress() {
      return this.data.get(0);
   }

   public int totalTicks() {
      return Math.max(1, this.data.get(1));
   }

   public int skillLevel() {
      return this.data.getCount() > 2 ? this.data.get(2) : 1;
   }

   public ForgingRules.Preview preview() {
      if (this.busy()) {
         return new ForgingRules.Preview("busy", 0, List.of(), "", null);
      } else if (!this.container.getItem(3).isEmpty()) {
         return new ForgingRules.Preview("output", 0, List.of(), "", null);
      } else {
         ForgingRules.Preview preview = ForgingRules.preview(this.container.getItem(0), this.container.getItem(2));
         if (preview.valid() && !this.container.getItem(1).is(CultivationResources.STONE.get())) {
            return new ForgingRules.Preview("stone", 0, preview.existing(), "", preview.slot());
         } else {
            return preview.valid() && this.skillLevel() < ForgingSkill.requiredLevel(preview.tier())
               ? new ForgingRules.Preview("skill", preview.tier(), preview.existing(), "", preview.slot())
               : preview;
         }
      }
   }

   @Override
   public boolean clickMenuButton(Player player, int id) {
      return id == 0 && this.container instanceof ForgingTableEntity table && table.start(player);
   }

   @Override
   public boolean stillValid(Player player) {
      return this.container.stillValid(player);
   }

   @Override
   public ItemStack quickMoveStack(Player player, int index) {
      Slot slot = this.slots.get(index);
      if (!slot.hasItem()) {
         return ItemStack.EMPTY;
      } else {
         ItemStack stack = slot.getItem();
         ItemStack copy = stack.copy();
         if (index < 4) {
            if (!this.moveItemStackTo(stack, 4, 40, true)) {
               return ItemStack.EMPTY;
            }
         } else {
            boolean moved = false;

            for (int input = 0; input < 3; input++) {
               if (this.slots.get(input).mayPlace(stack) && this.moveItemStackTo(stack, input, input + 1, false)) {
                  moved = true;
                  break;
               }
            }

            if (!moved) {
               return ItemStack.EMPTY;
            }
         }

         if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
         } else {
            slot.setChanged();
         }

         slot.onTake(player, stack);
         return copy;
      }
   }
}
