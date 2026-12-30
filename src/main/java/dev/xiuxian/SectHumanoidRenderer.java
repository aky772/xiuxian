package dev.xiuxian;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

public final class SectHumanoidRenderer<T extends Mob> extends HumanoidMobRenderer<T, HumanoidModel<T>> {
   public SectHumanoidRenderer(Context context) {
      super(context, model(0.0F, 64), 0.4F);
      this.addLayer(new HumanoidArmorLayer<>(this, model(0.5F, 32), model(1.0F, 32), context.getModelManager()));
   }

   private static <T extends LivingEntity> HumanoidModel<T> model(float inflation, int height) {
      return new HumanoidModel<>(LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(inflation), 0.0F), 64, height).bakeRoot());
   }

   public ResourceLocation getTextureLocation(T entity) {
      String role = entity instanceof DemonicCultivator evil
         ? (evil.elder() ? "demonic_elder" : "demonic_cultivator")
         : (
            entity instanceof SpiritMerchant
               ? "spirit_merchant"
               : (
                  entity instanceof TrialOpponent
                     ? "guard"
                     : (entity instanceof SectCultivator npc ? (npc.slot() == 0 ? "master" : (npc.slot() == 1 ? "deacon" : "guard")) : "disciple")
               )
         );
      return new ResourceLocation("xiuxian", "textures/entity/sect_" + role + ".png");
   }
}
