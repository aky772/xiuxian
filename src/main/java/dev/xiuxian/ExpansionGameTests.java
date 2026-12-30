package dev.xiuxian;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public final class ExpansionGameTests {
   @GameTest(
      batch = "expansions",
      template = "formation_arena"
   )
   public static void questAccountRoundTripPreservesTemporaryHostility(GameTestHelper h) {
      SectData.Sect sect = SectGameTests.sect(h, 7001);
      SectData.Account account = sect.account(UUID.randomUUID());
      account.questDay = 42L;
      account.questOffers.addAll(List.of("hunt_azure_fang", "deliver_qi_herb"));
      account.questProgress.put("hunt_azure_fang", 2);
      account.questClaimed.add("deliver_qi_herb");
      account.temporaryUntil = 123456L;
      account.lastIncident = 654321L;
      account.lastSource = "attack:npc";
      SectData.Account restored = SectData.Account.load(account.save());
      h.assertTrue(restored.questDay == 42L && restored.questOffers.equals(account.questOffers), "Quest day and offers survive NBT");
      h.assertTrue(restored.questProgress.get("hunt_azure_fang") == 2, "Kill progress survives NBT");
      h.assertTrue(restored.questClaimed.equals(account.questClaimed), "Claimed rewards survive NBT");
      h.assertTrue(
         restored.temporaryUntil == 123456L && restored.lastIncident == 654321L && restored.lastSource.equals("attack:npc"),
         "Existing temporary hostility fields now round-trip too"
      );
      h.succeed();
   }

   @GameTest(
      batch = "expansions",
      template = "formation_arena"
   )
   public static void dailyOffersAreStableAndUnique(GameTestHelper h) {
      ServerPlayer p = SectGameTests.player(h, 3);
      SectData.Sect sect = SectGameTests.sect(h, 7002);
      List<String> first = SectQuests.generateOffers(p, sect, 17L);
      List<String> second = SectQuests.generateOffers(p, sect, 17L);
      h.assertTrue(first.size() == 3 && new HashSet<>(first).size() == first.size(), "Three distinct daily offers");
      h.assertTrue(first.equals(second), "Same player, sect and day produce the same board");
      h.assertTrue(first.stream().allMatch(id -> SectQuests.find(id) != null), "Every offer resolves to a catalog entry");
      h.succeed();
   }

   @GameTest(
      batch = "expansions",
      template = "formation_arena"
   )
   public static void bountyClaimPaysOnceAndDeliveryConsumesItems(GameTestHelper h) {
      ServerPlayer p = SectGameTests.player(h, 3);
      SectData.Sect sect = SectGameTests.sect(h, 7003);
      h.assertTrue(SectMembership.join(p, sect) == SectMembership.Result.JOINED, "Test disciple joins the sect");
      SectQuests.ensureDay(p, sect);
      SectData.Account account = sect.account(p.getUUID());
      account.questDay = sect.day();
      account.questOffers.clear();
      account.questOffers.add("hunt_azure_fang");
      account.questProgress.clear();
      account.questClaimed.clear();
      account.questProgress.put("hunt_azure_fang", 3);
      int contribution = account.contribution;
      SectQuests.act(p, p, sect, "claim:hunt_azure_fang");
      h.assertTrue(account.questClaimed.contains("hunt_azure_fang"), "Bounty is marked claimed");
      h.assertTrue(account.contribution == contribution + 12, "Hunting bounty pays exactly its contribution reward");
      SectQuests.act(p, p, sect, "claim:hunt_azure_fang");
      h.assertTrue(account.contribution == contribution + 12, "Clicking claim again never pays twice");
      account.questOffers.add("deliver_qi_herb");
      account.questProgress.put("deliver_qi_herb", 0);
      p.getInventory().add(new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.QI).get(), 8));
      Item herb = Xiuxian.HERB_ITEMS.get(HerbKind.QI).get();
      int before = account.contribution;
      SectQuests.act(p, p, sect, "claim:deliver_qi_herb");
      h.assertTrue(account.questClaimed.contains("deliver_qi_herb"), "Delivery bounty is marked claimed");
      h.assertTrue(p.getInventory().countItem(herb) == 0, "Delivery consumes exactly eight qi herbs");
      h.assertTrue(account.contribution == before + 8, "Delivery bounty pays its contribution reward");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void expeditionsAreFreshInstancesAndPersist(GameTestHelper h) {
      XuanYueData data = XuanYueData.get(h.getLevel());
      XuanYueData.Room first = data.allocateExpedition("expedition-test:" + UUID.randomUUID(), DungeonKind.XUANYUE);
      XuanYueData.Room second = data.allocateExpedition(first.party, DungeonKind.XUANYUE);
      h.assertTrue(first.id == second.id && first.expedition && second.expedition, "Teammates queuing together share one fresh expedition room");
      h.assertTrue(
         data.allocateExpedition("other-expedition:" + UUID.randomUUID(), DungeonKind.XUANYUE).id != first.id,
         "Different parties get independent expedition rooms"
      );
      XuanYueData.Room old = data.allocate("expedition-persistent:" + UUID.randomUUID(), DungeonKind.XUANYUE);
      h.assertTrue(!old.expedition && data.allocate(old.party) == old, "Ordinary exploration keeps its repeat-entry semantics");
      first.members.add(UUID.randomUUID());
      first.bossDefeated = true;
      first.expeditionRewarded = true;
      data.forgetExpedition(first);
      h.assertTrue(data.allocateExpedition(first.party, first.kind).id != first.id, "A completed expedition opens a fresh instance on the next run");
      XuanYueData restoredData = XuanYueData.load(data.save(new CompoundTag()));
      XuanYueData.Room restored = restoredData.rooms.get(first.id);
      h.assertTrue(restored.expedition && restored.expeditionRewarded && restored.bossDefeated, "Expedition flags survive restart");
      h.assertTrue(restored.members.equals(first.members), "Expedition membership survives restart");
      h.assertTrue(restoredData.allocate(first.party, first.kind).id != first.id, "A saved expedition is not re-offered by ordinary allocation");
      h.succeed();
   }

   @GameTest(
      batch = "expansions",
      template = "formation_arena"
   )
   public static void recyclingAcceptsOnlyRawHerbsWithinDailyQuota(GameTestHelper h) {
      ServerPlayer p = SectGameTests.player(h, 3);
      SectData.Sect sect = SectGameTests.sect(h, 7004);
      h.assertTrue(SectMembership.join(p, sect) == SectMembership.Result.JOINED, "Test disciple joins the sect");
      SectData.Account account = sect.account(p.getUUID());
      p.getInventory().add(new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.QI).get(), 6));
      int before = account.contribution;

      for (int i = 0; i < 6; i++) {
         SectRecycling.act(p, p, sect, HerbKind.QI.id);
      }

      h.assertTrue(account.contribution == before + 4, "Only four qi herbs are accepted per day, each worth one contribution");
      h.assertTrue(p.getInventory().countItem(Xiuxian.HERB_ITEMS.get(HerbKind.QI).get()) == 2, "Rejected quota keeps the remaining herbs");
      Item pill = Alchemy.item("healing_pill");
      p.getInventory().add(new ItemStack(pill));
      SectRecycling.act(p, p, sect, "healing_pill");
      h.assertTrue(p.getInventory().countItem(pill) == 1 && account.contribution == before + 4, "Processed pills are never recycled");
      h.succeed();
   }

   @GameTest(
      batch = "expansions",
      template = "formation_arena"
   )
   public static void wanderingMerchantStockIsDailyRandomAndPaidInStones(GameTestHelper h) {
      ServerPlayer p = SectGameTests.player(h, 1);
      SpiritMerchant merchant = SpiritMerchants.MERCHANT.get().create(h.getLevel());
      h.assertTrue(merchant != null, "Merchant entity can be created");
      List<SpiritMerchantTrade.Offer> first = SpiritMerchantTrade.offers(p, merchant);
      List<SpiritMerchantTrade.Offer> second = SpiritMerchantTrade.offers(p, merchant);
      h.assertTrue(first.size() == 6 && first.equals(second), "Six stable offers for one merchant and day");
      h.assertTrue(first.stream().map(SpiritMerchantTrade.Offer::item).distinct().count() == 6L, "Stock contains no duplicate goods");
      p.getInventory().clearContent();
      p.getInventory().add(new ItemStack(CultivationResources.STONE.get(), 100));
      SpiritMerchantTrade.Offer offer = first.get(0);
      SpiritMerchantTrade.act(p, merchant, "merchant:buy:0");
      h.assertTrue(p.getInventory().countItem(CultivationResources.STONE.get()) == 100 - offer.price(), "Merchant deducts exactly the spirit-stone price");
      h.assertTrue(p.getInventory().countItem(offer.item()) >= offer.count(), "Merchant delivers the purchased random goods");
      h.succeed();
   }

   @GameTest(
      batch = "expansions",
      template = "formation_arena"
   )
   public static void switchingClearsOnlyOldContributionAndContributionCommandAdjustsIt(GameTestHelper h) {
      ServerPlayer p = SectGameTests.player(h, 3);
      SectData.Sect old = SectGameTests.sect(h, 7005);
      SectData.Sect next = SectGameTests.sect(h, 7006);
      h.assertTrue(SectMembership.join(p, old) == SectMembership.Result.JOINED, "First sect joined");
      old.account(p.getUUID()).contribution = 7;
      h.assertTrue(
         SectMembership.join(p, next) == SectMembership.Result.JOINED, "Switching succeeds even when old contribution is below the old twenty-point threshold"
      );
      h.assertTrue(old.account(p.getUUID()).contribution == 0, "Leaving clears the old sect contribution");
      h.assertTrue(next.account(p.getUUID()).contribution == 10, "New sect still grants its first-join contribution");
      next.account(p.getUUID()).contribution = 3;
      int added = ContributionCommand.add(p.createCommandSourceStack().withPermission(4), List.of(p), 15);
      h.assertTrue(added == 1 && next.account(p.getUUID()).contribution == 18, "Contribution command adds to the current sect account");
      int set = ContributionCommand.set(p.createCommandSourceStack().withPermission(4), List.of(p), 5);
      h.assertTrue(set == 1 && next.account(p.getUUID()).contribution == 5, "Contribution command can set an exact value");
      int queried = h.getLevel().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "xiuxian contribution");
      h.assertTrue(queried == 1, "Registered /xiuxian contribution self-query runs");
      h.succeed();
   }

   private ExpansionGameTests() {
   }
}
