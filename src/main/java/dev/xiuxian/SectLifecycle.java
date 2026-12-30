package dev.xiuxian;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

public final class SectLifecycle {
   private static final ConcurrentMap<SectLifecycle.ChunkKey, LevelChunk> PENDING = new ConcurrentHashMap<>();
   private static final Map<ServerLevel, Set<UUID>> ACTIVE = new IdentityHashMap<>();

   static void queueLoad(ServerLevel level, LevelChunk chunk) {
      PENDING.put(new SectLifecycle.ChunkKey(level, chunk.getPos().toLong()), chunk);
   }

   static void processLoads(ServerLevel level) {
      int budget = 64;

      for (Entry<SectLifecycle.ChunkKey, LevelChunk> entry : PENDING.entrySet()) {
         if (budget <= 0) {
            break;
         }

         SectLifecycle.ChunkKey key = entry.getKey();
         if (key.level() == level) {
            ChunkPos pos = new ChunkPos(key.chunk());
            LevelChunk current = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (current != null && PENDING.remove(key, entry.getValue())) {
               loaded(level, current);
               budget--;
            }
         }
      }
   }

   static void loaded(ServerLevel level, LevelChunk chunk) {
      for (BlockPos pos : List.copyOf(chunk.getBlockEntitiesPos())) {
         if (!chunk.getBlockState(pos).hasBlockEntity()) {
            chunk.removeBlockEntity(pos);
         } else {
            BlockEntity entity = chunk.getBlockEntity(pos);
            if (entity != null) {
               register(level, entity);
            }
         }
      }

      Set<UUID> active = ACTIVE.computeIfAbsent(level, k -> new HashSet<>());
      active.addAll(SectData.get(level).anchors(level, chunk.getPos()));
   }

   static void register(ServerLevel level, BlockEntity entity) {
      CompoundTag forge = entity.getPersistentData();
      SectContext context = SectContext.load(forge.getCompound("SectContext"));
      if (context != null) {
         SectData data = SectData.get(level);
         SectData.Sect sect = data.touch(context);
         BlockState state = entity.getBlockState();
         SectData.PropertyKind kind;
         if (entity instanceof FormationEntity) {
            kind = SectData.PropertyKind.PLATE;
         } else if (entity instanceof SectSoilBlock.SoilEntity) {
            kind = SectData.PropertyKind.FARM;
         } else if (state.is(VeinBlocks.CORE.get())) {
            kind = SectData.PropertyKind.CORE;
         } else {
            kind = SectData.PropertyKind.WORKSTATION;
         }

         data.register(sect, entity.getBlockPos(), kind);
         if (entity instanceof FormationEntity && forge.getBoolean("SectAnchor") && !sect.initialized) {
            data.anchor(sect, entity.getBlockPos());
            sect.initialized = true;

            for (long flag : forge.getLongArray("SectFlags")) {
               data.register(sect, BlockPos.of(flag), SectData.PropertyKind.FLAG);
            }

            data.register(sect, BlockPos.of(forge.getLong("SectDefense")), SectData.PropertyKind.PLATE);
            data.register(sect, BlockPos.of(forge.getLong("SectCore")), SectData.PropertyKind.CORE);
            data.setDirty();
         }

         if (sect.initialized && level.hasChunkAt(sect.anchor)) {
            ACTIVE.computeIfAbsent(level, k -> new HashSet<>()).add(sect.context.id());
         }
      }
   }

   static void unloaded(ServerLevel level, ChunkPos chunk) {
      PENDING.remove(new SectLifecycle.ChunkKey(level, chunk.toLong()));
      Set<UUID> active = ACTIVE.get(level);
      if (active != null) {
         active.removeIf(id -> {
            SectData.Sect s = SectData.get(level).find(id);
            return s == null || new ChunkPos(s.anchor).equals(chunk);
         });
      }
   }

   static void unload(ServerLevel level) {
      ACTIVE.remove(level);
      PENDING.keySet().removeIf(k -> k.level() == level);
   }

