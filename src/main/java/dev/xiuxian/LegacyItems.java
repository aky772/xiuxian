package dev.xiuxian;

import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.ForgeRegistries.Keys;
import net.minecraftforge.registries.MissingMappingsEvent.Mapping;

@EventBusSubscriber(
   modid = "xiuxian"
)
public class LegacyItems {
   @SubscribeEvent
   public static void remapLeaves(MissingMappingsEvent event) {
      for (Mapping<Item> mapping : event.getMappings(Keys.ITEMS, "xiuxian")) {
         if (mapping.getKey().getPath().equals("qi_leaf")) {
            mapping.remap(Xiuxian.HERB_ITEM.get());
         }
      }
   }
}
