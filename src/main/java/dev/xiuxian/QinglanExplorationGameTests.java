package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_exploration")
@PrefixGameTestTemplate(false)
public final class QinglanExplorationGameTests {
   static BlockPos base(GameTestHelper h) {
      return h.absolutePos(new BlockPos(8, 4, 8));
   }

   static QinglanMob mob(GameTestHelper h, QinglanMob.Kind kind) {
      QinglanMob m = QinglanEncounters.TYPES.get(kind).get().create(h.getLevel());
      m.setPos(base(h).getCenter());
      m.bind(base(h));
      return m;
   }

   static Zombie dummy(GameTestHelper h) {
      Zombie z = EntityType.ZOMBIE.create(h.getLevel());
      z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
      z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
      z.setHealth(100.0F);
      z.setPos(base(h).getCenter().add(4.0, 0.0, 0.0));
      return z;
   }

   @GameTest(
      template = "patrol_arena"
   )
   public static void fixedFoundationProfilesAndHealthPersistence(GameTestHelper h) {
      for (QinglanMob.Kind kind : QinglanMob.Kind.values()) {
         QinglanMob m = mob(h, kind);
         h.assertTrue(
            kind.realm >= 3
               && kind.realm <= 6
               && (double)m.getMaxHealth() == kind.health
               && m.getAttributeValue(Attributes.ATTACK_DAMAGE) == kind.attack
               && m.getAttributeValue(Attributes.ARMOR) == kind.armor,
            "Real attributes match fixed Foundation III-VI profile"
         );
         m.setHealth(37.0F);
         CompoundTag saved = new CompoundTag();
         m.saveWithoutId(saved);
         QinglanMob restored = QinglanEncounters.TYPES.get(kind).get().create(h.getLevel());
         restored.load(saved);
         h.assertTrue(restored.getHealth() == 37.0F && restored.bound() && restored.home().equals(m.home()), "Reload retains wound and encounter home");
      }

      h.assertTrue(
         (double)mob(h, QinglanMob.Kind.WOLF).getBbHeight() < 1.1 && mob(h, QinglanMob.Kind.GOLEM).getBbHeight() > 2.0F,
         "Species have appropriate collision height"
      );
      h.succeed();
   }

   @GameTest(
      template = "patrol_arena"
   )
   public static void patrolCapUnloadCooldownAndSave(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      BlockPos p = base(h);

      for (int x = -4; x <= 4; x++) {
         for (int z = -4; z <= 4; z++) {
            l.setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
         }
      }

      l.setBlockAndUpdate(p, QinglanEncounters.SEAL.get().defaultBlockState());
      QinglanEncounters.SealEntity seal = (QinglanEncounters.SealEntity)l.getBlockEntity(p);
      h.assertTrue(QinglanEncounters.spawn(seal) == 0, "Player-placed seal cannot spawn patrols");
      seal.natural = true;
      seal.kind = 0;
      seal.count = 2;
      h.assertTrue(QinglanEncounters.spawn(seal) == 2 && QinglanEncounters.spawn(seal) == 0, "Natural group is capped and cannot duplicate");
      QinglanEncounters.Entry entry = QinglanEncounters.data(l).entries.get(QinglanEncounters.key(l, p));
      QinglanMob first = (QinglanMob)l.getEntity(entry.alive.iterator().next());
      CompoundTag saved = new CompoundTag();
      first.saveWithoutId(saved);
      first.discard();
      h.assertTrue(QinglanEncounters.spawn(seal) == 0, "Missing unloaded member is not silently replaced");
      QinglanMob restored = QinglanEncounters.TYPES.get(QinglanMob.Kind.WOLF).get().create(l);
      restored.load(saved);
      l.addFreshEntity(restored);

      for (UUID id : List.copyOf(entry.alive)) {
         ((QinglanMob)l.getEntity(id)).hurt(restored.damageSources().genericKill(), 10000.0F);
      }

      h.assertTrue(entry.alive.isEmpty() && entry.cooldown == 1200, "Whole group death starts the loaded-time cooldown");
      QinglanEncounters.Ledger copy = QinglanEncounters.Ledger.load(QinglanEncounters.data(l).save(new CompoundTag()));
      h.assertTrue(copy.entries.get(QinglanEncounters.key(l, p)).cooldown == 1200, "Cooldown persists through NBT");

      for (int i = 0; i < 1200; i++) {
         QinglanEncounters.SealEntity.loadedSecond(seal);
      }

      h.assertTrue(entry.cooldown == 0 && QinglanEncounters.spawn(seal) == 2, "Eligible group can return after cooldown, not immediately");
      h.succeed();
   }

