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

public final class SpiritMerchants {
   public static final RegistryObject<EntityType<SpiritMerchant>> MERCHANT = Beasts.ENTITIES
      .register(
         "spirit_merchant",
         () -> Builder.of(SpiritMerchant::new, MobCategory.CREATURE).sized(0.6F, 1.95F).clientTrackingRange(10).build("xiuxian:spirit_merchant")
      );
   public static final RegistryObject<Item> EGG = Xiuxian.ITEMS
      .register("spirit_merchant_spawn_egg", () -> new ForgeSpawnEggItem(MERCHANT, 4615061, 15189354, new Properties()));

   static void register(IEventBus bus) {
      bus.addListener(SpiritMerchants::attributes);
   }

   static void attributes(EntityAttributeCreationEvent event) {
      event.put(MERCHANT.get(), SpiritMerchant.attributes().build());
   }

   private SpiritMerchants() {
   }
}
