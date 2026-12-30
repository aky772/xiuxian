package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.joml.Vector3f;

final class DungeonMechanics {
   static void apply(ServerLevel realm, XuanYueData.Room room, XuanYueLayout.Action action) {
      for (BlockPos local : action.remove()) {
         BlockPos p = room.origin().offset(local);
         BlockState state = realm.getBlockState(p);
         if (state.is(XuanYueContent.GATE.get()) || state.is(Blocks.WATER)) {
            realm.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
         }
      }

      BlockState material = BuiltInRegistries.BLOCK.get(new ResourceLocation(action.material())).defaultBlockState();

      for (BlockPos localx : action.bridge()) {
         BlockPos p = room.origin().offset(localx);
         BlockState state = realm.getBlockState(p);
         if (state.isAir() || state.is(Blocks.WATER)) {
            realm.setBlock(p, material, 3);
         }
      }
   }

   static void tick(ServerLevel realm, ServerPlayer player, XuanYueData.Room room, XuanYueLayout layout) {
      if (!player.isCreative() && !player.isSpectator() && player.isAlive()) {
         long time = realm.getGameTime();

         for (XuanYueLayout.Hazard hazard : layout.hazards) {
            if ((room.seals & 1 << hazard.stopBit()) == 0) {
               BoundingBox b = hazard.box();
               BlockPos o = room.origin();
               if (!(player.distanceToSqr(o.offset((b.minX() + b.maxX()) / 2, (b.minY() + b.maxY()) / 2, (b.minZ() + b.maxZ()) / 2).getCenter()) > 1024.0)) {
                  DustParticleOptions warning = new DustParticleOptions(
                     new Vector3f(
                        hazard.type().equals("fire") ? 1.0F : 0.35F, hazard.type().equals("fire") ? 0.35F : 0.8F, hazard.type().equals("sword") ? 1.0F : 0.2F
                     ),
                     1.2F
                  );
                  if (hazard.warning(time) && time % 4L == 0L) {
                     for (int x = b.minX(); x <= b.maxX(); x += 2) {
                        for (int z : new int[]{b.minZ(), b.maxZ()}) {
                           realm.sendParticles(
                              warning, (double)(o.getX() + x) + 0.5, (double)(o.getY() + b.minY()) + 0.1, (double)(o.getZ() + z) + 0.5, 1, 0.0, 0.0, 0.0, 0.0
                           );
                        }
                     }

                     for (int z = b.minZ(); z <= b.maxZ(); z += 2) {
                        for (int x : new int[]{b.minX(), b.maxX()}) {
                           realm.sendParticles(
                              warning, (double)(o.getX() + x) + 0.5, (double)(o.getY() + b.minY()) + 0.1, (double)(o.getZ() + z) + 0.5, 1, 0.0, 0.0, 0.0, 0.0
                           );
                        }
                     }
                  }

                  if (hazard.striking(time)) {
                     realm.sendParticles(
                        hazard.type().equals("sword")
                           ? ParticleTypes.SWEEP_ATTACK
                           : (hazard.type().equals("poison") ? ParticleTypes.SNEEZE : ParticleTypes.FLAME),
                        (double)o.getX() + (double)(b.minX() + b.maxX()) * 0.5,
                        (double)(o.getY() + b.minY()) + 0.6,
                        (double)o.getZ() + (double)(b.minZ() + b.maxZ()) * 0.5,
                        10,
                        (double)(b.maxX() - b.minX()) * 0.3,
                        0.2,
                        (double)(b.maxZ() - b.minZ()) * 0.3,
                        0.0
                     );
                     if (b.isInside(player.blockPosition().subtract(o))) {
                        hit(player, hazard);
                     }
                  }
               }
            }
         }
      }
   }

   static void hit(LivingEntity target, XuanYueLayout.Hazard hazard) {
      if (!hazard.type().equals("fire") || !target.hasEffect(MobEffects.FIRE_RESISTANCE)) {
         target.hurt(hazard.type().equals("fire") ? target.damageSources().inFire() : target.damageSources().magic(), hazard.damage());
         if (hazard.type().equals("poison")) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
         }

         if (hazard.type().equals("sword")) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 0));
         }
      }
   }

   private DungeonMechanics() {
   }
}
