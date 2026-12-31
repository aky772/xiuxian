package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AlchemyEntity extends BlockEntity implements Container, MenuProvider {
   private final NonNullList<ItemStack> items = NonNullList.withSize(8, ItemStack.EMPTY);
   int elapsed;
   int totalTicks = 600;
   double chance;
   ItemStack pending = ItemStack.EMPTY;
   final ContainerData data = new ContainerData() {
      @Override
      public int get(int i) {
         return i == 0 ? AlchemyEntity.this.elapsed : (i == 1 ? (int)Math.round(AlchemyEntity.this.chance * 100.0) : AlchemyEntity.this.totalTicks);
      }

      @Override
      public void set(int i, int v) {
         if (i == 0) {
            AlchemyEntity.this.elapsed = v;
         } else if (i == 1) {
            AlchemyEntity.this.chance = (double)v / 100.0;
         } else {
            AlchemyEntity.this.totalTicks = v;
         }
      }

      @Override
      public int getCount() {
         return 3;
      }
   };

   public AlchemyEntity(BlockPos p, BlockState s) {
      super(Alchemy.ENTITY.get(), p, s);
   }

   public Alchemy.Formula formula() {
      return Alchemy.formulas().stream().filter(f -> this.items.get(0).is(Alchemy.item(f.id() + "_formula"))).findFirst().orElse(null);
   }

   public static double success(int realm, int furnace, int requiredRealm, int requiredFurnace) {
      return Math.min(
         Cultivation.ALCHEMY_CAP.get(),
         Cultivation.ALCHEMY_BASE.get()
            + (double)Math.max(0, realm - requiredRealm) * Cultivation.ALCHEMY_REALM.get()
            + (double)Math.max(0, furnace - requiredFurnace) * Cultivation.ALCHEMY_FURNACE.get()
      );
   }

   public boolean start(Player p) {
      var special = RealmPills.recipe(this);
      if(special!=null)return special.brew(this,p);
      if (this.startFoundation(p)) {
         return true;
      } else {
         Alchemy.Formula f = this.formula();
         if (this.level != null && !this.level.isClientSide && f != null && Cultivation.initiated(p) && this.pending.isEmpty() && this.items.get(5).isEmpty()) {
            boolean main = f.id().equals("qi_gathering") ? this.items.get(1).getItem() instanceof QiHerbItem : this.items.get(1).is(f.main());
            if (main
               && this.items.get(1).getCount() >= f.mainCount()
               && this.items.get(2).is(f.auxiliary())
               && this.items.get(2).getCount() >= f.auxiliaryCount()
               && this.items.get(3).is(CultivationResources.STONE.get())
               && this.items.get(3).getCount() >= f.stones()
               && (this.items.get(4).is(Items.COAL) || this.items.get(4).is(Items.CHARCOAL))) {
               this.totalTicks = 600;
               this.chance = success(GoldenCore.active(p) ? 3 : FoundationBreakthrough.founded(p) ? 2 : 1, 1, 1, 1);
               this.pending = new ItemStack(f.result());
               this.elapsed = 0;
               this.items.get(1).shrink(f.mainCount());
               this.items.get(2).shrink(f.auxiliaryCount());
               this.items.get(3).shrink(f.stones());
               this.items.get(4).shrink(1);
               this.setChanged();
               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   boolean startFoundation(Player p) {
      if (this.level != null
         && !this.level.isClientSide
         && this.stillValid(p)
         && this.items.get(0).is(FoundationContent.FORMULA.get())
         && this.pending.isEmpty()
         && this.items.get(5).isEmpty()
         && Cultivation.progress(p).level() >= 9) {
         int[] slots = new int[]{1, 2, 3, 6, 7};
         Item[] inputs = new Item[]{
            FoundationContent.FRUIT.get(),
            FoundationContent.MARROW.get(),
            CultivationResources.STONE_2.get(),
            Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get(),
            Xiuxian.HERB_ITEMS.get(HerbKind.STONE).get()
         };
         int[] counts = new int[]{2, 1, 2, 4, 4};

         for (int i = 0; i < slots.length; i++) {
            if (!this.items.get(slots[i]).is(inputs[i]) || this.items.get(slots[i]).getCount() < counts[i]) {
               return false;
            }
         }

         if (!this.items.get(4).is(Items.COAL) && !this.items.get(4).is(Items.CHARCOAL)) {
            return false;
         } else {
            this.chance = Math.min(Cultivation.ALCHEMY_CAP.get(), 0.7 + (FoundationBreakthrough.founded(p) ? Cultivation.ALCHEMY_REALM.get() : 0.0));
            this.totalTicks = 1200;
            this.elapsed = 0;
            this.pending = new ItemStack(FoundationContent.PILL.get());

            for (int ix = 0; ix < slots.length; ix++) {
               this.items.get(slots[ix]).shrink(counts[ix]);
            }

            this.items.get(4).shrink(1);
            this.setChanged();
            return true;
         }
      } else {
         return false;
      }
   }

   public static void tick(Level l, BlockPos p, BlockState s, AlchemyEntity e) {
      if (!e.pending.isEmpty()) {
         if (++e.elapsed >= e.totalTicks) {
            e.items.set(5, l.random.nextDouble() < e.chance ? e.pending : new ItemStack(Alchemy.item("pill_residue")));
            e.pending = ItemStack.EMPTY;
            e.elapsed = 0;
         }

         e.setChanged();
      }
   }

   @Override
   protected void saveAdditional(CompoundTag t) {
      super.saveAdditional(t);
      ContainerHelper.saveAllItems(t, this.items);
      t.putInt("Elapsed", this.elapsed);
      t.putInt("TotalTicks", this.totalTicks);
      t.putDouble("Chance", this.chance);
      t.put("Pending", this.pending.save(new CompoundTag()));
   }

   @Override
   public void load(CompoundTag t) {
      super.load(t);
      ContainerHelper.loadAllItems(t, this.items);
      this.totalTicks = t.contains("TotalTicks") ? Math.max(600, Math.min(1200, t.getInt("TotalTicks"))) : 600;
      this.elapsed = Math.max(0, Math.min(this.totalTicks - 1, t.getInt("Elapsed")));
      this.chance = t.getDouble("Chance");
      this.pending = ItemStack.of(t.getCompound("Pending"));
   }

   @Override
   public Component getDisplayName() {
      return Component.translatable("block.xiuxian.basic_alchemy_furnace");
   }

   @Override
   public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
      return new AlchemyMenu(id, inv, this, this.data);
   }

   @Override
   public int getContainerSize() {
      return 8;
   }

   @Override
   public boolean isEmpty() {
      return this.items.stream().allMatch(ItemStack::isEmpty);
   }

   @Override
   public ItemStack getItem(int i) {
      return this.items.get(i);
   }

   @Override
   public ItemStack removeItem(int i, int n) {
      ItemStack s = ContainerHelper.removeItem(this.items, i, n);
      this.setChanged();
      return s;
   }

   @Override
   public ItemStack removeItemNoUpdate(int i) {
      return ContainerHelper.takeItem(this.items, i);
   }

   @Override
   public void setItem(int i, ItemStack s) {
      this.items.set(i, s);
      s.setCount(Math.min(s.getCount(), 64));
      this.setChanged();
   }

   @Override
   public boolean stillValid(Player p) {
      return this.level != null
         && SectAccess.canUse(p, this.level, this.worldPosition)
         && this.level.getBlockEntity(this.worldPosition) == this
         && p.distanceToSqr((double)this.worldPosition.getX() + 0.5, (double)this.worldPosition.getY() + 0.5, (double)this.worldPosition.getZ() + 0.5) <= 64.0;
   }

   @Override
   public void clearContent() {
      this.items.clear();
      this.setChanged();
   }
}
