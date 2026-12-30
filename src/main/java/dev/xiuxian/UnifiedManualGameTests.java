package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public class UnifiedManualGameTests {
   private static FakePlayer player(GameTestHelper h) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "UnifiedManualTest"));
      CultivationFoundation.ensure(p);
      Cultivation.initiate(p);
      CompoundTag tag = CultivationFoundation.data(p);
      tag.putDouble("Mana", 100.0);
      CultivationFoundation.save(p, tag);
      BlockPos pos = h.absolutePos(new BlockPos(1, 1, 0));
      p.setPos((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5);
      p.setYRot(0.0F);
      p.setXRot(0.0F);
      p.setOnGround(true);
      return p;
   }

   @GameTest(
      template = "empty"
   )
   public static void swordBooksTeachTheirOwnAttacks(GameTestHelper h) {
      Zombie target = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 2));
      target.setNoAi(true);
      target.setNoGravity(true);

      for (ManualDefinition manual : ManualDefinition.ALL) {
         if (manual.sword() && !manual.foundation()) {
            FakePlayer p = player(h);
            ItemStack book = new ItemStack(FoundationItems.MANUALS.get(manual.id()).get());
            p.setItemSlot(EquipmentSlot.MAINHAND, book);
            book.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            h.assertTrue(CultivationFoundation.active(p) == null, "Reading sword book is not auto learning");
            h.assertTrue(SpellManuals.bookAction(p, new SpellManuals.BookAction(manual.id(), InteractionHand.MAIN_HAND, 0)), "Sword book activates cultivation");
            h.assertTrue(SpellManuals.bookAction(p, new SpellManuals.BookAction(manual.id(), InteractionHand.MAIN_HAND, 1)), "First sword page can be studied");
            p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            target.setHealth(20.0F);
            target.invulnerableTime = 0;
            h.assertTrue(SwordCombat.cast(p), "Same book supplies attack without a separate art: " + manual.id());
            h.assertTrue(SwordCombat.known(p).isEmpty(), "No standalone sword book was learned");
            h.assertTrue(SwordCombat.available(p).contains("recall"), "Recall is a shared utility");
            CompoundTag persisted = p.getPersistentData().getCompound("PlayerPersisted");
            persisted.putInt("xiuxian_level", 6);
            p.getPersistentData().put("PlayerPersisted", persisted);
            p.setItemSlot(EquipmentSlot.MAINHAND, book);
            boolean second = SpellManuals.bookAction(p, new SpellManuals.BookAction(manual.id(), InteractionHand.MAIN_HAND, 2));
            h.assertTrue(second == manual.coverage() >= 6, "Second page respects fragment coverage");
            if (second) {
               p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
               CompoundTag tag = CultivationFoundation.data(p);
               tag.putLong("SwordGlobalUntil", 0L);
               CultivationFoundation.save(p, tag);
               h.assertTrue(SwordCombat.cast(p), "Second sword art executes");
            }

            h.assertTrue(book.getCount() == 1, "Learning keeps the sword manual");
            FlyingSword projection = SwordCombat.current(p);
            if (projection != null) {
               projection.discard();
            }
         }
      }

      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void fragmentUpgradePreservesPracticeAndKnowledge(GameTestHelper h) {
      FakePlayer p = player(h);
      String fragment = "basic_sword_fragment_3";
      CultivationFoundation.learn(p, fragment);
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(FoundationItems.MANUALS.get(fragment).get()));
      SpellManuals.bookAction(p, new SpellManuals.BookAction(fragment, InteractionHand.MAIN_HAND, 1));
      ManualPractice.train(p, (double)Cultivation.MANUAL_PRACTICE_BASE.get().intValue());
      h.assertTrue(ManualPractice.rank(p) == 1, "Sword manuals gain independent levels");
      CultivationFoundation.learn(p, "basic_sword");
      h.assertTrue(ManualPractice.rank(p) == 1 && SpellManuals.learned(p, "basic_sword") == 1, "Completing same manual preserves rank and pages");
      CompoundTag persisted = p.getPersistentData().getCompound("PlayerPersisted");
      persisted.putInt("xiuxian_level", 6);
      p.getPersistentData().put("PlayerPersisted", persisted);
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(FoundationItems.MANUALS.get("basic_sword").get()));
      SpellManuals.bookAction(p, new SpellManuals.BookAction("basic_sword", InteractionHand.MAIN_HAND, 2));
      CultivationFoundation.select(p, fragment);
      h.assertTrue(!SwordCombat.available(p).contains("sweep"), "Three-layer fragment cannot use missing sixth-layer page");
      CultivationFoundation.learn(p, "stone_sword");
      h.assertTrue(ManualPractice.rank(p) == 0, "Different manual resets practice");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void rewardPoolHasFullAndPartialManuals(GameTestHelper h) {
      h.assertTrue(
         ManualDefinition.ALL.size() == 88 && ManualDefinition.ALL.stream().filter(m -> !m.foundation()).count() == 66L,
         "22 families keep their 66 Qi variants and gain 22 Foundation chapters"
      );
      HashMap<String, Set<Integer>> families = new HashMap<>();

      for (ManualDefinition manual : ManualDefinition.ALL) {
         families.computeIfAbsent(manual.family(), k -> new HashSet<>()).add(manual.coverage());
      }

      h.assertTrue(families.size() == 22 && families.values().stream().allMatch(v -> v.equals(Set.of(3, 6, 9))), "Every family has full and both fragments");

      for (String path : ManualLoot.CHESTS) {
         LootTable actual = h.getLevel().getServer().getLootData().getLootTable(new ResourceLocation("minecraft", path));
         h.assertTrue(
            actual != LootTable.EMPTY && actual.getPool("xiuxian_cultivation_manuals") != null, "Reward table is real and receives manual pool: " + path
         );
      }

      LootTable table = LootTable.lootTable().withPool(ManualLoot.pool()).build();
      LootParams params = new Builder(h.getLevel())
         .withParameter(LootContextParams.ORIGIN, h.absolutePos(new BlockPos(1, 1, 1)).getCenter())
         .create(LootContextParamSets.CHEST);
      Set<Integer> coverage = new HashSet<>();
      Set<Boolean> routes = new HashSet<>();
      int dropped = 0;
      Random seeds = new Random(20261103L);

      for (int sample = 0; sample < 2000; sample++) {
         for (ObjectListIterator var9 = table.getRandomItems(params, seeds.nextLong()).iterator(); var9.hasNext(); dropped++) {
            ItemStack stack = (ItemStack)var9.next();
            ManualDefinition manual = ManualDefinition.ALL.stream().filter(m -> stack.is(FoundationItems.MANUALS.get(m.id()).get())).findFirst().orElseThrow();
            coverage.add(manual.coverage());
            routes.add(manual.sword());
         }
      }

      h.assertTrue(
         coverage.equals(Set.of(3, 6, 9)) && routes.size() == 2 && dropped > 0 && dropped < 2000,
         "Seeded reward rolls contain both routes, complete books and fragments"
      );
      h.succeed();
   }
}
