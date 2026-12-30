package dev.xiuxian;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

public final class SectConfig {
   public static final Map<String, SectConfig.Prices> PRICES = new LinkedHashMap<>();
   public static final ForgeConfigSpec SPEC;

   private static void add(Builder b, String key, int price, int limit) {
      b.push(key);
      PRICES.put(key, new SectConfig.Prices(b.defineInRange("price", price, 1, 10000), b.defineInRange("dailyBatches", limit, 0, 10000)));
      b.pop();
   }

   private SectConfig() {
   }

   static {
      Builder b = new Builder();
      b.push("market");
      add(b, "plant", 2, 16);
      add(b, "elixir", 4, 8);
      add(b, "qi_pill", 6, 8);
      add(b, "medicine", 8, 4);
      add(b, "nourishing", 10, 4);
      add(b, "talisman", 8, 8);
      add(b, "enhanced_talisman", 12, 4);
      add(b, "paper", 2, 16);
      add(b, "cinnabar", 2, 16);
      add(b, "spirit_gold", 4, 16);
      add(b, "sword_blank", 12, 4);
      add(b, "helmet_blank", 20, 2);
      add(b, "chest_blank", 32, 2);
      add(b, "legs_blank", 28, 2);
      add(b, "boots_blank", 16, 2);
      add(b, "food", 6, 8);
      add(b, "skill_book", 12, 1);
      add(b, "foundation_manual", 48, 1);
      add(b, "herb_purchase", 1, 16);
      add(b, "plant_purchase", 1, 16);
      add(b, "beast_purchase", 1, 8);
      add(b, "cinnabar_purchase", 1, 8);
      add(b, "dust_purchase", 1, 8);
      add(b, "supplies", 1, 16);
      add(b, "bricks", 1, 32);
      add(b, "iron_pick", 6, 4);
      add(b, "foundation_fruit", 18, 8);
      add(b, "foundation_seed", 72, 1);
      add(b, "foundation_marrow", 54, 4);
      add(b, "foundation_formula", 90, 1);
      add(b, "foundation_pill", 252, 1);
      add(b, "contribution_stone_5", 8, 12);
      add(b, "contribution_stone_2", 20, 2);
      b.pop();
      SPEC = b.build();
   }

   public static record Prices(IntValue price, IntValue quota) {
   }
}
