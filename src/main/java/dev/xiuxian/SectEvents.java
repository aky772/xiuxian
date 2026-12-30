package dev.xiuxian;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent.LevelTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.event.level.BlockEvent.BreakEvent;
import net.minecraftforge.event.level.ChunkEvent.Load;
import net.minecraftforge.event.level.ChunkEvent.Unload;
import net.minecraftforge.event.level.ExplosionEvent.Detonate;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class SectEvents {
   private static final Set<SectEvents.Removed> REMOVED = new HashSet<>();
   private static final List<SectEvents.Broken> PENDING_BREAKS = new ArrayList<>();

   static void removed(Level world, BlockPos pos, Block original) {
      if (world instanceof ServerLevel level && level.getServer().isSameThread()) {
         SectData.Property property = SectData.get(level).property(level, pos);
         if (property != null) {
            REMOVED.add(new SectEvents.Removed(level, pos.immutable()));
            if (PENDING_BREAKS.stream().noneMatch(p -> p.level == level && p.pos.equals(pos))) {
               PENDING_BREAKS.add(new SectEvents.Broken(level, pos.immutable(), original, null, property));
            }
         }
      }
   }

   @SubscribeEvent
   public static void npcJoin(EntityJoinLevelEvent event) {
      if (event.getLevel() instanceof ServerLevel) {
         if (event.getEntity() instanceof Projectile projectile && projectile.getOwner() instanceof Player owner) {
            projectile.getPersistentData().putUUID("SectResponsible", owner.getUUID());
         }

         if (event.getEntity() instanceof PrimedTnt tnt && tnt.getOwner() instanceof Player owner) {
            tnt.getPersistentData().putUUID("SectResponsible", owner.getUUID());
         }
      }

      if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof SectCultivator npc && npc.isAlive() && npc.sect() != null) {
         SectData.Sect sect = npc.sect();
         UUID previous = sect.npcs.get(npc.slot());
         if (previous != null && !previous.equals(npc.getUUID())) {
            event.setCanceled(true);
         } else {
            sect.npcs.put(npc.slot(), npc.getUUID());
            sect.replacements.remove(npc.slot());
            SectData.get(level).setDirty();
         }
      }
   }

   @SubscribeEvent
   public static void loaded(Load event) {
      if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
         SectLifecycle.queueLoad(level, chunk);
      }
   }

   @SubscribeEvent
   public static void unloaded(Unload event) {
      if (event.getLevel() instanceof ServerLevel level) {
         SectLifecycle.unloaded(level, event.getChunk().getPos());
      }
   }

   @SubscribeEvent
   public static void levelUnload(net.minecraftforge.event.level.LevelEvent.Unload event) {
      if (event.getLevel() instanceof ServerLevel level) {
         SectLifecycle.unload(level);
         PENDING_BREAKS.removeIf(p -> p.level == level);
         REMOVED.removeIf(p -> p.level == level);
      }
   }

   @SubscribeEvent
   public static void tick(LevelTickEvent event) {
      if (event.phase == Phase.END && event.level instanceof ServerLevel level) {
         SectLifecycle.processLoads(level);
         SectLifecycle.tick(level);
         Iterator var7 = PENDING_BREAKS.iterator();

         while (var7.hasNext()) {
            SectEvents.Broken p = (SectEvents.Broken)var7.next();
            if (p.level == level) {
               var7.remove();
               boolean confirmed = REMOVED.remove(new SectEvents.Removed(level, p.pos));
               if (confirmed || level.hasChunkAt(p.pos) && !level.getBlockState(p.pos).is(p.original)) {
                  SectData data = SectData.get(level);
                  if (p.property.kind() != SectData.PropertyKind.FARM && p.player != null) {
                     SectData.Sect sect = data.find(p.property.sect());
                     if (sect != null) {
                        SectRelations.permanent(level, sect, p.player);
                     }
                  }

                  data.destroyed(level, p.pos);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void login(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer p) {
         SectMembership.expelIfNeeded(p);
         SectNetwork.sync(p);
      }
   }

   @SubscribeEvent
   public static void clone(Clone event) {
      Player old = event.getOriginal();
      Player next = event.getEntity();
      CompoundTag tag = CultivationFoundation.data(next);
      CompoundTag before = CultivationFoundation.data(old);

      for (String key : new String[]{"SectId", "LastSectId"}) {
         if (before.hasUUID(key)) {
            tag.putUUID(key, before.getUUID(key));
         }
      }

      CultivationFoundation.save(next, tag);
   }

   @SubscribeEvent
   public static void dimension(PlayerChangedDimensionEvent event) {
      if (event.getEntity() instanceof ServerPlayer p) {
         SectMembership.expelIfNeeded(p);
         SectNetwork.sync(p);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGH
   )
   public static void use(RightClickBlock event) {
      if (event.getEntity() instanceof ServerPlayer p) {
         ServerLevel var3 = p.serverLevel();
         if (!SectAccess.canUse(p, var3, event.getPos()) || !SectAccess.canHarvest(p, var3, event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            p.displayClientMessage(Component.translatable("sect.xiuxian.members_only"), true);
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void breakBlock(BreakEvent event) {
      if (event.getLevel() instanceof ServerLevel level) {
         Player var4 = event.getPlayer();
         SectData.Property property = SectData.get(level).property(level, event.getPos());
         if (SectAccess.canHarvest(var4, level, event.getPos())
            && (property == null || property.kind() != SectData.PropertyKind.FARM || SectAccess.canUse(var4, level, event.getPos()))) {
            if (property != null) {
               PENDING_BREAKS.add(new SectEvents.Broken(level, event.getPos().immutable(), event.getState().getBlock(), var4.getUUID(), property));
            }
         } else {
            event.setCanceled(true);
            var4.displayClientMessage(Component.translatable("sect.xiuxian.members_only"), true);
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void explosion(Detonate event) {
      if (event.getLevel() instanceof ServerLevel level) {
         DamageSource source = event.getExplosion().getDamageSource();
         UUID player = SectRelations.responsibleId(source);

         for (BlockPos pos : List.copyOf(event.getAffectedBlocks())) {
            SectData.Property property = SectData.get(level).property(level, pos);
            if (property != null) {
               PENDING_BREAKS.add(new SectEvents.Broken(level, pos, level.getBlockState(pos).getBlock(), player, property));
            }
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void hurt(LivingDamageEvent event) {
      if (!(event.getAmount() <= 0.0F) && event.getEntity().level() instanceof ServerLevel level) {
         LivingEntity var11 = event.getEntity();
         Player player = SectRelations.responsible(event.getSource());
         UUID offender = SectRelations.responsibleId(event.getSource());
         if (var11 instanceof SectMember && offender != null) {
            Entity direct = event.getSource().getDirectEntity();
            int fireTicks = event.getSource().is(DamageTypeTags.IS_FIRE) || direct instanceof Projectile && direct.isOnFire() ? 125 : 0;
            if (event.getSource().is(DamageTypes.PLAYER_ATTACK) && event.getSource().getEntity() instanceof LivingEntity living) {
               fireTicks = Math.max(fireTicks, EnchantmentHelper.getFireAspect(living) * 80 + 5);
            }

            if (fireTicks > 5) {
               var11.getPersistentData().putUUID("SectFireOwner", offender);
               var11.getPersistentData().putLong("SectFireUntil", level.getGameTime() + (long)fireTicks);
            }
         }

         if (var11 instanceof SectMember member && member.sect() != null && offender != null) {
            Entity source = event.getSource().getDirectEntity();
            SectRelations.hurt(level, member.sect(), offender, source == null ? offender.toString() : source.getUUID().toString());
            if (player instanceof ServerPlayer p) {
               SectMembership.expelIfNeeded(p);
            }

            if (player != null) {
               SectLifecycle.help(level, member.sect(), player);
            }
         }

         if (var11 instanceof SectMember member
            && member.sect() != null
            && event.getSource().getEntity() instanceof LivingEntity aggressor
            && (aggressor instanceof Enemy || offender != null && aggressor instanceof TamableAnimal)) {
            SectLifecycle.help(level, member.sect(), aggressor);
         }

         if (var11 instanceof ServerPlayer victim) {
            UUID id = SectMembership.current(victim);
            SectData.Sect sect = SectData.get(level).find(id);
            if (sect != null
               && event.getSource().getEntity() instanceof LivingEntity living
               && (living instanceof Enemy || living instanceof Player p && sect.account(p.getUUID()).enemy)) {
               SectLifecycle.help(level, sect, living);
            }
         }
      }
   }

   @SubscribeEvent
   public static void fireAttribution(LivingTickEvent event) {
      LivingEntity entity = event.getEntity();
      if (entity instanceof SectMember
         && entity.getPersistentData().hasUUID("SectFireOwner")
         && (
            !entity.isOnFire()
               || entity.isInWaterOrBubble()
               || entity.isInLava()
               || entity.level().getGameTime() > entity.getPersistentData().getLong("SectFireUntil")
         )) {
         entity.getPersistentData().remove("SectFireOwner");
         entity.getPersistentData().remove("SectFireUntil");
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void death(LivingDeathEvent event) {
      if (event.getEntity().level() instanceof ServerLevel level && event.getEntity() instanceof SectMember member && member.sect() != null) {
         UUID player = SectRelations.responsibleId(event.getSource());
         if (player == null
            && event.getSource().is(DamageTypes.ON_FIRE)
            && event.getEntity().getPersistentData().hasUUID("SectFireOwner")
            && event.getEntity().getPersistentData().getLong("SectFireUntil") >= level.getGameTime()) {
            player = event.getEntity().getPersistentData().getUUID("SectFireOwner");
         }

         if (player != null) {
            SectRelations.permanent(level, member.sect(), player);
            if (SectRelations.responsible(event.getSource()) instanceof ServerPlayer p) {
               SectMembership.expelIfNeeded(p);
            }
         }

         if (event.getEntity() instanceof SectCultivator npc) {
            SectLifecycle.died(npc);
         }
      }
   }

   private static record Broken(ServerLevel level, BlockPos pos, Block original, UUID player, SectData.Property property) {
   }

   private static record Removed(ServerLevel level, BlockPos pos) {
   }
}
