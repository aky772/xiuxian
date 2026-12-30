package dev.xiuxian;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FoundationSkills {
   public static final List<FoundationSkills.Definition> ALL = load();
   private static final Map<String, FoundationSkills.Definition> BY_ID = index();

   private static Map<String, FoundationSkills.Definition> index() {
      LinkedHashMap<String, FoundationSkills.Definition> map = new LinkedHashMap<>();

      for (FoundationSkills.Definition d : ALL) {
         if (map.put(d.id(), d) != null) {
            throw new IllegalStateException("Duplicate Foundation skill: " + d.id());
         }
      }

      return Map.copyOf(map);
   }

   public static FoundationSkills.Definition find(String family, int page) {
      return BY_ID.get(family + ":" + page);
   }

   public static List<FoundationSkills.Definition> family(String family) {
      return ALL.stream().filter(d -> d.family.equals(family)).sorted(Comparator.comparingInt(FoundationSkills.Definition::page)).toList();
   }

   private static List<FoundationSkills.Definition> load() {
      try {
         List var12;
         try (InputStream input = FoundationSkills.class.getResourceAsStream("/data/xiuxian/foundation_skills.json")) {
            if (input == null) {
               throw new IOException("Missing Foundation skill definitions");
            }

            JsonObject json = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            ArrayList<FoundationSkills.Definition> out = new ArrayList<>();
            HashSet<String> families = new HashSet<>();
            ManualDefinition.BASE.forEach(m -> families.add(m.family()));

            for (JsonElement row : json.getAsJsonArray("skills")) {
               JsonObject d = row.getAsJsonObject();
               FoundationSkills.Definition def = new FoundationSkills.Definition(
                  d.get("family").getAsString(),
                  d.get("page").getAsInt(),
                  d.get("name").getAsString(),
                  d.get("name_en").getAsString(),
                  FoundationSkills.Kind.valueOf(d.get("kind").getAsString()),
                  d.get("element").getAsString(),
                  d.get("required_layer").getAsInt(),
                  d.get("mana").getAsInt(),
                  d.get("cooldown").getAsInt(),
                  d.get("value").getAsFloat(),
                  d.get("radius").getAsFloat(),
                  d.get("duration").getAsInt(),
                  d.get("potency").getAsInt(),
                  FoundationSkills.Debuff.valueOf(d.get("debuff").getAsString()),
                  d.get("art").getAsString(),
                  d.get("description").getAsString(),
                  d.get("description_en").getAsString()
               );
               if (!families.contains(def.family)
                  || def.page < 2
                  || def.page > 29
                  || def.layer < 1
                  || def.layer > 9
                  || def.mana < 0
                  || def.mana > 200
                  || def.cooldown < 10
                  || def.cooldown > 2400
                  || !Float.isFinite(def.value)
                  || def.value < 0.0F
                  || def.value > 100.0F
                  || !Float.isFinite(def.radius)
                  || def.radius < 0.0F
                  || def.radius > 8.0F
                  || def.duration < 0
                  || def.duration > 1200
                  || def.potency < 0
                  || def.potency > 2
                  || !Set.of("金", "木", "水", "火", "土", "冰", "雷", "风", "光").contains(def.element)) {
                  throw new IllegalArgumentException("Invalid Foundation definition: " + def.id());
               }

               out.add(def);
            }

            for (String family : families) {
               List<Integer> pages = out.stream().filter(d -> d.family.equals(family)).map(FoundationSkills.Definition::page).sorted().toList();
               if (pages.isEmpty()) {
                  throw new IllegalArgumentException("Missing Foundation family: " + family);
               }

               for (int i = 0; i < pages.size(); i++) {
                  if (pages.get(i) != i + 2) {
                     throw new IllegalArgumentException("Non-contiguous Foundation pages: " + family);
                  }
               }
            }

            var12 = List.copyOf(out);
         }

         return var12;
      } catch (RuntimeException | IOException var10) {
         throw new IllegalStateException("Cannot load Foundation skill catalogue", var10);
      }
   }

   private FoundationSkills() {
   }

   public static enum Debuff {
      NONE,
      SLOW,
      FREEZE,
      BURN,
      POISON,
      ARMOR_BREAK,
      LIFESTEAL,
      EXECUTE;
   }

   public static record Definition(
      String family,
      int page,
      String name,
      String nameEn,
      FoundationSkills.Kind kind,
      String element,
      int layer,
      int mana,
      int cooldown,
      float value,
      float radius,
      int duration,
      int potency,
      FoundationSkills.Debuff debuff,
      String art,
      String description,
      String descriptionEn
   ) {
      public String id() {
         return this.family + ":" + this.page;
      }

      public String textKey() {
         return "foundation_skill.xiuxian." + this.family + "." + this.page;
      }
   }

   public static enum Kind {
      SWORD,
      SWORD_AREA,
      GUARD,
      DASH,
      RETURN,
      SURGE,
      MAGIC,
      ROOT,
      PULL,
      HEAL,
      RECOVER,
      LINE,
      AREA,
      PUSH,
      CHAIN,
      CLEANSE;
   }
}
