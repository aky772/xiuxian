package dev.xiuxian;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class ElementalDungeonProjectile extends ThrowableItemProjectile {
   private static final EntityDataAccessor<Integer> THEME = SynchedEntityData.defineId(ElementalDungeonProjectile.class, EntityDataSerializers.INT);
   private boolean sword;

   public ElementalDungeonProjectile(EntityType<? extends ElementalDungeonProjectile> t, Level l) {
      super(t, l);
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(THEME, 1);
   }

   void configure(DungeonKind dungeon, boolean sword) {
      this.entityData.set(THEME, dungeon.ordinal());
      this.sword = sword;
      this.setItem(
         sword
            ? SoulProjectile.sword()
            : new ItemStack(
               dungeon == DungeonKind.CANG_LAN ? Items.PRISMARINE_CRYSTALS : (dungeon == DungeonKind.CHI_XIAO ? Items.FIRE_CHARGE : Items.IRON_SWORD)
            )
      );
   }

   @Override
   protected Item getDefaultItem() {
      return Items.PRISMARINE_CRYSTALS;
   }

   @Override
   protected float getGravity() {
      return 0.0F;
   }

   @Override
   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }

   @Override
   public void tick() {
      Vec3 velocity = this.getDeltaMovement();
      super.tick();
      if (this.isInWater()) {
         this.setDeltaMovement(velocity);
      }

      if (this.level() instanceof ServerLevel l) {
         if (this.tickCount >= 70 || this.getOwner() == null || !this.getOwner().isAlive()) {
            this.discard();
            return;
         }

         l.sendParticles(
            FxParticles.element(this.entityData.get(THEME) == 1 ? "水" : (this.entityData.get(THEME) == 2 ? "火" : "风")),
            this.getX(),
            this.getY(),
            this.getZ(),
            1,
            0.03,
            0.03,
            0.03,
            0.0
         );
      }
   }

   @Override
   protected boolean canHitEntity(Entity e) {
      return super.canHitEntity(e)
         && (!(e instanceof LivingEntity living) || this.getOwner() instanceof ElementalDungeonMob owner && owner.validTarget(living));
   }

   boolean damage(LivingEntity target) {
      if (this.getOwner() instanceof ElementalDungeonMob owner && owner.isAlive() && target != owner && !(target instanceof QinglanMob)) {
         boolean hit = target.hurt(this.damageSources().indirectMagic(this, owner), (float)((double)(this.sword ? 22 : 18) * QinglanEncounters.DAMAGE.get()));
         if (hit) {
            owner.element(target);
         }

         return hit;
      }

      return false;
   }

   @Override
   protected void onHit(HitResult hit) {
      super.onHit(hit);
      if (!this.level().isClientSide) {
         if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity target) {
            this.damage(target);
         }

         this.discard();
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag t) {
      super.addAdditionalSaveData(t);
      t.putInt("Theme", this.entityData.get(THEME));
      t.putBoolean("Sword", this.sword);
      t.putInt("Age", this.tickCount);
   }

   @Override
   public void readAdditionalSaveData(CompoundTag t) {
      super.readAdditionalSaveData(t);
      this.entityData.set(THEME, Math.max(1, Math.min(3, t.getInt("Theme"))));
      this.sword = t.getBoolean("Sword");
      this.tickCount = Math.max(0, t.getInt("Age"));
   }
}
