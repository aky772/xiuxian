package dev.xiuxian;

import java.util.Locale;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class TalismanEffects {
   private static final String SHIELD_LEFT = "xiuxian_talisman_shield_left";
   private static final String SHIELD_TOTAL = "xiuxian_talisman_shield_total";
   private static final Set<Block> ROCKS = Set.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.COBBLESTONE, Blocks.TUFF, Blocks.DIRT, Blocks.GRAVEL);

   static void reconcileShield(LivingEntity entity) {
      CompoundTag tag = entity.getPersistentData();
      float left = tag.getFloat("xiuxian_talisman_shield_left");
      if (!(left <= 0.0F)) {
         float loss = Math.max(0.0F, tag.getFloat("xiuxian_talisman_shield_total") - entity.getAbsorptionAmount());
         tag.putFloat("xiuxian_talisman_shield_left", Math.max(0.0F, left - loss));
         tag.putFloat("xiuxian_talisman_shield_total", entity.getAbsorptionAmount());
      }
   }

   static void clearShield(LivingEntity entity) {
      CompoundTag tag = entity.getPersistentData();
      entity.setAbsorptionAmount(Math.max(0.0F, entity.getAbsorptionAmount() - tag.getFloat("xiuxian_talisman_shield_left")));
      tag.remove("xiuxian_talisman_shield_left");
      tag.remove("xiuxian_talisman_shield_total");
   }

   static void shield(LivingEntity player, int points, int duration) {
      clearShield(player);
      player.addEffect(new MobEffectInstance(Talismans.SHIELD.get(), duration, 0));
      player.setAbsorptionAmount(player.getAbsorptionAmount() + (float)points);
      player.getPersistentData().putFloat("xiuxian_talisman_shield_left", (float)points);
      player.getPersistentData().putFloat("xiuxian_talisman_shield_total", player.getAbsorptionAmount());
   }

   public static void activate(ServerPlayer player, TalismanKind kind, boolean enhanced) {
      int travel = enhanced ? 6000 : 3600;
      switch (kind) {
         case ARMOR:
            int duration = enhanced ? 1800 : 1200;
            shield(player, enhanced ? 14 : 10, duration);
            effect(player, MobEffects.DAMAGE_RESISTANCE, duration, 0);
            break;
         case HEAL:
            player.heal(enhanced ? 8.0F : 6.0F);
            effect(player, MobEffects.REGENERATION, enhanced ? 300 : 200, 1);
            player.removeEffect(MobEffects.POISON);
            player.removeEffect(MobEffects.WITHER);
            break;
         case SPEED:
            effect(player, Talismans.SPEED.get(), travel, 0);
            effect(player, MobEffects.JUMP, travel, 0);
            break;
         case SIGHT:
            effect(player, Talismans.SIGHT.get(), 3600, enhanced ? 1 : 0);
            effect(player, MobEffects.NIGHT_VISION, 3600, 0);
            break;
         case WATER:
            effect(player, MobEffects.WATER_BREATHING, travel, 0);
            effect(player, MobEffects.DOLPHINS_GRACE, travel, 0);
            effect(player, MobEffects.NIGHT_VISION, travel, 0);
      }

      player.serverLevel().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.5, 0.6, 0.5, 0.1);
   }

   private static void effect(LivingEntity player, MobEffect effect, int ticks, int amplifier) {
      player.addEffect(new MobEffectInstance(effect, ticks, amplifier));
   }

   static boolean protectedRock(ServerLevel level, BlockPos pos) {
      if (!level.hasChunkAt(pos)) {
         return true;
      } else {
         BlockState state = level.getBlockState(pos);
         return !ROCKS.contains(state.getBlock()) || state.getDestroySpeed(level, pos) < 0.0F || state.hasBlockEntity() || level.getBlockEntity(pos) != null;
      }
   }

   static boolean breakRocks(ServerPlayer player, BlockPos center) {
      ServerLevel level = player.serverLevel();
      boolean any = false;

      for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
         BlockPos pos = cursor.immutable();
         if (!protectedRock(level, pos)
            && level.mayInteract(player, pos)
            && player.mayBuild()
            && ForgeHooks.onBlockBreakEvent(level, player.gameMode.getGameModeForPlayer(), player, pos) != -1) {
            any |= level.destroyBlock(pos, true, player);
         }
      }

      return any;
   }

   static String direction(BlockPos player, BlockPos target) {
      double angle = Math.atan2((double)(target.getX() - player.getX()), (double)(-(target.getZ() - player.getZ())));
      String[] names = new String[]{"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};
      return names[Math.floorMod((int)Math.round(angle / (Math.PI / 4)), 8)];
   }

   static void scan(ServerPlayer player, int radius) {
      ServerLevel level = player.serverLevel();
      double rangeSquared = (double)(radius * radius);

      for (LivingEntity monster : level.getEntitiesOfClass(
         LivingEntity.class, player.getBoundingBox().inflate((double)radius), e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(player) <= rangeSquared
      )) {
         effect(monster, MobEffects.GLOWING, 60, 0);
      }

      BlockPos core = SpiritVeins.get(level).nearestLoadedCore(level, player.position(), radius);
      if (core != null) {
         player.displayClientMessage(
            Component.translatable(
               "talisman.xiuxian.core",
               Component.translatable("talisman.xiuxian.direction." + direction(player.blockPosition(), core)),
               Component.translatable(
                  "talisman.xiuxian." + ((double)core.getY() > player.getY() + 2.0 ? "above" : ((double)core.getY() < player.getY() - 2.0 ? "below" : "level"))
               ),
               String.format(Locale.ROOT, "%.1f", Math.sqrt(core.getCenter().distanceToSqr(player.position())))
            ),
            true
         );
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void beforeDamage(LivingHurtEvent event) {
      LivingEntity entity = event.getEntity();
      if (entity.getPersistentData().getFloat("xiuxian_talisman_shield_left") > 0.0F) {
         entity.getPersistentData().putFloat("xiuxian_talisman_shield_total", entity.getAbsorptionAmount());
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void afterAbsorption(LivingDamageEvent event) {
      reconcileShield(event.getEntity());
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent event) {
      if (event.phase == Phase.END && event.player instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) {
         MobEffectInstance sight = player.getEffect(Talismans.SIGHT.get());
         if (sight != null && player.tickCount % 40 == 0) {
            scan(player, sight.getAmplifier() > 0 ? 32 : 24);
         }

         if (player.hasEffect(Talismans.SHIELD.get()) && player.tickCount % 10 == 0) {
            player.serverLevel().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 2, 0.4, 0.5, 0.4, 0.0);
         }
      }
   }

   static class Marker extends MobEffect {
      Marker(int color) {
         super(MobEffectCategory.BENEFICIAL, color);
      }
   }

   static class Shield extends TalismanEffects.Marker {
      Shield() {
         super(14334043);
      }

      @Override
      public void removeAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
         TalismanEffects.clearShield(entity);
         super.removeAttributeModifiers(entity, attributes, amplifier);
      }
   }
}
