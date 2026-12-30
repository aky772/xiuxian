package dev.xiuxian;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

public final class DungeonBossModel extends EntityModel<DungeonBoss> {
   private static final int[][] FACES = new int[][]{{1, 0, 3, 2}, {4, 5, 6, 7}, {0, 4, 7, 3}, {5, 1, 2, 6}, {7, 6, 2, 3}, {0, 1, 5, 4}};
   private static final String[] SIDES = new String[]{"north", "south", "west", "east", "up", "down"};
   private final List<DungeonBossModel.Bone> roots = new ArrayList<>();
   private float age;
   private float walk;
   private float walkAmount;
   private float yaw;
   private float pitch;
   private int attack;
   private int castAge;

   public DungeonBossModel(DungeonKind kind) {
      super(RenderType::entityCutoutNoCull);
      ResourceLocation resource = new ResourceLocation("xiuxian", "geo/dungeon_" + kind.id + ".json");

      try {
         try (BufferedReader reader = Minecraft.getInstance().getResourceManager().openAsReader(resource)) {
            JsonObject data = JsonParser.parseReader(reader).getAsJsonObject();
            HashMap<String, DungeonBossModel.Cube> cubes = new HashMap<>();

            for (JsonElement entry : data.getAsJsonArray("elements")) {
               JsonObject e = entry.getAsJsonObject();
               cubes.put(e.get("uuid").getAsString(), cube(e));
            }

            for (JsonElement entry : data.getAsJsonArray("outliner")) {
               this.roots.add(bone(entry.getAsJsonObject(), cubes));
            }
         }
      } catch (RuntimeException | IOException var11) {
         throw new IllegalStateException("Cannot load supplied dungeon boss geometry", var11);
      }
   }

   private static float[] vector(JsonObject o, String key) {
      JsonArray a = o.getAsJsonArray(key);
      return a == null ? new float[3] : new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
   }

   private static DungeonBossModel.Bone bone(JsonObject o, Map<String, DungeonBossModel.Cube> cubes) {
      ArrayList<DungeonBossModel.Bone> children = new ArrayList<>();
      ArrayList<DungeonBossModel.Cube> geometry = new ArrayList<>();

      for (JsonElement child : o.getAsJsonArray("children")) {
         if (child.isJsonObject()) {
            children.add(bone(child.getAsJsonObject(), cubes));
         } else {
            geometry.add(Objects.requireNonNull(cubes.get(child.getAsString())));
         }
      }

      return new DungeonBossModel.Bone(o.get("name").getAsString(), vector(o, "origin"), vector(o, "rotation"), children, geometry);
   }

   private static DungeonBossModel.Cube cube(JsonObject e) {
      float[] a = vector(e, "from");
      float[] b = vector(e, "to");
      float[] origin = vector(e, "origin");
      float[][] vertices = new float[][]{
         {a[0], a[1], a[2]},
         {b[0], a[1], a[2]},
         {b[0], b[1], a[2]},
         {a[0], b[1], a[2]},
         {a[0], a[1], b[2]},
         {b[0], a[1], b[2]},
         {b[0], b[1], b[2]},
         {a[0], b[1], b[2]}
      };
      ArrayList<DungeonBossModel.Face> faces = new ArrayList<>();

      for (int side = 0; side < 6; side++) {
         JsonObject f = e.getAsJsonObject("faces").getAsJsonObject(SIDES[side]);
         if (f.has("texture") && !f.get("texture").isJsonNull()) {
            JsonArray uv = f.getAsJsonArray("uv");
            float u = uv.get(0).getAsFloat() / 256.0F;
            float v = uv.get(1).getAsFloat() / 256.0F;
            float u1 = uv.get(2).getAsFloat() / 256.0F;
            float v1 = uv.get(3).getAsFloat() / 256.0F;
            float[][] tex = new float[][]{{u, v1}, {u1, v1}, {u1, v}, {u, v}};
            float[][] points = new float[4][3];
            int turn = f.has("rotation") ? Math.floorMod(f.get("rotation").getAsInt() / 90, 4) : 0;
            float[][] rotated = new float[4][2];

            for (int i = 0; i < 4; i++) {
               for (int j = 0; j < 3; j++) {
                  points[i][j] = (vertices[FACES[side][i]][j] - origin[j]) / 16.0F;
               }

               rotated[i] = tex[Math.floorMod(i - turn, 4)];
            }

            Vector3f edge1 = new Vector3f(points[1]).sub(new Vector3f(points[0]));
            Vector3f normal = edge1.cross(new Vector3f(points[2]).sub(new Vector3f(points[0])));
            if (normal.lengthSquared() > 1.0E-10F) {
               faces.add(new DungeonBossModel.Face(points, rotated, normal.normalize()));
            }
         }
      }

      return new DungeonBossModel.Cube(origin, vector(e, "rotation"), faces);
   }

   public void setupAnim(DungeonBoss e, float limb, float amount, float time, float headYaw, float headPitch) {
      this.age = time;
      this.walk = limb;
      this.walkAmount = amount;
      this.yaw = headYaw;
      this.pitch = headPitch;
      this.attack = e.attack();
      this.castAge = e.castAge();
   }

