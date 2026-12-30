package dev.xiuxian;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class ForgingTableEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
   public static final int INFUSE_TICKS = 600;
   private final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
   private int progress;
   private int skillLevelView = 1;
   private ItemStack pendingEquipment = ItemStack.EMPTY;
   private String pendingMaterial = "";
   private UUID pendingOwner;
   final ContainerData data = new ContainerData() {
      @Override
      public int get(int index) {
         return index == 0 ? ForgingTableEntity.this.progress : (index == 1 ? 600 : ForgingTableEntity.this.skillLevelView);
      }

      @Override
      public void set(int index, int value) {
         if (index == 0) {
            ForgingTableEntity.this.progress = Math.max(0, Math.min(600, value));
         } else if (index == 2) {
            ForgingTableEntity.this.skillLevelView = Math.max(1, Math.min(9, value));
         }
      }

      @Override
      public int getCount() {
         return 3;
      }
   };

   public ForgingTableEntity(BlockPos pos, BlockState state) {
      super(ForgingContent.ENTITY.get(), pos, state);
   }

   public boolean busy() {
      return !this.pendingEquipment.isEmpty();
   }

   public int progress() {
      return this.progress;
   }

   public ForgingRules.Preview preview() {
      return ForgingRules.preview(this.items.get(0), this.items.get(2));
   }

   public boolean start(Player player) {
      if (this.level != null && !this.level.isClientSide && !this.busy() && this.items.get(3).isEmpty()) {
         ForgingRules.Preview preview = this.preview();
         if (!preview.valid() || !this.items.get(1).is(CultivationResources.STONE.get())) {
            return false;
         } else if (ForgingSkill.level(player) < ForgingSkill.requiredLevel(preview.tier())) {
            return false;
         } else if (this.items.get(0).getCount() >= 1 && this.items.get(1).getCount() >= 1 && this.items.get(2).getCount() >= 1) {
            this.pendingEquipment = this.items.get(0).copyWithCount(1);
            this.pendingMaterial = ForgingRules.materialId(this.items.get(2));
            this.pendingOwner = player.getUUID();
            this.items.get(0).shrink(1);
            this.items.get(1).shrink(1);
            this.items.get(2).shrink(1);
            this.progress = 0;
            this.setChanged();
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static void tick(Level level, BlockPos pos, BlockState state, ForgingTableEntity table) {
      if (!table.pendingEquipment.isEmpty() && table.items.get(3).isEmpty()) {
         if (++table.progress >= 600) {
            ItemStack result = ForgedItemData.infuse(table.pendingEquipment, table.pendingMaterial);
            if (!result.isEmpty()) {
               table.items.set(3, result);
            }

            int awardedLevel = ForgingSkill.award((ServerLevel)level, table.pendingOwner);
            if (awardedLevel > 0) {
               table.skillLevelView = awardedLevel;
            }

            table.pendingEquipment = ItemStack.EMPTY;
            table.pendingMaterial = "";
            table.pendingOwner = null;
            table.progress = 0;
         }

         table.setChanged();
      }
   }

   @Override
   protected void saveAdditional(CompoundTag tag) {
      super.saveAdditional(tag);
      ContainerHelper.saveAllItems(tag, this.items);
      tag.putInt("InfusionProgress", this.progress);
      tag.putInt("SkillLevel", this.skillLevelView);
      tag.put("PendingEquipment", this.pendingEquipment.save(new CompoundTag()));
      tag.putString("PendingMaterial", this.pendingMaterial);
      if (this.pendingOwner != null) {
         tag.putUUID("PendingOwner", this.pendingOwner);
      }
   }

   @Override
   public void load(CompoundTag tag) {
      super.load(tag);
      ContainerHelper.loadAllItems(tag, this.items);
      this.progress = Math.max(0, Math.min(599, tag.getInt("InfusionProgress")));
      this.skillLevelView = Math.max(1, Math.min(9, tag.getInt("SkillLevel")));
      this.pendingEquipment = ItemStack.of(tag.getCompound("PendingEquipment"));
      this.pendingMaterial = tag.getString("PendingMaterial");
      this.pendingOwner = tag.hasUUID("PendingOwner") ? tag.getUUID("PendingOwner") : null;
      if (this.pendingEquipment.isEmpty() || ForgingRules.materialLayer(this.pendingMaterial) == 0) {
         this.pendingEquipment = ItemStack.EMPTY;
         this.pendingMaterial = "";
         this.pendingOwner = null;
         this.progress = 0;
      }
   }

   public void dropPending() {
      if (this.level != null && !this.pendingEquipment.isEmpty()) {
         ForgingTableEntity.ContainersDrop.drop(this.level, this.worldPosition, this.pendingEquipment);
         this.pendingEquipment = ItemStack.EMPTY;
         this.pendingMaterial = "";
         this.pendingOwner = null;
         this.progress = 0;
      }
   }

   @Override
   public Component getDisplayName() {
      return Component.translatable("block.xiuxian.basic_forging_table");
   }

   @Override
   public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
      this.skillLevelView = ForgingSkill.level(player);
      return new ForgingMenu(id, inventory, this, this.data, ForgingSkill.level(player));
   }

   @Override
   public int getContainerSize() {
      return this.items.size();
   }

   @Override
   public boolean isEmpty() {
      return this.items.stream().allMatch(ItemStack::isEmpty) && this.pendingEquipment.isEmpty();
   }

   @Override
   public ItemStack getItem(int slot) {
      return this.items.get(slot);
   }

   @Override
   public ItemStack removeItem(int slot, int amount) {
      if (slot == 3 && this.busy()) {
         return ItemStack.EMPTY;
      } else {
         ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
         if (!result.isEmpty()) {
            this.setChanged();
         }

         return result;
      }
   }

   @Override
   public ItemStack removeItemNoUpdate(int slot) {
      return slot == 3 && this.busy() ? ItemStack.EMPTY : ContainerHelper.takeItem(this.items, slot);
   }

   @Override
   public void setItem(int slot, ItemStack stack) {
      this.items.set(slot, stack);
      stack.setCount(Math.min(stack.getCount(), this.getMaxStackSize()));
      this.setChanged();
   }

   @Override
   public boolean canPlaceItem(int slot, ItemStack stack) {
      if (this.busy()) {
         return false;
      } else {
         return switch (slot) {
            case 0 -> ForgingRules.isEquipmentBlank(stack) || ForgedItemData.isInfused(stack);
            case 1 -> stack.is(CultivationResources.STONE.get());
            case 2 -> !ForgingRules.materialId(stack).isEmpty();
            default -> false;
         };
      }
   }

   @Override
   public void clearContent() {
      if (this.busy()) {
         this.dropPending();
      }

      this.items.clear();
      this.setChanged();
   }

   @Override
   public boolean stillValid(Player player) {
      return this.level != null
         && SectAccess.canUse(player, this.level, this.worldPosition)
         && this.level.getBlockEntity(this.worldPosition) == this
         && player.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) <= 64.0;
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

   private static final class ContainersDrop {
      private static void drop(Level level, BlockPos pos, ItemStack stack) {
         ItemEntity item = new ItemEntity(level, (double)pos.getX() + 0.5, (double)pos.getY() + 0.5, (double)pos.getZ() + 0.5, stack.copy());
         item.setDefaultPickUpDelay();
         level.addFreshEntity(item);
      }
   }
}
