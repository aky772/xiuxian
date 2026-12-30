package dev.xiuxian;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

public final class SectCultivator extends PathfinderMob implements SectMember {
   private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(SectCultivator.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> REALM = SynchedEntityData.defineId(SectCultivator.class, EntityDataSerializers.INT);
   private static final UUID ARMOR_TUNING = UUID.fromString("8734a326-118c-4af6-9ad3-34569f2d6aca");
   private static final UUID ATTACK_TUNING = UUID.fromString("8734a326-118c-4af6-9ad3-34569f2d6acb");
   private SectContext context;
   private LivingEntity defendedTarget;
   private long defendUntil;

   void defend(LivingEntity entity) {
      if (this.validEnemy(entity)) {
         this.defendedTarget = entity;
         this.defendUntil = this.level().getGameTime() + 600L;
         this.setTarget(entity);
      }
   }

   public SectCultivator(EntityType<? extends PathfinderMob> type, Level level) {
      super(type, level);
      this.setPersistenceRequired();
      this.xpReward = 0;
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(SLOT, 1);
      this.entityData.define(REALM, 6);
   }

   public int slot() {
      return this.entityData.get(SLOT);
   }

   public boolean fighter() {
      return this.slot() != 1;
   }

   public void initialize(SectContext context, int slot) {
      this.context = context;
      this.entityData.set(SLOT, slot);
      this.entityData.set(REALM, slot == 0 ? 9 : (slot == 1 ? 6 : 7 + new Random(context.seed() + (long)slot).nextInt(3)));
      if (this.fighter()) {
         this.equip(context.seed() + (long)slot);
      }

      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(slot == 0 ? 160.0 : (slot == 1 ? 100.0 : (double)(48 + 8 * this.realm())));
      this.setHealth(this.getMaxHealth());
      this.updateName();
   }

   private void equip(long seed) {
      Random random = new Random(seed);
      ArrayList<RegistryObject<Item>> swords = new ArrayList<>(ForgingContent.SWORDS.values());
      this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(swords.get(random.nextInt(swords.size())).get()));

      for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         List<Item> pool = ForgingContent.ARMOR.values().stream().map(v -> v.get()).filter(item -> {
            if (item instanceof ArmorItem armor && armor.getEquipmentSlot() == slot) {
               return true;
            }

            return false;
         }).toList();
         this.setItemSlot(slot, new ItemStack(pool.get(random.nextInt(pool.size()))));
      }

