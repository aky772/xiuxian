package dev.xiuxian;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

public final class Alchemy {
   public static final RegistryObject<Block> FURNACE = Xiuxian.BLOCKS.register("basic_alchemy_furnace", AlchemyBlock::new);
   public static final RegistryObject<Item> FURNACE_ITEM = Xiuxian.ITEMS
      .register("basic_alchemy_furnace", () -> new BlockItem(FURNACE.get(), new Properties()));
   public static final RegistryObject<BlockEntityType<AlchemyEntity>> ENTITY = Xiuxian.ENTITIES
      .register("basic_alchemy_furnace", () -> Builder.of(AlchemyEntity::new, FURNACE.get()).build(null));
   public static final RegistryObject<MenuType<AlchemyMenu>> MENU = Xiuxian.MENUS
      .register("basic_alchemy_furnace", () -> IForgeMenuType.create(AlchemyMenu::new));
   public static final Map<String, RegistryObject<Item>> ITEMS = new LinkedHashMap<>();
   public static final RegistryObject<MobEffect> WARM = CultivationResources.EFFECTS.register("warm_nourishment", () -> new Alchemy.Marker(14068309));
   public static final RegistryObject<MobEffect> QI = CultivationResources.EFFECTS.register("qi_nourishment", () -> new Alchemy.Marker(6663813));
   public static final RegistryObject<MobEffect> ANTIDOTE = CultivationResources.EFFECTS.register("poison_immunity", () -> new Alchemy.Marker(12379627));
   public static final RegistryObject<MobEffect> RECOVERY = CultivationResources.EFFECTS.register("herbal_recovery", Alchemy.Recovery::new);

   public static void register() {
   }

   public static Item item(String id) {
      return ITEMS.get(id).get();
   }

   public static List<Alchemy.Formula> formulas() {
      return List.of(
         new Alchemy.Formula("qi_gathering", Xiuxian.HERB_ITEM.get(), 3, Items.WHEAT, 1, 1, CultivationResources.PILL.get()),
         new Alchemy.Formula(
            "healing", Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get(), 3, Xiuxian.HERB_ITEMS.get(HerbKind.STONE).get(), 1, 1, item("healing_pill")
         ),
         new Alchemy.Formula(
            "cleansing", Xiuxian.HERB_ITEMS.get(HerbKind.FROST).get(), 2, Xiuxian.HERB_ITEMS.get(HerbKind.MARSH).get(), 2, 1, item("cleansing_pill")
         ),
         new Alchemy.Formula("nourishing", Xiuxian.HERB_ITEM.get(), 3, Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get(), 2, 2, item("nourishing_pill"))
      );
   }

   static {
      for (String id : List.of("healing_liquid", "cleansing_liquid", "warming_liquid", "healing_pill", "cleansing_pill", "nourishing_pill")) {
         ITEMS.put(id, Xiuxian.ITEMS.register(id, () -> new Alchemy.Medicine(id)));
      }

      for (String id : List.of("qi_gathering", "healing", "cleansing", "nourishing")) {
         ITEMS.put(id + "_formula", Xiuxian.ITEMS.register(id + "_formula", () -> new FormulaPage(FormulaPage.IDS.indexOf(id))));
      }

      ITEMS.put("pill_residue", Xiuxian.ITEMS.register("pill_residue", () -> new Item(new Properties())));
   }

   public static record Formula(String id, Item main, int mainCount, Item auxiliary, int auxiliaryCount, int stones, Item result) {
   }

   static class Marker extends MobEffect {
      Marker(int color) {
         super(MobEffectCategory.BENEFICIAL, color);
      }
   }

   static class Medicine extends Item {
      final String id;

      Medicine(String id) {
         super(new Properties().stacksTo(id.endsWith("liquid") ? 16 : 64));
         this.id = id;
      }

      @Override
      public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
         p.startUsingItem(h);
         return InteractionResultHolder.consume(p.getItemInHand(h));
      }

      @Override
      public int getUseDuration(ItemStack s) {
         return 32;
      }

      @Override
      public UseAnim getUseAnimation(ItemStack s) {
         return this.id.endsWith("liquid") ? UseAnim.DRINK : UseAnim.EAT;
      }

      @Override
      public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
         if (!level.isClientSide) {
            boolean pill = this.id.endsWith("pill");
            if (this.id.startsWith("healing")) {
               entity.addEffect(new MobEffectInstance(Alchemy.RECOVERY.get(), 160, pill ? 1 : 0));
            }

            if (this.id.startsWith("cleansing")) {
               entity.removeEffect(MobEffects.POISON);
               if (pill) {
                  entity.addEffect(new MobEffectInstance(Alchemy.ANTIDOTE.get(), 3600));
               }
            }

            if (this.id.startsWith("warming")) {
               entity.addEffect(new MobEffectInstance(Alchemy.WARM.get(), 3600));
            }

            if (this.id.startsWith("nourishing")) {
               entity.addEffect(new MobEffectInstance(Alchemy.QI.get(), 6000));
            }

            if (entity instanceof Player p && !p.getAbilities().instabuild) {
               stack.shrink(1);
               if (!pill) {
                  if (stack.isEmpty()) {
                     return new ItemStack(Items.GLASS_BOTTLE);
                  }

                  if (!p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) {
                     p.drop(new ItemStack(Items.GLASS_BOTTLE), false);
                  }
               }
            }
         }

         return stack;
      }
   }

   static class Recovery extends MobEffect {
      Recovery() {
         super(MobEffectCategory.BENEFICIAL, 13915746);
      }

      @Override
      public boolean isDurationEffectTick(int duration, int amplifier) {
         return duration % (amplifier > 0 ? 20 : 40) == 0;
      }

      @Override
      public void applyEffectTick(LivingEntity entity, int amplifier) {
         entity.heal(1.0F);
      }
   }
}
