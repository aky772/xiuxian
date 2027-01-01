package dev.xiuxian;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod("xiuxian")
public class Xiuxian {
   public static final String ID = "xiuxian";
   public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "xiuxian");
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "xiuxian");
   public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "xiuxian");
   public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, "xiuxian");
   public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "xiuxian");
   public static final RegistryObject<CreativeModeTab> CREATURE_TAB = TABS.register(
      "creatures",
      () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.xiuxian.creatures"))
            .icon(() -> new ItemStack(SwordImmortalEncounter.EGG.get()))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .displayItems(
               (parameters, output) -> ITEMS.getEntries()
                     .stream()
                     .filter(entry -> entry.get() instanceof SpawnEggItem)
                     .sorted(Comparator.comparing(entry -> entry.getId().getPath()))
                     .forEach(entry -> output.accept(entry.get()))
            )
            .build()
   );
   public static final RegistryObject<CreativeModeTab> TAB = TABS.register(
      "xiuxian",
      () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.xiuxian"))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .icon(() -> new ItemStack(CultivationResources.STONE.get()))
            .displayItems((parameters, output) -> {
               ITEMS.getEntries().stream().filter(e->group(e.get())==Group.GENERAL).sorted(Comparator.comparing(entry -> entry.getId().getPath())).forEach(entry -> output.accept(entry.get()));

               for (TalismanKind kindx : TalismanKind.values()) {
                  output.accept(kindx.output(true));
               }
            })
            .build()
   );
   public static final Map<HerbKind, RegistryObject<Block>> HERBS = new EnumMap<>(HerbKind.class);
   public static final Map<HerbKind, RegistryObject<Item>> HERB_ITEMS = new EnumMap<>(HerbKind.class);
   public static final Map<HerbKind, RegistryObject<Item>> ELIXIRS = new EnumMap<>(HerbKind.class);
   public static final RegistryObject<Block> HERB;
   public static final RegistryObject<Item> HERB_ITEM;
   public static final RegistryObject<Item> LIQUID;
   public static final RegistryObject<Block> FURNACE;
   public static final RegistryObject<Item> FURNACE_ITEM;
   public static final RegistryObject<BlockEntityType<FurnaceEntity>> FURNACE_ENTITY;
   public static final RegistryObject<MenuType<FurnaceMenu>> FURNACE_MENU;

   static final RegistryObject<MenuType<MeridianMenu>> MERIDIANS=MENUS.register("meridians",()->IForgeMenuType.create(MeridianMenu::new));
   static final RegistryObject<Item> PIAOMIAO=ITEMS.register("piaomiao_lu",()->new Item(new Item.Properties().stacksTo(1)));
   static final RegistryObject<MenuType<StarMenu>> STAR_MENU=MENUS.register("inner_stars",()->IForgeMenuType.create(StarMenu::new));
   static final RegistryObject<MenuType<GateMenu>> GATE_MENU=MENUS.register("qi_gate",()->IForgeMenuType.create(GateMenu::new));
   enum Group { GENERAL, SWORD, GEAR, DROPS, EGGS, SPELL, INNER, HERBS, DUNGEON }

   static Group group(Item item) {
      if(item==PIAOMIAO.get())return Group.DROPS;
      if (item instanceof SpawnEggItem) return Group.EGGS;
      if (item instanceof FoundationItems.ManualItem book) return book.manual.sword() ? Group.SWORD : Group.SPELL;
      if (item instanceof SwordItems.ArtBook) return Group.SWORD;
      if (item instanceof TechniqueItem || item==InnerArts.SWORD.get() || item==InnerArts.MANA.get()) return Group.INNER;
      if (item instanceof BlockItem placed) {
         Block block = placed.getBlock();
         if (block instanceof QiHerb) return Group.HERBS;
         if (block instanceof XuanYueContent.GlyphBlock || block == SwordTrials.GATE.get()
            || block == SwordTrials.LINTEL.get() || block == RuinBosses.ALTAR.get()
            || block == SwordImmortalEncounter.SEAL.get() || block == QinglanEncounters.SEAL.get()
            || block == XuanYueContent.GATE.get()) return Group.DUNGEON;
      }
      if (item instanceof Souls.Orb || Beasts.MATERIALS.values().stream().anyMatch(v -> v.get() == item))
         return Group.DROPS;
      if (item instanceof net.minecraft.world.item.ArmorItem || item instanceof net.minecraft.world.item.SwordItem
         || item instanceof net.minecraft.world.item.DiggerItem || item instanceof net.minecraft.world.item.BowItem
         || item instanceof net.minecraft.world.item.ShieldItem) return Group.GEAR;
      return Group.GENERAL;
   }

   private static RegistryObject<CreativeModeTab> category(String id, Group group, String title, Supplier<Item> icon) {
      return TABS.register(id, () -> CreativeModeTab.builder()
         .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
         .title(Component.literal("修仙 · " + title)).icon(() -> new ItemStack(icon.get()))
         .displayItems((params, output) -> ITEMS.getEntries().stream().map(RegistryObject::get)
            .filter(item -> group(item) == group).forEach(item -> output.accept(item))).build());
   }

   static final RegistryObject<CreativeModeTab> BOOK_TAB = category("manuals", Group.SWORD, "剑法", () -> FoundationItems.MANUALS.get("basic_sword").get());
   static final RegistryObject<CreativeModeTab> SPELL_TAB = category("spells", Group.SPELL, "术法", () -> FoundationItems.MANUALS.get("metal_origin").get());
   static final RegistryObject<CreativeModeTab> INNER_TAB = category("inner", Group.INNER, "内功", () -> InnerArts.SWORD.get());
   static final RegistryObject<CreativeModeTab> HERB_TAB = category("herbs", Group.HERBS, "药草", () -> RareHerbs.GOLD.block.get().asItem());
   static final RegistryObject<CreativeModeTab> DUNGEON_TAB = category("dungeons", Group.DUNGEON, "副本方块", () -> RuinBosses.ALTAR_ITEM.get());
   static final RegistryObject<CreativeModeTab> DROP_TAB = category("drops", Group.DROPS, "掉落物", () -> Beasts.material("jade_scale"));
   static final RegistryObject<CreativeModeTab> GEAR_TAB = category("equipment", Group.GEAR, "装备", () -> ForgingContent.SWORDS.values().iterator().next().get());

   public Xiuxian() {
      IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
      bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(HealthBands::enableTopTier));
      FxParticles.TYPES.register(bus);
      ChineseArchitecture.register(bus);
      QinglanWorldgen.register(bus);
      XuanYueContent.register(bus);
      DungeonExtensions.register(bus);
      DungeonBosses.register(bus);
      QinglanEncounters.register(bus);
      SwordImmortalEncounter.register(bus);
      ModLoadingContext.get().registerConfig(Type.SERVER, QinglanEncounters.SPEC, "xiuxian-qinglan-patrols.toml");
      RuinBosses.register(bus);
      ModLoadingContext.get().registerConfig(Type.SERVER, RuinBosses.SPEC, "xiuxian-ruin-bosses.toml");
      ForgingContent.register();
      SpiritualFarming.register();
      Talismans.register();
      Formations.register();
      FoundationContent.register();
      SwordTrials.register(bus);
      ModLoadingContext.get().registerConfig(Type.SERVER, FoundationBreakthrough.SPEC, "xiuxian-foundation.toml");
      SectContent.register(bus);
      ModLoadingContext.get().registerConfig(Type.SERVER, SectConfig.SPEC, "xiuxian-sects.toml");
      SpiritMerchants.register(bus);
      CultivationResources.register(bus);
      BLOCKS.register(bus);
      ITEMS.register(bus);
      ENTITIES.register(bus);
      MENUS.register(bus);
      ModLoadingContext.get().registerConfig(Type.SERVER, Cultivation.CONFIG);
      Cultivation.registerNetwork();
      CombatSkills.network();
      XuanYueContent.network();
      TABS.register(bus);
   }

   static {
      RareHerbs.register();
      for (String id : java.util.List.of("jade_roof","ember_masonry","cloud_lattice")) {
         var material=BLOCKS.register(id,()->new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties
            .copy(net.minecraft.world.level.block.Blocks.STONE_BRICKS).lightLevel(s->id.equals("cloud_lattice")?12:0)));
         ITEMS.register(id,()->new net.minecraft.world.item.BlockItem(material.get(),new Item.Properties()));
      }
      InnerArts.register();
      RealmPills.register();
      for (HerbKind kind : HerbKind.values()) {
         RegistryObject<Block> block = BLOCKS.register(kind.id, () -> new QiHerb(kind));
         HERBS.put(kind, block);
         HERB_ITEMS.put(kind, ITEMS.register(kind.id, () -> new QiHerbItem(kind, block.get())));
         ELIXIRS.put(kind, ITEMS.register(kind.elixirId, () -> new InitiationItem(true)));
      }

      HERB = HERBS.get(HerbKind.QI);
      HERB_ITEM = HERB_ITEMS.get(HerbKind.QI);
      LIQUID = ELIXIRS.get(HerbKind.QI);
      FURNACE = BLOCKS.register("herbal_furnace", HerbalFurnace::new);
      FURNACE_ITEM = ITEMS.register("herbal_furnace", () -> new BlockItem(FURNACE.get(), new Properties()));
      FURNACE_ENTITY = ENTITIES.register("herbal_furnace", () -> Builder.of(FurnaceEntity::new, FURNACE.get()).build(null));
      FURNACE_MENU = MENUS.register("herbal_furnace", () -> IForgeMenuType.create(FurnaceMenu::new));
   }
}
