package dev.xiuxian;

import com.mojang.brigadier.ParseResults;
import java.util.Map.Entry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public class BlockItemGameTests {
   @GameTest(
      template = "empty"
   )
   public static void everyModBlockHasGiveableItem(GameTestHelper helper) {
      helper.assertTrue(Xiuxian.TAB.isPresent(), "Independent Xiuxian creative tab must be registered");
      CommandSourceStack commandSource = helper.getLevel().getServer().createCommandSourceStack().withPermission(4);

      for (Entry<ResourceKey<Block>, Block> entry : ForgeRegistries.BLOCKS.getEntries()) {
         ResourceLocation id = entry.getKey().location();
         if (id.getNamespace().equals("xiuxian")) {
            boolean var10001;
            label28: {
               helper.assertTrue(ForgeRegistries.ITEMS.containsKey(id), "Missing /give item for " + id);
               Item item = ForgeRegistries.ITEMS.getValue(id);
               if (item instanceof BlockItem blockItem && blockItem.getBlock() == entry.getValue()) {
                  var10001 = true;
                  break label28;
               }

               var10001 = false;
            }

            helper.assertTrue(var10001, "Item ID must place matching block: " + id);
            ParseResults<CommandSourceStack> parsed = helper.getLevel().getServer().getCommands().getDispatcher().parse("give @p " + id, commandSource);
            helper.assertTrue(!parsed.getReader().canRead() && parsed.getExceptions().isEmpty(), "/give must parse block item ID: " + id);
         }
      }

      helper.succeed();
   }
}
