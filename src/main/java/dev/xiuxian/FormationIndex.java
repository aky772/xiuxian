package dev.xiuxian;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

final class FormationIndex {
   private static final Map<ServerLevel, FormationIndex> LEVELS = new IdentityHashMap<>();
   private final ServerLevel level;
   private final Map<Long, Map<BlockPos, FormationEntity>> buckets = new HashMap<>();
   private final Map<BlockPos, Set<FormationEntity>> flagUsers = new HashMap<>();
   private final Set<Long> unloadedChunks = new HashSet<>();
   private int scanTurn;

   static FormationIndex get(ServerLevel level) {
      return LEVELS.computeIfAbsent(level, FormationIndex::new);
   }

   static void unload(ServerLevel level) {
      LEVELS.remove(level);
   }

   private FormationIndex(ServerLevel level) {
      this.level = level;
   }

   boolean loaded(BlockPos pos) {
      return !this.unloadedChunks.contains(ChunkPos.asLong(pos)) && this.level.hasChunkAt(pos);
   }

   void add(FormationEntity plate) {
      BlockPos pos = plate.getBlockPos();
      Map<BlockPos, FormationEntity> bucket = this.buckets.computeIfAbsent(ChunkPos.asLong(pos), k -> new HashMap<>());
      if (bucket.get(pos) != plate) {
         if (bucket.containsKey(pos)) {
            this.remove(pos);
         }

         this.buckets.computeIfAbsent(ChunkPos.asLong(pos), k -> new HashMap<>()).put(pos, plate);

         for (BlockPos flag : this.candidates(pos)) {
            this.flagUsers.computeIfAbsent(flag, k -> new HashSet<>()).add(plate);
         }
      }
   }

   void remove(BlockPos pos) {
      Map<BlockPos, FormationEntity> bucket = this.buckets.get(ChunkPos.asLong(pos));
      if (bucket != null) {
         FormationEntity removed = bucket.remove(pos);
         if (bucket.isEmpty()) {
            this.buckets.remove(ChunkPos.asLong(pos));
         }

         if (removed != null) {
            for (BlockPos flag : this.candidates(pos)) {
               Set<FormationEntity> users = this.flagUsers.get(flag);
               if (users != null) {
                  users.remove(removed);
                  if (users.isEmpty()) {
                     this.flagUsers.remove(flag);
                  }
               }
            }

            this.unloadedChunks.removeIf(id -> this.flagUsers.keySet().stream().noneMatch(flagx -> ChunkPos.asLong(flagx) == id));
         }
      }
   }

   private List<BlockPos> candidates(BlockPos pos) {
      ArrayList<BlockPos> result = new ArrayList<>(24);

      for (int r : new int[]{4, 8}) {
         for (Direction d : Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy++) {
               result.add(pos.relative(d, r).offset(0, dy, 0));
            }
         }
      }

      return result;
   }

   void flagChanged(BlockPos flag) {
      Set<FormationEntity> users = this.flagUsers.get(flag);
      if (users != null) {
         for (FormationEntity plate : List.copyOf(users)) {
            plate.flagChanged();
         }
      }
   }

   void chunkChanged(ChunkPos chunk, boolean loading) {
      long id = chunk.toLong();
      if (loading) {
         this.unloadedChunks.remove(id);
      } else if (this.flagUsers.keySet().stream().anyMatch(pos -> ChunkPos.asLong(pos) == id)) {
         this.unloadedChunks.add(id);
      }

      if (!loading) {
         Map<BlockPos, FormationEntity> bucket = this.buckets.get(id);
         if (bucket != null) {
            for (BlockPos pos : List.copyOf(bucket.keySet())) {
               this.remove(pos);
            }
         }
      }

      for (int x = chunk.x - 1; x <= chunk.x + 1; x++) {
         for (int z = chunk.z - 1; z <= chunk.z + 1; z++) {
            Map<BlockPos, FormationEntity> bucket = this.buckets.get(ChunkPos.asLong(x, z));
            if (bucket != null) {
               for (FormationEntity plate : List.copyOf(bucket.values())) {
                  plate.invalidate();
               }
            }
         }
      }
   }

   List<FormationEntity> plates() {
      ArrayList<FormationEntity> result = new ArrayList<>();

      for (Map<BlockPos, FormationEntity> bucket : this.buckets.values()) {
         result.addAll(bucket.values());
      }

      return result;
   }

   List<FormationEntity> nearby(BlockPos pos) {
      return this.nearby(pos, 16);
   }

   List<FormationEntity> nearby(BlockPos pos, int radius) {
      ArrayList<FormationEntity> result = new ArrayList<>();

      for (int x = pos.getX() - radius >> 4; x <= pos.getX() + radius >> 4; x++) {
         for (int z = pos.getZ() - radius >> 4; z <= pos.getZ() + radius >> 4; z++) {
            Map<BlockPos, FormationEntity> bucket = this.buckets.get(ChunkPos.asLong(x, z));
            if (bucket != null) {
               result.addAll(bucket.values());
            }
         }
      }

      result.sort(Comparator.comparingLong(p -> p.getBlockPos().asLong()));
      return result;
   }

   List<FormationEntity> at(BlockPos pos, FormationKind kind) {
      ArrayList<FormationEntity> result = new ArrayList<>();

      for (FormationEntity plate : this.nearby(pos)) {
         if (plate.kind() == kind && plate.scale() > 0 && plate.contains(pos) && plate.active()) {
            result.add(plate);
         }
      }

      return result;
   }

   void plantChanged(BlockPos pos, boolean removing) {
      for (FormationEntity plate : this.nearby(pos)) {
         if (plate.kind() == FormationKind.GATHERING) {
            plate.plantChanged(pos, removing);
         }
      }
   }

   int scanPlants() {
      List<FormationEntity> all = this.plates().stream().filter(p -> p.kind() == FormationKind.GATHERING && p.scanPending() && p.active()).toList();
      if (all.isEmpty()) {
         return 0;
      } else {
         int remaining = 1024;
         int attempts = 16;

         while (remaining > 0 && attempts-- > 0) {
            FormationEntity plate = all.get(Math.floorMod(this.scanTurn++, all.size()));
            remaining -= plate.scanPlants(Math.min(64, remaining));
         }

         return 1024 - remaining;
      }
   }
}
