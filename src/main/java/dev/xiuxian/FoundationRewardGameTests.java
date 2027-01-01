package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("xiuxian_foundation_arts")
@PrefixGameTestTemplate(false)
public final class FoundationRewardGameTests {
   static final Map<String, FoundationRewardGameTests.Reward> REWARDS = new LinkedHashMap<>();
   static final String STONES = "xiuxian:spirit_stone_tier_2";

   static ServerPlayer buyer(GameTestHelper h, boolean founded) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), founded ? "ChapterBuyer" : "QiBuyer"));
      if (founded) {
         FoundationTestPill.complete(p);
      } else {
         Cultivation.initiate(p);
      }

      p.setPos(h.absolutePos(new BlockPos(4, 2, 4)).getCenter());
      p.getInventory().add(new ItemStack(CultivationResources.STONE.get(), 100));
      return p;
   }

   @GameTest(
      template = "arena"
   )
   public static void bossTablesGuaranteeThemedChapterAndSupplies(GameTestHelper h) {
      ServerLevel level = h.getLevel();
      MinecraftServer server = level.getServer();
      HashSet<String> allServed = new HashSet<>();

      for (DungeonKind kind : DungeonKind.values()) {
         FoundationRewardGameTests.Reward spec = REWARDS.get(kind.id);
         h.assertTrue(spec != null, "Reward expectation exists for " + kind.id);
         String tableName = "entities/" + kind.id + "_boss";
         ResourceLocation tableId = new ResourceLocation("xiuxian", tableName);
         DungeonBoss boss = DungeonBosses.TYPES.get(kind).get().create(level);
         h.assertTrue(boss != null && tableId.equals(boss.getLootTable()), "Living boss death uses its own entity loot table: " + tableId);
         LootTable table = server.getLootData().getLootTable(tableId);
         h.assertTrue(table != LootTable.EMPTY, "Boss loot table is loaded: " + tableId);

         for (String name : List.of("xiuxian_boss_stones", "xiuxian_foundation_chapters", "xiuxian_boss_theme_supply", "xiuxian_boss_bonus_supply")) {
            h.assertTrue(table.getPool(name) != null, "Named reward pool present: " + kind.id + "/" + name);
         }

         LootParams params = new Builder(level)
            .withParameter(LootContextParams.THIS_ENTITY, boss)
            .withParameter(LootContextParams.ORIGIN, boss.position())
            .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().genericKill())
            .create(LootContextParamSets.ENTITY);
         HashMap<String, String> chapterIds = new HashMap<>();

         for (String family : spec.chapters()) {
            chapterIds.put("xiuxian:" + family + "_foundation", family);
         }

         h.assertTrue(
            chapterIds.size() == spec.chapters().size() && spec.chapters().stream().allMatch(f -> ManualDefinition.find(f + "_foundation") != null),
            "Only real Foundation chapter items: " + kind.id
         );
         String primaryId = "xiuxian:" + spec.primary().id();
         String bonusId = "xiuxian:" + spec.bonus().id();
         HashSet<String> allowed = new HashSet<>(chapterIds.keySet());
         allowed.add("xiuxian:spirit_stone_tier_2");
         allowed.add(primaryId);
         allowed.add("xiuxian:piaomiao_lu");
         allowed.add(bonusId);
         HashSet<String> seenChapters = new HashSet<>();
         boolean bonusSeen = false;
         boolean bonusAbsent = false;

         for (int roll = 0; roll < 600; roll++) {
            ObjectArrayList<ItemStack> drops = table.getRandomItems(params);
            HashMap<String, Integer> counts = new HashMap<>();
            ObjectListIterator chapterCount = drops.iterator();

            while (chapterCount.hasNext()) {
               ItemStack stack = (ItemStack)chapterCount.next();
               if (!stack.isEmpty()) {
                  counts.merge(ForgeRegistries.ITEMS.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
               }
            }

            h.assertTrue(counts.getOrDefault("xiuxian:piaomiao_lu",0)==1,"one record");
            h.assertTrue(allowed.containsAll(counts.keySet()), "No unexpected drop in " + kind.id + " table: " + counts);
            h.assertTrue(
               counts.containsKey("xiuxian:spirit_stone_tier_2") && inRange(counts.get("xiuxian:spirit_stone_tier_2"), 2, 4),
               "Guaranteed two to four tier-two spirit stones: " + counts
            );
            int chapterCountx = 0;
            String picked = null;

            for (Entry<String, String> entry : chapterIds.entrySet()) {
               if (counts.containsKey(entry.getKey())) {
                  chapterCountx += counts.get(entry.getKey());
                  picked = entry.getValue();
               }
            }

            h.assertTrue(chapterCountx == 1 && picked != null, "Exactly one matching Foundation chapter is guaranteed: " + kind.id + " " + counts);
            seenChapters.add(picked);
            allServed.add(picked);
            h.assertTrue(
               counts.containsKey(primaryId) && inRange(counts.get(primaryId), spec.primary().min(), spec.primary().max()),
               "Themed primary supply is guaranteed within its count range: " + kind.id + " " + counts
            );
            if (counts.containsKey(bonusId)) {
               bonusSeen = true;
               h.assertTrue(
                  inRange(counts.get(bonusId), spec.bonus().min(), spec.bonus().max()), "Optional bonus uses its own count range: " + kind.id + " " + counts
               );
            } else {
               bonusAbsent = true;
            }
         }

         h.assertTrue(seenChapters.equals(spec.chapters()), "Every thematic chapter can drop from " + kind.id + ": " + seenChapters);
         h.assertTrue(bonusSeen && bonusAbsent, "Fifty percent bonus supply both appears and stays absent: " + kind.id);
      }

      h.assertTrue(allServed.size() == 22, "All 22 Foundation chapters have at least one boss source: " + allServed.size());

      for (ManualDefinition manual : ManualDefinition.ALL) {
         if (manual.foundation()) {
            h.assertTrue(allServed.contains(manual.family()), "Chapter has a boss source: " + manual.id());
         }
      }

      h.succeed();
   }

   private static boolean inRange(Integer value, int min, int max) {
      return value != null && value >= min && value <= max;
   }

   @GameTest(
      template = "arena"
   )
   public static void sectMarketFoundationChapterGatePriceAndQuota(GameTestHelper h) {
      ServerLevel level = h.getLevel();
      SectData data = SectData.get(level);
      SectContext context = SectContext.create(
         level.getSeed() + 901L, level.dimension().location().toString(), new ChunkPos(h.absolutePos(new BlockPos(4, 2, 4)))
      );
      SectData.Sect sect = data.touch(context);
      sect.initialized = true;
      SectMarket.Offer offer = SectMarket.offers(sect).stream().filter(o -> o.id().equals("sect_foundation_manual")).findFirst().orElseThrow();
      Item expected = FoundationItems.MANUALS.get(ManualDefinition.find(sect.manual).family() + "_foundation").get();
      h.assertTrue(offer.stack().is(expected) && offer.stack().getCount() == 1, "Sect sells only its own family's Foundation chapter");
      h.assertTrue(
         offer.role() == SectRole.LIBRARY && offer.price() == 48 && offer.quota() == 1,
         "Library offer uses the configured foundation_manual price and daily quota"
      );
      ServerPlayer qi = buyer(h, false);
      int qiStones = qi.getInventory().countItem(CultivationResources.STONE.get());
      h.assertTrue(!SectMarket.trade(qi, sect, null, "sect_foundation_manual"), "A Qi cultivator cannot buy a Foundation chapter");
      h.assertTrue(
         qi.getInventory().countItem(CultivationResources.STONE.get()) == qiStones && qi.getInventory().countItem(expected) == 0,
         "Rejected Qi purchase takes no spirit stones"
      );
      ServerPlayer founded = buyer(h, true);
      h.assertTrue(SectMarket.trade(founded, sect, null, "sect_foundation_manual"), "A Foundation cultivator with non-negative standing can buy");
      h.assertTrue(
         founded.getInventory().countItem(expected) == 1 && founded.getInventory().countItem(CultivationResources.STONE.get()) == 52,
         "Buyer receives the chapter and pays 48 ordinary spirit stones"
      );
      h.assertTrue(!SectMarket.trade(founded, sect, null, "sect_foundation_manual"), "The same NPC or another one shares the one-per-day quota");
      ServerPlayer hostile = buyer(h, true);
      sect.account(hostile.getUUID()).relation = -1;
      h.assertTrue(
         !SectMarket.trade(hostile, sect, null, "sect_foundation_manual") && hostile.getInventory().countItem(expected) == 0,
         "Negative standing blocks the Foundation chapter purchase"
      );
      h.succeed();
   }

   static {
      REWARDS.put(
         "xuanyue",
         new FoundationRewardGameTests.Reward(
            Set.of("metal_origin", "thick_earth", "earth_metal", "metal_wood", "stone_sword"),
            new FoundationRewardGameTests.Supply("spirit_stone_tier_2", 1, 2),
            new FoundationRewardGameTests.Supply("healing_pill", 1, 2)
         )
      );
      REWARDS.put(
         "canglan",
         new FoundationRewardGameTests.Reward(
            Set.of("dark_water", "frost", "wind", "thunder", "water_fire", "ice_water", "wind_thunder"),
            new FoundationRewardGameTests.Supply("healing_pill", 2, 3),
            new FoundationRewardGameTests.Supply("cleansing_pill", 1, 2)
         )
      );
      REWARDS.put(
         "chixiao",
         new FoundationRewardGameTests.Reward(
            Set.of("scarlet_fire", "greenwood", "wood_fire", "water_fire", "metal_wood"),
            new FoundationRewardGameTests.Supply("condensing_fruit", 2, 4),
            new FoundationRewardGameTests.Supply("warming_liquid", 1, 2)
         )
      );
      REWARDS.put(
         "wanjian",
         new FoundationRewardGameTests.Reward(
            Set.of("basic_sword", "breeze_sword", "stone_sword", "river_sword", "piercing_sword", "returning_sword", "lone_sword", "radiant_sword_fragment"),
            new FoundationRewardGameTests.Supply("spirit_gold_sword", 1, 1),
            new FoundationRewardGameTests.Supply("spirit_gold_ingot", 1, 2)
         )
      );
   }

   static record Reward(Set<String> chapters, FoundationRewardGameTests.Supply primary, FoundationRewardGameTests.Supply bonus) {
   }

   static record Supply(String id, int min, int max) {
   }
}
