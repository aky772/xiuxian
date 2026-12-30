package dev.xiuxian;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class TalismanTableEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
   private final NonNullList<ItemStack> items = NonNullList.withSize(6, ItemStack.EMPTY);
   private int energy;
   private long nextDrawTick;

   public TalismanTableEntity(BlockPos pos, BlockState state) {
      super(Talismans.ENTITY.get(), pos, state);
   }

   public int energy() {
      return this.energy;
   }

   public TalismanKind recipe() {
      return TalismanKind.recipe(this.items.get(3));
   }

   public TalismanTableEntity.Result draw(ServerPlayer player, boolean stoneMode) {
      return this.draw(player, stoneMode, player.getRandom().nextDouble());
   }

   TalismanTableEntity.Result draw(ServerPlayer player, boolean stoneMode, double roll) {
      if (this.level == null || this.level.isClientSide || !this.stillValid(player)) {
         return TalismanTableEntity.Result.MATERIALS;
      } else if (!Cultivation.initiated(player)) {
         return this.report(player, TalismanTableEntity.Result.MORTAL);
      } else if (this.level.getGameTime() < this.nextDrawTick) {
         return this.report(player, TalismanTableEntity.Result.COOLDOWN);
      } else {
         TalismanKind recipe = this.recipe();
         if (recipe != null
            && this.items.get(0).is(Talismans.BRUSH.get())
            && this.items.get(0).getDamageValue() < this.items.get(0).getMaxDamage()
            && this.items.get(1).is(Talismans.PAPER.get())
            && (this.items.get(2).is(Talismans.CINNABAR.get()) || this.items.get(2).is(Talismans.SPIRIT_CINNABAR.get()))) {
            ItemStack output = recipe.output(this.items.get(2).is(Talismans.SPIRIT_CINNABAR.get()));
            ItemStack existing = this.items.get(5);
            if (existing.isEmpty() || ItemStack.isSameItemSameTags(existing, output) && existing.getCount() < existing.getMaxStackSize()) {
               if (stoneMode) {
                  if (this.energy < recipe.energy && !this.items.get(4).is(CultivationResources.STONE.get())) {
                     return this.report(player, TalismanTableEntity.Result.ENERGY);
                  }
               } else if (CultivationFoundation.mana(player) < (double)recipe.energy) {
                  return this.report(player, TalismanTableEntity.Result.MANA);
               }

               if (stoneMode) {
                  if (this.energy < recipe.energy) {
                     this.items.get(4).shrink(1);
                     this.energy += 100;
                  }

                  this.energy = this.energy - recipe.energy;
               } else if (!CultivationFoundation.spendMana(player, (double)recipe.energy)) {
                  return this.report(player, TalismanTableEntity.Result.MANA);
               }

               this.items.get(1).shrink(1);
               this.items.get(2).shrink(1);
               this.items.get(3).shrink(1);
               ItemStack brush = this.items.get(0);
               brush.setDamageValue(brush.getDamageValue() + 1);
               if (brush.getDamageValue() >= brush.getMaxDamage()) {
                  this.items.set(0, ItemStack.EMPTY);
               }

               if (recipe.herb != null) {
                  ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                  if (!player.getInventory().add(bottle)) {
                     player.drop(bottle, false);
                  }
               }

               this.nextDrawTick = this.level.getGameTime() + 40L;
               boolean success = roll * 100.0 < (double)recipe.chance(GoldenCore.cumulativeLayer(player));
               if (success) {
                  if (existing.isEmpty()) {
                     this.items.set(5, output);
                  } else {
                     existing.grow(1);
                  }
               }

               this.level
                  .playSound(
                     null, this.worldPosition, success ? SoundEvents.ENCHANTMENT_TABLE_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F
                  );
               this.setChanged();
               return this.report(player, success ? TalismanTableEntity.Result.SUCCESS : TalismanTableEntity.Result.FAILURE);
            } else {
               return this.report(player, TalismanTableEntity.Result.OUTPUT);
            }
         } else {
            return this.report(player, TalismanTableEntity.Result.MATERIALS);
         }
      }
   }

   private TalismanTableEntity.Result report(ServerPlayer player, TalismanTableEntity.Result result) {
      player.displayClientMessage(Component.translatable("talisman.xiuxian.draw." + result.name().toLowerCase(Locale.ROOT)), true);
      return result;
   }

   @Override
   protected void saveAdditional(CompoundTag tag) {
      super.saveAdditional(tag);
      ContainerHelper.saveAllItems(tag, this.items);
      tag.putInt("Energy", this.energy);
      tag.putLong("NextDrawTick", this.nextDrawTick);
   }

   @Override
   public void load(CompoundTag tag) {
      super.load(tag);
      ContainerHelper.loadAllItems(tag, this.items);
      this.energy = Math.max(0, Math.min(100, tag.getInt("Energy")));
      this.nextDrawTick = tag.getLong("NextDrawTick");
   }

   @Override
   public Component getDisplayName() {
      return Component.translatable("block.xiuxian.talisman_table");
   }

   @Override
   public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
      return new TalismanMenu(id, inv, this, new SimpleContainerData(3));
   }

   @Override
   public int getContainerSize() {
      return 6;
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
      stack.setCount(Math.min(this.getMaxStackSize(), stack.getCount()));
      this.setChanged();
   }

   @Override
   public void clearContent() {
      this.items.clear();
      this.setChanged();
   }

   @Override
   public boolean stillValid(Player player) {
      return this.level != null
         && SectAccess.canUse(player, this.level, this.worldPosition)
         && this.level.getBlockEntity(this.worldPosition) == this
         && player.distanceToSqr(this.worldPosition.getCenter()) <= 64.0;
   }

   @Override
   public boolean canPlaceItem(int slot, ItemStack stack) {
      return switch (slot) {
         case 0 -> stack.is(Talismans.BRUSH.get());
         case 1 -> stack.is(Talismans.PAPER.get());
         case 2 -> stack.is(Talismans.CINNABAR.get()) || stack.is(Talismans.SPIRIT_CINNABAR.get());
         case 3 -> TalismanKind.recipe(stack) != null;
         case 4 -> stack.is(CultivationResources.STONE.get());
         default -> false;
      };
   }

   @Override
   public int[] getSlotsForFace(Direction face) {
      return SectAccess.owned(this.level, this.worldPosition) ? new int[0] : new int[]{0, 1, 2, 3, 4, 5};
   }

   @Override
   public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) {
      return !SectAccess.owned(this.level, this.worldPosition) && this.canPlaceItem(slot, stack);
   }

   @Override
   public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
      return !SectAccess.owned(this.level, this.worldPosition);
   }

   public static enum Result {
      SUCCESS,
      FAILURE,
      MORTAL,
      MATERIALS,
      MANA,
      ENERGY,
      OUTPUT,
      COOLDOWN;
   }
}
