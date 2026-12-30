package dev.xiuxian;

public final class SwordPages {
   public static String art(ManualDefinition manual, int page) {
      if (page == 0) {
         return manual.family().equals("piercing_sword") ? "pierce" : "drive";
      } else {
         String var2 = manual.family();

         return switch (var2) {
            case "breeze_sword" -> "step";
            case "stone_sword" -> "guard";
            case "river_sword" -> "combo";
            case "piercing_sword" -> "armor_break";
            case "returning_sword" -> "return_strike";
            case "lone_sword" -> "charge";
            case "radiant_sword_fragment" -> "shadows";
            default -> "sweep";
         };
      }
   }
}
