package dev.xiuxian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FormationEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
   private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
   private UUID owner;
   private boolean enabled;
   private boolean structureDirty = true;
   private int scale;
   private long checkedAt = Long.MIN_VALUE;
   private long paidUntil = Long.MIN_VALUE;
   private double energy;
   private List<BlockPos> flags = List.of();
   private final Set<BlockPos> plants = new HashSet<>();
   private int scanCursor;
   private long nextScan;

   public FormationEntity(BlockPos pos, BlockState state) {
      super(Formations.ENTITY.get(), pos, state);
   }

   @Override
   public void onLoad() {
      super.onLoad();
      if (this.level instanceof ServerLevel server) {
         FormationIndex.get(server).add(this);
         this.invalidate();
      }
   }

   @Override
   public void setRemoved() {
      if (this.level instanceof ServerLevel server) {
         FormationIndex.get(server).remove(this.worldPosition);
      }

      super.setRemoved();
   }

   @Override
   public void onChunkUnloaded() {
      if (this.level instanceof ServerLevel server) {
         FormationIndex.get(server).remove(this.worldPosition);
      }

      super.onChunkUnloaded();
   }

   public void assignOwner(UUID id) {
      this.owner = id;
      this.setChanged();
   }

   UUID ownerId() {
      return this.owner;
   }

   public boolean canManage(Player player) {
      return this.sectOwned()
         ? player.hasPermissions(2) || SectAccess.beneficiary(this, player)
         : player.hasPermissions(2) || player.getUUID().equals(this.owner);
   }

   public boolean sectOwned() {
      return SectAccess.plate(this) != null;
   }

   public boolean canConfigure(Player player) {
      return !this.sectOwned() ? this.canManage(player) : player.hasPermissions(2);
   }

   public FormationKind kind() {
      return FormationKind.from(this.items.get(0));
   }

   public double energy() {
      return this.energy;
   }

   public boolean enabled() {
      return this.enabled;
   }

   public int scale() {
      this.ensureStructure();
      return this.scale;
   }

   public void setEnabled(boolean value) {
      this.enabled = value;
      this.invalidate();
      this.setChanged();
   }

   public void invalidate() {
      this.structureDirty = true;
   }

   void flagChanged() {
      this.invalidate();
      if (this.level instanceof ServerLevel server && this.enabled) {
         ServerPlayer player = server.players().stream().filter(p -> p.getUUID().equals(this.owner)).findFirst().orElse(null);
         if (player != null) {
            player.displayClientMessage(Component.translatable("formation.xiuxian.changed"), true);
         }
      }
   }

   private void ensureStructure() {
      if (this.level instanceof ServerLevel server && !this.isRemoved()) {
         FormationIndex.get(server).add(this);
         long now = this.level.getGameTime();
         if (this.structureDirty || now - this.checkedAt >= 40L) {
            int previous = this.scale;
            this.scale = 0;
            this.flags = List.of();
            this.checkedAt = now;
            this.structureDirty = false;

            for (int distance : new int[]{8, 4}) {
               List<BlockPos> found = new ArrayList<>();

               for (Direction direction : Plane.HORIZONTAL) {
                  BlockPos base = this.worldPosition.relative(direction, distance);
                  BlockPos flag = null;

                  for (int dy : new int[]{0, -1, 1}) {
                     BlockPos candidate = base.offset(0, dy, 0);
                     if (FormationIndex.get(server).loaded(candidate) && this.level.getBlockState(candidate).is(Formations.FLAG.get())) {
                        flag = candidate;
                        break;
                     }
                  }

                  if (flag == null) {
                     break;
                  }

                  found.add(flag);
               }

               if (found.size() == 4) {
                  this.scale = distance == 8 ? 2 : 1;
                  this.flags = List.copyOf(found);
                  break;
               }
            }

            if (this.scale != previous) {
               this.plants.clear();
               this.scanCursor = 0;
               this.nextScan = 0L;
            }
         }
      }
   }

   public int radius() {
      return this.scale == 2 ? 16 : 8;
   }

   public int height() {
      return this.scale == 2 ? 6 : 4;
   }

   public boolean contains(BlockPos pos) {
      return this.scale > 0
         && Math.abs((long)pos.getX() - (long)this.worldPosition.getX()) <= (long)this.radius()
         && Math.abs((long)pos.getZ() - (long)this.worldPosition.getZ()) <= (long)this.radius()
         && Math.abs((long)pos.getY() - (long)this.worldPosition.getY()) <= (long)this.height();
   }

   public AABB bounds() {
      return new AABB(
         this.worldPosition.offset(-this.radius(), -this.height(), -this.radius()),
         this.worldPosition.offset(this.radius() + 1, this.height() + 1, this.radius() + 1)
      );
   }

   public double gatheringMultiplier() {
      return this.scale == 2 ? 1.5 : 1.35;
   }

   public double upkeep() {
      FormationKind kind = this.kind();
      return kind == null ? 0.0 : kind.upkeep;
   }

   ServerPlayer assaultOwner() {
      if (this.level instanceof ServerLevel server && this.owner != null) {
         return server.players()
            .stream()
            .filter(p -> this.owner.equals(p.getUUID()) && p.isAlive() && !p.isRemoved() && p.level() == this.level)
            .findFirst()
            .orElse(null);
      }

      return null;
   }

   private FormationEntity.Status baseStatus() {
      this.ensureStructure();
      if (!this.enabled) {
         return FormationEntity.Status.OFF;
      } else if (this.kind() == null) {
         return FormationEntity.Status.NO_TOKEN;
      } else if (this.scale == 0) {
         return FormationEntity.Status.STRUCTURE;
      } else {
         if (this.level instanceof ServerLevel server && !this.isRemoved() && FormationIndex.get(server).loaded(this.worldPosition)) {
            for (BlockPos flag : this.flags) {
               if (!FormationIndex.get(server).loaded(flag)) {
                  this.structureDirty = true;
                  return FormationEntity.Status.STRUCTURE;
               }
            }

            if (this.level.hasNeighborSignal(this.worldPosition)) {
               return FormationEntity.Status.REDSTONE;
            }

            return this.kind() == FormationKind.ASSAULT && !this.sectOwned() && this.assaultOwner() == null
               ? FormationEntity.Status.OWNER
               : FormationEntity.Status.ACTIVE;
         }

         return FormationEntity.Status.STRUCTURE;
      }
   }

   public FormationEntity.Status status() {
      FormationEntity.Status status = this.baseStatus();
      if (status != FormationEntity.Status.ACTIVE) {
         return status;
      } else if (this.level.getGameTime() < this.paidUntil) {
         return FormationEntity.Status.ACTIVE;
      } else {
         double cost = this.upkeep();
         return !this.sectOwned() && !(this.energy + 1.0E-9 >= cost) && !Formations.fuel(this.items.get(1))
            ? FormationEntity.Status.ENERGY
            : FormationEntity.Status.ACTIVE;
      }
   }

   public boolean active() {
      if (this.baseStatus() != FormationEntity.Status.ACTIVE) {
         return false;
      } else {
         long now = this.level.getGameTime();
         double cost = this.upkeep();
         if (now >= this.paidUntil) {
            if (!this.spend(cost)) {
               return false;
            }

            this.paidUntil = now + 20L;
         }

         return true;
      }
   }

   boolean spend(double cost) {
      if (!Double.isFinite(cost) || cost < 0.0) {
         return false;
      } else if (this.sectOwned()) {
         return true;
      } else {
         if (this.energy + 1.0E-9 < cost) {
            if (!Formations.fuel(this.items.get(1))) {
               return false;
            }

            this.energy = this.energy + (this.items.get(1).is(CultivationResources.STONE_2.get()) ? 12000.0 : 1200.0);
            this.items.get(1).shrink(1);
         }

         if (this.energy + 1.0E-9 < cost) {
            return false;
         } else {
            this.energy = Math.max(0.0, this.energy - cost);
            if (cost > 0.0) {
               this.setChanged();
            }

            return true;
         }
      }
   }

   boolean hostile(LivingEntity entity) {
      SectData.Sect sect = SectAccess.plate(this);
      if (sect != null) {
         return entity.isAlive() && SectAccess.hostile(sect, entity, this.level.getGameTime());
      } else if (entity instanceof Enemy && entity.isAlive() && !(entity instanceof Player) && !(entity instanceof TamableAnimal)) {
         ServerPlayer player = this.assaultOwner();
         return player == null || !player.isAlliedTo(entity);
      } else {
         return false;
      }
   }

   void guardPulse() {
      if (this.level instanceof ServerLevel server && this.active()) {
         for (LivingEntity entity : server.getEntitiesOfClass(LivingEntity.class, this.bounds(), e -> this.contains(e.blockPosition()))) {
            if (entity instanceof Player player && SectAccess.beneficiary(this, player)) {
               entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 0));
               entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0));
               continue;
            }

            if (this.hostile(entity)) {
               entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
               entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1));
               Vec3 outward = entity.position().subtract(this.worldPosition.getCenter()).multiply(1.0, 0.0, 1.0).normalize();
               if (outward.lengthSqr() == 0.0) {
                  outward = new Vec3(1.0, 0.0, 0.0);
               }

               entity.push(outward.x * 0.12, 0.0, outward.z * 0.12);
            }
         }
      }
   }

   int attackPulse() {
      if (this.level instanceof ServerLevel server && this.active()) {
         LivingEntity player = this.assaultOwner();
         SectData.Sect sect = SectAccess.plate(this);
         if (sect != null) {
            player = SectLifecycle.fighter(server, sect);
         } else if (player == null) {
            return 0;
         }

         List<LivingEntity> targets = server.getEntitiesOfClass(LivingEntity.class, this.bounds(), e -> this.contains(e.blockPosition()) && this.hostile(e));
         targets.sort(Comparator.<LivingEntity>comparingDouble(e -> e.distanceToSqr(this.worldPosition.getCenter())).thenComparingInt(Entity::getId));
         int attacked = 0;
         DamageSource source = new DamageSource(
            server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(Formations.DAMAGE), null, player
         );

         for (LivingEntity target : targets) {
            if (attacked >= 5 || !this.spend(10.0)) {
               break;
            }

            attacked++;
            if (target.hurt(source, 10.0F)) {
               target.setSecondsOnFire(3);
            }

            server.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0, target.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
            server.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + 0.5, target.getZ(), 3, 0.2, 0.3, 0.2, 0.0);
         }

         return attacked;
      }

      return 0;
   }

   void assaultSlow() {
      if (this.level instanceof ServerLevel server && this.active()) {
         for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, this.bounds(), e -> this.contains(e.blockPosition()) && this.hostile(e))) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
         }
      }
   }

   void particles() {
      if (this.level instanceof ServerLevel server && this.active()) {
         SimpleParticleType particle = this.kind() == FormationKind.GATHERING
            ? ParticleTypes.ENCHANT
            : (this.kind() == FormationKind.GUARDIAN ? ParticleTypes.END_ROD : ParticleTypes.SOUL_FIRE_FLAME);

         for (BlockPos flag : this.flags) {
            Vec3 start = this.worldPosition.getCenter();
            Vec3 end = flag.getCenter().add(0.0, 0.6, 0.0);

            for (int i = 0; i <= 8; i++) {
               Vec3 point = start.lerp(end, (double)i / 8.0);
               server.sendParticles(particle, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
         }
      }
   }

   static boolean growing(BlockState state) {
      return state.getBlock() instanceof QiHerb && state.getValue(QiHerb.AGE) < 2
         || state.getBlock() instanceof FoodPlantBlock && state.getValue(FoodPlantBlock.AGE) < 3;
   }

   void plantChanged(BlockPos pos, boolean removing) {
      this.ensureStructure();
      if (this.contains(pos)) {
         if (removing) {
            this.plants.remove(pos);
         } else if (this.level != null && growing(this.level.getBlockState(pos))) {
            this.plants.add(pos.immutable());
         }
      }
   }

   boolean scanPending() {
      return this.level != null && this.level.getGameTime() >= this.nextScan;
   }

   int scanPlants(int budget) {
      if (this.level instanceof ServerLevel server && this.kind() == FormationKind.GATHERING && this.active()) {
         long now = this.level.getGameTime();
         if (now < this.nextScan) {
            return 0;
         }

         int width = 2 * this.radius() + 1;
         int depth = 2 * this.height() + 1;
         int total = width * width * depth;

         int count;
         for (count = 0; count < budget && this.scanCursor < total; count++) {
            int index = this.scanCursor++;
            int x = index % width;
            int z = index / width % width;
            int y = index / (width * width);
            BlockPos pos = this.worldPosition.offset(x - this.radius(), y - this.height(), z - this.radius());
            if (FormationIndex.get(server).loaded(pos)) {
               if (growing(this.level.getBlockState(pos))) {
                  this.plants.add(pos);
               } else {
                  this.plants.remove(pos);
               }
            }
         }

         if (this.scanCursor >= total) {
            this.scanCursor = 0;
            this.nextScan = now + 200L;
         }

         return count;
      }

      return 0;
   }

   int growPlants(Set<BlockPos> used) {
      if (this.level instanceof ServerLevel server && this.active()) {
         ArrayList<BlockPos> candidates = new ArrayList<>(this.plants);
         Collections.shuffle(candidates, new Random(server.random.nextLong()));
         int count = 0;

         for (BlockPos pos : candidates) {
            if (this.contains(pos) && FormationIndex.get(server).loaded(pos)) {
               BlockState state = server.getBlockState(pos);
               if (!growing(state)) {
                  this.plants.remove(pos);
               } else {
                  if (count >= 3) {
                     break;
                  }

                  if (used.add(pos)) {
                     state.randomTick(server, pos, server.random);
                     count++;
                  }
               }
            }
         }

         return count;
      }

      return 0;
   }

   void showActive() {
      if (this.level instanceof ServerLevel && !this.isRemoved()) {
         boolean value = this.active();
         BlockState state = this.level.getBlockState(this.worldPosition);
         if (state.is(Formations.PLATE.get()) && state.getValue(FormationBlock.ACTIVE) != value) {
            this.level.setBlock(this.worldPosition, state.setValue(FormationBlock.ACTIVE, Boolean.valueOf(value)), 3);
         }
      }
   }

   @Override
   protected void saveAdditional(CompoundTag tag) {
      super.saveAdditional(tag);
      ContainerHelper.saveAllItems(tag, this.items);
      tag.putDouble("Energy", this.energy);
      tag.putBoolean("Enabled", this.enabled);
      if (this.owner != null) {
         tag.putUUID("Owner", this.owner);
      }
   }

   @Override
   public void load(CompoundTag tag) {
      super.load(tag);
      ContainerHelper.loadAllItems(tag, this.items);
      double saved = tag.getDouble("Energy");
      this.energy = Double.isFinite(saved) ? Math.max(0.0, Math.min(13200.0, saved)) : 0.0;
      this.enabled = tag.getBoolean("Enabled");
      this.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
      this.paidUntil = Long.MIN_VALUE;
      this.invalidate();
   }

   @Override
   public Component getDisplayName() {
      return Component.translatable("block.xiuxian.formation_plate");
   }

   @Override
   public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
      return new FormationMenu(id, inv, this, new SimpleContainerData(5));
   }

   @Override
   public int getContainerSize() {
      return 2;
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
      if (!result.isEmpty()) {
         this.invalidate();
         this.setChanged();
      }

      return result;
   }

   @Override
   public ItemStack removeItemNoUpdate(int slot) {
      ItemStack result = ContainerHelper.takeItem(this.items, slot);
      this.invalidate();
      return result;
   }

   @Override
   public void setItem(int slot, ItemStack stack) {
      this.items.set(slot, stack);
      stack.setCount(Math.min(stack.getMaxStackSize(), this.getMaxStackSize()));
      this.invalidate();
      this.setChanged();
   }

   @Override
   public void clearContent() {
      this.items.clear();
      this.invalidate();
      this.setChanged();
   }

   @Override
   public boolean stillValid(Player player) {
      return this.level != null
         && this.level.getBlockEntity(this.worldPosition) == this
         && this.canManage(player)
         && player.distanceToSqr(this.worldPosition.getCenter()) <= 64.0;
   }

   static boolean accepts(int slot, ItemStack stack) {
      return slot == 0 ? FormationKind.from(stack) != null : slot == 1 && Formations.fuel(stack);
   }

   @Override
   public boolean canPlaceItem(int slot, ItemStack stack) {
      return !this.sectOwned() && accepts(slot, stack);
   }

   @Override
   public int[] getSlotsForFace(Direction face) {
      return new int[0];
   }

   @Override
   public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) {
      return false;
   }

   @Override
   public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
      return false;
   }

   public static enum Status {
      ACTIVE,
      OFF,
      NO_TOKEN,
      STRUCTURE,
      REDSTONE,
      OWNER,
      ENERGY;
   }
}
