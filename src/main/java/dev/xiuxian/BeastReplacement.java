package dev.xiuxian;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class BeastReplacement {
   @SubscribeEvent
   public static void finalizeSpawn(FinalizeSpawn event) {
      if (event.getLevel() instanceof ServerLevel level) {
         Mob var4 = event.getEntity();
         if (allowed(event.getSpawnType())) {
            Mob replacement = replacement(var4.getType(), level);
            if (replacement != null) {
               event.setSpawnCancelled(true);
               replacement.moveTo(var4.getX(), var4.getY(), var4.getZ(), var4.getYRot(), var4.getXRot());
               replacement.setYHeadRot(var4.getYRot());
               replacement.setYBodyRot(var4.getYRot());
               replacement.setDeltaMovement(var4.getDeltaMovement());
               if (var4.isPersistenceRequired()) {
                  replacement.setPersistenceRequired();
               }

               level.addFreshEntity(replacement);
            }
         }
      }
   }

   static boolean allowed(MobSpawnType type) {
      return switch (type) {
         case NATURAL, CHUNK_GENERATION, SPAWNER, STRUCTURE, PATROL, REINFORCEMENT -> true;
         default -> false;
      };
   }

   private static Mob beast(ServerLevel level, BeastKind kind) {
      return new SpiritBeast(Beasts.TYPES.get(kind).get(), level, kind);
   }

   static Mob replacement(EntityType<?> type, ServerLevel level) {
      if (type == EntityType.ZOMBIE || type == EntityType.HUSK) {
         return beast(level, BeastKind.ASH_HOUND);
      } else if (type == EntityType.SKELETON || type == EntityType.STRAY) {
         return beast(level, BeastKind.BONE_SERPENT);
      } else if (type == EntityType.CREEPER) {
         return beast(level, BeastKind.CINDER_BOAR);
      } else if (type == EntityType.SLIME) {
         return beast(level, BeastKind.MIRE_TOAD);
      } else if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) {
         return beast(level, BeastKind.SPIDER);
      } else if (type == EntityType.PILLAGER || type == EntityType.VINDICATOR) {
         return new DemonicCultivator(DemonicCultivators.CULTIVATOR.get(), level, false);
      } else {
         return type != EntityType.EVOKER && type != EntityType.ILLUSIONER ? null : new DemonicCultivator(DemonicCultivators.ELDER.get(), level, true);
      }
   }

   private BeastReplacement() {
   }
}
