package dev.xiuxian.compat;

import dev.xiuxian.Alchemy;
import dev.xiuxian.Beasts;
import dev.xiuxian.CultivationResources;
import dev.xiuxian.ForgedItemData;
import dev.xiuxian.ForgingContent;
import dev.xiuxian.ForgingRules;
import dev.xiuxian.FormationKind;
import dev.xiuxian.Formations;
import dev.xiuxian.FoundationContent;
import dev.xiuxian.HerbKind;
import dev.xiuxian.SpiritKitchenRecipes;
import dev.xiuxian.SpiritualFarming;
import dev.xiuxian.TalismanKind;
import dev.xiuxian.Talismans;
import dev.xiuxian.Xiuxian;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.registries.RegistryObject;

@JeiPlugin
public class XiuxianJeiPlugin implements IModPlugin {
   static final RecipeType<XiuxianJeiPlugin.Entry> BREW = new RecipeType(new ResourceLocation("xiuxian", "herbal_brewing"), XiuxianJeiPlugin.Entry.class);
   static final RecipeType<XiuxianJeiPlugin.Entry> PILL = new RecipeType(new ResourceLocation("xiuxian", "alchemy"), XiuxianJeiPlugin.Entry.class);
   static final RecipeType<XiuxianJeiPlugin.Entry> FORGE = new RecipeType(new ResourceLocation("xiuxian", "forging"), XiuxianJeiPlugin.Entry.class);
   static final RecipeType<XiuxianJeiPlugin.Entry> TALISMAN = new RecipeType(new ResourceLocation("xiuxian", "talisman_drawing"), XiuxianJeiPlugin.Entry.class);
   static final RecipeType<XiuxianJeiPlugin.Entry> KITCHEN = new RecipeType(new ResourceLocation("xiuxian", "spirit_cooking"), XiuxianJeiPlugin.Entry.class);

   public void registerItemSubtypes(ISubtypeRegistration r) {
      r.useNbtForSubtypes(Talismans.ITEMS.values().stream().map(v -> v.get()).toArray(Item[]::new));
   }

   public ResourceLocation getPluginUid() {
      return new ResourceLocation("xiuxian", "jei");
   }

   public void registerCategories(IRecipeCategoryRegistration r) {
      IGuiHelper gui = r.getJeiHelpers().getGuiHelper();
      r.addRecipeCategories(
         new IRecipeCategory[]{
            new XiuxianJeiPlugin.Category(gui, BREW, Xiuxian.FURNACE_ITEM.get()),
            new XiuxianJeiPlugin.Category(gui, PILL, Alchemy.FURNACE_ITEM.get()),
            new XiuxianJeiPlugin.Category(gui, FORGE, ForgingContent.BASIC_FORGING_TABLE_ITEM.get()),
            new XiuxianJeiPlugin.Category(gui, KITCHEN, SpiritualFarming.KITCHEN_ITEM.get()),
            new XiuxianJeiPlugin.Category(gui, TALISMAN, Talismans.TABLE_ITEM.get())
         }
      );
   }

