package dev.xiuxian;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

public final class SwordImmortalRenderer extends MobRenderer<SwordImmortalBoss, SwordImmortalModel> {
   public SwordImmortalRenderer(Context c) {
      super(c, new SwordImmortalModel(), 0.45F);
   }

   protected void scale(SwordImmortalBoss e, PoseStack p, float partial) {
      p.scale(1.45F, 1.45F, 1.45F);
   }

   public ResourceLocation getTextureLocation(SwordImmortalBoss e) {
      return new ResourceLocation("xiuxian", "textures/entity/qinglan_sword_immortal.png");
   }
}
