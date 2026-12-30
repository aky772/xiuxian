package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_test_pill")
@PrefixGameTestTemplate(false)
public final class FoundationTestPillGameTests {
   @GameTest(
      template = "empty"
   )
   public static void mortalToFullFoundationAndRepeatedUse(GameTestHelper h) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "PillTester"));
      CultivationFoundation.ensure(p);
      List<String> roots = CultivationFoundation.roots(p);
      CompoundTag tag = CultivationFoundation.data(p);
      tag.putString("SectId", "keep-test");
      tag.putInt("BreakthroughWeakness", 36000);
      tag.putBoolean("FoundationMedicine", true);
      CultivationFoundation.save(p, tag);
      ItemStack stack = new ItemStack(FoundationContent.TEST_PILL.get(), 2);
      stack.finishUsingItem(h.getLevel(), p);
      h.assertTrue(
         stack.getCount() == 1 && Cultivation.initiated(p) && Cultivation.progress(p).level() == 9 && FoundationBreakthrough.founded(p),
         "Survival consumption completes both realm flags"
      );
      h.assertTrue(
         RealmProgression.layer(p) == 9 && RealmProgression.progress(p).full(RealmProgression.foundationBase()), "Actual Foundation IX progress is capped full"
      );
      h.assertTrue(
         p.getMaxHealth() == 82.0F
            && p.getAttributeValue(Attributes.ATTACK_DAMAGE) == 26.0
            && p.getHealth() == 82.0F
            && CultivationFoundation.mana(p) == CultivationFoundation.maxMana(p),
         "Real attributes, health and mana match completed Foundation"
      );
      h.assertTrue(
         FoundationBreakthrough.weakness(p) == 0
            && !FoundationBreakthrough.medicine(p)
            && CultivationFoundation.roots(p).equals(roots)
            && CultivationFoundation.data(p).getString("SectId").equals("keep-test"),
         "Clear breakthrough state while preserving existing identity data"
      );
      stack.finishUsingItem(h.getLevel(), p);
      h.assertTrue(
         stack.isEmpty() && p.getMaxHealth() == 82.0F && p.getAttributeValue(Attributes.ATTACK_DAMAGE) == 26.0, "Repeated use does not stack realm attributes"
      );
      CompoundTag saved = p.getPersistentData().copy();
      FakePlayer copy = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "PillReload"));
      copy.getPersistentData().merge(saved);
      Cultivation.applyAttributes(copy);
      h.assertTrue(
         RealmProgression.progress(copy).full(RealmProgression.foundationBase()) && RealmProgression.layer(copy) == 9,
         "Completion survives persisted data read"
      );
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void creativeRetainsPillAndNoRecipe(GameTestHelper h) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "CreativePill"));
      p.getAbilities().instabuild = true;
      ItemStack stack = new ItemStack(FoundationContent.TEST_PILL.get());
      stack.finishUsingItem(h.getLevel(), p);
      h.assertTrue(stack.getCount() == 1 && RealmProgression.layer(p) == 9, "Creative use retains the item");

      for (Recipe<?> recipe : h.getLevel().getRecipeManager().getRecipes()) {
         h.assertTrue(!recipe.getResultItem(h.getLevel().registryAccess()).is(FoundationContent.TEST_PILL.get()), "No recipe yields the test pill");
      }

      h.succeed();
   }
}
