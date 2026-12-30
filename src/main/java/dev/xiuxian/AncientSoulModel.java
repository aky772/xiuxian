package dev.xiuxian;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

public final class AncientSoulModel extends HierarchicalModel<AncientSoul> {
   public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("xiuxian", "ancient_soul"), "main");
   private final ModelPart root;
   private final ModelPart head;
   private final ModelPart left;
   private final ModelPart right;
   private final ModelPart robe;
   private final ModelPart halo;

   public AncientSoulModel(ModelPart baked) {
      this.root = baked.getChild("soul");
      this.head = this.root.getChild("head");
      this.left = this.root.getChild("left_arm");
      this.right = this.root.getChild("right_arm");
      this.robe = this.root.getChild("robe");
      this.halo = this.head.getChild("halo");
   }

   public static LayerDefinition layer() {
      MeshDefinition mesh = new MeshDefinition();
      PartDefinition root = mesh.getRoot().addOrReplaceChild("soul", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F).texOffs(32, 20).addBox(-4.0F, -10.0F, -2.0F, 8.0F, 2.0F, 4.0F),
         PartPose.ZERO
      );
      head.addOrReplaceChild(
         "halo",
         CubeListBuilder.create()
            .texOffs(0, 52)
            .addBox(-6.0F, -7.0F, 4.0F, 12.0F, 1.0F, 1.0F)
            .addBox(-6.0F, 4.0F, 4.0F, 12.0F, 1.0F, 1.0F)
            .texOffs(28, 45)
            .addBox(-6.0F, -6.0F, 4.0F, 1.0F, 10.0F, 1.0F)
            .addBox(5.0F, -6.0F, 4.0F, 1.0F, 10.0F, 1.0F),
         PartPose.ZERO
      );
      root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-4.0F, 0.0F, -2.5F, 8.0F, 12.0F, 5.0F), PartPose.ZERO);
      root.addOrReplaceChild(
         "right_arm", CubeListBuilder.create().texOffs(32, 0).addBox(-6.0F, -2.0F, -3.0F, 6.0F, 12.0F, 6.0F), PartPose.offset(-4.0F, 2.0F, 0.0F)
      );
      root.addOrReplaceChild(
         "left_arm", CubeListBuilder.create().texOffs(32, 0).mirror().addBox(0.0F, -2.0F, -3.0F, 6.0F, 12.0F, 6.0F), PartPose.offset(4.0F, 2.0F, 0.0F)
      );
      PartDefinition robe = root.addOrReplaceChild("robe", CubeListBuilder.create().texOffs(0, 34).addBox(-6.0F, 8.0F, -4.0F, 12.0F, 9.0F, 8.0F), PartPose.ZERO);
      robe.addOrReplaceChild(
         "front_hem",
         CubeListBuilder.create().texOffs(40, 32).addBox(-6.0F, 17.0F, -4.0F, 4.0F, 6.0F, 2.0F).addBox(2.0F, 17.0F, -4.0F, 4.0F, 7.0F, 2.0F),
         PartPose.ZERO
      );
      robe.addOrReplaceChild(
         "back_hem",
         CubeListBuilder.create().texOffs(40, 32).addBox(-5.0F, 17.0F, 2.0F, 3.0F, 7.0F, 2.0F).addBox(1.0F, 17.0F, 2.0F, 4.0F, 5.0F, 2.0F),
         PartPose.ZERO
      );
      return LayerDefinition.create(mesh, 64, 64);
   }

   @Override
   public ModelPart root() {
      return this.root;
   }

   public void setupAnim(AncientSoul entity, float limb, float amount, float age, float yaw, float pitch) {
      this.root.y = -2.0F + (float)Math.sin((double)age * 0.09) * 1.2F;
      this.head.yRot = yaw * (float) Math.PI / 180.0F;
      this.head.xRot = pitch * (float) Math.PI / 180.0F;
      float cast = entity.casting() ? 1.0F : 0.0F;
      this.right.zRot = 0.22F;
      this.left.zRot = -0.22F;
      this.right.xRot = -cast * 1.25F + (float)Math.sin((double)age * 0.06) * 0.06F;
      this.left.xRot = -cast * 1.25F - (float)Math.sin((double)age * 0.06) * 0.06F;
      this.robe.xRot = (float)Math.sin((double)age * 0.045) * 0.025F;
      this.halo.zRot = age * 0.012F;
   }
}
