package dev.xiuxian;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

public final class Talismans {
   public static final RegistryObject<Feature<?>> ORE_FEATURE = CultivationResources.FEATURES.register("cinnabar_ore", CinnabarFeature::new);
   public static final RegistryObject<Block> ORE = Xiuxian.BLOCKS.register("cinnabar_ore", () -> new Block(Properties.copy(Blocks.IRON_ORE)));
   public static final RegistryObject<Item> ORE_ITEM = Xiuxian.ITEMS
      .register("cinnabar_ore", () -> new BlockItem(ORE.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<Item> CINNABAR = material("cinnabar");
   public static final RegistryObject<Item> DUST = material("spirit_stone_dust");
   public static final RegistryObject<Item> PAPER = material("blank_talisman_paper");
   public static final RegistryObject<Item> SPIRIT_CINNABAR = material("spirit_cinnabar");
   public static final RegistryObject<Item> BRUSH = Xiuxian.ITEMS
      .register("wolf_hair_brush", () -> new Item(new net.minecraft.world.item.Item.Properties().durability(64)));
   public static final RegistryObject<Block> TABLE = Xiuxian.BLOCKS.register("talisman_table", TalismanTableBlock::new);
   public static final RegistryObject<Item> TABLE_ITEM = Xiuxian.ITEMS
      .register("talisman_table", () -> new BlockItem(TABLE.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<BlockEntityType<TalismanTableEntity>> ENTITY = Xiuxian.ENTITIES
      .register("talisman_table", () -> Builder.of(TalismanTableEntity::new, TABLE.get()).build(null));
   public static final RegistryObject<MenuType<TalismanMenu>> MENU = Xiuxian.MENUS.register("talisman_table", () -> IForgeMenuType.create(TalismanMenu::new));
   public static final Map<TalismanKind, RegistryObject<Item>> ITEMS = new EnumMap<>(TalismanKind.class);
   public static final RegistryObject<EntityType<TalismanProjectile>> PROJECTILE = Beasts.ENTITIES
      .register(
         "talisman_projectile",
         () -> net.minecraft.world.entity.EntityType.Builder.of(TalismanProjectile::new, MobCategory.MISC)
               .sized(0.25F, 0.25F)
               .clientTrackingRange(8)
               .updateInterval(1)
               .build("xiuxian:talisman_projectile")
      );
   public static final RegistryObject<MobEffect> SHIELD = CultivationResources.EFFECTS.register("talisman_shield", TalismanEffects.Shield::new);
   public static final RegistryObject<MobEffect> SPEED = CultivationResources.EFFECTS
      .register(
         "talisman_swiftness",
         () -> new TalismanEffects.Marker(13228169)
               .addAttributeModifier(Attributes.MOVEMENT_SPEED, "f6350886-a0c4-4f18-83d6-fb838dbe6280", 0.4, Operation.MULTIPLY_TOTAL)
               .addAttributeModifier(ForgeMod.STEP_HEIGHT_ADDITION.get(), "f6350886-a0c4-4f18-83d6-fb838dbe6281", 0.5, Operation.ADDITION)
      );
   public static final RegistryObject<MobEffect> SIGHT = CultivationResources.EFFECTS
      .register("talisman_heavenly_eye", () -> new TalismanEffects.Marker(12821485));

   private static RegistryObject<Item> material(String id) {
      return Xiuxian.ITEMS.register(id, () -> new Item(new net.minecraft.world.item.Item.Properties()));
   }

   private Talismans() {
   }

   public static void register() {
   }

   public static boolean enhanced(ItemStack stack) {
      return stack.hasTag() && stack.getTag().getBoolean("Enhanced");
   }

   static {
      for (TalismanKind kind : TalismanKind.values()) {
         ITEMS.put(kind, Xiuxian.ITEMS.register(kind.id, () -> new TalismanItem(kind)));
      }
   }
}