   @GameTest(
      template = "patrol_arena"
   )
   public static void spellSwordAndMeleeDamage(GameTestHelper h) {
      QinglanMob caster = mob(h, QinglanMob.Kind.TALISMAN);
      QinglanProjectile spell = new QinglanProjectile(QinglanEncounters.PROJECTILE.get(), h.getLevel());
      spell.setOwner(caster);
      Zombie a = dummy(h);
      spell.configure(false, a);
      h.assertTrue(spell.damage(a) && a.getHealth() == 82.0F && a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Talisman projectile deals 18 with brief slow");
      QinglanMob swordsman = mob(h, QinglanMob.Kind.SWORD);
      QinglanProjectile sword = new QinglanProjectile(QinglanEncounters.PROJECTILE.get(), h.getLevel());
      sword.setOwner(swordsman);
      Zombie b = dummy(h);
      sword.configure(true, b);
      h.assertTrue(sword.getItem().getItem() instanceof SwordItem && sword.damage(b) && b.getHealth() == 78.0F, "Actual sword projectile deals 22");
      QinglanMob golem = mob(h, QinglanMob.Kind.GOLEM);
      Zombie c = dummy(h);
      h.assertTrue(golem.skillDamage(c) && c.getHealth() == 82.0F, "Stone slam uses its distinct skill damage");
      h.succeed();
   }

   @GameTest(
      template = "patrol_arena"
   )
   public static void telegraphLeashLifetimeAndBuildingSafety(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      l.getServer().setDifficulty(Difficulty.NORMAL, true);
      QinglanMob m = mob(h, QinglanMob.Kind.TALISMAN);
      l.addFreshEntity(m);
      FakePlayer p = FakePlayerFactory.get(l, new GameProfile(UUID.randomUUID(), "QinglanTarget"));
      p.setPos(base(h).getCenter().add(6.0, 0.0, 0.0));
      m.setTarget(p);
      h.assertTrue(m.beginSkill() && m.casting(), "Ranged skill visibly prepares");

      for (int i = 0; i < 19; i++) {
         m.advanceSkill();
      }

      h.assertTrue(
         l.getEntitiesOfClass(QinglanProjectile.class, m.getBoundingBox().inflate(30.0), e -> e.getOwner() == m).isEmpty(), "No projectile before wind-up ends"
      );
      m.advanceSkill();
      List<QinglanProjectile> shots = l.getEntitiesOfClass(QinglanProjectile.class, m.getBoundingBox().inflate(30.0), e -> e.getOwner() == m);
      h.assertTrue(shots.size() == 1 && !m.casting(), "Wind-up releases one projectile");
      QinglanProjectile shot = shots.get(0);
      shot.setPos(base(h).getCenter().add(0.0, 7.0, 0.0));
      shot.tickCount = 60;
      shot.tick();
      h.assertTrue(shot.isRemoved(), "No lingering projectile");
      p.setPos(base(h).getCenter().add(30.0, 0.0, 0.0));
      h.assertTrue(!m.validTarget(p), "Patrol does not pursue indefinitely");
      BlockPos block = base(h).offset(0, 0, 3);
      l.setBlockAndUpdate(block, Blocks.OAK_PLANKS.defaultBlockState());
      QinglanProjectile impact = new QinglanProjectile(QinglanEncounters.PROJECTILE.get(), l);
      impact.setOwner(m);
      impact.setPos(block.getCenter());
      impact.onHit(new BlockHitResult(block.getCenter(), Direction.UP, block, false));
      h.assertTrue(l.getBlockState(block).is(Blocks.OAK_PLANKS) && !l.getBlockState(block.above()).is(Blocks.FIRE), "Attacks do not break or ignite buildings");
      m.discard();
      h.succeed();
   }

   @GameTest(
      template = "large_arena",
      timeoutTicks = 300
   )
   public static void actualSceneContainsPatrolsResourcesAndBossSeal(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      StructureTemplate template = l.getStructureManager().get(new ResourceLocation("xiuxian:qinglan/exploration")).orElseThrow();
      BlockPos origin = h.absolutePos(new BlockPos(4, 1, 4));
      h.assertTrue(template.placeInWorld(l, origin, origin, new StructurePlaceSettings(), RandomSource.create(42L), 2), "Populated scene actually places");
      int seals = 0;
      int caches = 0;
      int ores = 0;
      int bosses = 0;

      for (BlockPos pos : BlockPos.betweenClosed(origin, origin.offset(82, 29, 124))) {
         BlockState state = l.getBlockState(pos);
         if (l.getBlockEntity(pos) instanceof QinglanEncounters.SealEntity seal) {
            h.assertTrue(seal.natural && seal.count <= 2, "Natural capped patrol marker");
            seals++;
         }

         if (l.getBlockEntity(pos) instanceof BarrelBlockEntity barrel && barrel.saveWithoutMetadata().contains("LootTable")) {
            caches++;
         }

         if (state.is(CultivationResources.ORE.get())) {
            ores++;
         }

         if (state.is(SwordImmortalEncounter.SEAL.get())) {
            bosses++;
         }
      }

      h.assertTrue(
         seals == 7 && caches == 4 && ores == 12 && bosses == 1, "Scene has seven encounters, four one-time caches, twelve ores and one sword immortal seal"
      );
      h.succeed();
   }

   @GameTest(
      template = "patrol_arena"
   )
   public static void templateStatesLootAndBossReservation(GameTestHelper h) {
      StructureTemplate template = h.getLevel().getStructureManager().get(new ResourceLocation("xiuxian:qinglan/exploration")).orElseThrow();
      CompoundTag raw = template.save(new CompoundTag());
      h.assertTrue(raw.getList("entities", 10).isEmpty(), "Enemies are managed encounters, not embedded duplicate entities");

      for (Tag value : raw.getList("palette", 10)) {
         CompoundTag t = (CompoundTag)value;
         ResourceLocation id = new ResourceLocation(t.getString("Name"));
         Registry<Block> registry = h.getLevel().registryAccess().registryOrThrow(Registries.BLOCK);
         h.assertTrue(registry.containsKey(id), "Scene block exists");
         Block block = registry.get(id);

         for (String key : t.getCompound("Properties").getAllKeys()) {
            Property<? extends Comparable<?>> property = (Property<? extends Comparable<?>>)block.getStateDefinition().getProperty(key);
            h.assertTrue(property != null && property.getValue(t.getCompound("Properties").getString(key)).isPresent(), "Scene state legal");
         }
      }

      for (String table : List.of("herbal_cache", "study_cache", "mining_cache")) {
         h.assertTrue(
            h.getLevel().getServer().getLootData().getLootTable(new ResourceLocation("xiuxian:chests/qinglan/" + table)) != LootTable.EMPTY,
            "Exploration reward table loaded"
         );
      }

      h.succeed();
   }
}
