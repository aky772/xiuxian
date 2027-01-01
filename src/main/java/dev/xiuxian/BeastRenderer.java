package dev.xiuxian;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

public class BeastRenderer extends MobRenderer<SpiritBeast, BeastRenderer.Model> {
   private final ResourceLocation texture;

   public BeastRenderer(Context context, BeastKind kind) {
      super(context, new BeastRenderer.Model(kind), kind.width * 0.45F);
      this.texture = new ResourceLocation("xiuxian", "textures/entity/" + kind.id + ".png");
   }

   protected void scale(SpiritBeast beast, PoseStack pose, float partial) {
      if (beast.kind == BeastKind.KING) {
         pose.scale(1.6F, 1.6F, 1.6F);
      }
   }

   public ResourceLocation getTextureLocation(SpiritBeast beast) {
      return this.texture;
   }

   protected float getWhiteOverlayProgress(SpiritBeast beast, float partial) {
      return beast.phase() == 1 ? 0.5F : 0.0F;
   }

   static class Model extends EntityModel<SpiritBeast> {
      final ModelPart root;
      final ModelPart head;
      final BeastKind kind;

      static void box(PartDefinition root, String name, float x, float y, float z, int w, int h, int d) {
         root.addOrReplaceChild(
            name,
            CubeListBuilder.create()
               .texOffs(
                  name.startsWith("fang") ? 0 : (name.equals("horn") ? 8 : (name.startsWith("tusk") ? 16 : 0)),
                  !name.startsWith("fang") && !name.equals("horn") && !name.startsWith("tusk")
                     ? (name.startsWith("petal") ? 50 : name.equals("armor") ? 40 : (name.equals("head") ? 24 : 0))
                     : 44
               )
               .addBox((float)(-w) / 2.0F, (float)(-h) / 2.0F, (float)(-d) / 2.0F, (float)w, (float)h, (float)d),
            PartPose.offset(x, y, z)
         );
      }

