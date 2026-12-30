package dev.xiuxian;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

final class XuanYueLayout {
   final int width;
   final int height;
   final int depth;
   final int vaultRequires;
   final BlockPos entry;
   final BlockPos hub;
   final BlockPos bossSpawn;
   final BoundingBox bossArena;
   final boolean bossEnabled;
   final List<XuanYueLayout.Group> groups;
   final List<BlockPos> mainGate;
   final List<BlockPos> bossGate;
   final List<BlockPos> vaultGate;
   final List<BlockPos> checkpoints;
   final List<XuanYueLayout.Action> actions;
   final List<XuanYueLayout.Stage> stages;
   final List<XuanYueLayout.Hazard> hazards;
   final int[] requires = new int[3];

   private XuanYueLayout(JsonObject o) {
      JsonArray size = o.getAsJsonArray("size");
      this.width = size.get(0).getAsInt();
      this.height = size.get(1).getAsInt();
      this.depth = size.get(2).getAsInt();
      if (this.width >= 1 && this.width <= 256 && this.depth >= 1 && this.depth <= 256 && this.height >= 8 && this.height <= 64) {
         this.entry = this.pos(o.getAsJsonArray("entry"));
         this.hub = this.pos(o.getAsJsonArray("hub"));
         this.mainGate = this.positions(o, "main_gate");
         this.bossGate = this.positions(o, "boss_gate");
         this.vaultGate = this.positions(o, "vault_gate");
         this.checkpoints = this.positions(o, "checkpoints");
         this.vaultRequires = o.has("vault_requires") ? o.get("vault_requires").getAsInt() : 4;
         JsonArray arena = o.getAsJsonArray("boss_arena");
         BlockPos low = this.pos((new XuanYueLayout.JsonArrayBuilder(arena, 0)).array);
         BlockPos high = this.pos((new XuanYueLayout.JsonArrayBuilder(arena, 3)).array);
         this.bossArena = new BoundingBox(low.getX(), low.getY(), low.getZ(), high.getX(), high.getY(), high.getZ());
         this.bossSpawn = o.has("boss_spawn")
            ? this.pos(o.getAsJsonArray("boss_spawn"))
            : new BlockPos((low.getX() + high.getX()) / 2, low.getY(), (low.getZ() + high.getZ()) / 2);
         this.bossEnabled = o.has("boss_enabled") && o.get("boss_enabled").getAsBoolean();
         ArrayList<XuanYueLayout.Group> list = new ArrayList<>();
         HashSet<String> ids = new HashSet<>();

         for (JsonElement element : o.getAsJsonArray("groups")) {
            JsonObject g = element.getAsJsonObject();
            String id = g.get("id").getAsString();
            int count = g.get("count").getAsInt();
            int branch = g.get("branch").getAsInt();
            if (!ids.add(id) || count < 1 || count > 3 || branch < -1 || branch > 2) {
               throw new IllegalArgumentException("Invalid encounter: " + id);
            }

            list.add(new XuanYueLayout.Group(id, QinglanMob.Kind.valueOf(g.get("kind").getAsString()), count, this.pos(g.getAsJsonArray("pos")), branch));
         }

         this.groups = List.copyOf(list);
         if (o.has("requires")) {
            for (int i = 0; i < 3; i++) {
               this.requires[i] = o.getAsJsonArray("requires").get(i).getAsInt();
               if (this.requires[i] < 0 || this.requires[i] > 7) {
                  throw new IllegalArgumentException("Invalid objective requirement");
               }
            }
         }

         ArrayList<XuanYueLayout.Action> operations = new ArrayList<>();
         if (o.has("actions")) {
            for (JsonElement value : o.getAsJsonArray("actions")) {
               JsonObject a = value.getAsJsonObject();
               String material = a.has("material") ? a.get("material").getAsString() : "minecraft:dark_oak_planks";
               if (!Set.of("minecraft:dark_oak_planks", "minecraft:polished_diorite", "minecraft:quartz_block").contains(material)) {
                  throw new IllegalArgumentException("Invalid bridge material");
               }

               operations.add(new XuanYueLayout.Action(this.positions(a, "remove"), this.positions(a, "bridge"), material));
            }
         }

         while (operations.size() < 3) {
            operations.add(new XuanYueLayout.Action(List.of(), List.of(), "minecraft:dark_oak_planks"));
         }

         if (operations.size() != 3) {
            throw new IllegalArgumentException("Expected three objective actions");
         } else {
            this.actions = List.copyOf(operations);
            ArrayList<XuanYueLayout.Stage> gates = new ArrayList<>();
            if (o.has("stages")) {
               for (JsonElement value : o.getAsJsonArray("stages")) {
                  JsonObject a = value.getAsJsonObject();
                  ArrayList<String> required = new ArrayList<>();

                  for (JsonElement id : a.getAsJsonArray("groups")) {
                     if (!ids.contains(id.getAsString())) {
                        throw new IllegalArgumentException("Unknown stage group");
                     }

                     required.add(id.getAsString());
                  }

                  gates.add(new XuanYueLayout.Stage(required, a.get("seals").getAsInt(), this.positions(a, "blocks")));
               }
            }

            this.stages = List.copyOf(gates);
            ArrayList<XuanYueLayout.Hazard> zones = new ArrayList<>();
            if (o.has("hazards")) {
               for (JsonElement value : o.getAsJsonArray("hazards")) {
                  JsonObject a = value.getAsJsonObject();
                  JsonArray box = a.getAsJsonArray("box");
                  BlockPos min = this.pos((new XuanYueLayout.JsonArrayBuilder(box, 0)).array);
                  BlockPos max = this.pos((new XuanYueLayout.JsonArrayBuilder(box, 3)).array);
                  int period = a.get("period").getAsInt();
                  int strike = a.get("strike").getAsInt();
                  int stop = a.get("stop_bit").getAsInt();
                  float damage = a.get("damage").getAsFloat();
                  String type = a.get("type").getAsString();
                  if (period < 40
                     || strike < 20
                     || strike >= period
                     || stop < 0
                     || stop > 2
                     || damage < 0.0F
                     || damage > 20.0F
                     || !Set.of("fire", "poison", "sword").contains(type)) {
                     throw new IllegalArgumentException("Invalid hazard");
                  }

                  zones.add(
                     new XuanYueLayout.Hazard(
                        new BoundingBox(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ()), type, stop, period, strike, damage
                     )
                  );
               }
            }

            this.hazards = List.copyOf(zones);
         }
      } else {
         throw new IllegalArgumentException("Invalid dungeon dimensions");
      }
   }