   public void registerRecipes(IRecipeRegistration r) {
      List<XiuxianJeiPlugin.Entry> brews = new ArrayList<>();

      for (HerbKind kind : HerbKind.values()) {
         brews.add(
            new XiuxianJeiPlugin.Entry(List.of(new ItemStack(Xiuxian.HERB_ITEMS.get(kind).get()), water()), new ItemStack(Xiuxian.ELIXIRS.get(kind).get()))
         );
      }

      brews.add(
         new XiuxianJeiPlugin.Entry(
            List.of(new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get()), new ItemStack(Items.WHEAT), water()),
            new ItemStack(Alchemy.item("healing_liquid"))
         )
      );
      brews.add(
         new XiuxianJeiPlugin.Entry(
            List.of(new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.FROST).get()), new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.MARSH).get()), water()),
            new ItemStack(Alchemy.item("cleansing_liquid"))
         )
      );
      brews.add(
         new XiuxianJeiPlugin.Entry(
            List.of(new ItemStack(Xiuxian.HERB_ITEM.get()), new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get()), water()),
            new ItemStack(Alchemy.item("warming_liquid"))
         )
      );
      r.addRecipes(BREW, brews);
      List<XiuxianJeiPlugin.Entry> pills = new ArrayList<>();

      for (Alchemy.Formula f : Alchemy.formulas()) {
         for (HerbKind kind : HerbKind.values()) {
            if (f.id().equals("qi_gathering") || kind == HerbKind.QI) {
               pills.add(
                  new XiuxianJeiPlugin.Entry(
                     List.of(
                        new ItemStack(Alchemy.item(f.id() + "_formula")),
                        new ItemStack((ItemLike)(f.id().equals("qi_gathering") ? Xiuxian.HERB_ITEMS.get(kind).get() : f.main()), f.mainCount()),
                        new ItemStack(f.auxiliary(), f.auxiliaryCount()),
                        new ItemStack(CultivationResources.STONE.get(), f.stones()),
                        new ItemStack(Items.COAL)
                     ),
                     new ItemStack(f.result())
                  )
               );
            }
         }
      }

      pills.add(
         new XiuxianJeiPlugin.Entry(
            List.of(
               new ItemStack(FoundationContent.FORMULA.get()),
               new ItemStack(FoundationContent.FRUIT.get(), 2),
               new ItemStack(FoundationContent.MARROW.get()),
               new ItemStack(CultivationResources.STONE_2.get(), 2),
               new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get(), 4),
               new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.STONE).get(), 4),
               new ItemStack(Items.COAL)
            ),
            new ItemStack(FoundationContent.PILL.get()),
            Component.translatable("foundation.xiuxian.jei")
         )
      );
      r.addRecipes(PILL, pills);
      List<XiuxianJeiPlugin.Entry> forging = new ArrayList<>();

      for (Map.Entry<String, RegistryObject<Item>> blankEntry : ForgingContent.BLANKS.entrySet()) {
         ItemStack blank = new ItemStack(blankEntry.getValue().get());
         ForgingRules.Slot slot = ForgingRules.slot(blank);
         if (slot != null) {
            List<String> compatible = ForgingRules.compatibleMaterials(slot);

            for (int first = 0; first < compatible.size(); first++) {
               String firstId = compatible.get(first);
               ItemStack firstInfusion = ForgedItemData.infuse(blank, firstId);
               forging.add(
                  new XiuxianJeiPlugin.Entry(
                     List.of(blank.copy(), new ItemStack(CultivationResources.STONE.get()), new ItemStack(Beasts.material(firstId))), firstInfusion
                  )
               );

               for (int second = first + 1; second < compatible.size(); second++) {
                  String secondId = compatible.get(second);
                  ItemStack result = ForgedItemData.infuse(firstInfusion, secondId);
                  forging.add(
                     new XiuxianJeiPlugin.Entry(
                        List.of(firstInfusion.copy(), new ItemStack(CultivationResources.STONE.get()), new ItemStack(Beasts.material(secondId))), result
                     )
                  );
               }
            }
         }
      }

      r.addRecipes(FORGE, forging);
      List<XiuxianJeiPlugin.Entry> meals = new ArrayList<>();

      for (SpiritKitchenRecipes.Recipe recipe : SpiritKitchenRecipes.all()) {
         for (Item main : recipe.mains()) {
            for (Item fuel : List.of(Items.COAL, CultivationResources.STONE.get())) {
               List<ItemStack> ingredients = new ArrayList<>();
               ingredients.add(new ItemStack(main));
               ingredients.add(new ItemStack(SpiritualFarming.PLANTS.get(recipe.plant()).get(), recipe.plantCount()));
               if (recipe.container() != null) {
                  ingredients.add(new ItemStack(recipe.container()));
               }

               ingredients.add(new ItemStack(fuel));
               meals.add(new XiuxianJeiPlugin.Entry(ingredients, recipe.output()));
            }
         }
      }

      r.addRecipes(KITCHEN, meals);
      List<XiuxianJeiPlugin.Entry> talismans = new ArrayList<>();

      for (TalismanKind kindx : TalismanKind.values()) {
         for (boolean enhanced : new boolean[]{false, true}) {
            talismans.add(
               new XiuxianJeiPlugin.Entry(
                  List.of(
                     new ItemStack(Talismans.BRUSH.get()),
                     new ItemStack(Talismans.PAPER.get()),
                     new ItemStack(enhanced ? Talismans.SPIRIT_CINNABAR.get() : Talismans.CINNABAR.get()),
                     new ItemStack(kindx.catalyst())
                  ),
                  kindx.output(enhanced),
                  Component.translatable("jei.xiuxian.talisman", kindx.energy, kindx.baseChance)
               )
            );
         }
      }

      r.addRecipes(TALISMAN, talismans);

      for (FormationKind kindx : FormationKind.values()) {
         r.addIngredientInfo(
            new ItemStack(Formations.TOKENS.get(kindx).get()),
            VanillaTypes.ITEM_STACK,
            new Component[]{Component.translatable("formation.xiuxian.jei." + kindx.id)}
         );
      }
   }

   static ItemStack water() {
      return PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
   }

   public void registerRecipeCatalysts(IRecipeCatalystRegistration r) {
      r.addRecipeCatalyst(new ItemStack(Xiuxian.FURNACE_ITEM.get()), new RecipeType[]{BREW});
      r.addRecipeCatalyst(new ItemStack(Alchemy.FURNACE_ITEM.get()), new RecipeType[]{PILL});
      r.addRecipeCatalyst(new ItemStack(ForgingContent.BASIC_FORGING_TABLE_ITEM.get()), new RecipeType[]{FORGE});
      r.addRecipeCatalyst(new ItemStack(SpiritualFarming.KITCHEN_ITEM.get()), new RecipeType[]{KITCHEN});
      r.addRecipeCatalyst(new ItemStack(Talismans.TABLE_ITEM.get()), new RecipeType[]{TALISMAN});
   }

   static class Category implements IRecipeCategory<XiuxianJeiPlugin.Entry> {
      final RecipeType<XiuxianJeiPlugin.Entry> type;
      final Item machine;
      final IDrawable bg;
      final IDrawable icon;

      Category(IGuiHelper gui, RecipeType<XiuxianJeiPlugin.Entry> type, Item machine) {
         this.type = type;
         this.machine = machine;
         this.bg = gui.createBlankDrawable(170, type == XiuxianJeiPlugin.TALISMAN ? 90 : 65);
         this.icon = gui.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(machine));
      }

      public RecipeType<XiuxianJeiPlugin.Entry> getRecipeType() {
         return this.type;
      }

      public Component getTitle() {
         return this.machine.getDescription();
      }

      public IDrawable getBackground() {
         return this.bg;
      }

      public IDrawable getIcon() {
         return this.icon;
      }

      public void setRecipe(IRecipeLayoutBuilder b, XiuxianJeiPlugin.Entry e, IFocusGroup f) {
         for (int i = 0; i < e.inputs().size(); i++) {
            b.addSlot(RecipeIngredientRole.INPUT, 4 + (e.inputs().size() > 5 ? i % 4 * 28 : i * 25), e.inputs().size() > 5 ? 2 + i / 4 * 20 : 12)
               .addItemStack(e.inputs().get(i));
         }

         b.addSlot(RecipeIngredientRole.OUTPUT, 148, 12).addItemStack(e.output());
      }

      public void draw(XiuxianJeiPlugin.Entry e, IRecipeSlotsView slots, GuiGraphics g, double x, double y) {
         Component hint = (Component)(this.type != XiuxianJeiPlugin.TALISMAN && e.inputs().size() <= 5
            ? (
               this.type == XiuxianJeiPlugin.PILL
                  ? Component.translatable("jei.xiuxian.alchemy")
                  : (
                     this.type == XiuxianJeiPlugin.FORGE
                        ? Component.translatable("jei.xiuxian.forging")
                        : (this.type == XiuxianJeiPlugin.KITCHEN ? Component.translatable("jei.xiuxian.kitchen") : Component.literal("→"))
                  )
            )
            : e.detail());
         Font font = Minecraft.getInstance().font;
         if (this.type == XiuxianJeiPlugin.TALISMAN) {
            int lineY = 36;

            for (Component text : List.of(hint, Component.translatable("jei.xiuxian.talisman_formula"))) {
               for (FormattedCharSequence line : font.split(text, 162)) {
                  g.drawString(font, line, 4, lineY, -10466763, false);
                  lineY += 10;
               }
            }
         } else {
            g.drawString(font, hint, 4, 39, -10466763, false);
         }
      }
   }

   public static record Entry(List<ItemStack> inputs, ItemStack output, Component detail) {
      public Entry(List<ItemStack> inputs, ItemStack output) {
         this(inputs, output, Component.empty());
      }
   }
}