      for (EquipmentSlot slot : EquipmentSlot.values()) {
         this.setDropChance(slot, 0.0F);
      }
   }

   private void updateName() {
      SectData.Sect sect = this.sect();
      if (sect != null) {
         this.setCustomName(
            Component.literal(sect.name + " · ")
               .append(Component.translatable(this.slot() == 0 ? "sect.xiuxian.master" : (this.slot() == 1 ? "sect.xiuxian.deacon" : "sect.xiuxian.guard")))
               .append(" · ")
               .append(Component.translatable("realm.xiuxian.qi_" + this.realm()))
         );
         this.setCustomNameVisible(true);
      }
   }

   @Override
   public int realm() {
      return this.entityData.get(REALM);
   }

   @Override
   public UUID sectId() {
      return this.context == null ? null : this.context.id();
   }

   @Override
   public SectData.Sect sect() {
      if (this.level() instanceof ServerLevel server && this.context != null) {
         return SectData.get(server).touch(this.context);
      }

      return null;
   }

   boolean validEnemy(LivingEntity entity) {
      SectData.Sect sect = this.sect();
      if (sect != null && sect.anchor != null && this.fighter() && entity.isAlive() && !(entity.position().distanceToSqr(sect.anchor.getCenter()) > 4096.0)) {
         if (entity instanceof SectMember member && this.sectId().equals(member.sectId())) {
            return false;
         }

         if (entity instanceof Player player) {
            return SectRelations.hostile(sect, player, this.level().getGameTime());
         } else {
            if (entity instanceof TamableAnimal pet && pet.getOwnerUUID() != null) {
               SectData.Account owner = sect.accounts.get(pet.getOwnerUUID());
               return owner != null && (owner.enemy || owner.temporaryUntil > this.level().getGameTime());
            }

            return entity instanceof Enemy;
         }
      } else {
         return false;
      }
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true) {
         @Override
         public boolean canUse() {
            return SectCultivator.this.fighter() && super.canUse();
         }
      });
      this.goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 1.0));
      this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.7));
      this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
      this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
      this.targetSelector
         .addGoal(
            1,
            new NearestAttackableTargetGoal<LivingEntity>(this, LivingEntity.class, 10, true, false, this::validEnemy) {
               @Override
               public boolean canUse() {
                  return (
                        SectCultivator.this.defendedTarget == null
                           || SectCultivator.this.level().getGameTime() >= SectCultivator.this.defendUntil
                           || !SectCultivator.this.validEnemy(SectCultivator.this.defendedTarget)
                     )
                     && super.canUse();
               }
            }
         );
   }

   private void tune(Attribute attribute, UUID id, double target) {
      AttributeInstance instance = this.getAttribute(attribute);
      instance.removeModifier(id);
      double equipment = 0.0;

      for (EquipmentSlot slot : EquipmentSlot.values()) {
         for (AttributeModifier modifier : this.getItemBySlot(slot).getAttributeModifiers(slot).get(attribute)) {
            if (modifier.getOperation() == Operation.ADDITION) {
               equipment += modifier.getAmount();
            }
         }
      }

      double difference = target - instance.getBaseValue() - equipment;
      instance.addTransientModifier(new AttributeModifier(id, "Sect equipment calibration", difference, Operation.ADDITION));
   }

   @Override
   protected void customServerAiStep() {
      super.customServerAiStep();
      SectData.Sect s = this.sect();
      if (s != null) {
         if (this.defendedTarget != null) {
            if (this.level().getGameTime() < this.defendUntil && this.validEnemy(this.defendedTarget)) {
               this.setTarget(this.defendedTarget);
            } else {
               this.defendedTarget = null;
            }
         }

         if (s.anchor != null) {
            this.restrictTo(s.anchor, this.slot() >= 2 ? 32 : 16);
            if (this.getTarget() != null && !this.validEnemy(this.getTarget())) {
               this.setTarget(null);
            }
         }

         if (this.tickCount % 20 == 0) {
            this.updateName();
            if (this.slot() == 1) {
               this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 3));
            } else {
               this.tune(Attributes.ATTACK_DAMAGE, ATTACK_TUNING, this.slot() == 0 ? 16.0 : (double)(this.realm() + 3));
               this.tune(Attributes.ARMOR, ARMOR_TUNING, this.slot() == 0 ? 16.0 : (double)(this.realm() + 3));
            }
         }
      }
   }

   @Override
   public boolean doHurtTarget(Entity target) {
      boolean hit = super.doHurtTarget(target);
      if (hit && this.level() instanceof ServerLevel server) {
         server.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0, target.getZ(), 8, 0.3, 0.3, 0.3, 0.01);
      }

      return hit;
   }

   @Override
   protected InteractionResult mobInteract(Player player, InteractionHand hand) {
      if (player instanceof ServerPlayer server) {
         SectNetwork.open(server, this, false);
      }

      return InteractionResult.sidedSuccess(this.level().isClientSide);
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      if (this.context != null) {
         tag.put("SectContext", this.context.save());
      }

      tag.putInt("SectSlot", this.slot());
      tag.putInt("SectRealm", this.realm());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      this.context = SectContext.load(tag.getCompound("SectContext"));
      this.entityData.set(SLOT, Math.max(0, Math.min(3, tag.getInt("SectSlot"))));
      this.entityData.set(REALM, Math.max(1, Math.min(9, tag.getInt("SectRealm"))));
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.slot() == 0 ? 160.0 : (this.slot() == 1 ? 100.0 : (double)(48 + 8 * this.realm())));

      for (EquipmentSlot slot : EquipmentSlot.values()) {
         this.setDropChance(slot, 0.0F);
      }
   }
}
