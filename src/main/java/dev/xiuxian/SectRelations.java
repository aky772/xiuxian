package dev.xiuxian;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

public final class SectRelations {
   static Player responsible(DamageSource source) {
      Entity entity = source.getEntity();
      if (entity instanceof Player) {
         return (Player)entity;
      } else {
         if (entity instanceof TamableAnimal pet && pet.getOwner() instanceof Player player) {
            return player;
         }

         return null;
      }
   }

   static void permanent(ServerLevel level, SectData.Sect sect, UUID player) {
      SectData.Account a = sect.account(player);
      boolean newly = !a.enemy;
      a.enemy = true;
      a.relation = -100;
      SectData.get(level).setDirty();
      ServerPlayer online = level.getServer().getPlayerList().getPlayer(player);
      if (online != null) {
         if (newly) {
            online.sendSystemMessage(Component.translatable("sect.xiuxian.permanent", sect.name));
         }

         SectMembership.expelIfNeeded(online);
         SectNetwork.sync(online);
      }
   }

   static UUID responsibleId(DamageSource source) {
      Entity entity = source.getEntity();
      if (entity instanceof Player player) {
         return player.getUUID();
      } else if (entity instanceof TamableAnimal pet) {
         return pet.getOwnerUUID();
      } else {
         Entity direct = source.getDirectEntity();
         return direct != null && direct.getPersistentData().hasUUID("SectResponsible") ? direct.getPersistentData().getUUID("SectResponsible") : null;
      }
   }

   static void hurt(ServerLevel level, SectData.Sect sect, Player player, String source) {
      hurt(level, sect, player.getUUID(), source);
   }

   static void hurt(ServerLevel level, SectData.Sect sect, UUID player, String source) {
      SectData.Account a = sect.account(player);
      if (!a.enemy) {
         long now = level.getGameTime();
         if (a.lastIncident != now || !a.lastSource.equals(source)) {
            a.lastIncident = now;
            a.lastSource = source;
            a.relation = Math.max(-100, a.relation - 10);
            a.temporaryUntil = now + 600L;
            a.attacks.removeIf(t -> now - t > 200L);
            a.attacks.add(now);
            if (a.attacks.size() < 3 && a.relation > -50) {
               SectData.get(level).setDirty();
               ServerPlayer online = level.getServer().getPlayerList().getPlayer(player);
               if (online != null) {
                  online.displayClientMessage(Component.translatable("sect.xiuxian.warning"), true);
                  SectNetwork.sync(online);
               }
            } else {
               permanent(level, sect, player);
            }
         }
      }
   }

   static boolean hostile(SectData.Sect sect, Player player, long now) {
      SectData.Account a = sect.accounts.get(player.getUUID());
      return a != null && (a.enemy || a.temporaryUntil > now);
   }

   private SectRelations() {
   }
}
