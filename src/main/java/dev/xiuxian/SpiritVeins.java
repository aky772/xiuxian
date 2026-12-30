package dev.xiuxian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent.LevelTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class SpiritVeins extends SavedData {
   private final Map<Long, Map<BlockPos, SpiritVeins.Core>> chunks = new HashMap<>();

   static SpiritVeins get(ServerLevel level) {
      return level.getDataStorage().computeIfAbsent(SpiritVeins::load, SpiritVeins::new, "xiuxian_spirit_veins");
   }

   void add(SpiritVeins.Core core) {
      this.chunks.computeIfAbsent(ChunkPos.asLong(core.pos), k -> new HashMap<>()).putIfAbsent(core.pos, core);
      this.setDirty();
   }

   void remove(BlockPos pos) {
      Map<BlockPos, SpiritVeins.Core> bucket = this.chunks.get(ChunkPos.asLong(pos));
      if (bucket != null) {
         bucket.remove(pos);
         if (bucket.isEmpty()) {
            this.chunks.remove(ChunkPos.asLong(pos));
         }

         this.setDirty();
      }
   }

   private List<SpiritVeins.Core> nearby(BlockPos pos) {
      return this.nearby(pos, 0);
   }

   private List<SpiritVeins.Core> nearby(BlockPos pos, int extraRadius) {
      List<SpiritVeins.Core> result = new ArrayList<>();
      int cx = pos.getX() >> 4;
      int cz = pos.getZ() >> 4;
      int range = (Collections.max(Cultivation.VEIN_RADII.stream().map(v -> v.get()).toList()) + Math.max(0, extraRadius) + 15) / 16;

      for (int x = cx - range; x <= cx + range; x++) {
         for (int z = cz - range; z <= cz + range; z++) {
            Map<BlockPos, SpiritVeins.Core> bucket = this.chunks.get(ChunkPos.asLong(x, z));
            if (bucket != null) {
               result.addAll(bucket.values());
            }
         }
      }

      return result;
   }

   BlockPos nearestLoadedCore(ServerLevel level, Vec3 origin, int radius) {
      BlockPos best = null;
      double distance = (double)(radius * radius);
      int chunksRadius = (radius + 15) / 16;
      BlockPos at = BlockPos.containing(origin);

      for (int x = (at.getX() >> 4) - chunksRadius; x <= (at.getX() >> 4) + chunksRadius; x++) {
         for (int z = (at.getZ() >> 4) - chunksRadius; z <= (at.getZ() >> 4) + chunksRadius; z++) {
            Map<BlockPos, SpiritVeins.Core> bucket = this.chunks.get(ChunkPos.asLong(x, z));
            if (bucket != null) {
               for (SpiritVeins.Core core : bucket.values()) {
                  if (level.hasChunkAt(core.pos) && level.getBlockState(core.pos).is(VeinBlocks.CORE.get())) {
                     double d = core.pos.getCenter().distanceToSqr(origin);
                     if (d <= distance) {
                        distance = d;
                        best = core.pos;
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   double multiplier(Player player) {
      int extra = player.hasEffect(SpiritualFarming.STARLIGHT.get()) ? 8 : 0;
      return this.multiplierAt(player.getX(), player.getY(), player.getZ(), extra);
   }

   double multiplierAt(BlockPos pos) {
      return this.multiplierAt((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5, 0);
   }

   private double multiplierAt(double x, double y, double z, int extraRadius) {
      double best = 1.0;

      for (SpiritVeins.Core core : this.nearby(BlockPos.containing(x, y, z), extraRadius)) {
         if (!(y < (double)core.pos.getY()) && !(y > (double)(core.surface + 16))) {
            double distance = Math.hypot(x - (double)core.pos.getX() - 0.5, z - (double)core.pos.getZ() - 0.5);
            double fraction = Math.max(0.0, 1.0 - distance / (double)(Cultivation.VEIN_RADII.get(core.tier - 1).get() + extraRadius));
            best = Math.max(best, 1.0 + (Cultivation.VEIN_MULTIPLIERS.get(core.tier - 1).get() - 1.0) * fraction);
         }
      }

      return best;
   }

   boolean deplete(BlockPos pos) {
      for (SpiritVeins.Core core : this.nearby(pos)) {
         if (core.ores.containsKey(pos)) {
            core.ores.put(pos, 0);
            this.setDirty();
            return true;
         }
      }

      return false;
   }

   void forget(BlockPos pos) {
      for (SpiritVeins.Core core : this.nearby(pos)) {
         if (core.ores.remove(pos) != null) {
            this.setDirty();
         }
      }
   }

   @SubscribeEvent
   public static void tick(LevelTickEvent event) {
      if (event.phase == Phase.END && event.level instanceof ServerLevel level && level.getGameTime() % 20L == 0L) {
         get(level).regenerate(level);
      }
   }

   void regenerate(ServerLevel level) {
      SpiritVeins data = this;

      for (Map<BlockPos, SpiritVeins.Core> bucket : this.chunks.values()) {
         for (SpiritVeins.Core core : bucket.values()) {
            if (!level.hasChunkAt(core.pos) || level.getBlockState(core.pos).is(VeinBlocks.CORE.get())) {
               Iterator<Entry<BlockPos, Integer>> iterator = core.ores.entrySet().iterator();

               while (iterator.hasNext()) {
                  Entry<BlockPos, Integer> ore = iterator.next();
                  BlockPos pos = ore.getKey();
                  if (level.hasChunkAt(pos)) {
                     BlockState state = level.getBlockState(pos);
                     if (state.is(VeinBlocks.DEPLETED.get()) || state.is(VeinBlocks.DEEP_DEPLETED.get())) {
                        int seconds = ore.getValue() + 1 + (Formations.gathering(level, pos) > 1.0 ? 1 : 0);
                        if (seconds >= Cultivation.VEIN_REGEN_SECONDS.get()) {
                           level.setBlockAndUpdate(
                              pos,
                              (state.is(VeinBlocks.DEEP_DEPLETED.get()) ? CultivationResources.DEEP_ORE : CultivationResources.ORE).get().defaultBlockState()
                           );
                           seconds = 0;
                        }

                        ore.setValue(seconds);
                        data.setDirty();
                     } else if (!state.is(CultivationResources.ORE.get()) && !state.is(CultivationResources.DEEP_ORE.get())) {
                        iterator.remove();
                        data.setDirty();
                     }
                  }
               }
            }
         }
      }
   }

   static SpiritVeins load(CompoundTag tag) {
      SpiritVeins data = new SpiritVeins();

      for (Tag t : tag.getList("cores", 10)) {
         CompoundTag c = (CompoundTag)t;
         int tier = c.getInt("tier");
         if (tier >= 1 && tier <= 3) {
            SpiritVeins.Core core = new SpiritVeins.Core(BlockPos.of(c.getLong("pos")), tier, c.getInt("surface"));

            for (Tag o : c.getList("ores", 10)) {
               CompoundTag n = (CompoundTag)o;
               core.ores.put(BlockPos.of(n.getLong("pos")), n.getInt("seconds"));
            }

            data.add(core);
         }
      }

      return data;
   }

   @Override
   public CompoundTag save(CompoundTag tag) {
      ListTag cores = new ListTag();

      for (Map<BlockPos, SpiritVeins.Core> bucket : this.chunks.values()) {
         for (SpiritVeins.Core core : bucket.values()) {
            CompoundTag c = new CompoundTag();
            c.putLong("pos", core.pos.asLong());
            c.putInt("tier", core.tier);
            c.putInt("surface", core.surface);
            ListTag ores = new ListTag();
            core.ores.forEach((pos, seconds) -> {
               CompoundTag o = new CompoundTag();
               o.putLong("pos", pos.asLong());
               o.putInt("seconds", seconds);
               ores.add(o);
            });
            c.put("ores", ores);
            cores.add(c);
         }
      }

      tag.put("cores", cores);
      return tag;
   }

   static final class Core {
      final BlockPos pos;
      final int tier;
      final int surface;
      final Map<BlockPos, Integer> ores = new HashMap<>();

      Core(BlockPos pos, int tier, int surface) {
         this.pos = pos;
         this.tier = tier;
         this.surface = surface;
      }
   }
}
