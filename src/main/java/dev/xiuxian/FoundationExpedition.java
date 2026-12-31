package dev.xiuxian;

import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class FoundationExpedition {
   public static final int[] THRESHOLDS = new int[]{0, 40, 100, 200, 350};

   static int points(Player player) {
      return Math.max(0, CultivationFoundation.data(player).getInt("ExpeditionPoints"));
   }

   static int rank(Player player) {
      int points = points(player);
      int rank = 0;

      for (int i = 0; i < THRESHOLDS.length; i++) {
         if (points >= THRESHOLDS[i]) {
            rank = i;
         }
      }

      return rank;
   }

   static int nextThreshold(ServerPlayer player) {
      int rank = rank(player);
      return rank + 1 < THRESHOLDS.length ? THRESHOLDS[rank + 1] : 0;
   }

   static double healthBonus(Player player) {
      return FoundationBreakthrough.founded(player) ? (double)rank(player) * 2.0 : 0.0;
   }

   static double attackBonus(Player player) {
      return FoundationBreakthrough.founded(player) ? (double)rank(player) * 0.5 : 0.0;
   }

   static double manaBonus(Player player) {
      return FoundationBreakthrough.founded(player) ? (double)rank(player) * 10.0 : 0.0;
   }

   private static long day(ServerLevel level) {
      return java.time.LocalDate.now().toEpochDay();
   }

   private static void ensureDay(ServerPlayer player, ServerLevel level) {
      CompoundTag tag = CultivationFoundation.data(player);
      long day = day(level);
      if (tag.getLong("ExpeditionDay") != day) {
         tag.putLong("ExpeditionDay", day);
         tag.put("ExpeditionDaily", new ListTag());
         CultivationFoundation.save(player, tag);
      }
   }

   private static boolean dailyFirst(ServerPlayer player, ServerLevel level, DungeonKind kind) {
      ensureDay(player, level);
      CompoundTag tag = CultivationFoundation.data(player);

      for (Tag raw : tag.getList("ExpeditionDaily", 8)) {
         if (raw.getAsString().equals(kind.id)) {
            return false;
         }
      }

      ListTag list = tag.getList("ExpeditionDaily", 8).copy();
      list.add(StringTag.valueOf(kind.id));
      tag.put("ExpeditionDaily", list);
      CultivationFoundation.save(player, tag);
      return true;
   }

   private static int dailyClears(ServerPlayer player, ServerLevel level) {
      ensureDay(player, level);
      return CultivationFoundation.data(player).getList("ExpeditionDaily", 8).size();
   }

   static void complete(ServerLevel realm, XuanYueData.Room room) {
      if (room.expedition && !room.expeditionRewarded) {
         room.expeditionRewarded = true;
         XuanYueData data = XuanYueData.get(realm);
         data.setDirty();
         data.forgetExpedition(room);

         int base = switch (room.kind) {
            case XUANYUE -> 24;
            case CANG_LAN -> 32;
            case CHI_XIAO -> 40;
            case WAN_JIAN -> 50;
         };

         for (UUID id : List.copyOf(room.members)) {
            ServerPlayer player = realm.getServer().getPlayerList().getPlayer(id);
            if (player != null && player.isAlive() && !player.isSpectator() && player.serverLevel()==realm) {
               dailyFirst(player, realm, room.kind);
               int pct=RealmRewards.clear(player,room.kind.id,base*50);
               int points = Math.round((base + base/2)*pct/100f);
               int stones = Math.round((8 + player.getRandom().nextInt(9))*pct/100f);
               int stones2 = Math.round(3*pct/100f);
               int oldRank = rank(player);
               CompoundTag tag = CultivationFoundation.data(player);
               tag.putInt("ExpeditionPoints", points(player) + points);
               tag.putInt("ExpeditionRuns", tag.getInt("ExpeditionRuns") + 1);
               CultivationFoundation.save(player, tag);
               SectMembership.give(player, new ItemStack(CultivationResources.STONE.get(), stones));
               SectMembership.give(player, new ItemStack(CultivationResources.STONE_2.get(), stones2));
               int newRank = rank(player);
               player.sendSystemMessage(
                  Component.translatable("foundation_expedition.xiuxian.completed", Component.translatable(room.kind.key("title")), points, stones, stones2)
               );
               if (newRank > oldRank) {
                  Cultivation.applyAttributes(player);
                  player.sendSystemMessage(
                     Component.translatable("foundation_expedition.xiuxian.rank_up", Component.translatable("foundation_expedition.xiuxian.rank." + newRank))
                  );
                  player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
               }

               Cultivation.sync(player);
            }
         }
      }
   }

   static void detach(ServerPlayer player) {
      XuanYueData.Room room = XuanYueDungeon.room(player);
      if (room != null && room.expedition) {
         removeMember(player, room);
      }
   }

   private static void removeMember(ServerPlayer player, XuanYueData.Room room) {
      room.members.remove(player.getUUID());
      if (room.members.isEmpty()) {
         XuanYueData data = XuanYueData.get(player.serverLevel());
         data.rooms.remove(room.id);
         data.forgetExpedition(room);
         data.setDirty();
      }
   }

   static void detachOnLeave(ServerPlayer player) {
      XuanYueData.Room room = XuanYueDungeon.room(player);
      if (room != null && room.expedition) {
         removeMember(player, room);
      }
   }

   static CompoundTag view(ServerPlayer player) {
      CompoundTag data = new CompoundTag();
      data.putInt("Points", points(player));
      data.putInt("Rank", rank(player));
      data.putInt("Next", nextThreshold(player));
      data.putInt("DailyClears", dailyClears(player, player.serverLevel()));
      return data;
   }

   private FoundationExpedition() {
   }
}
