package dev.xiuxian;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class SpellEffects {
   private SpellEffects() {
   }

   static void hit(ServerLevel level, Vec3 from, Vec3 to, String element) {
      SimpleParticleType particle = FxParticles.element(element);
      Vec3 direction = to.subtract(from).normalize().scale(0.1);
      int points = Math.min(24, Math.max(10, (int)Math.ceil(from.distanceTo(to) * 2.0)));

      for (int i = 0; i < points; i++) {
         Vec3 point = from.lerp(to, ((double)i + 0.5) / (double)points);
         level.sendParticles(particle, point.x, point.y, point.z, 0, direction.x, direction.y, direction.z, 1.0);
      }

      level.sendParticles(particle, to.x, to.y, to.z, 8, 0.2, 0.3, 0.2, 0.035);
   }

   static void shield(ServerLevel level, Vec3 center, String element) {
      SimpleParticleType particle = FxParticles.element(element);

      for (int i = 0; i < 20; i++) {
         double angle = (Math.PI * 2) * (double)i / 20.0;
         level.sendParticles(
            particle, center.x + Math.cos(angle) * 1.1, center.y + Math.sin(angle * 2.0) * 0.18, center.z + Math.sin(angle) * 1.1, 1, 0.0, 0.0, 0.0, 0.015
         );
      }
   }
}
