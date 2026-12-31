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
   public static void tabOrderAndContents(GameTestHelper h) {
      List<CreativeModeTab> tabs = CreativeModeTabRegistry.getSortedCreativeModeTabs();
      var groups = java.util.Map.of(
          Xiuxian.Group.GENERAL, Xiuxian.TAB.get(), Xiuxian.Group.SWORD, Xiuxian.BOOK_TAB.get(),
          Xiuxian.Group.GEAR, Xiuxian.GEAR_TAB.get(), Xiuxian.Group.DROPS, Xiuxian.DROP_TAB.get(),
          Xiuxian.Group.EGGS, Xiuxian.CREATURE_TAB.get(), Xiuxian.Group.SPELL, Xiuxian.SPELL_TAB.get(),
          Xiuxian.Group.INNER, Xiuxian.INNER_TAB.get(), Xiuxian.Group.HERBS, Xiuxian.HERB_TAB.get(),
          Xiuxian.Group.DUNGEON, Xiuxian.DUNGEON_TAB.get());
      for (var tab : groups.values()) {
         tab.buildContents(new ItemDisplayParameters(FeatureFlags.REGISTRY.allFlags(), true, h.getLevel().registryAccess()));
         long before = tabs.stream().takeWhile(t -> t != tab).filter(t -> t.getType()==CreativeModeTab.Type.CATEGORY).count();
         System.out.println("XIUXIAN_TAB " + tab.getDisplayName().getString()+" index="+before+" items="+tab.getDisplayItems().size());
         h.assertTrue(tabs.contains(tab) && before >= 10 && !tab.getDisplayItems().isEmpty(), "category order " + before);
      }
      for (RegistryObject<Item> entry : Xiuxian.ITEMS.getEntries()) {
         var stack = new ItemStack(entry.get());
         h.assertTrue(groups.get(Xiuxian.group(entry.get())).contains(stack), "item missing " + entry.getId());
         h.assertTrue(groups.values().stream().filter(tab -> tab.contains(stack)).count()==1,"duplicate " + entry.getId());
      }
      h.assertTrue(Xiuxian.HERB_TAB.get().getDisplayItems().size()==15,"15 herbs");
      h.assertTrue(Xiuxian.INNER_TAB.get().getDisplayItems().size()==3,"3 inner manuals");
      for (var manual : ManualDefinition.ALL)
         h.assertTrue((manual.sword()?Xiuxian.BOOK_TAB:Xiuxian.SPELL_TAB).get().contains(
            new ItemStack(FoundationItems.MANUALS.get(manual.id()).get())),manual.id());
      h.succeed();
   }
}
