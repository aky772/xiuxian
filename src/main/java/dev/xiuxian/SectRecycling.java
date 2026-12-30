package dev.xiuxian;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

public final class SectRecycling {
   public static final List<SectRecycling.Entry> ENTRIES = List.of(
      new SectRecycling.Entry(HerbKind.QI, 1, 4),
      new SectRecycling.Entry(HerbKind.WOOD, 2, 4),
      new SectRecycling.Entry(HerbKind.FROST, 2, 4),
      new SectRecycling.Entry(HerbKind.STONE, 2, 4),
      new SectRecycling.Entry(HerbKind.SUN, 2, 4),
      new SectRecycling.Entry(HerbKind.MARSH, 2, 4),
      new SectRecycling.Entry(HerbKind.TIDE, 2, 4),
      new SectRecycling.Entry(HerbKind.MOSS, 2, 4)
   );

   static SectRecycling.Entry find(String id) {
      for (SectRecycling.Entry entry : ENTRIES) {
         if (entry.kind().id.equals(id)) {
            return entry;
         }
      }

      return null;
   }

   static void open(ServerPlayer player, LivingEntity npc, SectData.Sect sect) {
      if (!SectMembership.member(player, sect.context.id())) {
         player.displayClientMessage(Component.translatable("sect.xiuxian.recycle.members_only"), true);
      } else {
         SectData.Account account = sect.account(player.getUUID());
         account.refreshDay(sect.day());
         CompoundTag data = new CompoundTag();
         data.putInt("Npc", npc.getId());
         data.putString("Name", sect.name);
         data.putInt("Contribution", account.contribution);
         data.putInt("Quota", ENTRIES.get(0).quota());
         ListTag rows = new ListTag();

         for (SectRecycling.Entry entry : ENTRIES) {
            Item item = Xiuxian.HERB_ITEMS.get(entry.kind()).get();
            CompoundTag row = new CompoundTag();
            row.putString("Id", entry.kind().id);
            row.put("Item", new ItemStack(item).save(new CompoundTag()));
            row.putInt("Value", entry.value());
            row.putInt("Quota", entry.quota());
            row.putInt("Have", player.getInventory().countItem(item));
            row.putInt("Remaining", Math.max(0, entry.quota() - account.trades.getOrDefault("recycle:" + entry.kind().id, 0)));
            rows.add(row);
         }

         data.put("Rows", rows);
         Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SectNetwork.RecycleView(data));
      }
   }

   static void act(ServerPlayer player, LivingEntity npc, SectData.Sect sect, String id) {
      if (!SectMembership.member(player, sect.context.id())) {
         player.displayClientMessage(Component.translatable("sect.xiuxian.recycle.members_only"), true);
      } else {
         SectRecycling.Entry entry = find(id);
         if (entry != null) {
            SectData.Account account = sect.account(player.getUUID());
            account.refreshDay(sect.day());
            String key = "recycle:" + entry.kind().id;
            if (account.trades.getOrDefault(key, 0) >= entry.quota()) {
               player.displayClientMessage(Component.translatable("sect.xiuxian.recycle.limit"), true);
               open(player, npc, sect);
            } else {
               Item item = Xiuxian.HERB_ITEMS.get(entry.kind()).get();
               if (player.getInventory().countItem(item) >= 1 && SectMembership.take(player, item, 1)) {
                  account.trades.merge(key, 1, Integer::sum);
                  account.contribution = account.contribution + entry.value();
                  SectData.get(player.getServer()).setDirty();
                  SectNetwork.sync(player);
                  player.displayClientMessage(Component.translatable("sect.xiuxian.recycle.done", new ItemStack(item).getHoverName(), entry.value()), true);
                  open(player, npc, sect);
               } else {
                  player.displayClientMessage(Component.translatable("sect.xiuxian.recycle.none"), true);
                  open(player, npc, sect);
               }
            }
         }
      }
   }

   private SectRecycling() {
   }

   public static record Entry(HerbKind kind, int value, int quota) {
   }
}
