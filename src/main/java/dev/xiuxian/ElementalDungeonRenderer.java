package dev.xiuxian;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ElementalDungeonRenderer extends MobRenderer<ElementalDungeonMob, ElementalDungeonRenderer.Model> {
   public ElementalDungeonRenderer(Context c) {
      super(c, new ElementalDungeonRenderer.Model(c), 0.4F);
   }

   public ResourceLocation getTextureLocation(ElementalDungeonMob e) {
      return new ResourceLocation("xiuxian", "textures/entity/" + e.kind.id + ".png");
   }

   public void render(ElementalDungeonMob e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
      super.render(e, yaw, partial, pose, buffers, light);
      if (!e.isInvisible() && (e.kind == QinglanMob.Kind.SWORD || e.kind == QinglanMob.Kind.TALISMAN)) {
         ItemStack item = e.kind == QinglanMob.Kind.SWORD
            ? SoulProjectile.sword()
            : new ItemStack(
               e.dungeon == DungeonKind.CANG_LAN ? Items.HEART_OF_THE_SEA : (e.dungeon == DungeonKind.CHI_XIAO ? Items.BLAZE_POWDER : Items.AMETHYST_SHARD)
            );
         pose.pushPose();
         pose.translate(0.0F, 1.0F, 0.0F);
         pose.mulPose(Axis.YP.rotationDegrees(-e.yBodyRot));
         pose.translate(-0.6, 0.06 * Math.sin((double)((float)e.tickCount + partial) * 0.08), 0.0);
         pose.scale(0.65F, 0.65F, 0.65F);
         Minecraft.getInstance()
            .getItemRenderer()
            .renderStatic(item, ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffers, e.level(), e.getId());
         pose.popPose();
      }
   }

   static final class Model extends EntityModel<ElementalDungeonMob> {
      final QinglanMobModel delegate;
      DungeonKind dungeon = DungeonKind.CANG_LAN;

      Model(Context c) {
         this.delegate = new QinglanMobModel(c.bakeLayer(QinglanMobModel.LAYER));
      }

      public void setupAnim(ElementalDungeonMob e, float limb, float amount, float age, float yaw, float pitch) {
         this.dungeon = e.dungeon;
         this.delegate.setupAnim((QinglanMob)e, limb, amount, age, yaw, pitch);
      }

      @Override
      public void renderToBuffer(PoseStack p, VertexConsumer out, int light, int overlay, float r, float g, float b, float a) {
         float red = this.dungeon == DungeonKind.CANG_LAN ? 0.5F : (this.dungeon == DungeonKind.CHI_XIAO ? 1.0F : 0.8F);
         float green = this.dungeon == DungeonKind.CHI_XIAO ? 0.5F : 0.85F;
         float blue = this.dungeon == DungeonKind.CHI_XIAO ? 0.35F : 1.0F;
         this.delegate.renderToBuffer(p, out, light, overlay, r * red, g * green, b * blue, a);
      }
   }
}