      static LayerDefinition layer(BeastKind kind) {
         MeshDefinition mesh = new MeshDefinition();
         PartDefinition root = mesh.getRoot();
         if(kind==BeastKind.PEACH){
            box(root,"head",0,7,0,9,8,8);
            box(root,"body",0,15,0,6,9,5);
            box(root,"armor",0,19,0,10,4,8);
            for(int side:new int[]{-1,1}){
               box(root,"branch"+side,side*6,4,0,4,3,3);
               box(root,"petal"+side,side*6,2,0,5,4,5);
               box(root,"leg_"+side+"_0",side*4,14,0,3,7,3);
               box(root,"leg_"+side+"_1",side*2,22,0,3,4,3);
            }
            return LayerDefinition.create(mesh,64,64);
         }
         boolean snake = kind == BeastKind.VIPER || kind == BeastKind.PYTHON || kind == BeastKind.BONE_SERPENT;
         int bodyW = kind == BeastKind.KING ? 14 : (kind == BeastKind.PYTHON ? 12 : (kind == BeastKind.VIPER ? 5 : (kind == BeastKind.RABBIT ? 6 : 10)));
         int bodyH = snake ? 4 : (kind == BeastKind.SPIDER ? 5 : 8);
         int bodyD = snake ? 14 : (kind == BeastKind.EAGLE ? 7 : 12);
         box(root, "body", 0.0F, 18.0F, 0.0F, bodyW, bodyH, bodyD);
         box(
            root,
            "head",
            0.0F,
            kind == BeastKind.PYTHON ? 9.0F : (snake ? 17.0F : (kind == BeastKind.RABBIT ? 14.0F : 15.0F)),
            (float)(-bodyD) / 2.0F - 3.0F,
            kind == BeastKind.RABBIT ? 5 : 7,
            6,
            6
         );
         if (kind == BeastKind.PYTHON) {
            box(root, "neck", 0.0F, 14.0F, -9.0F, 8, 10, 7);
         }

         if (snake) {
            box(root, "tail", 0.0F, 20.0F, (float)bodyD / 2.0F + 5.0F, 5, 3, 10);
         } else if (kind == BeastKind.EAGLE) {
            box(root, "left_wing", 10.0F, 16.0F, 0.0F, 14, 1, 6);
            box(root, "right_wing", -10.0F, 16.0F, 0.0F, 14, 1, 6);
            box(root, "beak", 0.0F, 16.0F, -9.0F, 3, 2, 4);
            box(root, "tail", 0.0F, 18.0F, 7.0F, 6, 1, 7);
         } else {
            int pairs = kind == BeastKind.SPIDER ? 4 : 2;

            for (int side = -1; side <= 1; side += 2) {
               for (int i = 0; i < pairs; i++) {
                  box(
                     root,
                     "leg_" + side + "_" + i,
                     (float)side * (kind == BeastKind.SPIDER ? 9.0F : (float)bodyW / 2.0F - 1.0F),
                     kind == BeastKind.SPIDER ? 21.0F : 22.0F,
                     (float)(-4 + i * (pairs == 4 ? 3 : 8)),
                     kind == BeastKind.SPIDER ? 10 : 3,
                     kind == BeastKind.SPIDER ? 2 : 5,
                     3
                  );
               }
            }
         }

         if (kind == BeastKind.RABBIT) {
            box(root, "ear_l", 2.0F, 8.0F, -8.0F, 2, 9, 2);
            box(root, "ear_r", -2.0F, 8.0F, -8.0F, 2, 9, 2);
            box(root, "horn", 0.0F, 9.0F, -10.0F, 1, 5, 1);
         }

         if (kind == BeastKind.BOAR || kind == BeastKind.KING || kind == BeastKind.CINDER_BOAR) {
            box(root, "armor", 0.0F, 12.0F, 0.0F, bodyW + 2, 3, 11);
            box(root, "tusk_l", 4.0F, 16.0F, -10.0F, 2, 5, 2);
            box(root, "tusk_r", -4.0F, 16.0F, -10.0F, 2, 5, 2);
         }

         if (kind == BeastKind.WOLF || kind == BeastKind.ASH_HOUND) {
            box(root, "ear_l", 3.0F, 10.0F, -8.0F, 2, 4, 2);
            box(root, "ear_r", -3.0F, 10.0F, -8.0F, 2, 4, 2);
            box(root, "tail", 0.0F, 15.0F, 9.0F, 3, 3, 7);
            box(root, "fang_l", 2.0F, 18.0F, -10.0F, 1, 3, 1);
            box(root, "fang_r", -2.0F, 18.0F, -10.0F, 1, 3, 1);
         }

         if (kind == BeastKind.LIZARD) {
            for (int i = 0; i < 4; i++) {
               box(root, "crest_" + i, 0.0F, 12.0F, (float)(-3 + i * 3), 2, 5, 2);
            }
         }

         return LayerDefinition.create(mesh, 64, 64);
      }

      Model(BeastKind kind) {
         this.kind = kind;
         this.root = layer(kind).bakeRoot();
         this.head = this.root.getChild("head");
      }

      public void setupAnim(SpiritBeast beast, float walk, float amount, float age, float yaw, float pitch) {
         this.head.yRot = yaw * 0.0174533F;
         this.head.xRot = pitch * 0.0174533F;
         if (this.kind == BeastKind.EAGLE) {
            this.root.getChild("left_wing").zRot = beast.phase() == 2 ? -0.9F : (float)Math.sin((double)age * 0.5) * 0.6F;
            this.root.getChild("right_wing").zRot = beast.phase() == 2 ? 0.9F : -((float)Math.sin((double)age * 0.5)) * 0.6F;
         } else if (this.kind != BeastKind.VIPER && this.kind != BeastKind.PYTHON && this.kind != BeastKind.BONE_SERPENT) {
            for (int side = -1; side <= 1; side += 2) {
               for (int i = 0; i < (this.kind == BeastKind.SPIDER ? 4 : 2); i++) {
                  this.root.getChild("leg_" + side + "_" + i).xRot = (float)Math.cos((double)walk * 0.8 + (double)i * Math.PI + (double)side) * amount * 0.7F;
               }
            }
         } else {
            this.root.getChild("tail").yRot = (float)Math.sin((double)walk * 0.7) * amount;
         }
      }

      @Override
      public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float alpha) {
         this.root.render(pose, buffer, light, overlay, r, g, b, alpha);
      }
   }
}
