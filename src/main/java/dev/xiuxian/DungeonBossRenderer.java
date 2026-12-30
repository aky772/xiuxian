package dev.xiuxian;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

public final class DungeonBossRenderer extends MobRenderer<DungeonBoss, DungeonBossModel> {
   private final DungeonKind kind;

   public DungeonBossRenderer(Context context, DungeonKind kind) {
      super(context, new DungeonBossModel(kind), 0.5F);
      this.kind = kind;
   }

   protected void scale(DungeonBoss e, PoseStack pose, float partial) {
      pose.scale(1.7F, 1.7F, 1.7F);
   }

   public ResourceLocation getTextureLocation(DungeonBoss e) {
      return new ResourceLocation("xiuxian", "textures/entity/dungeon_boss_" + this.kind.id + ".png");
   }
}
