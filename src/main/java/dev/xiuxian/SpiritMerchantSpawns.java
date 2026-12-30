package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class SpiritMerchantSpawns {
   @SubscribeEvent
   public static void tick(PlayerTickEvent event) {
      if (event.phase == Phase.END && event.player instanceof ServerPlayer player && player.tickCount > 0 && player.tickCount % 600 == 0) {
         ServerLevel level = player.serverLevel();
         if (level == player.getServer().overworld() && !(player.getRandom().nextFloat() >= 0.06F)) {
            if (level.getEntitiesOfClass(SpiritMerchant.class, player.getBoundingBox().inflate(96.0), LivingEntity::isAlive).isEmpty()) {
               for (SectData.Sect sect : SectData.get(level).sects.values()) {
                  if (sect.anchor != null
                     && sect.context.dimension().equals(level.dimension().location().toString())
                     && sect.anchor.distToCenterSqr(player.position()) < 25600.0) {
                     return;
                  }
               }

               for (int attempt = 0; attempt < 24; attempt++) {
                  double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
                  int radius = 12 + player.getRandom().nextInt(13);
                  int x = (int)Math.floor(player.getX() + Math.cos(angle) * (double)radius);
                  int z = (int)Math.floor(player.getZ() + Math.sin(angle) * (double)radius);
                  BlockPos pos = new BlockPos(x, level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                  if (level.getFluidState(pos).isEmpty() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                     SpiritMerchant merchant = SpiritMerchants.MERCHANT.get().create(level);
                     if (merchant == null) {
                        return;
                     }

                     merchant.moveTo((double)x + 0.5, (double)pos.getY(), (double)z + 0.5, player.getRandom().nextFloat() * 360.0F, 0.0F);
                     if (level.noCollision(merchant) && level.addFreshEntity(merchant)) {
                        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, (double)x + 0.5, (double)pos.getY() + 1.0, (double)z + 0.5, 12, 0.4, 0.5, 0.4, 0.0);
                        return;
                     }
                  }
               }
            }
         }
      }
   }

   private SpiritMerchantSpawns() {
   }
}
