package dev.xiuxian;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class DungeonBossCombat {
   private static DustParticleOptions dust(DungeonKind kind) {
      return new DustParticleOptions(switch (kind) {
         case XUANYUE -> new Vector3f(1.0F, 0.78F, 0.25F);
         case CANG_LAN -> new Vector3f(0.25F, 0.8F, 1.0F);
         case CHI_XIAO -> new Vector3f(1.0F, 0.3F, 0.15F);
         case WAN_JIAN -> new Vector3f(0.65F, 0.85F, 1.0F);
      }, 1.2F);
   }

   static void ring(ServerLevel l, DungeonBoss b, Vec3 center, double radius) {
      for (int i = 0; i < 24; i++) {
         double a = (double)i * Math.PI / 12.0;
         l.sendParticles(dust(b.dungeon), center.x + Math.cos(a) * radius, center.y + 0.12, center.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
      }
   }

   private static void circle(ServerLevel l, DungeonBoss b, Vec3 center, double radius, float damage, int effect) {
      for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius, 3.0, radius), b::canDamage)) {
         if (e.position().subtract(center).horizontalDistanceSqr() <= radius * radius) {
            b.hurtTarget(e, damage, effect);
         }
      }

      l.sendParticles(ParticleTypes.CRIT, center.x, center.y + 1.0, center.z, 24, radius * 0.6, 0.7, radius * 0.6, 0.05);
   }

   private static void line(ServerLevel l, DungeonBoss b, Vec3 from, Vec3 direction, double length, double halfWidth, boolean strike, float damage, int effect) {
      if (strike) {
         for (LivingEntity e : l.getEntitiesOfClass(
            LivingEntity.class, new AABB(from, from.add(direction.scale(length))).inflate(halfWidth, 3.0, halfWidth), b::canDamage
         )) {
            Vec3 d = e.position().subtract(from);
            double along = d.dot(direction);
            double across = Math.abs(d.x * direction.z - d.z * direction.x);
            if (along >= 0.0 && along <= length && across <= halfWidth && Math.abs(d.y) <= 3.0) {
               b.hurtTarget(e, damage, effect);
            }
         }
      } else {
         for (int i = 0; i <= 12; i++) {
            Vec3 p = from.add(direction.scale(length * (double)i / 12.0));
            Vec3 side = new Vec3(-direction.z, 0.0, direction.x).scale(halfWidth);

            for (int sign : new int[]{-1, 1}) {
               Vec3 q = p.add(side.scale((double)sign));
               l.sendParticles(dust(b.dungeon), q.x, q.y + 0.1, q.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
         }
      }
   }

   static void tick(DungeonBoss b, ServerLevel l) {
      int age = b.castAge();
      int attack = b.attack();
      LivingEntity target = b.getTarget();
      boolean warn = age % 4 == 0;
      switch (b.dungeon) {
         case XUANYUE:
            if (attack == 1) {
               Vec3 centerxxx = b.position();
               if (age <= 32 && warn) {
                  ring(l, b, centerxxx, 4.2);
               }

               if (age == 32) {
                  circle(l, b, centerxxx, 4.2, 24.0F, 0);

                  for (LivingEntity ex : l.getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(4.2), b::canDamage)) {
                     if (ex.distanceToSqr(centerxxx) <= 17.64 && b.hasLineOfSight(ex)) {
                        ex.knockback(0.65, b.getX() - ex.getX(), b.getZ() - ex.getZ());
                     }
                  }
               }
            } else if (attack == 2) {
               for (int i = 0; i < 3; i++) {
                  Vec3 centerxxxx = b.mark.add((double)(i - 1) * 3.5, 0.0, 0.0);
                  int timexx = 36 + i * 14;
                  if (age <= timexx && age >= timexx - 28 && warn) {
                     ring(l, b, centerxxxx, 2.3);
                  }

                  if (age == timexx) {
                     circle(l, b, centerxxxx, 2.3, 20.0F, 0);
                  }
               }
            } else {
               if (age < 40 && warn) {
                  line(l, b, b.position(), b.direction, 14.0, 1.6, false, 0.0F, 0);
               }

               if (age == 40) {
                  line(l, b, b.position(), b.direction, 14.0, 1.6, true, 28.0F, 3);
               }
            }
            break;
         case CANG_LAN:
            if (attack == 1) {
               if (age < 32 && warn) {
                  ring(l, b, b.position(), 1.5);
               }

               if (age == 32 && target != null) {
                  for (int angle : new int[]{-14, 0, 14}) {
                     b.launch(target, (float)angle, 20.0F, 3);
                  }
               }
            } else if (attack == 2) {
               if (age < 36 && warn) {
                  ring(l, b, b.position(), 4.0);
               }

               for (int i = 0; i < 3; i++) {
                  int timex = 36 + i * 12;
                  double radius = (double)(4 + i * 3);
                  if (age >= timex - 6 && age <= timex && warn) {
                     ring(l, b, b.position(), radius);
                  }

                  if (age == timex) {
                     for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(radius + 1.2, 3.0, radius + 1.2), b::canDamage)) {
                        double d = e.position().subtract(b.position()).horizontalDistance();
                        if (Math.abs(d - radius) <= 1.2 && e.onGround() && !b.waveHits.contains(e.getUUID()) && b.hurtTarget(e, 24.0F, 3)) {
                           b.waveHits.add(e.getUUID());
                        }
                     }
                  }
               }
            } else {
               if (age < 40 && warn) {
                  ring(l, b, b.position(), 1.8);
                  ring(l, b, b.mark, 2.5);
               }

               if (age == 40) {
                  b.heal(40.0F);
                  b.setAbsorptionAmount(Math.max(b.getAbsorptionAmount(), 30.0F));
                  circle(l, b, b.mark, 2.5, 22.0F, 3);
               }
            }
            break;
         case CHI_XIAO:
            if (attack == 1) {
               if (age < 28 && warn) {
                  ring(l, b, b.position(), 1.3);
               }

               if ((age == 28 || age == 40 || age == 52) && target != null) {
                  b.launch(target, 0.0F, 22.0F, 1);
               }
            } else if (attack == 2) {
               for (int i = 0; i < 3; i++) {
                  Vec3 centerx = b.mark.add((double)(i - 1) * 3.2, 0.0, i == 1 ? 2.0 : 0.0);
                  int time = 36 + i * 12;
                  if (age >= time - 24 && age <= time && warn) {
                     ring(l, b, centerx, 2.2);
                  }

                  if (age == time) {
                     circle(l, b, centerx, 2.2, 16.0F, 2);
                  }
               }
            } else {
               Vec3 centerxx = b.position().add(-12.0, 0.0, 0.0);
               if (age < 40 && warn) {
                  line(l, b, centerxx, new Vec3(1.0, 0.0, 0.0), 24.0, 1.3, false, 0.0F, 0);
                  line(l, b, b.position().add(0.0, 0.0, -12.0), new Vec3(0.0, 0.0, 1.0), 24.0, 1.3, false, 0.0F, 0);
               }

               if (age == 40) {
                  line(l, b, centerxx, new Vec3(1.0, 0.0, 0.0), 24.0, 1.3, true, 26.0F, 1);
                  line(l, b, b.position().add(0.0, 0.0, -12.0), new Vec3(0.0, 0.0, 1.0), 24.0, 1.3, true, 26.0F, 1);
               }
            }
            break;
         case WAN_JIAN:
            if (attack == 1) {
               if (age < 28 && warn) {
                  ring(l, b, b.position(), 1.3);
               }

               if ((age == 28 || age == 40 || age == 52) && target != null) {
                  b.launch(target, 0.0F, 26.0F, 3);
               }
            } else if (attack == 2) {
               if (age < 36 && warn) {
                  for (int angle : new int[]{-24, 0, 24}) {
                     line(l, b, b.position(), b.direction.yRot((float)Math.toRadians((double)angle)), 12.0, 0.1, false, 0.0F, 0);
                  }
               }

               if (age == 36 && target != null) {
                  for (int angle : new int[]{-24, -12, 0, 12, 24}) {
                     b.launch(target, (float)angle, 22.0F, 3);
                  }
               }
            } else {
               for (int i = 0; i < 3; i++) {
                  Vec3 center = b.mark.add((double)((i - 1) * 3), 0.0, i == 1 ? 0.0 : 2.5);
                  if (age < 44 && warn) {
                     ring(l, b, center, 2.2);
                  }

                  if (age == 44) {
                     circle(l, b, center, 2.2, 30.0F, 3);
                  }
               }
            }
      }
   }

   private DungeonBossCombat() {
   }
}
