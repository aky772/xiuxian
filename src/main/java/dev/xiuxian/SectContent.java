package dev.xiuxian;

import com.google.common.collect.ImmutableSet;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class SectContent {
   public static final RegistryObject<EntityType<SectDisciple>> DISCIPLE = Beasts.ENTITIES
      .register(
         "sect_disciple", () -> Builder.of(SectDisciple::new, MobCategory.CREATURE).sized(0.6F, 1.95F).clientTrackingRange(10).build("xiuxian:sect_disciple")
      );
   public static final RegistryObject<EntityType<SectCultivator>> CULTIVATOR = Beasts.ENTITIES
      .register(
         "sect_cultivator",
         () -> Builder.of(SectCultivator::new, MobCategory.CREATURE).sized(0.6F, 1.95F).clientTrackingRange(10).build("xiuxian:sect_cultivator")
      );
   public static final RegistryObject<Block> SOIL = Xiuxian.BLOCKS.register("sect_spirit_farmland", SectSoilBlock::new);
   public static final RegistryObject<Item> SOIL_ITEM = Xiuxian.ITEMS.register("sect_spirit_farmland", () -> new BlockItem(SOIL.get(), new Properties()));
   public static final RegistryObject<BlockEntityType<SectSoilBlock.SoilEntity>> SOIL_ENTITY = Xiuxian.ENTITIES
      .register(
         "sect_spirit_farmland", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(SectSoilBlock.SoilEntity::new, SOIL.get()).build(null)
      );
   static final DeferredRegister<PoiType> POIS = DeferredRegister.create(ForgeRegistries.POI_TYPES, "xiuxian");
   static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(ForgeRegistries.VILLAGER_PROFESSIONS, "xiuxian");
   static final DeferredRegister<StructureProcessorType<?>> PROCESSORS = DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, "xiuxian");
   static final DeferredRegister<StructurePoolElementType<?>> ELEMENTS = DeferredRegister.create(Registries.STRUCTURE_POOL_ELEMENT, "xiuxian");
   public static final RegistryObject<StructureProcessorType<SectVillageProcessor>> PROCESSOR = PROCESSORS.register(
      "sect_village", () -> () -> SectVillageProcessor.CODEC
   );
   public static final RegistryObject<StructurePoolElementType<SectStartElement>> START = ELEMENTS.register("sect_start", () -> () -> SectStartElement.CODEC);

   private static RegistryObject<PoiType> job(String id, RegistryObject<Block> block) {
      RegistryObject<PoiType> poi = POIS.register(id, () -> new PoiType(Set.copyOf(block.get().getStateDefinition().getPossibleStates()), 1, 1));
      PROFESSIONS.register(
         id,
         () -> new VillagerProfession(
               id, h -> h.value() == poi.get(), h -> h.value() == poi.get(), ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_LIBRARIAN
            )
      );
      return poi;
   }

   static VillagerProfession mappedProfession(VillagerProfession original) {
      String id = original == VillagerProfession.CLERIC
         ? "sect_alchemist"
         : (
            original != VillagerProfession.ARMORER && original != VillagerProfession.WEAPONSMITH
               ? (
                  original == VillagerProfession.CARTOGRAPHER
                     ? "sect_scribe"
                     : (original == VillagerProfession.LIBRARIAN ? "sect_librarian" : (original == VillagerProfession.BUTCHER ? "sect_cook" : ""))
               )
               : "sect_artificer"
         );
      return id.isEmpty() ? original : PROFESSIONS.getEntries().stream().filter(v -> v.getId().getPath().equals(id)).findFirst().orElseThrow().get();
   }

   public static void register(IEventBus bus) {
      POIS.register(bus);
      PROFESSIONS.register(bus);
      PROCESSORS.register(bus);
      ELEMENTS.register(bus);
      bus.addListener(SectContent::attributes);
   }

   static void attributes(EntityAttributeCreationEvent event) {
      event.put(DISCIPLE.get(), Villager.createAttributes().build());
      event.put(
         CULTIVATOR.get(),
         Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 100.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.ATTACK_DAMAGE, 12.0)
            .add(Attributes.ARMOR, 12.0)
            .add(Attributes.FOLLOW_RANGE, 32.0)
            .build()
      );
   }

   private SectContent() {
   }

   static {
      job("sect_alchemist", Xiuxian.FURNACE);
      job("sect_artificer", ForgingContent.BASIC_FORGING_TABLE);
      RegistryObject<PoiType> scribe = job("sect_scribe", Talismans.TABLE);
      PROFESSIONS.register(
         "sect_librarian",
         () -> new VillagerProfession(
               "sect_librarian",
               h -> h.value() == scribe.get(),
               h -> h.value() == scribe.get(),
               ImmutableSet.of(),
               ImmutableSet.of(),
               SoundEvents.VILLAGER_WORK_LIBRARIAN
            )
      );
      job("sect_cook", SpiritualFarming.KITCHEN);
   }
}
