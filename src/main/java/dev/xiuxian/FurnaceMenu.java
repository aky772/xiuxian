package dev.xiuxian;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

public class FurnaceMenu extends AbstractContainerMenu {
   private final Container furnace;
   private final ContainerData data;

   public FurnaceMenu(int id, Inventory inv, FriendlyByteBuf buf) {
      this(id, inv, containerAt(inv, buf), new SimpleContainerData(1));
   }

   private static Container containerAt(Inventory inv, FriendlyByteBuf buf) {
      BlockEntity var3 = inv.player.level().getBlockEntity(buf.readBlockPos());
      if (var3 instanceof FurnaceEntity) {
         return (FurnaceEntity)var3;
      } else {
         throw new IllegalStateException("Herbal furnace is missing");
      }
   }

   public FurnaceMenu(int id, Inventory inv, Container furnace, ContainerData data) {
      super(Xiuxian.FURNACE_MENU.get(), id);
      this.furnace = furnace;
      this.data = data;
      checkContainerSize(furnace, 4);
      this.addSlot(new Slot(furnace, 0, 44, 35) {
         @Override
         public boolean mayPlace(ItemStack s) {
            return s.getItem() instanceof QiHerbItem;
         }
      });
      this.addSlot(new Slot(furnace, 1, 80, 35) {
         @Override
         public boolean mayPlace(ItemStack s) {
            return FurnaceEntity.isReagent(s);
         }
      });
      this.addSlot(new Slot(furnace, 2, 134, 35) {
         @Override
         public boolean mayPlace(ItemStack s) {
            return false;
         }
      });
      this.addSlot(new Slot(furnace, 3, 44, 58) {
         @Override
         public boolean mayPlace(ItemStack s) {
            return s.getItem() instanceof QiHerbItem || s.is(Items.WHEAT);
         }
      });

      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
         }
      }

      for (int col = 0; col < 9; col++) {
         this.addSlot(new Slot(inv, col, 8 + col * 18, 142));
      }

      this.addDataSlots(data);
   }

   public int progress() {
      return this.data.get(0);
   }

   @Override
   public boolean stillValid(Player player) {
      return this.furnace.stillValid(player);
   }

   @Override
   public ItemStack quickMoveStack(Player player, int index) {
      Slot slot = this.slots.get(index);
      if (!slot.hasItem()) {
         return ItemStack.EMPTY;
      } else {
         ItemStack stack = slot.getItem();
         ItemStack original = stack.copy();
         if (index < 4) {
            if (!this.moveItemStackTo(stack, 4, 40, true)) {
               return ItemStack.EMPTY;
            }
         } else if (stack.getItem() instanceof QiHerbItem) {
            if (!this.moveItemStackTo(stack, 0, 1, false) && !this.moveItemStackTo(stack, 3, 4, false)) {
               return ItemStack.EMPTY;
            }
         } else if (FurnaceEntity.isReagent(stack)) {
            if (!this.moveItemStackTo(stack, 1, 2, false)) {
               return ItemStack.EMPTY;
            }
         } else if (stack.is(Items.WHEAT)) {
            if (!this.moveItemStackTo(stack, 3, 4, false)) {
               return ItemStack.EMPTY;
            }
         } else if (index < 31) {
            if (!this.moveItemStackTo(stack, 31, 40, false)) {
               return ItemStack.EMPTY;
            }
         } else if (!this.moveItemStackTo(stack, 4, 31, false)) {
            return ItemStack.EMPTY;
         }

         if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
         } else {
            slot.setChanged();
         }

         slot.onTake(player, stack);
         return original;
      }
   }
}
