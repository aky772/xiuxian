package dev.xiuxian;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class ForgingSkill {
   private ForgingSkill() {
   }

   private static CompoundTag data(Player player) {
      return player.getPersistentData().getCompound("PlayerPersisted").getCompound("xiuxian_forging");
   }

   private static void save(Player player, CompoundTag data) {
      CompoundTag persisted = player.getPersistentData().getCompound("PlayerPersisted");
      persisted.put("xiuxian_forging", data);
      player.getPersistentData().put("PlayerPersisted", persisted);
   }

   public static int level(Player player) {
      return Math.max(1, Math.min(9, 1 + data(player).getInt("Experience")));
   }

   public static int requiredLevel(int qualityTier) {
      return switch (qualityTier) {
         case 1 -> 1;
         case 2 -> 3;
         default -> 6;
      };
   }

   static int award(ServerLevel level, UUID owner) {
      if (owner == null) {
         return 1;
      } else {
         ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
         if (player != null) {
            return gain(player, 1);
         } else {
            ForgingProgressData.get(level).queue(owner);
            return -1;
         }
      }
   }

   private static int gain(ServerPlayer player, int amount) {
      CompoundTag data = data(player);
      int previous = level(player);
      int experience = Math.min(8, data.getInt("Experience") + amount);
      data.putInt("Experience", experience);
      int next = Math.min(9, 1 + experience);
      save(player, data);
      if (next > previous) {
         player.displayClientMessage(Component.translatable("forging.xiuxian.skill_up", next), false);
      }

      return next;
   }

   @SubscribeEvent
   public static void login(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         int pending = ForgingProgressData.get(player.serverLevel()).take(player.getUUID());
         if (pending > 0) {
            gain(player, pending);
         }
      }
   }
}
