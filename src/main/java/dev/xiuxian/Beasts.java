package dev.xiuxian;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.SpawnPlacements.Type;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Beasts {
   public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "xiuxian");
   public static final Map<BeastKind, RegistryObject<EntityType<SpiritBeast>>> TYPES = new EnumMap<>(BeastKind.class);
   public static final Map<BeastKind, RegistryObject<Item>> EGGS = new EnumMap<>(BeastKind.class);
   public static final Map<String, RegistryObject<Item>> MATERIALS = new LinkedHashMap<>();
   public static final RegistryObject<EntityType<FrostSilk>> SILK = ENTITIES.register(
      "frost_silk", () -> Builder.of(FrostSilk::new, MobCategory.MISC).sized(0.35F, 0.35F).clientTrackingRange(6).updateInterval(1).build("xiuxian:frost_silk")
   );

   public static Item material(String id) {
      return MATERIALS.get(id).get();
   }

   public static void register(IEventBus bus) {
      ENTITIES.register(bus);
      bus.addListener(Beasts::attributes);
      bus.addListener(Beasts::placements);
   }

   static void attributes(EntityAttributeCreationEvent event) {
      for (BeastKind kind : BeastKind.values()) {
         event.put(
            TYPES.get(kind).get(),
            Monster.createMonsterAttributes()
               .add(Attributes.MAX_HEALTH, (double)kind.health)
               .add(Attributes.ATTACK_DAMAGE, (double)kind.damage)
               .add(
                  Attributes.MOVEMENT_SPEED,
                  kind == BeastKind.RABBIT
                     ? 0.34
                     : (kind != BeastKind.WOLF && kind != BeastKind.ASH_HOUND ? (kind == BeastKind.MIRE_TOAD ? 0.27 : 0.25) : 0.31)
               )
               .add(Attributes.FOLLOW_RANGE, 24.0)
               .add(Attributes.FLYING_SPEED, 0.5)
               .add(Attributes.ARMOR, kind==BeastKind.EAGLE?3.0:kind==BeastKind.PEACH?2.0:kind != BeastKind.BOAR && kind != BeastKind.CINDER_BOAR ? (kind == BeastKind.KING ? 7.0 : 0.0) : 4.0)
               .build()
         );
      }
   }

   // V3.1 places the ice cavern at Y=142. Keep legacy limits in vanilla worlds.
   static boolean habitat(BeastKind kind, net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.core.BlockPos pos) {
      var key = level.getBiome(pos).unwrapKey().orElse(null);
      if (key != null && key.location().getNamespace().equals("xiuxian")) {
         if (WuxingCourts.protectedAt(level.getLevel(), pos)) return false;
         var zone = key.location().getPath();
         if (kind == BeastKind.KING)
            return zone.equals("frostmarrow_cavern") || zone.equals("blade_stone_forest") || zone.equals("eye_of_earth");
         if (kind == BeastKind.SPIDER)
            return zone.equals("taibai_peak") || zone.equals("frostmarrow_cavern") || zone.equals("guixu_island");
         if (zone.equals("cangming_sea") && !SpiritBeast.nearWater(level,pos)) return false;
         if (kind == BeastKind.WOLF && (zone.equals("lingxi_valley") || zone.equals("sakura_fields")))
            return Monster.isDarkEnoughToSpawn(level,pos,level.getRandom());
         return true;
      }
      return (kind != BeastKind.KING || pos.getY()<40) && (kind != BeastKind.SPIDER || pos.getY()<90);
   }

   static void placements(SpawnPlacementRegisterEvent event) {
      for (BeastKind kind : BeastKind.values()) {
         event.register(
            TYPES.get(kind).get(),
            Type.ON_GROUND,
            Types.MOTION_BLOCKING_NO_LEAVES,
            (t, l, r, p, random) -> l.getDifficulty() != Difficulty.PEACEFUL
                  && Mob.checkMobSpawnRules(t, l, r, p, random)
                  && habitat(kind,l,p)
                  && (kind != BeastKind.EAGLE || p.getY() >= 75 && l.canSeeSky(p))
                  && (kind != BeastKind.KING || random.nextInt(16) == 0)
                  && (kind != BeastKind.PYTHON || random.nextInt(24) == 0 && SpiritBeast.nearWater(l, p))
                  && (
                     kind != BeastKind.KING && kind != BeastKind.PYTHON
                        || l.getLevel().getEntitiesOfClass(SpiritBeast.class, new AABB(p).inflate(64.0), e -> e.kind == kind).isEmpty()
                  ),
            Operation.REPLACE
         );
      }
   }

   static {
      Souls.register();
      for (BeastKind kind : BeastKind.values()) {
         RegistryObject<EntityType<SpiritBeast>> type = ENTITIES.register(
            kind.id,
            () -> Builder.<SpiritBeast>of((t, l) -> new SpiritBeast(t, l, kind), MobCategory.MONSTER)
                  .sized(kind.width, kind.height)
                  .clientTrackingRange(8)
                  .build("xiuxian:" + kind.id)
         );
         TYPES.put(kind, type);
         EGGS.put(kind, Xiuxian.ITEMS.register(kind.id + "_spawn_egg", () -> new ForgeSpawnEggItem(type, kind.color, 13163426, new Properties())));
      }

      for (String id : List.of(
         "peach_branch","peach_blossom","spirit_horn",
         "wolf_pelt",
         "wolf_brush_hair",
         "rockhide_plate",
         "curved_tusk",
         "viper_fang",
         "frost_silk",
         "frost_gland",
         "wind_feather",
         "eagle_talon",
         "thunder_scale",
         "charged_spine",
         "thick_rock_plate",
         "king_tusk",
         "jade_scale",
         "beast_marrow",
         "ashen_hide",
         "bone_scale",
         "cinder_tusk",
         "toad_gall"
      )) {
         MATERIALS.put(id, Xiuxian.ITEMS.register(id, () -> Souls.material(id)));
      }
   }
}
