package dev.xiuxian;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class FormationMenu extends AbstractContainerMenu {
   final Container container;
   final ContainerData data;
   private final Player viewer;

   public FormationMenu(int id, Inventory inv, FriendlyByteBuf buffer) {
      this(id, inv, clientContainer(buffer), new SimpleContainerData(5));
   }

   private static Container clientContainer(FriendlyByteBuf buffer) {
      buffer.readBlockPos();
      return new SimpleContainer(2);
   }

   public FormationMenu(int id, Inventory inv, Container container, final ContainerData data) {
      super(Formations.MENU.get(), id);
      this.container = container;
      this.data = data;
      this.viewer = inv.player;

      for (int i = 0; i < 2; i++) {
         final int slot = i;
         this.addSlot(new Slot(container, i, 28 + i * 104, 36) {
            @Override
            public boolean mayPlace(ItemStack stack) {
               return ((data.get(0) & 512) == 0 || FormationMenu.this.viewer.hasPermissions(2)) && FormationEntity.accepts(slot, stack);
            }

            @Override
            public boolean mayPickup(Player player) {
               return (data.get(0) & 512) == 0 || player.hasPermissions(2);
            }

            @Override
            public int getMaxStackSize() {
               return slot == 0 ? 1 : 64;
            }
         });
      }

      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inv, col + row * 9 + 9, 12 + col * 18, 166 + row * 18));
         }
      }

      for (int col = 0; col < 9; col++) {
         this.addSlot(new Slot(inv, col, 12 + col * 18, 224));
      }

      this.addDataSlots(data);
      this.updateData();
   }

   private void updateData() {
      if (this.viewer instanceof ServerPlayer && this.container instanceof FormationEntity plate) {
         this.data.set(0, plate.status().ordinal() | (plate.enabled() ? 256 : 0) | (plate.sectOwned() ? 512 : 0));
         this.data.set(1, plate.scale());
         this.data.set(2, (int)plate.energy());
         this.data.set(3, (int)Math.floor(plate.energy() % 1.0 * 100.0));
         this.data.set(4, (int)Math.round(plate.upkeep() * 1000.0));
      }
   }

   @Override
   public void broadcastChanges() {
      this.updateData();
      super.broadcastChanges();
   }

   @Override
   public boolean stillValid(Player player) {
      return this.container.stillValid(player);
   }

   @Override
   public boolean clickMenuButton(Player player, int id) {
      if (id == 0 && player instanceof ServerPlayer && this.container instanceof FormationEntity plate && this.stillValid(player) && plate.canConfigure(player)
         )
       {
         plate.setEnabled(!plate.enabled());
         this.broadcastChanges();
         return true;
      } else {
         return false;
      }
   }

   @Override
   public ItemStack quickMoveStack(Player player, int index) {
      if (this.stillValid(player) && ((this.data.get(0) & 512) == 0 || player.hasPermissions(2))) {
         Slot slot = this.slots.get(index);
         if (!slot.hasItem()) {
            return ItemStack.EMPTY;
         } else {
            ItemStack stack = slot.getItem();
            ItemStack original = stack.copy();
            if (index < 2) {
               if (!this.moveItemStackTo(stack, 2, 38, true)) {
                  return ItemStack.EMPTY;
               }
            } else {
               int target = FormationEntity.accepts(0, stack) ? 0 : (FormationEntity.accepts(1, stack) ? 1 : -1);
               if (target < 0 || !this.moveItemStackTo(stack, target, target + 1, false)) {
                  return ItemStack.EMPTY;
               }
            }

            if (stack.isEmpty()) {
               slot.setByPlayer(ItemStack.EMPTY);
            } else {
               slot.setChanged();
            }

            slot.onTake(player, stack);
            return original;
         }
      } else {
         return ItemStack.EMPTY;
      }
   }
}
