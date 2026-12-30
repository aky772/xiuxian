package dev.xiuxian;

public final class ClientState {
   public static CultivationFoundation.State foundation;
   public static int coreLayer, rest;
   public static int level;
   public static int points;
   public static int required;
   public static int technique;
   public static String sectName = "";
   public static double rate;
   public static double formation = 1.0;
   public static double attackDamage = 1.0;

   public static void clear() {
      foundation = null;
      FoundationBreakthrough.client = new FoundationBreakthrough.State(false, false, false, 0, 0.0, 0);
      sectName = "";
      SpellManuals.client = null;
      coreLayer = rest = level = 0;
      points = 0;
      required = 0;
      attackDamage = 1.0;
      technique = 0;
      rate = 0.0;
      formation = 1.0;
   }

   private ClientState() {
   }
}
