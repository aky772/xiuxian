package dev.xiuxian;

import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters;
import net.minecraftforge.common.CreativeModeTabRegistry;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

@GameTestHolder("xiuxian_creative_tab")
@PrefixGameTestTemplate(false)
public final class CreativeTabGameTests {
   @GameTest(
      template = "empty"
   )
   public static void tabIsVisibleOnFirstPageAndContainsModItems(GameTestHelper h) {
      List<CreativeModeTab> tabs = CreativeModeTabRegistry.getSortedCreativeModeTabs();
      h.assertTrue(tabs.contains(Xiuxian.TAB.get()), "Mod tab is registered in sorted tabs");
      h.assertTrue(tabs.indexOf(Xiuxian.TAB.get()) == 0, "Mod category is on first page, actual index=" + tabs.indexOf(Xiuxian.TAB.get()));
      Xiuxian.TAB.get().buildContents(new ItemDisplayParameters(FeatureFlags.REGISTRY.allFlags(), true, h.getLevel().registryAccess()));
      h.assertTrue(tabs.contains(Xiuxian.CREATURE_TAB.get()), "Creature catalogue is registered");

      for(var tab:List.of(Xiuxian.BOOK_TAB.get(),Xiuxian.GEAR_TAB.get(),Xiuxian.DROP_TAB.get(),Xiuxian.CREATURE_TAB.get()))tab.buildContents(new ItemDisplayParameters(FeatureFlags.REGISTRY.allFlags(),true,h.getLevel().registryAccess()));
      for (RegistryObject<Item> entry : Xiuxian.ITEMS.getEntries()) {
         var target=List.of(Xiuxian.TAB.get(),Xiuxian.BOOK_TAB.get(),Xiuxian.GEAR_TAB.get(),Xiuxian.DROP_TAB.get(),Xiuxian.CREATURE_TAB.get()).get(Xiuxian.group(entry.get()));
         if(entry.get() instanceof net.minecraft.world.item.SpawnEggItem || Xiuxian.group(entry.get())==3)
            h.assertTrue(!Xiuxian.TAB.get().contains(new ItemStack(entry.get())),"no duplicates "+entry.getId());
         h.assertTrue(target.contains(new ItemStack(entry.get())), "Registered mod item is present: " + entry.getId());
      }

      System.out.println("XIUXIAN_TABS eggs="+Xiuxian.CREATURE_TAB.get().getDisplayItems().size()+" drops="+Xiuxian.DROP_TAB.get().getDisplayItems().size());
      h.succeed();
   }
}
