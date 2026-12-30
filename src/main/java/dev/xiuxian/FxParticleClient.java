package dev.xiuxian;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.RegistryObject;
import org.joml.Vector3f;

@EventBusSubscriber(
   modid = "xiuxian",
   value = {Dist.CLIENT},
   bus = Bus.MOD
)
public final class FxParticleClient {
   private FxParticleClient() {
   }

   @SubscribeEvent
   public static void register(RegisterParticleProvidersEvent event) {
      for (RegistryObject<ParticleType<?>> entry : FxParticles.TYPES.getEntries()) {
         SimpleParticleType type = (SimpleParticleType)entry.get();
         String kind = entry.getId().getPath();
         event.registerSpriteSet(
            type, sprites -> (options, level, x, y, z, xd, yd, zd) -> new FxParticleClient.SpiritParticle(level, x, y, z, xd, yd, zd, sprites, kind)
         );
      }
   }

   private static final class SpiritParticle extends TextureSheetParticle {
      private final boolean slash;
      private final float baseSize;
      private final Vector3f axis;
      private final float stretch;

      SpiritParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, String kind) {
         super(level, x, y, z, xd, yd, zd);
         boolean slash = kind.equals("sword_slash");
         this.slash = slash;
         this.axis = new Vector3f((float)xd, (float)yd, (float)zd);
         if (this.axis.lengthSquared() < 1.0E-6F) {
            this.axis.set(1.0F, 0.15F, 0.0F);
         }

         this.axis.normalize();

         this.stretch = switch (kind) {
            case "thunder" -> 4.0F;
            case "wind" -> 3.6F;
            case "fire", "water" -> 2.8F;
            case "earth", "ice" -> 1.5F;
            default -> 2.2F;
         };
         this.xd = slash ? 0.0 : xd;
         this.yd = slash ? 0.0 : yd;
         this.zd = slash ? 0.0 : zd;
         this.hasPhysics = false;
         this.gravity = 0.0F;
         this.friction = 0.96F;
         this.lifetime = slash ? 10 : 26 + this.random.nextInt(11);
         this.baseSize = slash ? 1.3F : 0.22F + this.random.nextFloat() * 0.08F;
         this.quadSize = this.baseSize;
         this.setSize(3.0F, 3.0F);
         this.roll = slash ? -0.35F + this.random.nextFloat() * 0.3F : this.random.nextFloat() * (float) (Math.PI * 2);
         this.oRoll = this.roll;
         this.pickSprite(sprites);
      }

      @Override
      public void render(VertexConsumer buffer, Camera camera, float partialTick) {
         if (this.slash) {
            super.render(buffer, camera, partialTick);
         } else {
            Vec3 eye = camera.getPosition();
            Vector3f center = new Vector3f(
               (float)(Mth.lerp((double)partialTick, this.xo, this.x) - eye.x),
               (float)(Mth.lerp((double)partialTick, this.yo, this.y) - eye.y),
               (float)(Mth.lerp((double)partialTick, this.zo, this.z) - eye.z)
            );
            float size = this.getQuadSize(partialTick);
            Vector3f reference = Math.abs(this.axis.y) > 0.9F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
            Vector3f side = new Vector3f(this.axis).cross(reference).normalize();
            Vector3f up = new Vector3f(this.axis).cross(side).normalize();
            Vector3f along = new Vector3f(this.axis).mul(size * this.stretch);

            for (int i = 0; i < 3; i++) {
               float angle = this.roll + (float)i * (float) Math.PI / 3.0F;
               Vector3f across = new Vector3f(side).mul((float)Math.cos((double)angle)).fma((float)Math.sin((double)angle), up).mul(size);
               this.sheet(buffer, center, along, across, 0.45F);
            }

            this.sheet(buffer, new Vector3f(center).fma(size * 0.35F, this.axis), new Vector3f(side).mul(size * 0.8F), new Vector3f(up).mul(size * 0.8F), 0.25F);
            this.sheet(buffer, new Vector3f(center).fma(-size * 0.35F, this.axis), new Vector3f(side).mul(size * 0.6F), new Vector3f(up).mul(size * 0.6F), 0.2F);
         }
      }

      private void sheet(VertexConsumer buffer, Vector3f center, Vector3f along, Vector3f across, float opacity) {
         Vector3f[] points = new Vector3f[]{
            new Vector3f(center).sub(along).sub(across),
            new Vector3f(center).sub(along).add(across),
            new Vector3f(center).add(along).add(across),
            new Vector3f(center).add(along).sub(across)
         };
         float[] us = new float[]{this.getU0(), this.getU0(), this.getU1(), this.getU1()};
         float[] vs = new float[]{this.getV1(), this.getV0(), this.getV0(), this.getV1()};
         boolean reverse = new Vector3f(across).cross(along).dot(center) > 0.0F;

         for (int corner = 0; corner < 4; corner++) {
            int i = reverse ? 3 - corner : corner;
            buffer.vertex((double)points[i].x, (double)points[i].y, (double)points[i].z)
               .uv(us[i], vs[i])
               .color(this.rCol, this.gCol, this.bCol, this.alpha * opacity)
               .uv2(15728880)
               .endVertex();
         }
      }

      @Override
      public void tick() {
         super.tick();
         if (this.isAlive()) {
            float progress = (float)this.age / (float)this.lifetime;
            this.alpha = (1.0F - progress) * (this.slash ? 1.0F - progress : 1.0F);
            this.oRoll = this.roll;
            if (!this.slash) {
               this.roll += 0.035F;
            }
         }
      }

      @Override
      public float getQuadSize(float partialTick) {
         float progress = Math.min(1.0F, ((float)this.age + partialTick) / (float)this.lifetime);
         return this.baseSize * (this.slash ? 0.65F + progress * 0.85F : 1.0F - progress * 0.45F);
      }

      @Override
      public int getLightColor(float partialTick) {
         return 15728880;
      }

      @Override
      public ParticleRenderType getRenderType() {
         return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
      }
   }
}
