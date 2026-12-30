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

public final class QinglanMobModel extends HierarchicalModel<QinglanMob> {
   public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("xiuxian", "qinglan_patrol"), "main");
   private final ModelPart root;
   private final ModelPart wolf;
   private final ModelPart golem;
   private final ModelPart human;

   public QinglanMobModel(ModelPart root) {
      this.root = root;
      this.wolf = root.getChild("wolf");
      this.golem = root.getChild("golem");
      this.human = root.getChild("human");
   }

   public static LayerDefinition layer() {
      MeshDefinition mesh = new MeshDefinition();
      PartDefinition root = mesh.getRoot();
      PartDefinition wolf = root.addOrReplaceChild(
         "wolf",
         CubeListBuilder.create().texOffs(0, 16).addBox(-4.0F, 12.0F, -6.0F, 8.0F, 7.0F, 12.0F).texOffs(0, 36).addBox(-3.0F, 11.0F, 5.0F, 6.0F, 6.0F, 5.0F),
         PartPose.ZERO
      );
      wolf.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, -4.0F, -4.0F, 8.0F, 7.0F, 7.0F)
            .texOffs(32, 0)
            .addBox(-3.0F, -1.0F, -8.0F, 6.0F, 3.0F, 4.0F)
            .texOffs(48, 0)
            .addBox(-4.0F, -7.0F, -2.0F, 2.0F, 4.0F, 2.0F)
            .addBox(2.0F, -7.0F, -2.0F, 2.0F, 4.0F, 2.0F),
         PartPose.offset(0.0F, 12.0F, -6.0F)
      );

      for (int i = 0; i < 4; i++) {
         wolf.addOrReplaceChild(
            "leg" + i,
            CubeListBuilder.create().texOffs(40, 20).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F),
            PartPose.offset(i % 2 == 0 ? -2.5F : 2.5F, 18.0F, i < 2 ? -4.0F : 4.0F)
         );
      }

      PartDefinition golem = root.addOrReplaceChild(
         "golem", CubeListBuilder.create().texOffs(0, 16).addBox(-6.0F, 2.0F, -3.0F, 12.0F, 14.0F, 6.0F), PartPose.ZERO
      );
      golem.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -7.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.offset(0.0F, 2.0F, 0.0F));

      for (String side : new String[]{"left", "right"}) {
         int sign = side.equals("left") ? 1 : -1;
         golem.addOrReplaceChild(
            side + "_arm",
            CubeListBuilder.create().texOffs(36, 0).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 15.0F, 5.0F),
            PartPose.offset((float)(sign * 8), 3.0F, 0.0F)
         );
         golem.addOrReplaceChild(
            side + "_leg",
            CubeListBuilder.create().texOffs(40, 24).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F),
            PartPose.offset((float)(sign * 3), 16.0F, 0.0F)
         );
      }

      PartDefinition human = root.addOrReplaceChild(
         "human", CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F), PartPose.ZERO
      );
      human.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.ZERO);

      for (String side : new String[]{"left", "right"}) {
         int sign = side.equals("left") ? 1 : -1;
         human.addOrReplaceChild(
            side + "_arm",
            CubeListBuilder.create().texOffs(40, 16).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset((float)(sign * 6), 2.0F, 0.0F)
         );
         human.addOrReplaceChild(
            side + "_leg",
            CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset((float)(sign * 2), 12.0F, 0.0F)
         );
      }

      return LayerDefinition.create(mesh, 64, 64);
   }

   @Override
   public ModelPart root() {
      return this.root;
   }

   public void setupAnim(QinglanMob entity, float limb, float amount, float age, float yaw, float pitch) {
      this.wolf.visible = entity.kind == QinglanMob.Kind.WOLF;
      this.golem.visible = entity.kind == QinglanMob.Kind.GOLEM;
      this.human.visible = !this.wolf.visible && !this.golem.visible;
      ModelPart body = this.wolf.visible ? this.wolf : (this.golem.visible ? this.golem : this.human);
      ModelPart head = body.getChild("head");
      head.yRot = yaw * (float) Math.PI / 180.0F;
      head.xRot = pitch * (float) Math.PI / 180.0F;
      if (this.wolf.visible) {
         for (int i = 0; i < 4; i++) {
            this.wolf.getChild("leg" + i).xRot = (float)Math.cos((double)limb * 0.666 + (i % 3 == 0 ? Math.PI : 0.0)) * amount;
         }

         head.xRot = head.xRot + (entity.casting() ? 0.3F : 0.0F);
      } else {
         body.getChild("left_leg").xRot = (float)Math.cos((double)limb * 0.666) * amount;
         body.getChild("right_leg").xRot = -((float)Math.cos((double)limb * 0.666)) * amount;
         body.getChild("left_arm").xRot = entity.casting() ? -1.6F : -((float)Math.cos((double)limb * 0.666)) * amount * 0.6F;
         body.getChild("right_arm").xRot = entity.casting() ? -1.6F : (float)Math.cos((double)limb * 0.666) * amount * 0.6F;
      }
   }
}
