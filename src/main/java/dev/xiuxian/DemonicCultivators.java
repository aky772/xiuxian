package dev.xiuxian;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;

public final class DemonicCultivators {
   public static final RegistryObject<EntityType<DemonicCultivator>> CULTIVATOR = Beasts.ENTITIES
      .register(
         "demonic_cultivator",
         () -> Builder.<DemonicCultivator>of((type, level) -> new DemonicCultivator(type, level, false), MobCategory.MONSTER)
               .sized(0.6F, 1.95F)
               .clientTrackingRange(10)
               .build("xiuxian:demonic_cultivator")
      );
   public static final RegistryObject<EntityType<DemonicCultivator>> ELDER = Beasts.ENTITIES
      .register(
         "demonic_elder",
         () -> Builder.<DemonicCultivator>of((type, level) -> new DemonicCultivator(type, level, true), MobCategory.MONSTER)
               .sized(0.62F, 2.0F)
               .clientTrackingRange(10)
               .build("xiuxian:demonic_elder")
      );
   public static final RegistryObject<Item> EGG = Xiuxian.ITEMS
      .register("demonic_cultivator_spawn_egg", () -> new ForgeSpawnEggItem(CULTIVATOR, 4338224, 11622247, new Properties()));
   public static final RegistryObject<Item> ELDER_EGG = Xiuxian.ITEMS
      .register("demonic_elder_spawn_egg", () -> new ForgeSpawnEggItem(ELDER, 4079166, 12517423, new Properties()));
   public static final RegistryObject<Item> DEMONIC_CORE = Xiuxian.ITEMS.register("demonic_core", () -> new Item(new Properties()));

   static void register(IEventBus bus) {
      bus.addListener(DemonicCultivators::attributes);
   }

   static void attributes(EntityAttributeCreationEvent event) {
      event.put(CULTIVATOR.get(), DemonicCultivator.attributes(false).build());
      event.put(ELDER.get(), DemonicCultivator.attributes(true).build());
   }

   private DemonicCultivators() {
   }
}
