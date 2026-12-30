package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public class FurnaceGameTests {
   @GameTest(
      template = "empty",
      timeoutTicks = 230
   )
   public static void allHerbsProduceMatchingElixirs(GameTestHelper helper) {
      HerbKind[] herbs = HerbKind.values();

      for (int i = 0; i < herbs.length; i++) {
         BlockPos pos = new BlockPos(1 + i % 3, 1, 1 + i / 3);
         helper.setBlock(pos, Xiuxian.FURNACE.get());
         FurnaceEntity furnace = (FurnaceEntity)helper.getBlockEntity(pos);
         furnace.setItem(0, new ItemStack(Xiuxian.HERB_ITEMS.get(herbs[i]).get()));
         furnace.setItem(1, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER));
      }

      helper.runAfterDelay(205L, () -> {
         for (int ix = 0; ix < herbs.length; ix++) {
            FurnaceEntity furnacex = (FurnaceEntity)helper.getBlockEntity(new BlockPos(1 + ix % 3, 1, 1 + ix / 3));
            helper.assertTrue(furnacex.getItem(2).is(Xiuxian.ELIXIRS.get(herbs[ix]).get()), "Wrong elixir for " + herbs[ix].id);
            helper.assertTrue(furnacex.getItem(0).isEmpty() && furnacex.getItem(1).isEmpty(), "Ingredients not consumed for " + herbs[ix].id);
         }

         helper.succeed();
      });
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 230
   )
   public static void brewAndConsumeIngredients(GameTestHelper helper) {
      BlockPos pos = new BlockPos(1, 1, 1);
      helper.setBlock(pos, Xiuxian.FURNACE.get());
      FurnaceEntity furnace = (FurnaceEntity)helper.getBlockEntity(pos);
      furnace.setItem(0, new ItemStack(Xiuxian.HERB_ITEM.get(), 2));
      furnace.setItem(1, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER));
      helper.runAfterDelay(205L, () -> {
         helper.assertTrue(furnace.getItem(2).is(Xiuxian.LIQUID.get()), "Expected one elixir");
         helper.assertTrue(furnace.getItem(0).getCount() == 1, "Must consume exactly one herb");
         helper.assertTrue(furnace.getItem(1).isEmpty(), "Must consume water bottle");
         helper.succeed();
      });
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 230
   )
   public static void fullOutputPreservesInputs(GameTestHelper helper) {
      BlockPos pos = new BlockPos(1, 1, 1);
      helper.setBlock(pos, Xiuxian.FURNACE.get());
      FurnaceEntity furnace = (FurnaceEntity)helper.getBlockEntity(pos);
      furnace.setItem(0, new ItemStack(Xiuxian.HERB_ITEM.get()));
      furnace.setItem(1, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER));
      furnace.setItem(2, new ItemStack(Xiuxian.LIQUID.get()));
      helper.runAfterDelay(205L, () -> {
         helper.assertTrue(furnace.getItem(0).getCount() == 1 && FurnaceEntity.isWater(furnace.getItem(1)), "Full output must not consume ingredients");
         helper.assertTrue(furnace.data.get(0) == 0, "Full output must pause progress");
         helper.succeed();
      });
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 230
   )
   public static void rejectsNonWaterPotion(GameTestHelper helper) {
      BlockPos pos = new BlockPos(1, 1, 1);
      helper.setBlock(pos, Xiuxian.FURNACE.get());
      FurnaceEntity furnace = (FurnaceEntity)helper.getBlockEntity(pos);
      furnace.setItem(0, new ItemStack(Xiuxian.HERB_ITEM.get()));
      furnace.setItem(1, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.POISON));
      helper.runAfterDelay(205L, () -> {
         helper.assertTrue(furnace.getItem(2).isEmpty() && furnace.getItem(0).getCount() == 1, "Non-water potions must not brew");
         helper.succeed();
      });
   }
}
