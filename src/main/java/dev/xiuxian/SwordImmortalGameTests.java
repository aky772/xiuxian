package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_immortal")
@PrefixGameTestTemplate(false)
public final class SwordImmortalGameTests {
   static BlockPos base(GameTestHelper h) {
      return h.absolutePos(new BlockPos(8, 4, 8));
   }

   static SwordImmortalBoss boss(GameTestHelper h) {
      SwordImmortalBoss b = SwordImmortalEncounter.BOSS.get().create(h.getLevel());
      b.initialize(base(h), base(h).offset(0, 0, 8), 8);
      b.setPos((double)base(h).getX() + 0.5, (double)base(h).getY(), (double)base(h).getZ() + 0.5);
      return b;
   }

   static ServerPlayer target(GameTestHelper h, SwordImmortalBoss b) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "ImmortalTarget"));
      p.setPos(b.position().add(6.0, 0.0, 0.0));
      b.setTarget(p);
      return p;
   }

   static Zombie dummy(GameTestHelper h, Vec3 pos) {
      Zombie z = EntityType.ZOMBIE.create(h.getLevel());
      z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
      z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
      z.setHealth(200.0F);
      z.setPos(pos);
      z.setNoAi(true);
      return z;
   }

   @GameTest(
      template = "arena"
   )
   public static void profilesAndWoundedReload(GameTestHelper h) {
      for (int tier : new int[]{7, 8}) {
         SwordImmortalBoss b = boss(h);
         b.initialize(base(h), base(h).offset(0, 0, 8), tier);
         h.assertTrue(
            b.getMaxHealth() == (float)(tier == 7 ? 900 : 1000) && b.getAttributeValue(Attributes.ATTACK_DAMAGE) == (double)(tier == 7 ? 22 : 24),
            "Foundation VII/VIII real attributes stay under vanilla health cap"
         );
         b.setHealth(123.0F);
         CompoundTag n = new CompoundTag();
         b.saveWithoutId(n);
         SwordImmortalBoss restored = boss(h);
         restored.load(n);
         h.assertTrue(restored.getHealth() == 123.0F && restored.tier() == tier, "Reload preserves wounds and realm");
      }

      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void threeSwordTelegraphFanAndRecovery(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      SwordImmortalBoss b = boss(h);
      l.addFreshEntity(b);
      target(h, b);
      h.assertTrue(b.beginCast() && b.attack() == 1, "First stance starts");

      for (int i = 0; i < 27; i++) {
         b.advanceCast();
      }

      h.assertTrue(l.getEntitiesOfClass(ImmortalSwordProjectile.class, b.getBoundingBox().inflate(30.0)).isEmpty(), "No invisible immediate shot");

      for (int i = 27; i < 64; i++) {
         b.advanceCast();
      }

      List<ImmortalSwordProjectile> shots = l.getEntitiesOfClass(ImmortalSwordProjectile.class, b.getBoundingBox().inflate(30.0), s -> s.getOwner() == b);
      h.assertTrue(shots.size() == 3 && b.attack() == 0, "Three timed swords and recovery");
      shots.forEach(Entity::discard);
      h.assertTrue(b.beginCast() && b.attack() == 2, "Second stance fan");

      for (int i = 0; i < 36; i++) {
         b.advanceCast();
      }

      h.assertTrue(
         l.getEntitiesOfClass(ImmortalSwordProjectile.class, b.getBoundingBox().inflate(30.0), s -> s.getOwner() == b).size() == 5,
         "Five dodgeable fan trajectories"
      );
      b.discard();
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void fixedGroundMarkIsDodgeable(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      SwordImmortalBoss b = boss(h);
      ServerPlayer p = target(h, b);

      for (int stage = 1; stage <= 2; stage++) {
         b.beginCast();

         for (int i = 0; i < 64; i++) {
            b.advanceCast();
         }
      }

      b.beginCast();
      h.assertTrue(b.attack() == 3, "Third stance is ground array");
      Vec3 mark = p.position();
      Zombie hit = dummy(h, mark);
      Zombie escaped = dummy(h, mark.add(4.0, 0.0, 0.0));
      l.addFreshEntity(hit);
      l.addFreshEntity(escaped);
      p.setPos(mark.add(6.0, 0.0, 0.0));

      for (int i = 0; i < 43; i++) {
         b.advanceCast();
      }

      h.assertTrue(hit.getHealth() == 200.0F, "Ground mark is harmless during warning");
      b.advanceCast();
      h.assertTrue(hit.getHealth() == 164.0F && escaped.getHealth() == 200.0F, "Fixed marked area deals 36; moving out avoids hit");
      hit.discard();
      escaped.discard();
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void projectileDamageLifetimeAndBuildingSafety(GameTestHelper h) {
      SwordImmortalBoss b = boss(h);
      ImmortalSwordProjectile shot = SwordImmortalEncounter.SWORD.get().create(h.getLevel());
      shot.setOwner(b);
      Zombie z = dummy(h, b.position().add(4.0, 0.0, 0.0));
      h.assertTrue(shot.getItem().getItem() instanceof SwordItem && shot.damage(z) && z.getHealth() == 172.0F, "Visible sword does 28 actual magic damage");
      BlockPos block = base(h).offset(2, 0, 0);
      h.getLevel().setBlockAndUpdate(block, Blocks.OAK_PLANKS.defaultBlockState());
      shot.onHit(new BlockHitResult(block.getCenter(), Direction.UP, block, false));
      h.assertTrue(
         h.getLevel().getBlockState(block).is(Blocks.OAK_PLANKS) && !h.getLevel().getBlockState(block.above()).is(Blocks.FIRE),
         "Impact cannot destroy or burn construction"
      );
      ImmortalSwordProjectile expired = SwordImmortalEncounter.SWORD.get().create(h.getLevel());
      expired.setOwner(b);
      expired.setPos(base(h).getCenter().add(0.0, 8.0, 0.0));
      expired.tickCount = 80;
      expired.tick();
      h.assertTrue(expired.isRemoved(), "Sword lifetime is bounded");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void sealDedupDefeatAndLedgerPersistence(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      BlockPos home = base(h);

      for (int x = -2; x <= 2; x++) {
         for (int z = -2; z <= 2; z++) {
            l.setBlock(home.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
         }
      }

      BlockPos pos = home.offset(0, 0, 8);
      l.setBlockAndUpdate(pos, SwordImmortalEncounter.SEAL.get().defaultBlockState());
      SwordImmortalEncounter.SealEntity seal = (SwordImmortalEncounter.SealEntity)l.getBlockEntity(pos);
      h.assertTrue(SwordImmortalEncounter.spawn(seal) == null, "Player placed seal is decorative");
      seal.natural = true;
      SwordImmortalBoss b = SwordImmortalEncounter.spawn(seal);
      h.assertTrue(b != null && SwordImmortalEncounter.spawn(seal) == null, "Natural seal activates exactly once");
      b.hurt(b.damageSources().genericKill(), 10000.0F);
      RuinBosses.Ledger saved = RuinBosses.Ledger.load(RuinBosses.ledger(l).save(new CompoundTag()));
      h.assertTrue(
         saved.entries.get(RuinBosses.key(l, pos)).defeated && SwordImmortalEncounter.spawn(seal) == null,
         "Defeat survives ledger save and prevents replacement"
      );
      h.succeed();
   }

   @GameTest(
      template = "large_arena",
      timeoutTicks = 300
   )
   public static void actualHallContainsNaturalSealAndSafeSpawn(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      StructureTemplate template = l.getStructureManager().get(new ResourceLocation("xiuxian:qinglan/exploration")).orElseThrow();
      BlockPos origin = h.absolutePos(new BlockPos(4, 1, 4));
      h.assertTrue(template.placeInWorld(l, origin, origin, new StructurePlaceSettings(), RandomSource.create(42L), 2), "Actual scene places");
      BlockPos pos = origin.offset(41, 5, 114);
      h.assertTrue(l.getBlockEntity(pos) instanceof SwordImmortalEncounter.SealEntity, "Hall contains new seal");
      SwordImmortalEncounter.SealEntity seal = (SwordImmortalEncounter.SealEntity)l.getBlockEntity(pos);
      SwordImmortalBoss b = SwordImmortalEncounter.spawn(seal);
      h.assertTrue(seal.natural && b != null && b.blockPosition().equals(origin.offset(41, 5, 106)), "Real hall floor supports intended boss spawn");
      b.discard();
      h.succeed();
   }
}
