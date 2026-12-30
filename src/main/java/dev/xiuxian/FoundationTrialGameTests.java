package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_progression")
@PrefixGameTestTemplate(false)
public final class FoundationTrialGameTests {
   static ServerPlayer player(GameTestHelper h) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "TrialTester"));
      p.setPos(h.absolutePos(new BlockPos(2, 2, 2)).getCenter());
      CompoundTag t = new CompoundTag();
      t.putBoolean("xiuxian_initiated", true);
      t.putInt("xiuxian_level", 9);
      t.putInt("xiuxian_schema", 2);
      t.putInt("xiuxian_progress_base", Cultivation.progressBase());
      t.putInt("xiuxian_progress", Cultivation.progressBase() * 9);
      p.getPersistentData().put("PlayerPersisted", t);
      CultivationFoundation.ensure(p);
      Cultivation.applyAttributes(p);
      p.setHealth(p.getMaxHealth());
      return p;
   }

   static SectData.Sect sect(GameTestHelper h, ServerPlayer p) {
      SectContext context = SectContext.create(h.getLevel().getSeed(), h.getLevel().dimension().location().toString(), p.chunkPosition());
      SectData.Sect s = new SectData.Sect(context, "试剑宗", "lone_sword");
      s.initialized = true;
      SectData.get(h.getLevel()).sects.put(context.id(), s);
      SectData.get(h.getLevel()).anchor(s, p.blockPosition());
      SectMembership.join(p, s);
      CultivationFoundation.learn(p, "lone_sword");
      return s;
   }

   static void founded(ServerPlayer p) {
      CompoundTag t = CultivationFoundation.data(p);
      t.putBoolean("FoundationEstablished", true);
      CultivationFoundation.save(p, t);
      Cultivation.applyAttributes(p);
   }

   @GameTest(
      template = "empty"
   )
   public static void failurePotencyPersistenceAndCombat(GameTestHelper h) {
      ServerPlayer p = player(h);
      int points = Cultivation.progress(p).points();
      h.assertTrue(FoundationBreakthrough.attempt(p, 0.99), "Attempt accepted");
      h.assertTrue(
         !FoundationBreakthrough.founded(p) && FoundationBreakthrough.weakness(p) == 36000 && Cultivation.progress(p).points() == points,
         "Failure retains realm/progress and applies weakness"
      );
      h.assertTrue(!FoundationBreakthrough.takeMedicine(p) && !FoundationBreakthrough.attempt(p, 0.0), "Weakness blocks both operations");
      ServerPlayer copy = player(h);
      CultivationFoundation.clone(p, copy);
      h.assertTrue(FoundationBreakthrough.weakness(copy) == 36000, "Death clone retains penalty");
      CompoundTag t = CultivationFoundation.data(p);
      t.putInt("BreakthroughWeakness", 0);
      CultivationFoundation.save(p, t);
      FoundationBreakthrough.applyWeakness(p);
      double before = (double)SpellManuals.damage(p, 0);
      double mana = CultivationFoundation.maxMana(p);
      float health = p.getMaxHealth();
      h.assertTrue(FoundationBreakthrough.takeMedicine(p) && !FoundationBreakthrough.takeMedicine(p), "Potency applied once");
      CultivationFoundation.clone(p, copy);
      h.assertTrue(FoundationBreakthrough.medicine(copy), "Potency survives clone");
      h.assertTrue(
         FoundationBreakthrough.attempt(p, 0.999) && FoundationBreakthrough.founded(p) && !FoundationBreakthrough.medicine(p),
         "Pill guarantees and consumes potency"
      );
      h.assertTrue(
         Math.abs((double)SpellManuals.damage(p, 0) / before - 1.5) < 0.001
            && CultivationFoundation.maxMana(p) == mana + 140.0
            && p.getMaxHealth() == health + 12.0F,
         "Spells, mana and health improve together"
      );
      h.assertTrue(!FoundationBreakthrough.attempt(p, 0.0), "Cannot establish twice");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void foundationBatchAndLegacySlots(GameTestHelper h) {
      ServerPlayer p = player(h);
      BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
      p.setPos(pos.getCenter());
      h.getLevel().setBlockAndUpdate(pos, Alchemy.FURNACE.get().defaultBlockState());
      AlchemyEntity e = (AlchemyEntity)h.getLevel().getBlockEntity(pos);
      e.setItem(0, new ItemStack(FoundationContent.FORMULA.get()));
      e.setItem(1, new ItemStack(FoundationContent.FRUIT.get(), 2));
      e.setItem(2, new ItemStack(FoundationContent.MARROW.get()));
      e.setItem(3, new ItemStack(CultivationResources.STONE_2.get(), 2));
      e.setItem(4, new ItemStack(Items.COAL));
      e.setItem(6, new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get(), 4));
      h.assertTrue(!e.start(p) && e.getItem(1).getCount() == 2, "Missing fifth ingredient consumes nothing");
      e.setItem(7, new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.STONE).get(), 4));
      h.assertTrue(e.start(p) && Math.abs(e.chance - 0.7) < 0.001 && e.totalTicks == 1200, "Foundation recipe starts at configured baseline");
      h.assertTrue(e.getItem(0).getCount() == 1 && e.getItem(7).isEmpty() && !e.start(p), "Preserve formula, consume full counts, reject repeated start");
      CompoundTag saved = e.saveWithoutMetadata();
      AlchemyEntity restored = new AlchemyEntity(pos, e.getBlockState());
      restored.load(saved);
      h.assertTrue(restored.totalTicks == 1200 && restored.getContainerSize() == 8, "Extended inventory and duration persisted");
      e.chance = 1.0;

      for (int i = 0; i < 1200; i++) {
         AlchemyEntity.tick(h.getLevel(), pos, e.getBlockState(), e);
      }

      h.assertTrue(e.getItem(5).is(FoundationContent.PILL.get()), "Output retains original index five");
      CompoundTag legacy = new CompoundTag();
      legacy.putInt("Elapsed", 30);
      restored.load(legacy);
      h.assertTrue(restored.totalTicks == 600, "Old batches retain 30-second duration");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void sectMarketAndPlant(GameTestHelper h) {
      ServerPlayer p = player(h);
      SectData.Sect s = sect(h, p);
      p.getInventory().clearContent();
      p.getInventory().add(new ItemStack(CultivationResources.STONE.get(), 64));
      h.assertTrue(SectMarket.trade(p, s, null, "foundation_fruit"), "New fruit available from sect");
      h.assertTrue(p.getInventory().countItem(FoundationContent.FRUIT.get()) == 1, "Trade delivers fruit");
      SectData.Account a = s.account(p.getUUID());
      a.trades.put("foundation_seed", 1);
      h.assertTrue(!SectMarket.trade(p, s, null, "foundation_seed"), "Seedling quota shared across NPCs");
      BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
      h.getLevel().setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
      BlockState plant = FoundationContent.PLANT.get().defaultBlockState().setValue(FoundationContent.FruitPlant.AGE, Integer.valueOf(3));
      h.getLevel().setBlockAndUpdate(pos, plant);
      plant.use(h.getLevel(), p, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
      h.assertTrue(h.getLevel().getBlockState(pos).getValue(FoundationContent.FruitPlant.AGE) == 1, "Harvest keeps roots");
      h.assertTrue(
         !((FoundationContent.FruitPlant)FoundationContent.PLANT.get()).isValidBonemealTarget(h.getLevel(), pos, plant, false),
         "Rare crop cannot be instantly bonemealed"
      );
      h.succeed();
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 300
   )
   public static void isolatedLayersPracticeAndDefeat(GameTestHelper h) {
      ServerPlayer p = player(h);
      SectData.Sect sect = sect(h, p);
      h.assertTrue(!SwordTrials.allowed(p, sect), "Qi player cannot enter");
      founded(p);
      ServerPlayer other = player(h);
      SectMembership.join(other, sect);
      CultivationFoundation.learn(other, "lone_sword");
      founded(other);
      h.assertTrue(SwordTrials.enter(p, sect) && SwordTrials.enter(other, sect), "Both Foundation members enter");
      SwordTrials.Session first = SwordTrials.SESSIONS.get(p.getUUID());
      SwordTrials.Session second = SwordTrials.SESSIONS.get(other.getUUID());
      h.assertTrue(first.center.distSqr(second.center) >= 16384.0, "Separate arena allocations");
      h.assertTrue(SwordTrials.next(p) && !SwordTrials.next(p), "One opponent at a time");
      LivingEntity enemy = (LivingEntity)p.serverLevel().getEntity(first.enemy);
      double practice = ManualPractice.points(p);
      int rank = ManualPractice.rank(p);
      SwordTrials.complete(p, enemy);
      double awarded = ManualPractice.points(p);
      int rankAfter = ManualPractice.rank(p);
      SwordTrials.complete(p, enemy);
      h.assertTrue(first.passed == 1 && ManualPractice.points(p) == awarded && ManualPractice.rank(p) == rankAfter, "Layer rewarded exactly once");
      h.assertTrue(awarded > practice || rankAfter > rank, "Layer adds real practice");
      enemy.discard();
      h.assertTrue(!CultivationFoundation.select(p, "lone_sword"), "Practice target cannot switch during run");
      p.getInventory().add(new ItemStack(Items.DIAMOND, 3));
      int xp = p.totalExperience;
      LivingDeathEvent death = new LivingDeathEvent(p, p.damageSources().generic());
      MinecraftForge.EVENT_BUS.post(death);
      h.assertTrue(
         death.isCanceled()
            && !SwordTrials.running(p)
            && p.serverLevel() == h.getLevel()
            && p.getInventory().countItem(Items.DIAMOND) == 3
            && p.totalExperience == xp,
         "Defeat returns without normal death loss"
      );
      h.assertTrue(SwordTrials.running(other), "Other challenge is unaffected");
      SwordTrials.finish(other, false);
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void curveSlotsAndProjectionDamage(GameTestHelper h) {
      h.assertTrue(
         SwordTrials.health(20) > SwordTrials.health(10) * 4.0 && SwordTrials.attack(20) > SwordTrials.attack(1) * 5.0,
         "Late layers exceed ordinary starting Foundation power"
      );
      SwordTrials.TrialSlots slots = new SwordTrials.TrialSlots();
      UUID a = UUID.randomUUID();
      UUID b = UUID.randomUUID();
      int one = slots.allocate(a);
      int two = slots.allocate(b);
      SwordTrials.TrialSlots loaded = SwordTrials.TrialSlots.load(slots.save(new CompoundTag()));
      h.assertTrue(one != two && loaded.allocate(a) == one && loaded.allocate(b) == two, "Arena ownership survives restart");
      ServerPlayer p = player(h);
      Zombie target = EntityType.ZOMBIE.create(h.getLevel());
      double before = SwordCombat.attackBase(p, target) * FoundationBreakthrough.power(p);
      founded(p);
      double after = SwordCombat.attackBase(p, target) * FoundationBreakthrough.power(p);
      h.assertTrue(after > before * 1.5, "Flying sword gains both realm attack and explicit Foundation power");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void baseHoursAndAcceleration(GameTestHelper h) {
      int qi = Cultivation.progressBase();
      int foundation = RealmProgression.foundationBase();
      h.assertTrue(qi == 800 && foundation == 2800, "Defaults are calibrated to base breathing, not a geared reference player");
      h.assertTrue(qi * 45 == 36000 && foundation * 45 == 126000, "Full nine layers equal ten and thirty-five hours at one point per second");
      CultivationProgress start = new CultivationProgress(1, 0);
      h.assertTrue(start.advance(36000, qi).full(qi) && start.advance(126000, foundation).full(foundation), "Each total includes filling layer nine");
      h.assertTrue(
         start.advance(126000, foundation).level() == 9 && start.advance(252000, foundation).points() == foundation * 9,
         "No automatic Golden Core promotion or overflow stockpiling"
      );
      h.assertTrue((double)(foundation * 45) / 2.0 == 63000.0, "Double-rate completion takes half the base time");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void pacingMigrationKeepsLayerAndPercentage(GameTestHelper h) {
      ServerPlayer p = player(h);
      CompoundTag t = p.getPersistentData().getCompound("PlayerPersisted");
      t.putInt("xiuxian_schema", 1);
      t.remove("xiuxian_progress_base");
      t.putInt("xiuxian_level", 3);
      t.putInt("xiuxian_progress", 4500);
      p.getPersistentData().put("PlayerPersisted", t);
      CultivationProgress migrated = Cultivation.progress(p);
      h.assertTrue(migrated.level() == 3 && migrated.points() == 1200, "Old 50 percent stays 50 percent without granting a level");
      Cultivation.login(new PlayerLoggedInEvent(p));
      h.assertTrue(
         Cultivation.progress(p).equals(migrated) && p.getPersistentData().getCompound("PlayerPersisted").getInt("xiuxian_schema") == 2,
         "Migration saves once and is idempotent"
      );
      t = p.getPersistentData().getCompound("PlayerPersisted");
      t.putInt("xiuxian_schema", 0);
      t.remove("xiuxian_progress_base");
      t.putInt("xiuxian_level", 9);
      t.putInt("xiuxian_progress", 0);
      p.getPersistentData().put("PlayerPersisted", t);
      h.assertTrue(FoundationBreakthrough.full(p), "Legacy full ninth layer remains eligible to break through");
      founded(p);
      h.assertTrue(RealmProgression.layer(p) == 1 && RealmProgression.progress(p).points() == 0, "Old foundation-only saves start at Foundation I, not IX");
      h.assertTrue(RealmProgression.rescale(1400, 2800, 5600, 1) == 2800, "Later config changes also preserve percentage");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void foundationLayersStatsPillsAndCap(GameTestHelper h) {
      ServerPlayer p = player(h);
      CultivationFoundation.learn(p, "lone_sword");
      founded(p);
      float hp = p.getMaxHealth();
      double attack = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
      double mana = CultivationFoundation.maxMana(p);
      double power = FoundationBreakthrough.power(p);
      float spell = SpellManuals.damage(p, 0);
      h.assertTrue(
         Cultivation.addProgress(p, 2800) && RealmProgression.layer(p) == 2 && Cultivation.progress(p).level() == 9,
         "Foundation gains are independent of the retained Qi history"
      );
      h.assertTrue(
         p.getMaxHealth() == hp + 4.0F && p.getAttributeValue(Attributes.ATTACK_DAMAGE) == attack + 1.5 && CultivationFoundation.maxMana(p) == mana + 30.0,
         "Each foundation layer changes real attributes and mana"
      );
      h.assertTrue(
         FoundationBreakthrough.power(p) > power && SpellManuals.damage(p, 0) > spell, "Flying-sword multiplier and spells grow with foundation layers"
      );
      RealmProgression.save(p, new CultivationProgress(2, 5550));
      ItemStack dose = new ItemStack(CultivationResources.PILL.get());
      dose.getItem().finishUsingItem(dose, p.level(), p);
      h.assertTrue(
         dose.isEmpty() && RealmProgression.layer(p) == 3 && RealmProgression.progress(p).points() == 50,
         "Existing pills cross foundation levels and retain the exact remainder"
      );
      RealmProgression.save(p, new CultivationProgress(9, 25180));
      Cultivation.addProgress(p, 100);
      ItemStack spare = new ItemStack(CultivationResources.PILL.get());
      spare.getItem().finishUsingItem(spare, p.level(), p);
      h.assertTrue(
         RealmProgression.progress(p).points() == 25200 && spare.getCount() == 1 && Cultivation.cultivationRate(p) == 0.0,
         "Full ninth layer stops accumulation and does not consume another pill"
      );
      ServerPlayer clone = player(h);
      CultivationFoundation.clone(p, clone);
      h.assertTrue(
         RealmProgression.layer(clone) == 9 && RealmProgression.progress(clone).points() == 25200, "Foundation level and progress survive player cloning"
      );
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void foundationCoverageAndPassiveGain(GameTestHelper h) {
      ServerPlayer p = player(h);
      founded(p);
      RealmProgression.save(p, new CultivationProgress(1, 2800));
      h.assertTrue(CultivationFoundation.blocked(p) && !Cultivation.addProgress(p, 10), "Without a manual, filling layer one stops further accumulation");
      h.assertTrue(
         CultivationFoundation.learn(p, "lone_sword") && RealmProgression.layer(p) == 2, "A full manual releases the filled layer without discarding it"
      );
      double before = (double)RealmProgression.progress(p).points();
      p.tickCount = 20;
      Cultivation.tick(new PlayerTickEvent(Phase.END, p));
      h.assertTrue((double)RealmProgression.progress(p).points() > before, "The normal one-second breathing tick advances Foundation");
      Cultivation.applyAttributes(p);
      float health = p.getMaxHealth();
      Cultivation.applyAttributes(p);
      h.assertTrue(p.getMaxHealth() == health, "Repeated attribute reconciliation never stacks the same layer bonus");
      h.succeed();
   }
}