   static void tick(ServerLevel level) {
      Set<UUID> active = ACTIVE.get(level);
      if (active != null) {
         SectData data = SectData.get(level);

         for (UUID id : List.copyOf(active)) {
            SectData.Sect sect = data.find(id);
            if (sect != null && level.hasChunkAt(sect.anchor)) {
               long now = level.getGameTime();
               if (sect.lastTick != now) {
                  sect.lastTick = now;
                  sect.loadedTicks++;
                  if (now % 20L == 0L) {
                     data.setDirty();

                     for (int slot = 0; slot < 4; slot++) {
                        if (!sect.npcs.containsKey(slot) && sect.loadedTicks >= sect.replacements.getOrDefault(slot, 0L)) {
                           spawn(level, sect, slot);
                        }
                     }
                  }
               }
            } else {
               active.remove(id);
            }
         }
      }
   }

   static boolean spawn(ServerLevel level, SectData.Sect sect, int slot) {
      if (!sect.npcs.containsKey(slot) && sect.loadedTicks >= sect.replacements.getOrDefault(slot, 0L)) {
         SectCultivator npc = SectContent.CULTIVATOR.get().create(level);
         if (npc == null) {
            return false;
         } else {
            BlockPos center = sect.anchor.offset(slot % 2 == 0 ? -1 : 1, 0, slot < 2 ? 1 : -1);
            BlockPos safe = null;

            label77:
            for (int radius = 0; radius <= 8; radius++) {
               for (int dx = -radius; dx <= radius; dx++) {
                  for (int dz = -radius; dz <= radius; dz++) {
                     for (int dy = 0; dy <= 4; dy++) {
                        BlockPos p = center.offset(dx, dy, dz);
                        if (level.hasChunkAt(p)
                           && level.getBlockState(p).isAir()
                           && level.getBlockState(p.above()).isAir()
                           && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                           safe = p;
                           break label77;
                        }
                     }
                  }
               }
            }

            if (safe == null) {
               sect.replacements.put(slot, sect.loadedTicks + 400L);
               SectData.get(level).setDirty();
               return false;
            } else {
               npc.initialize(sect.context, slot);
               npc.setPos((double)safe.getX() + 0.5, (double)safe.getY(), (double)safe.getZ() + 0.5);
               if (level.noCollision(npc) && level.addFreshEntity(npc)) {
                  sect.npcs.put(slot, npc.getUUID());
                  sect.replacements.remove(slot);
                  SectData.get(level).setDirty();
                  return true;
               } else {
                  if (npc.getUUID().equals(sect.npcs.get(slot))) {
                     sect.npcs.remove(slot);
                  }

                  sect.replacements.put(slot, sect.loadedTicks + 400L);
                  SectData.get(level).setDirty();
                  return false;
               }
            }
         }
      } else {
         return false;
      }
   }

   static void died(SectCultivator npc) {
      SectData.Sect sect = npc.sect();
      if (sect != null && npc.getUUID().equals(sect.npcs.get(npc.slot()))) {
         sect.npcs.remove(npc.slot());
         sect.replacements.put(npc.slot(), sect.loadedTicks + 24000L);
         SectData.get((ServerLevel)npc.level()).setDirty();
      }
   }

   static LivingEntity fighter(ServerLevel level, SectData.Sect sect) {
      for (UUID id : sect.npcs.values()) {
         if (level.getEntity(id) instanceof SectCultivator npc && npc.fighter() && npc.isAlive()) {
            return npc;
         }
      }

      return null;
   }

   static void help(ServerLevel level, SectData.Sect sect, LivingEntity target) {
      if (sect.anchor != null && !(target.position().distanceToSqr(sect.anchor.getCenter()) > 4096.0)) {
         for (UUID id : sect.npcs.values()) {
            Entity var6 = level.getEntity(id);
            if (var6 instanceof SectCultivator) {
               SectCultivator npc = (SectCultivator)var6;
               if (npc.fighter() && npc.validEnemy(target)) {
                  npc.defend(target);
               }
            }
         }
      }
   }

   private SectLifecycle() {
   }

   private static record ChunkKey(ServerLevel level, long chunk) {
   }
}
