package dev.xiuxian;

import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraftforge.registries.ForgeRegistries;

public enum SectRole {
   PLANT,
   ALCHEMY,
   ARTIFICE,
   TALISMAN,
   LIBRARY,
   COOK,
   GATHER,
   BUILD,
   SERVICE;

   public String key() {
      return "sect.xiuxian.role." + this.name().toLowerCase(Locale.ROOT);
   }

   public static SectRole profession(VillagerProfession profession) {
      ResourceLocation key = ForgeRegistries.VILLAGER_PROFESSIONS.getKey(profession);
      String id = key == null ? "none" : key.getPath();

      return switch (id) {
         case "farmer" -> PLANT;
         case "cleric", "sect_alchemist" -> ALCHEMY;
         case "armorer", "weaponsmith", "sect_artificer" -> ARTIFICE;
         case "cartographer", "sect_scribe" -> TALISMAN;
         case "librarian", "sect_librarian" -> LIBRARY;
         case "butcher", "sect_cook" -> COOK;
         case "fisherman", "fletcher" -> GATHER;
         case "mason", "toolsmith" -> BUILD;
         default -> SERVICE;
      };
   }
}
