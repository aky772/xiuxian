package dev.xiuxian;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;

public record SectContext(UUID id, String dimension, int startX, int startZ, long seed) {
   public static SectContext create(long worldSeed, String dimension, ChunkPos start) {
      String key = worldSeed + ":" + dimension + ":" + start.x + ":" + start.z;
      UUID id = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
      return new SectContext(id, dimension, start.x, start.z, worldSeed ^ id.getMostSignificantBits() ^ id.getLeastSignificantBits());
   }

   public CompoundTag save() {
      CompoundTag tag = new CompoundTag();
      tag.putUUID("Id", this.id);
      tag.putString("Dimension", this.dimension);
      tag.putInt("StartX", this.startX);
      tag.putInt("StartZ", this.startZ);
      tag.putLong("Seed", this.seed);
      return tag;
   }

   public static SectContext load(CompoundTag tag) {
      return !tag.hasUUID("Id")
         ? null
         : new SectContext(tag.getUUID("Id"), tag.getString("Dimension"), tag.getInt("StartX"), tag.getInt("StartZ"), tag.getLong("Seed"));
   }
}
