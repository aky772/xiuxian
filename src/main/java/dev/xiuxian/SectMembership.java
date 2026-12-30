package dev.xiuxian;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class SectMembership {
   private static final String CURRENT = "SectId";
   private static final String LAST = "LastSectId";
   public static final int JOIN_CONTRIBUTION = 10;
   public static final int LEVEL_CONTRIBUTION = 5;

   public static UUID current(Player player) {
      CompoundTag t = CultivationFoundation.data(player);
      return t.hasUUID("SectId") ? t.getUUID("SectId") : null;
   }

   static UUID last(Player player) {
      CompoundTag t = CultivationFoundation.data(player);
      return t.hasUUID("LastSectId") ? t.getUUID("LastSectId") : null;
   }

   public static boolean member(Player player, UUID sect) {
      return sect != null && sect.equals(current(player)) && (!(player instanceof ServerPlayer server) || !enemy(server, sect));
   }

   static SectMembership.ContributionView contribution(MinecraftServer server, ServerPlayer player) {
      UUID id = current(player);
      SectData.Sect sect = id == null ? null : SectData.get(server).find(id);
      return sect == null ? null : new SectMembership.ContributionView(sect, sect.account(player.getUUID()));
   }

   static boolean enemy(ServerPlayer player, UUID id) {
      SectData.Sect s = SectData.get(player.getServer()).find(id);
      return s != null && s.account(player.getUUID()).enemy;
   }

   public static SectMembership.Result join(ServerPlayer player, SectData.Sect sect) {
      SectData.Account a = sect.account(player.getUUID());
      if (a.enemy) {
         return SectMembership.Result.ENEMY;
      } else if (a.relation < 0) {
         return SectMembership.Result.SUSPICIOUS;
      } else if (!Cultivation.initiated(player)) {
         return SectMembership.Result.MORTAL;
      } else if (sect.context.id().equals(current(player))) {
         return SectMembership.Result.ALREADY;
      } else {
         UUID previous = current(player) != null ? current(player) : last(player);
         boolean switching = previous != null && !previous.equals(sect.context.id());
         if (switching) {
            SectData.Sect old = SectData.get(player.getServer()).find(previous);
            SectData.Account oldAccount = old == null ? null : old.account(player.getUUID());
            if (oldAccount != null) {
               oldAccount.contribution = 0;
               SectData.get(player.getServer()).setDirty();
            }
         }

         CompoundTag tag = CultivationFoundation.data(player);
         tag.putUUID("SectId", sect.context.id());
         tag.putUUID("LastSectId", sect.context.id());
         CultivationFoundation.save(player, tag);
         if (!a.welcomed) {
            a.welcomed = true;
            a.relation = Math.max(20, a.relation);
            give(player, new ItemStack(FoundationItems.MANUALS.get(TrainingBar.BOOKS.contains(sect.manual)?sect.manual:"basic_sword").get()));
            a.contribution += 10;
         }

         SectData.get(player.getServer()).setDirty();
         SectNetwork.sync(player);
         Cultivation.sync(player);
         return SectMembership.Result.JOINED;
      }
   }

   public static SectMembership.Result leave(ServerPlayer player) {
      UUID current = current(player);
      if (current == null) {
         return SectMembership.Result.EMPTY;
      } else {
         CompoundTag tag = CultivationFoundation.data(player);
         tag.putUUID("LastSectId", current);
         tag.remove("SectId");
         CultivationFoundation.save(player, tag);
         SectNetwork.sync(player);
         return SectMembership.Result.LEFT;
      }
   }

   public static SectMembership.Result claim(ServerPlayer player, SectData.Sect sect) {
      SectData.Account a = sect.account(player.getUUID());
      if (a.enemy) {
         return SectMembership.Result.ENEMY;
      } else if (!member(player, sect.context.id())) {
         return SectMembership.Result.EMPTY;
      } else if (a.relation < 0) {
         return SectMembership.Result.SUSPICIOUS;
      } else {
         int level = Cultivation.progress(player).level();
         int count = Math.max(0, level - a.claimedLevel);
         if (count == 0) {
            return SectMembership.Result.EMPTY;
         } else {
            a.claimedLevel = level;
            a.relation = Math.min(100, a.relation + 2 * count);
            a.contribution += 5 * count;
            SectData.get(player.getServer()).setDirty();
            SectNetwork.sync(player);
            return SectMembership.Result.CLAIMED;
         }
      }
   }

   static void expelIfNeeded(ServerPlayer player) {
      UUID id = current(player);
      if (id != null && enemy(player, id)) {
         leave(player);
      }
   }

   static boolean take(ServerPlayer player, Item item, int count) {
      if (player.getInventory().countItem(item) < count) {
         return false;
      } else {
         for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) {
               int take = Math.min(count, stack.getCount());
               stack.shrink(take);
               count -= take;
               if (count == 0) {
                  break;
               }
            }
         }

         return count == 0;
      }
   }

   static void give(ServerPlayer player, ItemStack stack) {
      if (!player.getInventory().add(stack)) {
         player.drop(stack, false);
      }
   }

   private SectMembership() {
   }

   public static record ContributionView(SectData.Sect sect, SectData.Account account) {
      public int contribution() {
         return this.account.contribution;
      }
   }

   public static enum Result {
      JOINED,
      LEFT,
      CLAIMED,
      MORTAL,
      ENEMY,
      SUSPICIOUS,
      FUNDS,
      ALREADY,
      EMPTY;
   }
}
