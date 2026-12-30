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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class SpiritKitchenEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
   private static final int COOK_UNITS = 800;
   private static final int[] TOP = new int[]{0};
   private static final int[] SIDE = new int[]{1, 2, 3};
   private static final int[] BOTTOM = new int[]{4, 2};
   private final NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);
   private int progress;
   private int burnRemaining;
   private int burnTotal;
   private int heatMode;
   private String recipeId = "";
   private boolean containerRemainder;
   final ContainerData data = new ContainerData() {
      @Override
      public int get(int index) {
         return switch (index) {
            case 0 -> SpiritKitchenEntity.this.progress;
            case 1 -> SpiritKitchenEntity.this.burnRemaining;
            case 2 -> SpiritKitchenEntity.this.burnTotal;
            default -> SpiritKitchenEntity.this.heatMode;
         };
      }

      @Override
      public void set(int index, int value) {
         switch (index) {
            case 0:
               SpiritKitchenEntity.this.progress = value;
               break;
            case 1:
               SpiritKitchenEntity.this.burnRemaining = value;
               break;
            case 2:
               SpiritKitchenEntity.this.burnTotal = value;
               break;
            case 3:
               SpiritKitchenEntity.this.heatMode = value;
         }
      }

      @Override
      public int getCount() {
         return 4;
      }
   };

   public SpiritKitchenEntity(BlockPos pos, BlockState state) {
      super(SpiritualFarming.ENTITY.get(), pos, state);
   }

   public static boolean fuel(ItemStack stack) {
      return stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(CultivationResources.STONE.get());
   }

   public static void tick(Level level, BlockPos pos, BlockState state, SpiritKitchenEntity stove) {
      SpiritKitchenRecipes.Recipe recipe = SpiritKitchenRecipes.find(stove.items.get(0), stove.items.get(1), stove.items.get(2));
      String next = recipe == null ? "" : recipe.food().id;
      if (!next.equals(stove.recipeId)) {
         stove.recipeId = next;
         stove.progress = 0;
      }

      if (stove.burnRemaining > 0) {
         stove.burnRemaining--;
      }

      boolean ready = recipe != null && stove.canOutput(recipe.output());
      if (ready && stove.burnRemaining == 0 && fuel(stove.items.get(3))) {
         stove.heatMode = stove.items.get(3).is(CultivationResources.STONE.get()) ? 1 : 0;
         stove.burnTotal = stove.heatMode == 1 ? 3200 : 1600;
         stove.burnRemaining = stove.burnTotal;
         stove.items.get(3).shrink(1);
      }

      if (ready && stove.burnRemaining > 0) {
         stove.progress = stove.progress + (stove.heatMode == 1 ? 10 : 4);
         if (stove.progress >= 800) {
            stove.cook(recipe);
            stove.progress = 0;
         }
      }

      boolean lit = stove.burnRemaining > 0;
      if (state.getValue(SpiritKitchenBlock.LIT) != lit) {
         level.setBlock(pos, state.setValue(SpiritKitchenBlock.LIT, Boolean.valueOf(lit)), 3);
      }

      stove.setChanged();
   }

   private boolean canOutput(ItemStack result) {
      ItemStack output = this.items.get(4);
      return output.isEmpty() || ItemStack.isSameItemSameTags(output, result) && output.getCount() + result.getCount() <= output.getMaxStackSize();
   }

   private void cook(SpiritKitchenRecipes.Recipe recipe) {
      boolean honeyBottle = this.items.get(0).is(Items.HONEY_BOTTLE);
      this.items.get(0).shrink(1);
      this.items.get(1).shrink(recipe.plantCount());
      if (recipe.container() != null) {
         this.items.get(2).shrink(1);
      }

      if (honeyBottle) {
         this.items.set(2, new ItemStack(Items.GLASS_BOTTLE));
         this.containerRemainder = true;
      }

      ItemStack output = recipe.output();
      if (this.items.get(4).isEmpty()) {
         this.items.set(4, output);
      } else {
         this.items.get(4).grow(output.getCount());
      }
   }

   @Override
   protected void saveAdditional(CompoundTag tag) {
      super.saveAdditional(tag);
      ContainerHelper.saveAllItems(tag, this.items);
      tag.putInt("Progress", this.progress);
      tag.putInt("BurnRemaining", this.burnRemaining);
      tag.putInt("BurnTotal", this.burnTotal);
      tag.putInt("HeatMode", this.heatMode);
      tag.putString("Recipe", this.recipeId);
      tag.putBoolean("ContainerRemainder", this.containerRemainder);
   }

   @Override
   public void load(CompoundTag tag) {
      super.load(tag);
      ContainerHelper.loadAllItems(tag, this.items);
      this.progress = Math.max(0, Math.min(799, tag.getInt("Progress")));
      this.burnRemaining = Math.max(0, tag.getInt("BurnRemaining"));
      this.burnTotal = Math.max(0, tag.getInt("BurnTotal"));
      this.heatMode = tag.getInt("HeatMode") == 1 ? 1 : 0;
      this.recipeId = tag.getString("Recipe");
      this.containerRemainder = tag.getBoolean("ContainerRemainder");
   }

   @Override
   public Component getDisplayName() {
      return Component.translatable("block.xiuxian.spirit_kitchen");
   }

   @Override
   public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
      return new SpiritKitchenMenu(id, inventory, this, this.data);
   }

   @Override
   public int getContainerSize() {
      return this.items.size();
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
   public ItemStack removeItem(int slot, int amount) {
      ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
      if (slot == 2 && this.items.get(2).isEmpty()) {
         this.containerRemainder = false;
      }

      if (!result.isEmpty()) {
         this.setChanged();
      }

      return result;
   }

   @Override
   public ItemStack removeItemNoUpdate(int slot) {
      ItemStack result = ContainerHelper.takeItem(this.items, slot);
      if (slot == 2) {
         this.containerRemainder = false;
      }

      return result;
   }

   @Override
   public void setItem(int slot, ItemStack stack) {
      this.items.set(slot, stack);
      if (slot == 2) {
         this.containerRemainder = false;
      }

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
   public void clearContent() {
      this.items.clear();
      this.containerRemainder = false;
      this.setChanged();
   }

   @Override
   public boolean canPlaceItem(int slot, ItemStack stack) {
      return switch (slot) {
         case 0 -> SpiritKitchenRecipes.isMain(stack);
         case 1 -> SpiritKitchenRecipes.isPlant(stack);
         case 2 -> !this.containerRemainder && (stack.is(Items.BOWL) || stack.is(Items.GLASS_BOTTLE));
         case 3 -> fuel(stack);
         default -> false;
      };
   }

   @Override
   public int[] getSlotsForFace(Direction face) {
      return SectAccess.owned(this.level, this.worldPosition) ? new int[0] : (face == Direction.UP ? TOP : (face == Direction.DOWN ? BOTTOM : SIDE));
   }

   @Override
   public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
      return !SectAccess.owned(this.level, this.worldPosition) && direction != Direction.DOWN && this.canPlaceItem(slot, stack);
   }

   @Override
   public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
      return !SectAccess.owned(this.level, this.worldPosition)
         && direction == Direction.DOWN
         && (slot == 4 || slot == 2 && this.containerRemainder && stack.is(Items.GLASS_BOTTLE));
   }
}
