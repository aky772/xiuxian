package dev.xiuxian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.PacketDistributor;

public final class SpiritMerchantTrade {
   private static final int OFFER_COUNT = 6;
   private static final List<SpiritMerchantTrade.Catalog> CATALOG = List.of(
      new SpiritMerchantTrade.Catalog(Items.IRON_INGOT, 4, 3),
      new SpiritMerchantTrade.Catalog(Items.GOLD_INGOT, 2, 4),
      new SpiritMerchantTrade.Catalog(Items.DIAMOND, 1, 12),
      new SpiritMerchantTrade.Catalog(Items.EMERALD, 2, 8),
      new SpiritMerchantTrade.Catalog(Items.ENDER_PEARL, 1, 7),
      new SpiritMerchantTrade.Catalog(Items.BLAZE_ROD, 1, 7),
      new SpiritMerchantTrade.Catalog(Items.GHAST_TEAR, 1, 9),
      new SpiritMerchantTrade.Catalog(Items.NAME_TAG, 1, 15),
      new SpiritMerchantTrade.Catalog(Items.SADDLE, 1, 18),
      new SpiritMerchantTrade.Catalog(Items.COOKED_BEEF, 6, 2),
      new SpiritMerchantTrade.Catalog(Items.TORCH, 16, 2),
      new SpiritMerchantTrade.Catalog(CultivationResources.SPIRIT_COPPER.get(), 3, 4),
      new SpiritMerchantTrade.Catalog(Talismans.PAPER.get(), 2, 2),
      new SpiritMerchantTrade.Catalog(Talismans.CINNABAR.get(), 2, 3),
      new SpiritMerchantTrade.Catalog(CultivationResources.PILL.get(), 1, 6),
      new SpiritMerchantTrade.Catalog(FoundationContent.FRUIT.get(), 1, 12),
      new SpiritMerchantTrade.Catalog(FoundationContent.SEED.get(), 1, 38),
      new SpiritMerchantTrade.Catalog(FoundationContent.MARROW.get(), 1, 30)
   );

   static List<SpiritMerchantTrade.Offer> offers(ServerPlayer player, SpiritMerchant merchant) {
      long day = player.getServer().overworld().getDayTime() / 24000L;
      long seed = merchant.getUUID().getMostSignificantBits() ^ Long.rotateLeft(merchant.getUUID().getLeastSignificantBits(), 19) ^ day * -7046029254386353131L;
      ArrayList<SpiritMerchantTrade.Catalog> pool = new ArrayList<>(CATALOG);
      Collections.shuffle(pool, new Random(seed));
      ArrayList<SpiritMerchantTrade.Offer> offers = new ArrayList<>();

      for (SpiritMerchantTrade.Catalog entry : pool) {
         if (offers.size() >= 6) {
            break;
         }

         offers.add(new SpiritMerchantTrade.Offer(entry.item(), entry.count(), entry.price()));
      }

      return offers;
   }

   static void open(ServerPlayer player, SpiritMerchant merchant) {
      if (merchant.isAlive()) {
         CompoundTag data = new CompoundTag();
         data.putInt("Npc", merchant.getId());
         data.putString("Name", merchant.getName().getString());
         ListTag rows = new ListTag();
         List<SpiritMerchantTrade.Offer> offers = offers(player, merchant);

         for (int i = 0; i < offers.size(); i++) {
            SpiritMerchantTrade.Offer offer = offers.get(i);
            CompoundTag row = new CompoundTag();
            row.putInt("Index", i);
            row.put("Item", new ItemStack(offer.item(), offer.count()).save(new CompoundTag()));
            row.putInt("Price", offer.price());
            rows.add(row);
         }

         data.put("Rows", rows);
         Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SectNetwork.MerchantView(data));
      }
   }

   static void act(ServerPlayer player, SpiritMerchant merchant, String action) {
      if (action.startsWith("merchant:buy:")) {
         int index;
         try {
            index = Integer.parseInt(action.substring("merchant:buy:".length()));
         } catch (NumberFormatException var6) {
            return;
         }

         List<SpiritMerchantTrade.Offer> offers = offers(player, merchant);
         if (index >= 0 && index < offers.size()) {
            SpiritMerchantTrade.Offer offer = offers.get(index);
            if (player.getInventory().countItem(CultivationResources.STONE.get()) < offer.price()) {
               player.displayClientMessage(Component.translatable("merchant.xiuxian.funds", offer.price()), true);
               open(player, merchant);
            } else if (SectMembership.take(player, CultivationResources.STONE.get(), offer.price())) {
               SectMembership.give(player, new ItemStack(offer.item(), offer.count()));
               merchant.refreshLife();
               player.displayClientMessage(
                  Component.translatable("merchant.xiuxian.bought", new ItemStack(offer.item()).getHoverName(), offer.count(), offer.price()), true
               );
               open(player, merchant);
            }
         }
      }
   }

   private SpiritMerchantTrade() {
   }

   private static record Catalog(Item item, int count, int price) {
   }

   public static record Offer(Item item, int count, int price) {
   }
}
