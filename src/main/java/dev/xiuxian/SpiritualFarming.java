package dev.xiuxian;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

public final class SpiritualFarming {
   public static final RegistryObject<Block> SOIL = Xiuxian.BLOCKS.register("spirit_farmland", () -> new Block(Properties.copy(Blocks.DIRT).strength(0.8F)));
   public static final RegistryObject<Item> SOIL_ITEM = Xiuxian.ITEMS
      .register("spirit_farmland", () -> new BlockItem(SOIL.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<Block> KITCHEN = Xiuxian.BLOCKS.register("spirit_kitchen", SpiritKitchenBlock::new);
   public static final RegistryObject<Item> KITCHEN_ITEM = Xiuxian.ITEMS
      .register("spirit_kitchen", () -> new BlockItem(KITCHEN.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<BlockEntityType<SpiritKitchenEntity>> ENTITY = Xiuxian.ENTITIES
      .register("spirit_kitchen", () -> Builder.of(SpiritKitchenEntity::new, KITCHEN.get()).build(null));
   public static final RegistryObject<MenuType<SpiritKitchenMenu>> MENU = Xiuxian.MENUS
      .register("spirit_kitchen", () -> IForgeMenuType.create(SpiritKitchenMenu::new));
   public static final Map<FoodPlantKind, RegistryObject<Block>> CROPS = new EnumMap<>(FoodPlantKind.class);
   public static final Map<FoodPlantKind, RegistryObject<Item>> PLANTS = new EnumMap<>(FoodPlantKind.class);
   public static final Map<FoodPlantKind, RegistryObject<Feature<NoneFeatureConfiguration>>> FEATURES = new EnumMap<>(FoodPlantKind.class);
   public static final Map<SpiritFoodKind, RegistryObject<Item>> FOODS = new EnumMap<>(SpiritFoodKind.class);
   public static final RegistryObject<MobEffect> MANA_REGEN = CultivationResources.EFFECTS.register("spirit_food_mana_regen", SpiritualFarming.ManaRegen::new);
   public static final RegistryObject<MobEffect> ATTACK = CultivationResources.EFFECTS
      .register(
         "spirit_food_attack",
         () -> new SpiritualFarming.Marker(13059885)
               .addAttributeModifier(Attributes.ATTACK_DAMAGE, "49b4a751-59d7-47ec-9ed6-69dfb517b011", 3.0, Operation.ADDITION)
      );
   public static final RegistryObject<MobEffect> VITALITY = CultivationResources.EFFECTS
      .register(
         "spirit_food_vitality",
         () -> new SpiritualFarming.Marker(13007681)
               .addAttributeModifier(Attributes.MAX_HEALTH, "49b4a751-59d7-47ec-9ed6-69dfb517b012", 6.0, Operation.ADDITION)
               .addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, "49b4a751-59d7-47ec-9ed6-69dfb517b013", 0.2, Operation.ADDITION)
      );
   public static final RegistryObject<MobEffect> DEFENSE = CultivationResources.EFFECTS
      .register(
         "spirit_food_defense",
         () -> new SpiritualFarming.Marker(10324572).addAttributeModifier(Attributes.ARMOR, "49b4a751-59d7-47ec-9ed6-69dfb517b014", 4.0, Operation.ADDITION)
      );
   public static final RegistryObject<MobEffect> SPEED = CultivationResources.EFFECTS
      .register(
         "spirit_food_speed",
         () -> new SpiritualFarming.Marker(7386533)
               .addAttributeModifier(Attributes.MOVEMENT_SPEED, "49b4a751-59d7-47ec-9ed6-69dfb517b015", 0.2, Operation.MULTIPLY_TOTAL)
      );
   public static final RegistryObject<MobEffect> STARLIGHT = CultivationResources.EFFECTS
      .register("spirit_food_starlight", () -> new SpiritualFarming.Marker(9083633));

   public static boolean isSoil(BlockState state) {
      return state.is(SOIL.get()) || state.is(SectContent.SOIL.get());
   }

   private SpiritualFarming() {
   }

   public static void register() {
   }

   static {
      for (FoodPlantKind kind : FoodPlantKind.values()) {
         RegistryObject<Block> block = Xiuxian.BLOCKS.register(kind.id, () -> new FoodPlantBlock(kind));
         CROPS.put(kind, block);
         PLANTS.put(kind, Xiuxian.ITEMS.register(kind.id, () -> new BlockItem(block.get(), new net.minecraft.world.item.Item.Properties())));
         FEATURES.put(kind, CultivationResources.FEATURES.register("wild_" + kind.id, () -> new WildFoodPlantFeature(kind)));
      }

      for (SpiritFoodKind kind : SpiritFoodKind.values()) {
         FOODS.put(kind, Xiuxian.ITEMS.register(kind.id, () -> new SpiritFoodItem(kind)));
      }
   }

   private static final class ManaRegen extends SpiritualFarming.Marker {
      ManaRegen() {
         super(6673361);
      }

      @Override
      public boolean isDurationEffectTick(int duration, int amplifier) {
         return duration % 20 == 0;
      }

      @Override
      public void applyEffectTick(LivingEntity entity, int amplifier) {
         if (entity instanceof ServerPlayer player) {
            CultivationFoundation.restoreMana(player, 2.0);
         }
      }
   }

   private static class Marker extends MobEffect {
      Marker(int color) {
         super(MobEffectCategory.BENEFICIAL, color);
      }
   }
}
