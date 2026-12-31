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

public class AlchemyMenu extends AbstractContainerMenu {
   final Container container;
   final ContainerData data;

   public AlchemyMenu(int id, Inventory inv, FriendlyByteBuf buf) {
      this(id, inv, (AlchemyEntity)inv.player.level().getBlockEntity(buf.readBlockPos()), new SimpleContainerData(3));
   }

   public AlchemyMenu(int id, Inventory inv, Container c, ContainerData d) {
      super(Alchemy.MENU.get(), id);
      this.container = c;
      this.data = d;
      int[][] coords = new int[][]{{8, 26}, {44, 52}, {80, 52}, {116, 52}, {8, 78}, {152, 78}, {80, 26}, {116, 26}};

      for (int i = 0; i < 8; i++) {
         final int slot = i;
         this.addSlot(new Slot(c, i, coords[i][0], coords[i][1]) {
            @Override
            public boolean mayPlace(ItemStack s) {
               return switch (slot) {
                  case 0 -> s.is(FoundationContent.FORMULA.get()) || Alchemy.formulas().stream().anyMatch(f -> s.is(Alchemy.item(f.id() + "_formula")));
                  case 1 -> s.is(FoundationContent.FRUIT.get()) || s.getItem() instanceof QiHerbItem;
                  case 2 -> s.is(FoundationContent.MARROW.get()) || s.getItem() instanceof QiHerbItem || s.is(Items.WHEAT);
                  case 3 -> s.is(CultivationResources.STONE_2.get()) || s.is(CultivationResources.STONE.get());
                  case 4 -> s.is(Items.COAL) || s.is(Items.CHARCOAL);
                  default -> false;
                  case 6, 7 -> s.getItem() instanceof QiHerbItem || RealmPills.secondary(s);
               };
            }
         });
      }

      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 124 + row * 18));
         }
      }

      for (int col = 0; col < 9; col++) {
         this.addSlot(new Slot(inv, col, 8 + col * 18, 182));
      }

      this.addDataSlots(d);
   }

   @Override
   public boolean clickMenuButton(Player p, int id) {
      return this.stillValid(p) && id == 0 && this.container instanceof AlchemyEntity e && e.start(p);
   }

   @Override
   public boolean stillValid(Player p) {
      return this.container.stillValid(p);
   }

   @Override
   public ItemStack quickMoveStack(Player p, int index) {
      Slot slot = this.slots.get(index);
      if (!slot.hasItem()) {
         return ItemStack.EMPTY;
      } else {
         ItemStack s = slot.getItem();
         ItemStack copy = s.copy();
         if (index < 8) {
            if (!this.moveItemStackTo(s, 8, 44, true)) {
               return ItemStack.EMPTY;
            }
         } else {
            boolean moved = false;

            for (int i = 0; i < 8; i++) {
               if (this.slots.get(i).mayPlace(s) && this.moveItemStackTo(s, i, i + 1, false)) {
                  moved = true;
                  break;
               }
            }

            if (!moved) {
               return ItemStack.EMPTY;
            }
         }

         if (s.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
         } else {
            slot.setChanged();
         }

         slot.onTake(p, s);
         return copy;
      }
   }
}
