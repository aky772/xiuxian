package dev.xiuxian;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class FlyingSwordRenderer extends EntityRenderer<FlyingSword> {
   private static final Vector3f BLADE_AXIS = new Vector3f(1.0F, 1.0F, 0.0F).normalize();
   private final ItemRenderer items;
   private final WeakHashMap<FlyingSword, FlyingSwordRenderer.Pose> poses = new WeakHashMap<>();

   public FlyingSwordRenderer(Context context) {
      super(context);
      this.items = context.getItemRenderer();
      this.shadowRadius = 0.12F;
   }

   public void render(FlyingSword sword, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
      Vec3 direction = sword.getDeltaMovement();
      if (sword.isGuarding() && sword.getOwner() != null) {
         Vec3 radius = sword.position().subtract(sword.getOwner().position());
         direction = new Vec3(-radius.z, 0.0, radius.x);
      }

      if (direction.lengthSqr() < 1.0E-6) {
         direction = new Vec3(sword.getX() - sword.xOld, sword.getY() - sword.yOld, sword.getZ() - sword.zOld);
      }

      float time = (float)sword.tickCount + partialTick;
      FlyingSwordRenderer.Pose pose = this.poses.get(sword);
      if (direction.lengthSqr() > 1.0E-6) {
         direction = direction.normalize();
         Quaternionf target = new Quaternionf().rotationTo(BLADE_AXIS, new Vector3f((float)direction.x, (float)direction.y, (float)direction.z));
         if (pose == null) {
            pose = new FlyingSwordRenderer.Pose(target, time);
            this.poses.put(sword, pose);
         } else {
            float elapsed = Math.max(0.0F, Math.min(5.0F, time - pose.time));
            pose.rotation.slerp(target, 1.0F - (float)Math.exp((double)(-elapsed) * 0.55));
            pose.time = time;
         }
      }

      stack.pushPose();
      if (pose != null) {
         stack.mulPose(pose.rotation);
      }

      float bank = sword.isGuarding() ? -0.25F : 0.06F * (float)Math.sin((double)time * 0.1);
      stack.mulPose(new Quaternionf().rotationAxis(bank, BLADE_AXIS.x, BLADE_AXIS.y, BLADE_AXIS.z));
      this.items.renderStatic(sword.getItem(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, stack, buffers, sword.level(), sword.getId());
      stack.popPose();
      super.render(sword, yaw, partialTick, stack, buffers, light);
   }

   public ResourceLocation getTextureLocation(FlyingSword sword) {
      return TextureAtlas.LOCATION_BLOCKS;
   }

   private static final class Pose {
      final Quaternionf rotation;
      float time;

      Pose(Quaternionf rotation, float time) {
         this.rotation = rotation;
         this.time = time;
      }
   }
}
