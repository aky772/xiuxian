package dev.xiuxian;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public class BeastGameTests {
   @GameTest(
      template = "empty"
   )
   public static void speciesAttributesAndGuaranteedDrops(GameTestHelper h) {
      for (BeastKind kind : BeastKind.values()) {
         SpiritBeast beast = Beasts.TYPES.get(kind).get().create(h.getLevel());
         BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
         beast.setPos((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5);
         h.getLevel().addFreshEntity(beast);
         h.assertTrue(
            beast.getMaxHealth() == (float)kind.health && beast.getAttributeValue(Attributes.ATTACK_DAMAGE) == (double)kind.damage,
            "Species has fixed tier attributes: " + kind.id
         );
         h.assertTrue(beast.getMaxSpawnClusterSize() == (kind != BeastKind.WOLF && kind != BeastKind.ASH_HOUND ? 1 : 2), "Pack size limit");
         h.assertTrue(beast.removeWhenFarAway(100000.0) == (kind != BeastKind.KING && kind != BeastKind.PYTHON), "Rare bosses remain for later challenges");
         beast.dropCustomDeathLoot(beast.damageSources().generic(), 0, true);
         List<ItemEntity> items = h.getLevel().getEntitiesOfClass(ItemEntity.class, beast.getBoundingBox().inflate(2.0));

         String guaranteed = switch (kind) {
            case RABBIT -> "spirit_horn";
            case WOLF -> "wolf_pelt";
            case BOAR -> "rockhide_plate";
            case VIPER -> "viper_fang";
            case SPIDER -> "frost_silk";
            case EAGLE -> "wind_feather";
            case LIZARD -> "thunder_scale";
            case KING -> "king_tusk";
            case PYTHON -> "beast_marrow";
            case ASH_HOUND -> "ashen_hide";
            case BONE_SERPENT -> "bone_scale";
            case CINDER_BOAR -> "cinder_tusk";
            case MIRE_TOAD -> "toad_gall";
         };
         h.assertTrue(items.stream().anyMatch(e -> e.getItem().is(Beasts.material(guaranteed))), "Guaranteed species drop");
         if (kind == BeastKind.WOLF) {
            int hair = items.stream().filter(e -> e.getItem().is(Beasts.material("wolf_brush_hair"))).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(hair >= 1 && hair <= 2, "Wolf brush hair drops 1-2");
         }

         if (kind == BeastKind.KING) {
            h.assertTrue(
               items.stream().filter(e -> e.getItem().is(Beasts.material("thick_rock_plate"))).mapToInt(e -> e.getItem().getCount()).sum() == 2,
               "King drops exactly two thick plates"
            );
         }

         if (kind == BeastKind.PYTHON) {
            h.assertTrue(
               items.stream().filter(e -> e.getItem().is(Beasts.material("jade_scale"))).mapToInt(e -> e.getItem().getCount()).sum() >= 2,
               "Python drops at least two scales"
            );
         }

         items.forEach(Entity::discard);
         beast.discard();
      }

      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void venomAndSilkAreRealEffects(GameTestHelper h) {
      Cow target = h.spawn(EntityType.COW, new BlockPos(1, 1, 2));
      target.setNoAi(true);
      target.setNoGravity(true);
      SpiritBeast viper = Beasts.TYPES.get(BeastKind.VIPER).get().create(h.getLevel());
      BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
      viper.setPos((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5);
      h.getLevel().addFreshEntity(viper);
      viper.releaseAttack(target);
      h.assertTrue(target.hasEffect(MobEffects.POISON) && target.getHealth() < target.getMaxHealth(), "Viper bite deals real damage and poison");
      SpiritBeast spider = Beasts.TYPES.get(BeastKind.SPIDER).get().create(h.getLevel());
      spider.setPos(viper.position());
      h.getLevel().addFreshEntity(spider);
      FrostSilk silk = new FrostSilk(Beasts.SILK.get(), h.getLevel());
      silk.setOwner(spider);
      silk.onHitEntity(new EntityHitResult(target));
      h.assertTrue(target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Frost silk slows target");
      FrostSilk cut = new FrostSilk(Beasts.SILK.get(), h.getLevel());
      cut.hurt(target.damageSources().generic(), 1.0F);
      h.assertTrue(cut.isRemoved(), "Silk projectile can be cut");
      viper.discard();
      spider.discard();
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void biomeSpawnListsAreRegistered(GameTestHelper h) {
      Registry<Biome> biomes = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
      String[] expected = new String[]{"plains", "forest", "meadow", "swamp", "snowy_taiga", "meadow", "stony_peaks", "dripstone_caves", "swamp"};
      int index = 0;

      for (BeastKind kind : BeastKind.values()) {
         if (kind.ordinal() <= BeastKind.PYTHON.ordinal()) {
            Biome biome = biomes.get(new ResourceLocation("minecraft", expected[index++]));
            h.assertTrue(
               biome.getMobSettings()
                  .getMobs(MobCategory.MONSTER)
                  .unwrap()
                  .stream()
                  .anyMatch(entry -> entry.type == Beasts.TYPES.get(kind).get() && entry.maxCount <= (kind == BeastKind.WOLF ? 2 : 1)),
               "Biome modifier registers species: " + kind.id
            );
         }
      }

      h.assertTrue(!SpiritBeast.nearWater(h.getLevel(), h.absolutePos(new BlockPos(1, 1, 1))), "Dry site rejected for python habitat");
      h.setBlock(new BlockPos(1, 0, 1), Blocks.WATER);
      h.assertTrue(SpiritBeast.nearWater(h.getLevel(), h.absolutePos(new BlockPos(1, 1, 1))), "Water-edge habitat accepted");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void vanillaSpawnsAreConvertedWithoutTouchingBosses(GameTestHelper h) {
      Mob zombie;
      boolean var10001;
      label91: {
         zombie = BeastReplacement.replacement(EntityType.ZOMBIE, h.getLevel());
         if (zombie instanceof SpiritBeast hound && hound.kind == BeastKind.ASH_HOUND) {
            var10001 = true;
            break label91;
         }

         var10001 = false;
      }

      Mob skeleton;
      label86: {
         h.assertTrue(var10001, "Zombie becomes an ash hound");
         skeleton = BeastReplacement.replacement(EntityType.SKELETON, h.getLevel());
         if (skeleton instanceof SpiritBeast serpent && serpent.kind == BeastKind.BONE_SERPENT) {
            var10001 = true;
            break label86;
         }

         var10001 = false;
      }

      Mob creeper;
      label81: {
         h.assertTrue(var10001, "Skeleton becomes a bone serpent");
         creeper = BeastReplacement.replacement(EntityType.CREEPER, h.getLevel());
         if (creeper instanceof SpiritBeast boar && boar.kind == BeastKind.CINDER_BOAR) {
            var10001 = true;
            break label81;
         }

         var10001 = false;
      }

      Mob slime;
      label76: {
         h.assertTrue(var10001, "Creeper becomes a cinder boar");
         slime = BeastReplacement.replacement(EntityType.SLIME, h.getLevel());
         if (slime instanceof SpiritBeast toad && toad.kind == BeastKind.MIRE_TOAD) {
            var10001 = true;
            break label76;
         }

         var10001 = false;
      }

      Mob spider;
      label71: {
         h.assertTrue(var10001, "Slime becomes a mire toad");
         spider = BeastReplacement.replacement(EntityType.SPIDER, h.getLevel());
         if (spider instanceof SpiritBeast spiderBeast && spiderBeast.kind == BeastKind.SPIDER) {
            var10001 = true;
            break label71;
         }

         var10001 = false;
      }

      Mob pillager;
      label66: {
         h.assertTrue(var10001, "Spider becomes a frostback spider");
         pillager = BeastReplacement.replacement(EntityType.PILLAGER, h.getLevel());
         if (pillager instanceof DemonicCultivator base && !base.elder()) {
            var10001 = true;
            break label66;
         }

         var10001 = false;
      }

      Mob evoker;
      label61: {
         h.assertTrue(var10001, "Pillager becomes a demonic cultivator");
         evoker = BeastReplacement.replacement(EntityType.EVOKER, h.getLevel());
         if (evoker instanceof DemonicCultivator elder && elder.elder()) {
            var10001 = true;
            break label61;
         }

         var10001 = false;
      }

      h.assertTrue(var10001, "Evoker becomes a demonic elder");
      h.assertTrue(BeastReplacement.replacement(EntityType.DROWNED, h.getLevel()) == null, "Drowned stay for tridents, copper and nautilus shells");
      h.assertTrue(BeastReplacement.replacement(EntityType.WITCH, h.getLevel()) == null, "Witches stay for potion brewing drops");
      h.assertTrue(BeastReplacement.replacement(EntityType.ENDER_DRAGON, h.getLevel()) == null, "Bosses are excluded");
      h.assertTrue(BeastReplacement.replacement(EntityType.ENDERMAN, h.getLevel()) == null, "Pearl source is intentionally preserved");
      h.assertTrue(BeastReplacement.allowed(MobSpawnType.NATURAL), "Natural spawns are converted");
      h.assertTrue(!BeastReplacement.allowed(MobSpawnType.SPAWN_EGG), "Spawn eggs keep their vanilla entity");
      zombie.discard();
      skeleton.discard();
      creeper.discard();
      slime.discard();
      spider.discard();
      pillager.discard();
      evoker.discard();
      h.succeed();
   }
}
