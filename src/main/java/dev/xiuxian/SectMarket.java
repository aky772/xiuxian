package dev.xiuxian;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SectMarket {
   private static List<SectMarket.Offer> common;

   private static void add(List<SectMarket.Offer> list, String id, SectRole role, Item item, int count, String category, boolean sale) {
      list.add(new SectMarket.Offer(id, role, new ItemStack(item, count), category, sale));
   }

   static List<SectMarket.Offer> offers(SectData.Sect sect) {
      if (common == null) {
         ArrayList<SectMarket.Offer> all = new ArrayList<>();
         add(all, "foundation_fruit", SectRole.PLANT, FoundationContent.FRUIT.get(), 1, "foundation_fruit", true);
         add(all, "foundation_seed", SectRole.PLANT, FoundationContent.SEED.get(), 1, "foundation_seed", true);
         add(all, "foundation_formula", SectRole.ALCHEMY, FoundationContent.FORMULA.get(), 1, "foundation_formula", true);
         add(all, "foundation_pill", SectRole.ALCHEMY, FoundationContent.PILL.get(), 1, "foundation_pill", true);

         for (HerbKind herb : HerbKind.values()) {
            add(all, "herb:" + herb.id, SectRole.PLANT, Xiuxian.HERB_ITEMS.get(herb).get(), 1, "plant", true);
         }

         for (FoodPlantKind k : FoodPlantKind.values()) {
            add(all, "plant:" + k.id, SectRole.PLANT, SpiritualFarming.PLANTS.get(k).get(), 1, "plant", true);
            add(all, "buy_plant:" + k.id, SectRole.PLANT, SpiritualFarming.PLANTS.get(k).get(), 8, "plant_purchase", false);
         }

         for (HerbKind k : HerbKind.values()) {
            add(all, "elixir:" + k.id, SectRole.ALCHEMY, Xiuxian.ELIXIRS.get(k).get(), 1, "elixir", true);
            add(all, "buy_herb:" + k.id, SectRole.PLANT, Xiuxian.HERB_ITEMS.get(k).get(), 4, "herb_purchase", false);
         }

         add(all, "qi_pill", SectRole.ALCHEMY, CultivationResources.PILL.get(), 1, "qi_pill", true);

         for (String id : List.of("healing_pill", "cleansing_pill", "nourishing_pill")) {
            add(all, id, SectRole.ALCHEMY, Alchemy.item(id), 1, id.equals("nourishing_pill") ? "nourishing" : "medicine", true);
         }

         for (TalismanKind k : TalismanKind.values()) {
            for (boolean enhanced : new boolean[]{false, true}) {
               all.add(
                  new SectMarket.Offer(
                     k.id + (enhanced ? ":enhanced" : ":normal"), SectRole.TALISMAN, k.output(enhanced), enhanced ? "enhanced_talisman" : "talisman", true
                  )
               );
            }
         }

         add(all, "paper", SectRole.TALISMAN, Talismans.PAPER.get(), 4, "paper", true);
         add(all, "cinnabar", SectRole.TALISMAN, Talismans.CINNABAR.get(), 4, "cinnabar", true);
         add(all, "spirit_gold", SectRole.ARTIFICE, ForgingContent.SPIRIT_GOLD_INGOT.get(), 1, "spirit_gold", true);

         for (String[] pair : List.of(
            new String[]{"spirit_gold_sword", "sword_blank"},
            new String[]{"spirit_gold_helmet", "helmet_blank"},
            new String[]{"spirit_gold_chestplate", "chest_blank"},
            new String[]{"spirit_gold_leggings", "legs_blank"},
            new String[]{"spirit_gold_boots", "boots_blank"}
         )) {
            add(all, pair[0], SectRole.ARTIFICE, ForgingContent.BLANKS.get(pair[0]).get(), 1, pair[1], true);
         }

         for (SpiritFoodKind k : SpiritFoodKind.values()) {
            add(all, "food:" + k.id, SectRole.COOK, SpiritualFarming.FOODS.get(k).get(), 1, "food", true);
         }

         Beasts.MATERIALS.forEach((id, item) -> add(all, "buy_beast:" + id, SectRole.ARTIFICE, item.get(), 2, "beast_purchase", false));
         add(all, "buy_cinnabar", SectRole.TALISMAN, Talismans.CINNABAR.get(), 8, "cinnabar_purchase", false);
         add(all, "buy_dust", SectRole.TALISMAN, Talismans.DUST.get(), 16, "dust_purchase", false);
         add(all, "cod", SectRole.GATHER, Items.COOKED_COD, 4, "supplies", true);
         add(all, "arrows", SectRole.GATHER, Items.ARROW, 16, "supplies", true);
         add(all, "wool", SectRole.SERVICE, Items.WHITE_WOOL, 8, "supplies", true);
         add(all, "leather", SectRole.SERVICE, Items.LEATHER, 4, "supplies", true);
         add(all, "bricks", SectRole.BUILD, Items.STONE_BRICKS, 16, "bricks", true);
         add(all, "pick", SectRole.BUILD, Items.IRON_PICKAXE, 1, "iron_pick", true);
         common = List.copyOf(all);
      }

      ArrayList<SectMarket.Offer> all = new ArrayList<>(common);
      boolean heart=((sect.day()+sect.context.id().hashCode())&1)==0;
      add(all,heart?"inner_heart":"inner_ocean",SectRole.LIBRARY,heart?InnerArts.SWORD.get():InnerArts.MANA.get(),1,"skill_book",true);
      add(all,"sect_skill_book",SectRole.LIBRARY,FoundationItems.MANUALS.get(TrainingBar.BOOKS.contains(sect.manual)?sect.manual:"basic_sword").get(),1,"skill_book",true);
      add(all,"dash_book",SectRole.LIBRARY,FoundationItems.MANUALS.get("piercing_sword").get(),1,"skill_book",true);
      ManualDefinition higher = ManualDefinition.find(ManualDefinition.find(sect.manual).family() + "_foundation");
      add(all, "sect_foundation_manual", SectRole.LIBRARY, FoundationItems.MANUALS.get(higher.id()).get(), 1, "foundation_manual", true);
      add(all, "contribution_stone_5", SectRole.SERVICE, CultivationResources.STONE.get(), 5, "contribution_stone_5", true);
      add(all, "contribution_stone_2", SectRole.SERVICE, CultivationResources.STONE_2.get(), 1, "contribution_stone_2", true);
      return all;
   }

   static List<SectMarket.Offer> visible(SectData.Sect sect, SectRole role) {
      return offers(sect).stream().filter(o -> o.sale() && (role == null || o.role() == role)).toList();
   }

   static int remaining(ServerPlayer player, SectData.Sect sect, SectMarket.Offer offer) {
      SectData.Account a = sect.account(player.getUUID());
      a.refreshDay(sect.day());
      return Math.max(0, offer.quota() - a.trades.getOrDefault(offer.id(), 0));
   }

   static boolean trade(ServerPlayer player, SectData.Sect sect, SectRole role, String id) {
      SectData.Account a = sect.account(player.getUUID());
      if (a.enemy) {
         return false;
      } else if (SectMembership.member(player, sect.context.id()) && a.relation >= 0) {
         SectMarket.Offer offer = visible(sect, role).stream().filter(o -> o.id().equals(id)).findFirst().orElse(null);
         if (offer != null && remaining(player, sect, offer) > 0) {
            if (!offer.id().equals("sect_foundation_manual") || FoundationBreakthrough.founded(player) && a.relation >= 0) {
               int price = offer.price(player, sect);
               if (a.contribution < price) {
                  player.displayClientMessage(Component.translatable("sect.xiuxian.exchange.funds", price), true);
                  return false;
               } else {
                  a.contribution -= price;
                  SectMembership.give(player, offer.stack().copy());
                  a.trades.merge(offer.id(), 1, Integer::sum);
                  if (a.tradeReputation < 3) {
                     a.tradeReputation++;
                     a.relation = Math.min(100, a.relation + 1);
                  }

                  SectData.get(player.getServer()).setDirty();
                  SectNetwork.sync(player);
                  return true;
               }
            } else {
               player.displayClientMessage(Component.translatable("foundation_manual.xiuxian.trade_gate"), true);
               return false;
            }
         } else {
            return false;
         }
      } else {
         player.displayClientMessage(Component.translatable("sect.xiuxian.exchange.members_only"), true);
         return false;
      }
   }

   private SectMarket() {
   }

   public static record Offer(String id, SectRole role, ItemStack stack, String category, boolean sale) {
      public int price() {
         return SectConfig.PRICES.get(this.category).price().get();
      }

      public int quota() {
         return SectConfig.PRICES.get(this.category).quota().get();
      }

      public int price(ServerPlayer player, SectData.Sect sect) {
         return this.sale && SectMembership.member(player, sect.context.id()) && sect.account(player.getUUID()).relation >= 0
            ? Math.max(1, (this.price() * 4 + 4) / 5)
            : this.price();
      }
   }
}
