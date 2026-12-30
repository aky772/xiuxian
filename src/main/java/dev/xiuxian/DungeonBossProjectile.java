package dev.xiuxian;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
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

public final class DungeonBossProjectile extends ThrowableItemProjectile {
   private static final EntityDataAccessor<Integer> ELEMENT = SynchedEntityData.defineId(DungeonBossProjectile.class, EntityDataSerializers.INT);
   private float damage = 22.0F;
   private int effect;

   public DungeonBossProjectile(EntityType<? extends DungeonBossProjectile> type, Level l) {
      super(type, l);
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(ELEMENT, 0);
   }

   void configure(DungeonKind kind, float damage, int effect) {
      this.entityData.set(ELEMENT, kind.ordinal());
      this.damage = damage;
      this.effect = effect;
      this.setItem(
         kind == DungeonKind.CHI_XIAO
            ? new ItemStack(CultivationResources.PILL.get())
            : (kind == DungeonKind.CANG_LAN ? new ItemStack(Items.PRISMARINE_CRYSTALS) : SoulProjectile.sword())
      );
   }

   @Override
   protected Item getDefaultItem() {
      return Items.IRON_SWORD;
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
         if (this.tickCount >= 80 || this.getOwner() == null || !this.getOwner().isAlive()) {
            this.discard();
            return;
         }

         l.sendParticles(
            FxParticles.element(
               this.entityData.get(ELEMENT) == 1 ? "水" : (this.entityData.get(ELEMENT) == 2 ? "火" : (this.entityData.get(ELEMENT) == 3 ? "冰" : "土"))
            ),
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
      return super.canHitEntity(e) && (!(e instanceof LivingEntity living) || this.getOwner() instanceof DungeonBoss boss && boss.canDamage(living));
   }

   boolean damage(LivingEntity target) {
      if (this.getOwner() instanceof DungeonBoss boss && boss.isAlive() && boss.canDamage(target)) {
         float amount = this.damage;
         if (boss.dungeon == DungeonKind.CHI_XIAO && target.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            amount *= 0.6F;
         }

         boolean hit = target.hurt(this.damageSources().indirectMagic(this, boss), amount);
         if (hit) {
            boss.effect(target, this.effect);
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
      t.putInt("Element", this.entityData.get(ELEMENT));
      t.putFloat("Damage", this.damage);
      t.putInt("Effect", this.effect);
      t.putInt("Age", this.tickCount);
   }

   @Override
   public void readAdditionalSaveData(CompoundTag t) {
      super.readAdditionalSaveData(t);
      this.entityData.set(ELEMENT, Math.max(0, Math.min(3, t.getInt("Element"))));
      this.damage = Math.max(0.0F, Math.min(100.0F, t.getFloat("Damage")));
      this.effect = Math.max(0, Math.min(3, t.getInt("Effect")));
      this.tickCount = Math.max(0, t.getInt("Age"));
   }
}
