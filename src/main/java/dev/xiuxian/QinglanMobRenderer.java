package dev.xiuxian;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

public final class QinglanMobRenderer extends MobRenderer<QinglanMob, QinglanMobModel> {
   public QinglanMobRenderer(Context context) {
      super(context, new QinglanMobModel(context.bakeLayer(QinglanMobModel.LAYER)), 0.4F);
   }

   public ResourceLocation getTextureLocation(QinglanMob entity) {
      return new ResourceLocation("xiuxian", "textures/entity/" + entity.kind.id + ".png");
   }

   public void render(QinglanMob entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
      super.render(entity, yaw, partial, pose, buffer, light);
      if (entity.kind == QinglanMob.Kind.SWORD && !entity.isInvisible()) {
         pose.pushPose();
         pose.translate(0.0F, 1.0F, 0.0F);
         pose.mulPose(Axis.YP.rotationDegrees(-entity.yBodyRot));
         pose.translate(-0.65, 0.08 * Math.sin((double)((float)entity.tickCount + partial) * 0.08), 0.0);
         pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
         pose.scale(0.65F, 0.65F, 0.65F);
         Minecraft.getInstance()
            .getItemRenderer()
            .renderStatic(SoulProjectile.sword(), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffer, entity.level(), entity.getId());
         pose.popPose();
      }
   }
}
