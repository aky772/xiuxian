package dev.xiuxian;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public enum DungeonKind {
   XUANYUE("xuanyue"),
   CANG_LAN("canglan"),
   CHI_XIAO("chixiao"),
   WAN_JIAN("wanjian");

   public final String id;
   private final ResourceKey<Level> dimension;

   private DungeonKind(String id) {
      this.id = id;
      this.dimension = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("xiuxian", id + "_realm"));
   }

   public ResourceKey<Level> dimension() {
      return this.dimension;
   }

   public String key(String suffix) {
      return this.id + ".xiuxian." + suffix;
   }

   public Block portal() {
      return this == XUANYUE ? XuanYueContent.PORTAL.get() : DungeonExtensions.PORTALS.get(this).get();
   }

   static DungeonKind byId(String id) {
      if (id.isEmpty()) {
         return XUANYUE;
      } else {
         for (DungeonKind kind : values()) {
            if (kind.id.equals(id)) {
               return kind;
            }
         }

         throw new IllegalArgumentException("Unknown dungeon: " + id);
      }
   }

   static DungeonKind dimension(ResourceKey<Level> key) {
      for (DungeonKind kind : values()) {
         if (kind.dimension.equals(key)) {
            return kind;
         }
      }

      return null;
   }

   static boolean isDungeon(ResourceKey<Level> key) {
      return dimension(key) != null;
   }
}