   private BlockPos pos(JsonArray a) {
      BlockPos p = new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
      if (p.getX() >= 0 && p.getY() >= 0 && p.getZ() >= 0 && p.getX() < this.width && p.getY() < this.height && p.getZ() < this.depth) {
         return p;
      } else {
         throw new IllegalArgumentException("Dungeon position outside map: " + p);
      }
   }

   private List<BlockPos> positions(JsonObject o, String key) {
      ArrayList<BlockPos> out = new ArrayList<>();
      if (o.has(key)) {
         for (JsonElement p : o.getAsJsonArray(key)) {
            out.add(this.pos(p.getAsJsonArray()));
         }
      }

      return List.copyOf(out);
   }

   static XuanYueLayout load(ResourceManager resources) {
      return load(resources, DungeonKind.XUANYUE);
   }

   static XuanYueLayout load(ResourceManager resources, DungeonKind kind) {
      try {
         XuanYueLayout var3;
         try (BufferedReader reader = resources.openAsReader(new ResourceLocation("xiuxian", kind.id + "_layout.json"))) {
            var3 = new XuanYueLayout(JsonParser.parseReader(reader).getAsJsonObject());
         }

         return var3;
      } catch (RuntimeException | IOException var7) {
         throw new IllegalStateException("Cannot read dungeon layout: " + kind.id, var7);
      }
   }

   static record Action(List<BlockPos> remove, List<BlockPos> bridge, String material) {
   }

   static record Group(String id, QinglanMob.Kind kind, int count, BlockPos pos, int branch) {
   }

   static record Hazard(BoundingBox box, String type, int stopBit, int period, int strike, float damage) {
      boolean warning(long time) {
         int phase = (int)(time % (long)this.period);
         return phase >= this.strike - 20 && phase < this.strike;
      }

      boolean striking(long time) {
         return time % (long)this.period == (long)this.strike;
      }
   }

   private static final class JsonArrayBuilder {
      final JsonArray array = new JsonArray();

      JsonArrayBuilder(JsonArray a, int start) {
         for (int i = 0; i < 3; i++) {
            this.array.add(a.get(start + i));
         }
      }
   }

   static record Stage(List<String> groups, int seals, List<BlockPos> blocks) {
   }
}
