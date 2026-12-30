package dev.xiuxian;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class SwordEffects {
   private SwordEffects() {
   }

   static void trail(ServerLevel level, Vec3 from, Vec3 to) {
      double distance = from.distanceTo(to);
      if (!(distance < 0.02) && !(distance > 3.0)) {
         int points = Math.min(4, Math.max(1, (int)Math.ceil(distance / 0.35)));

         for (int i = 0; i < points; i++) {
            Vec3 point = from.lerp(to, ((double)i + 0.5) / (double)points);
            wisp(level, point, to.subtract(from).normalize().scale(0.04));
         }
      }
   }

   static void guard(ServerLevel level, Vec3 center, int age) {
      if (age % 4 == 0) {
         double angle = (double)age * 0.25;

         for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 5; i++) {
               double a = angle + (double)side * Math.PI - (double)i * 0.14;
               wisp(level, center.add(Math.cos(a) * 1.2, Math.sin(a * 2.0) * 0.06, Math.sin(a) * 1.2), new Vec3(-Math.sin(a), 0.0, Math.cos(a)).scale(0.025));
            }
         }
      }
   }

   static void hit(ServerLevel level, Vec3 center) {
      level.sendParticles(FxParticles.SWORD_SLASH.get(), center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);
   }

   private static void wisp(ServerLevel level, Vec3 position, Vec3 direction) {
      level.sendParticles(FxParticles.WIND.get(), position.x, position.y, position.z, 0, direction.x, direction.y, direction.z, 1.0);
   }
}
