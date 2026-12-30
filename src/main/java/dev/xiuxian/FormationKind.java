package dev.xiuxian;

import net.minecraft.world.item.ItemStack;

public enum FormationKind {
   GATHERING("gathering_formation_token", 1.0),
   GUARDIAN("guardian_formation_token", 1.0),
   ASSAULT("assault_formation_token", 0.5);

   public final String id;
   public final double upkeep;

   private FormationKind(String id, double upkeep) {
      this.id = id;
      this.upkeep = upkeep;
   }

   public static FormationKind from(ItemStack stack) {
      for (FormationKind kind : values()) {
         if (stack.is(Formations.TOKENS.get(kind).get())) {
            return kind;
         }
      }

      return null;
   }
}
