package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FurnaceEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
   public static final int BREW_TICKS = 200;
   private final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
   private int progress;
   final ContainerData data = new ContainerData() {
      @Override
      public int get(int index) {
         return FurnaceEntity.this.progress;
      }

      @Override
      public void set(int index, int value) {
         FurnaceEntity.this.progress = value;
      }

      @Override
      public int getCount() {
         return 1;
      }
   };

   public FurnaceEntity(BlockPos pos, BlockState state) {
      super(Xiuxian.FURNACE_ENTITY.get(), pos, state);
   }

   public static boolean isWater(ItemStack stack) {
      return stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER;
   }

   public static boolean isReagent(ItemStack stack) {
      return isWater(stack);
   }

   public static void tick(Level level, BlockPos pos, BlockState state, FurnaceEntity furnace) {
      ItemStack output = brewResult(furnace.items.get(0), furnace.items.get(1), furnace.items.get(3));
      if (output.isEmpty()) {
         if (furnace.progress != 0) {
            furnace.progress = 0;
            furnace.setChanged();
         }
      } else if (furnace.items.get(2).isEmpty()) {
         if (++furnace.progress >= 200) {
            furnace.items.get(0).shrink(1);
            furnace.items.get(1).shrink(1);
            if (!furnace.items.get(3).isEmpty()) {
               furnace.items.get(3).shrink(1);
            }

            furnace.items.set(2, output);
            furnace.progress = 0;
         }

         furnace.setChanged();
      }
   }

   public static ItemStack brewResult(ItemStack main, ItemStack water, ItemStack aux) {
      if (!(main.getItem() instanceof QiHerbItem herb) || !isWater(water)) {
         return ItemStack.EMPTY;
      }

      if (aux.isEmpty()) {
         return new ItemStack(Xiuxian.ELIXIRS.get(herb.kind()).get());
      } else {
         String id = null;
         if (herb.kind() == HerbKind.WOOD && aux.is(Items.WHEAT)) {
            id = "healing_liquid";
         }

         if (herb.kind() == HerbKind.FROST && aux.is(Xiuxian.HERB_ITEMS.get(HerbKind.MARSH).get())) {
            id = "cleansing_liquid";
         }

         if (herb.kind() == HerbKind.QI && aux.is(Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get())) {
            id = "warming_liquid";
         }

         return id == null ? ItemStack.EMPTY : new ItemStack(Alchemy.item(id));
      }
   }

   @Override
   protected void saveAdditional(CompoundTag tag) {
      super.saveAdditional(tag);
      ContainerHelper.saveAllItems(tag, this.items);
      tag.putInt("Progress", this.progress);
   }

   @Override
   public void load(CompoundTag tag) {
      super.load(tag);
      ContainerHelper.loadAllItems(tag, this.items);
      this.progress = Math.max(0, Math.min(199, tag.getInt("Progress")));
   }

   @Override
   public Component getDisplayName() {
      return Component.translatable("block.xiuxian.herbal_furnace");
   }

   @Override
   public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
      return new FurnaceMenu(id, inv, this, this.data);
   }

   @Override
   public int getContainerSize() {
      return 4;
   }

   @Override
   public boolean isEmpty() {
      return this.items.stream().allMatch(ItemStack::isEmpty);
   }

   @Override
   public ItemStack getItem(int slot) {
      return this.items.get(slot);
   }

   @Override
   public ItemStack removeItem(int slot, int count) {
      ItemStack result = ContainerHelper.removeItem(this.items, slot, count);
      if (!result.isEmpty()) {
         this.setChanged();
      }

      return result;
   }

   @Override
   public ItemStack removeItemNoUpdate(int slot) {
      return ContainerHelper.takeItem(this.items, slot);
   }

   @Override
   public void setItem(int slot, ItemStack stack) {
      this.items.set(slot, stack);
      stack.setCount(Math.min(stack.getCount(), this.getMaxStackSize()));
      this.setChanged();
   }

   @Override
   public boolean stillValid(Player player) {
      return this.level != null
         && SectAccess.canUse(player, this.level, this.worldPosition)
         && this.level.getBlockEntity(this.worldPosition) == this
         && player.distanceToSqr((double)this.worldPosition.getX() + 0.5, (double)this.worldPosition.getY() + 0.5, (double)this.worldPosition.getZ() + 0.5)
            <= 64.0;
   }

   @Override
   public boolean canPlaceItem(int slot, ItemStack stack) {
      return slot == 0
         ? stack.getItem() instanceof QiHerbItem
         : (slot == 1 ? isReagent(stack) : slot == 3 && (stack.getItem() instanceof QiHerbItem || stack.is(Items.WHEAT)));
   }

   @Override
   public void clearContent() {
      this.items.clear();
      this.setChanged();
   }

   @Override
   public int[] getSlotsForFace(Direction face) {
      return SectAccess.owned(this.level, this.worldPosition) ? new int[0] : new int[]{0, 1, 2, 3};
   }

   @Override
   public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) {
      return !SectAccess.owned(this.level, this.worldPosition) && this.canPlaceItem(slot, stack);
   }

   @Override
   public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
      return !SectAccess.owned(this.level, this.worldPosition);
   }
}
