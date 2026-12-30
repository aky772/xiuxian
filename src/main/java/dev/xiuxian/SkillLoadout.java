package dev.xiuxian;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;

public final class SkillLoadout {
   public static final int SLOTS = 7;
   public static final int[] DEFAULT_SLOT_KEYS = new int[]{49, 50, 51, 52, 53, 54, 55};
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private final Path file;
   private final Map<String, String[]> layouts = new LinkedHashMap<>();

   public SkillLoadout(Path file) {
      this.file = file;
      this.load();
   }

   public static boolean swordFamily(String family) {
      ManualDefinition manual = ManualDefinition.find(family);
      return manual != null && manual.sword();
   }

   public static boolean compatible(CombatSkills.Skill skill, String family) {
      return family != null && ManualDefinition.find(family) != null && (skill.legacy() ? swordFamily(family) : skill.family().equals(family));
   }

   public static String[] defaults(String family) {
      String[] out = new String[SLOTS];
      Arrays.fill(out, "");
      if (family != null && ManualDefinition.find(family) != null) {
         out[0] = "manual:" + family + ":0";
         out[1] = "manual:" + family + ":1";
         if (swordFamily(family)) {
            out[2] = "legacy:recall";
         }

         return out;
      } else {
         return out;
      }
   }

   public static String[] sanitize(String family, String[] raw) {
      String[] out = new String[SLOTS];
      Arrays.fill(out, "");
      if (family == null || ManualDefinition.find(family) == null) {
         return out;
      } else if (raw == null) {
         return defaults(family);
      } else {
         HashSet<String> seen = new HashSet<>();

         for (int i = 0; i < SLOTS && i < raw.length; i++) {
            String id = raw[i];
            if (id != null && !id.isEmpty() && seen.add(id)) {
               CombatSkills.Skill skill = CombatSkills.byId(id);
               if (skill != null && compatible(skill, family)) {
                  out[i] = id;
               }
            }
         }

         return out;
      }
   }

   public String[] layout(String family) {
      String[] stored = this.layouts.get(family);
      return stored == null ? defaults(family) : (String[])stored.clone();
   }

   public boolean customized(String family) {
      return this.layouts.containsKey(family);
   }

   public int slotOf(String family, String skillId) {
      String[] current = this.layout(family);

      for (int i = 0; i < SLOTS; i++) {
         if (current[i].equals(skillId)) {
            return i;
         }
      }

      return -1;
   }

   public boolean assign(String family, int slot, String skillId) {
      if (slot >= 0 && slot < SLOTS && family != null && ManualDefinition.find(family) != null) {
         CombatSkills.Skill skill = CombatSkills.byId(skillId);
         if (skill != null && compatible(skill, family)) {
            String[] current = this.layout(family);

            for (int i = 0; i < SLOTS; i++) {
               if (current[i].equals(skillId)) {
                  current[i] = "";
               }
            }

            current[slot] = skillId;
            this.layouts.put(family, current);
            this.save();
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean clear(String family, int slot) {
      if (slot >= 0 && slot < SLOTS && family != null && ManualDefinition.find(family) != null) {
         String[] current = this.layout(family);
         current[slot] = "";
         this.layouts.put(family, current);
         this.save();
         return true;
      } else {
         return false;
      }
   }

   public void reset(String family) {
      if (family != null) {
         this.layouts.remove(family);
         this.save();
      }
   }

   private void load() {
      this.layouts.clear();
      if (this.file != null && Files.isRegularFile(this.file)) {
         try {
            label93: {
               try (Reader reader = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
                  JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                  JsonObject saved = root.getAsJsonObject("layouts");
                  if (saved != null) {
                     for (Entry<String, JsonElement> entry : saved.entrySet()) {
                        if (ManualDefinition.find(entry.getKey()) != null && entry.getValue().isJsonArray()) {
                           JsonArray array = entry.getValue().getAsJsonArray();
                           String[] raw = new String[SLOTS];
                           Arrays.fill(raw, "");

                           for (int i = 0; i < SLOTS && i < array.size(); i++) {
                              if (array.get(i).isJsonPrimitive()) {
                                 raw[i] = array.get(i).getAsString();
                              }
                           }

                           this.layouts.put(entry.getKey(), sanitize(entry.getKey(), raw));
                        }
                     }
                     break label93;
                  }
               }

               return;
            }
         } catch (IOException | RuntimeException var11) {
            this.layouts.clear();
         }
      }
   }

   private void save() {
      if (this.file != null) {
         JsonObject root = new JsonObject();
         root.addProperty("version", 1);
         JsonObject saved = new JsonObject();

         for (Entry<String, String[]> entry : this.layouts.entrySet()) {
            JsonArray array = new JsonArray();

            for (String id : entry.getValue()) {
               array.add(id);
            }

            saved.add(entry.getKey(), array);
         }

         root.add("layouts", saved);

         try {
            Path parent = this.file.toAbsolutePath().getParent();
            if (parent != null) {
               Files.createDirectories(parent);
            }

            Files.writeString(this.file, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
         } catch (IOException var10) {
         }
      }
   }
}
