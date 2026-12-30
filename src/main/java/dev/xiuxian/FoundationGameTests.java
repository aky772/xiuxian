package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public class FoundationGameTests {
   private static FakePlayer player(GameTestHelper h) {
      FakePlayer player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FoundationTest"));
      CultivationFoundation.ensure(player);
      Cultivation.initiate(player);
      return player;
   }

   @GameTest(
      template = "empty"
   )
   public static void rootsAndKnowledgePersist(GameTestHelper h) {
      FakePlayer player = player(h);
      CompoundTag before = CultivationFoundation.data(player).copy();
      CultivationFoundation.ensure(player);
      h.assertTrue(before.equals(CultivationFoundation.data(player)), "Testing roots must never reroll");
      h.assertTrue(CultivationFoundation.roots(player).size() >= 1 && CultivationFoundation.roots(player).size() <= 5, "Root count range");
      h.assertTrue(CultivationFoundation.learn(player, "basic_sword"), "Any root can learn sword manual");
      List<String> roots = CultivationFoundation.roots(player);

      for (ManualDefinition manual : ManualDefinition.ALL) {
         if (!manual.sword() && !manual.foundation()) {
            h.assertTrue(CultivationFoundation.learn(player, manual.id()) == roots.containsAll(manual.elements()), "Spell manual requires every root");
         }
      }

      h.assertTrue(!CultivationFoundation.select(player, "nonexistent"), "Reject unknown id");
      FakePlayer copy = player(h);
      CultivationFoundation.clone(player, copy);
      h.assertTrue(CultivationFoundation.data(player).equals(CultivationFoundation.data(copy)), "Clone preserves roots and knowledge");
      h.assertTrue(CultivationFoundation.select(copy, "basic_sword"), "Known manuals remain selectable");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void coverageAndNinthLayer(GameTestHelper h) {
      FakePlayer player = player(h);
      int base = Cultivation.progressBase();
      Cultivation.addProgress(player, Integer.MAX_VALUE);
      h.assertTrue(Cultivation.progress(player).equals(new CultivationProgress(1, base)), "Without manual first layer caps");
      h.assertTrue(Cultivation.cultivationRate(player) == 0.0, "Blocked cultivation stops");
      ItemStack pill = new ItemStack(CultivationResources.PILL.get());
      pill.finishUsingItem(h.getLevel(), player);
      h.assertTrue(pill.getCount() == 1, "Blocked player must retain pill");
      CultivationFoundation.learn(player, "radiant_sword_fragment");
      h.assertTrue(Cultivation.progress(player).level() == 2, "Learning a fragment unlocks promotion");
      Cultivation.addProgress(player, Integer.MAX_VALUE);
      h.assertTrue(Cultivation.progress(player).equals(new CultivationProgress(3, base * 3)), "Fragment caps third layer");
      CultivationFoundation.learn(player, "basic_sword");
      CompoundTag persisted = player.getPersistentData().getCompound("PlayerPersisted");
      persisted.putInt("xiuxian_level", 9);
      persisted.putInt("xiuxian_progress", 0);
      player.getPersistentData().put("PlayerPersisted", persisted);
      h.assertTrue(!CultivationFoundation.blocked(player), "Fresh ninth layer is not full");
      Cultivation.addProgress(player, 100);
      h.assertTrue(Cultivation.progress(player).points() == 100, "Ninth layer must accumulate");
      Cultivation.addProgress(player, Integer.MAX_VALUE);
      h.assertTrue(Cultivation.progress(player).equals(new CultivationProgress(9, base * 9)), "Ninth layer caps at full");
      h.assertTrue(CultivationFoundation.blocked(player), "Full ninth layer waits for active breakthrough");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void legacyAndEnergy(GameTestHelper h) {
      FakePlayer player = player(h);
      CompoundTag persisted = player.getPersistentData().getCompound("PlayerPersisted");
      persisted.remove("xiuxian_schema");
      persisted.putInt("xiuxian_level", 9);
      persisted.putInt("xiuxian_progress", 0);
      player.getPersistentData().put("PlayerPersisted", persisted);
      h.assertTrue(Cultivation.progress(player).full(Cultivation.progressBase()), "Old ninth layer remains full");
      persisted.putInt("xiuxian_level", 1);
      persisted.putInt("xiuxian_technique", 2);
      player.getPersistentData().put("PlayerPersisted", persisted);
      h.assertTrue(CultivationFoundation.coverage(player) == 9, "Legacy knowledge retains coverage");
      CultivationFoundation.regenerate(player);
      double mana = CultivationFoundation.mana(player);
      h.assertTrue(mana > 0.0 && mana <= 100.0, "Initiated player restores bounded energy");
      CultivationProgress progress = Cultivation.progress(player);
      h.assertTrue(CultivationFoundation.spendMana(player, mana), "Energy can be spent");
      h.assertTrue(Cultivation.progress(player).equals(progress), "Energy use must not spend cultivation");
      h.assertTrue(
         !CultivationFoundation.spendMana(player, 1.0) && !CultivationFoundation.spendMana(player, Double.NaN), "Reject insufficient or invalid spending"
      );
      h.succeed();
   }
}
