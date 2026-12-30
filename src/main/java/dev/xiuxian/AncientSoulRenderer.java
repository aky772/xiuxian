package dev.xiuxian;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

public final class AncientSoulRenderer extends MobRenderer<AncientSoul, AncientSoulModel> {
   public AncientSoulRenderer(Context context) {
      super(context, new AncientSoulModel(context.bakeLayer(AncientSoulModel.LAYER)), 0.4F);
      this.addLayer(new AncientSoulRenderer.Glow(this));
   }

   public ResourceLocation getTextureLocation(AncientSoul soul) {
      return new ResourceLocation("xiuxian", "textures/entity/ancient_soul_" + soul.style() + ".png");
   }

   protected RenderType getRenderType(AncientSoul e, boolean visible, boolean translucent, boolean glowing) {
      return !visible && !translucent
         ? (glowing ? RenderType.outline(this.getTextureLocation(e)) : null)
         : RenderType.entityTranslucent(this.getTextureLocation(e));
   }

   public void render(AncientSoul soul, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
      super.render(soul, yaw, partial, pose, buffer, light);
      if (soul.style() == 1 && !soul.isInvisible()) {
         for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.translate(0.0, 1.25, 0.0);
            pose.mulPose(Axis.YP.rotationDegrees(((float)soul.tickCount + partial) * 2.5F + (float)(i * 120)));
            pose.translate(1.05, 0.1 * Math.sin((double)((float)soul.tickCount + partial) * 0.08 + (double)i), 0.0);
            pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
            pose.scale(0.7F, 0.7F, 0.7F);
            Minecraft.getInstance()
               .getItemRenderer()
               .renderStatic(
                  SoulProjectile.sword(), ItemDisplayContext.GROUND, 15728880, OverlayTexture.NO_OVERLAY, pose, buffer, soul.level(), soul.getId() + i
               );
            pose.popPose();
         }
      }
   }

   private static class Glow extends RenderLayer<AncientSoul, AncientSoulModel> {
      Glow(AncientSoulRenderer parent) {
         super(parent);
      }

      public void render(
         PoseStack pose, MultiBufferSource buffer, int light, AncientSoul soul, float limb, float amount, float partial, float age, float yaw, float pitch
      ) {
         if (!soul.isInvisible()) {
            this.getParentModel()
               .renderToBuffer(
                  pose,
                  buffer.getBuffer(RenderType.eyes(new ResourceLocation("xiuxian", "textures/entity/ancient_soul_" + soul.style() + "_glow.png"))),
                  15728880,
                  OverlayTexture.NO_OVERLAY,
                  1.0F,
                  1.0F,
                  1.0F,
                  1.0F
               );
         }
      }
   }
}
