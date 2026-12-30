package dev.xiuxian;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent.LevelTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck;
import net.minecraftforge.event.level.BlockEvent.BreakEvent;
import net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent;
import net.minecraftforge.event.level.ChunkEvent.Load;
import net.minecraftforge.event.level.ExplosionEvent.Detonate;
import net.minecraftforge.event.level.LevelEvent.Unload;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.Event.Result;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class FormationEvents {
   private static final Map<ServerPlayer, Double> PLAYER_MULTIPLIERS = new WeakHashMap<>();

   @SubscribeEvent
   public static void playerMove(PlayerTickEvent event) {
      if (event.phase == Phase.END && event.player instanceof ServerPlayer player) {
         double var5 = Formations.gathering(player);
         Double previous = PLAYER_MULTIPLIERS.put(player, var5);
         if (previous == null || Double.compare(previous, var5) != 0) {
            Cultivation.sync(player);
         }

         if (player.tickCount % 50 == 0) {
            guardianRecovery(player);
         }
      }
   }

   static boolean guardianRecovery(ServerPlayer player) {
      if (player.isAlive()
         && !FormationIndex.get(player.serverLevel())
            .at(player.blockPosition(), FormationKind.GUARDIAN)
            .stream()
            .noneMatch(plate -> SectAccess.beneficiary(plate, player))) {
         MobEffectInstance effect = player.getEffect(MobEffects.REGENERATION);
         if (effect == null || effect.getAmplifier() == 0 && effect.getDuration() <= 40) {
            player.heal(1.0F);
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   @SubscribeEvent
   public static void levelUnload(Unload event) {
      if (event.getLevel() instanceof ServerLevel server) {
         FormationIndex.unload(server);
      }
   }

   @SubscribeEvent
   public static void chunkLoad(Load event) {
      if (event.getLevel() instanceof ServerLevel server) {
         FormationIndex.get(server).chunkChanged(event.getChunk().getPos(), true);
      }
   }

   @SubscribeEvent
   public static void chunkUnload(net.minecraftforge.event.level.ChunkEvent.Unload event) {
      if (event.getLevel() instanceof ServerLevel server) {
         FormationIndex.get(server).chunkChanged(event.getChunk().getPos(), false);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void placed(EntityPlaceEvent event) {
      if (event.getLevel() instanceof ServerLevel server) {
         FormationIndex.get(server).plantChanged(event.getPos(), false);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void broken(BreakEvent event) {
      if (event.getLevel() instanceof ServerLevel server) {
         FormationIndex.get(server).plantChanged(event.getPos(), true);
      }
   }

   @SubscribeEvent
   public static void tick(LevelTickEvent event) {
      if (event.phase == Phase.END && event.level instanceof ServerLevel level) {
         FormationIndex var8 = FormationIndex.get(level);
         long now = level.getGameTime();
         HashSet usedPlants = new HashSet();

         for (FormationEntity plate : var8.plates()) {
            if (!plate.active()) {
               plate.showActive();
            } else {
               if (now % 20L == 0L) {
                  if (plate.kind() == FormationKind.GATHERING) {
                     plate.growPlants(usedPlants);
                  } else if (plate.kind() == FormationKind.GUARDIAN) {
                     plate.guardPulse();
                  } else {
                     plate.assaultSlow();
                  }
               }

               if (now % 30L == 0L && plate.kind() == FormationKind.ASSAULT) {
                  plate.attackPulse();
               }

               if (now % 40L == 0L) {
                  plate.particles();
               }

               plate.showActive();
            }
         }

         if (now % 20L == 0L) {
            gatheringRecovery(level);
         }

         var8.scanPlants();
      }
   }

   static void gatheringRecovery(ServerLevel level) {
      for (ServerPlayer player : level.players()) {
         if (player.isAlive() && !player.isSpectator() && Cultivation.initiated(player) && Formations.gathering(player) > 1.0) {
            CultivationFoundation.restoreMana(player, 3.0);
         }
      }
   }

   static boolean blocksNatural(ServerLevel level, BlockPos pos, MobSpawnType source, LivingEntity entity) {
      return source == MobSpawnType.NATURAL && entity instanceof Enemy && !FormationIndex.get(level).at(pos, FormationKind.GUARDIAN).isEmpty();
   }

   @SubscribeEvent
   public static void spawn(PositionCheck event) {
      if (blocksNatural(event.getLevel().getLevel(), event.getEntity().blockPosition(), event.getSpawnType(), event.getEntity())) {
         event.setResult(Result.DENY);
      }
   }

   static boolean protectBlock(ServerLevel level, BlockPos pos) {
      for (FormationEntity plate : FormationIndex.get(level).at(pos, FormationKind.GUARDIAN)) {
         if (plate.spend(5.0)) {
            return true;
         }
      }

      return false;
   }

   static void protectExplosion(ServerLevel level, List<BlockPos> affected) {
      Set<FormationEntity> paid = new HashSet<>();
      Set<FormationEntity> failed = new HashSet<>();
      affected.removeIf(pos -> {
         for (FormationEntity plate : FormationIndex.get(level).at(pos, FormationKind.GUARDIAN)) {
            if (paid.contains(plate)) {
               return true;
            }

            if (!failed.contains(plate)) {
               if (plate.spend(5.0)) {
                  paid.add(plate);
                  return true;
               }

               failed.add(plate);
            }
         }

         return false;
      });
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void explosion(Detonate event) {
      if (event.getLevel() instanceof ServerLevel server) {
         protectExplosion(server, event.getAffectedBlocks());
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void destroy(LivingDestroyBlockEvent event) {
      if (event.getEntity() instanceof Enemy && event.getEntity().level() instanceof ServerLevel level && protectBlock(level, event.getPos())) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void enderman(EntityMobGriefingEvent event) {
      if (event.getEntity() instanceof EnderMan
         && event.getEntity().level() instanceof ServerLevel level
         && event.getResult() != Result.DENY
         && (event.getResult() == Result.ALLOW || level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))) {
         for (FormationEntity plate : FormationIndex.get(level).nearby(event.getEntity().blockPosition(), 18)) {
            if (plate.kind() == FormationKind.GUARDIAN
               && plate.scale() > 0
               && plate.bounds().inflate(2.0).contains(event.getEntity().position())
               && plate.active()
               && plate.spend(5.0)) {
               event.setResult(Result.DENY);
               break;
            }
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void endermanPlace(EntityPlaceEvent event) {
      if (event.getEntity() instanceof EnderMan && event.getLevel() instanceof ServerLevel level && protectBlock(level, event.getPos())) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void damage(LivingHurtEvent event) {
      if (event.getEntity().level() instanceof ServerLevel level && event.getEntity() instanceof Enemy) {
         DamageSource source = event.getSource();
         if (!source.is(Formations.DAMAGE)) {
            boolean supported = source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof Player
               || source.getDirectEntity() instanceof TalismanProjectile;
            if (supported
               && source.getEntity() instanceof Player
               && FormationIndex.get(level)
                  .at(event.getEntity().blockPosition(), FormationKind.ASSAULT)
                  .stream()
                  .anyMatch(plate -> plate.hostile(event.getEntity()))) {
               event.setAmount(event.getAmount() * 1.25F);
            }
         }
      }
   }
}
