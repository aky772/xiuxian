package dev.xiuxian;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

public final class BlenderBeastRenderer extends MobRenderer<SpiritBeast, BlenderBeastRenderer.Model> {
   private static final ResourceLocation WHITE = new ResourceLocation("xiuxian", "textures/entity/blender_white.png");

   public BlenderBeastRenderer(Context context, BeastKind kind) {
      super(context, new BlenderBeastRenderer.Model(kind), 0.4F);
   }

   public ResourceLocation getTextureLocation(SpiritBeast beast) {
      return WHITE;
   }

   private static record ColoredPart(String name, ModelPart part, int color) {
   }

   public static final class Model extends EntityModel<SpiritBeast> {
      private final List<BlenderBeastRenderer.ColoredPart> rendered = new ArrayList<>();

      Model(BeastKind kind) {
         MeshDefinition mesh = new MeshDefinition();
         List<BlenderBeastRenderer.PartName> names = new ArrayList<>();
         int index = 0;

         for (BeastGeometries.Part part : BeastGeometries.get(kind).parts()) {
            String child = "part_" + index++;
            CubeListBuilder cubes = CubeListBuilder.create();

            for (BeastGeometries.Box box : part.boxes()) {
               cubes.texOffs(0, 0).addBox(box.x() - box.w() / 2.0F, box.y() - box.h() / 2.0F, box.z() - box.d() / 2.0F, box.w(), box.h(), box.d());
            }

            mesh.getRoot().addOrReplaceChild(child, cubes, PartPose.offset(part.px(), part.py(), part.pz()));
            names.add(new BlenderBeastRenderer.PartName(child, part.name(), part.color()));
         }

         ModelPart baked = LayerDefinition.create(mesh, 16, 16).bakeRoot();

         for (BlenderBeastRenderer.PartName name : names) {
            this.rendered.add(new BlenderBeastRenderer.ColoredPart(name.name(), baked.getChild(name.child()), name.color()));
         }
      }

      public void setupAnim(SpiritBeast beast, float walk, float amount, float age, float yaw, float pitch) {
         float radians = (float) (Math.PI / 180.0);
         float swing = (float)Math.cos((double)(walk * 0.6662F)) * 1.35F * amount;

         for (BlenderBeastRenderer.ColoredPart colored : this.rendered) {
            ModelPart part = colored.part();
            String var12 = colored.name();
            switch (var12) {
               case "head":
                  part.yRot = yaw * radians;
                  part.xRot = pitch * radians;
                  break;
               case "neck":
                  part.yRot = yaw * radians * 0.45F;
                  part.xRot = pitch * radians * 0.3F;
                  break;
               case "leg_fl":
                  part.xRot = swing;
                  break;
               case "leg_fr":
                  part.xRot = -swing;
                  break;
               case "leg_bl":
                  part.xRot = -swing * 0.8F;
                  break;
               case "leg_br":
                  part.xRot = swing * 0.8F;
                  break;
               case "tail":
                  part.yRot = (float)Math.sin((double)(age * 0.12F)) * 0.22F;
                  part.xRot = (float)Math.cos((double)(age * 0.09F)) * 0.1F;
                  break;
               case "tail1":
                  part.yRot = (float)Math.sin((double)(age * 0.1F)) * 0.18F;
                  break;
               case "tail2":
                  part.yRot = (float)Math.sin((double)(age * 0.1F + 0.9F)) * 0.24F;
                  break;
               case "tail3":
                  part.yRot = (float)Math.sin((double)(age * 0.1F + 1.8F)) * 0.3F;
            }
         }
      }

      @Override
      public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float red, float green, float blue, float alpha) {
         for (BlenderBeastRenderer.ColoredPart colored : this.rendered) {
            int value = colored.color();
            float r = (float)(value >> 16 & 0xFF) / 255.0F;
            float g = (float)(value >> 8 & 0xFF) / 255.0F;
            float b = (float)(value & 0xFF) / 255.0F;
            colored.part().render(pose, buffer, light, overlay, r, g, b, alpha);
         }
      }
   }

   private static record PartName(String child, String name, int color) {
   }
}