   private static void transform(PoseStack p, float[] origin, float[] parent, float[] rot) {
      p.translate((origin[0] - parent[0]) / 16.0F, (origin[1] - parent[1]) / 16.0F, (origin[2] - parent[2]) / 16.0F);
      p.mulPose(Axis.ZP.rotationDegrees(rot[2]));
      p.mulPose(Axis.YP.rotationDegrees(rot[1]));
      p.mulPose(Axis.XP.rotationDegrees(rot[0]));
   }

   private void renderBone(
      DungeonBossModel.Bone b, float[] parent, PoseStack p, VertexConsumer out, int light, int overlay, float r, float g, float blue, float alpha
   ) {
      p.pushPose();
      transform(p, b.origin, parent, b.rotation);
      if (b.name.equals("head")) {
         p.mulPose(Axis.YP.rotationDegrees(-this.yaw));
         p.mulPose(Axis.XP.rotationDegrees(-this.pitch));
      }

      if (b.name.equals("right_leg") || b.name.equals("left_leg")) {
         p.mulPose(Axis.XP.rotation((float)Math.cos((double)this.walk * 0.6662 + (b.name.equals("left_leg") ? Math.PI : 0.0)) * this.walkAmount * 0.65F));
      }

      if (b.name.equals("right_arm")) {
         p.mulPose(Axis.XP.rotation(this.attack > 0 ? 1.1F : (float)Math.sin((double)this.age * 0.06) * 0.04F));
      }

      if (b.name.equals("left_arm")) {
         p.mulPose(Axis.XP.rotation(this.attack == 3 ? 0.8F : (float)Math.sin((double)this.age * 0.06 + 2.0) * 0.04F));
      }

      if (b.name.equals("stone_hammer") && this.attack > 0) {
         p.mulPose(
            Axis.ZP
               .rotationDegrees(
                  -45.0F * Math.min(1.0F, (float)this.castAge / 24.0F) + (this.castAge > 24 ? 60.0F * Math.min(1.0F, (float)(this.castAge - 24) / 8.0F) : 0.0F)
               )
         );
      }

      if (b.name.equals("floating_censer")) {
         p.translate(0.0, 0.06 * Math.sin((double)this.age * 0.06), 0.0);
         p.mulPose(Axis.YP.rotationDegrees((float)Math.sin((double)this.age * 0.04) * 8.0F));
      }

      if (b.name.equals("water_staff")) {
         p.translate(0.0, this.attack > 0 ? 0.08 : 0.0, 0.0);
         p.mulPose(Axis.ZP.rotationDegrees(this.attack > 0 ? -8.0F : 0.0F));
      }

      if (b.name.equals("pill")) {
         p.translate(0.0, 0.04 * Math.sin((double)this.age * 0.1), 0.0);
         p.mulPose(Axis.YP.rotation(this.age * 0.025F));
      }

      if (b.name.startsWith("flying_sword_")) {
         p.translate(0.0, 0.045 * Math.sin((double)this.age * 0.08 + (double)b.origin[0]), 0.03 * Math.cos((double)this.age * 0.06));
      }

      if (b.name.startsWith("ponytail_lock") || b.name.equals("long_hair") || b.name.equals("short_ponytail") || b.name.equals("water_silk_ribbons")) {
         p.mulPose(Axis.XP.rotation((float)Math.sin((double)this.age * 0.05) * 0.025F));
      }

      if (b.name.startsWith("hair_lock") || b.name.equals("skirt")) {
         p.mulPose(Axis.XP.rotation((float)Math.sin((double)this.age * 0.045) * 0.025F));
      }

      for (DungeonBossModel.Cube c : b.cubes) {
         p.pushPose();
         transform(p, c.origin, b.origin, c.rotation);
         Pose pose = p.last();

         for (DungeonBossModel.Face f : c.faces) {
            for (int i = 0; i < 4; i++) {
               out.vertex(pose.pose(), f.vertices[i][0], f.vertices[i][1], f.vertices[i][2])
                  .color(r, g, blue, alpha)
                  .uv(f.uv[i][0], f.uv[i][1])
                  .overlayCoords(overlay)
                  .uv2(light)
                  .normal(pose.normal(), f.normal.x(), f.normal.y(), f.normal.z())
                  .endVertex();
            }
         }

         p.popPose();
      }

      for (DungeonBossModel.Bone child : b.children) {
         this.renderBone(child, b.origin, p, out, light, overlay, r, g, blue, alpha);
      }

      p.popPose();
   }

   @Override
   public void renderToBuffer(PoseStack p, VertexConsumer out, int light, int overlay, float r, float g, float b, float alpha) {
      p.pushPose();
      p.translate(0.0, 1.5, 0.0);
      p.scale(1.0F, -1.0F, 1.0F);

      for (DungeonBossModel.Bone root : this.roots) {
         this.renderBone(root, new float[3], p, out, light, overlay, r, g, b, alpha);
      }

      p.popPose();
   }

   private static record Bone(String name, float[] origin, float[] rotation, List<DungeonBossModel.Bone> children, List<DungeonBossModel.Cube> cubes) {
   }

   private static record Cube(float[] origin, float[] rotation, List<DungeonBossModel.Face> faces) {
   }

   private static record Face(float[][] vertices, float[][] uv, Vector3f normal) {
   }
}
