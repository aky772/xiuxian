package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_dungeon_bosses")
@PrefixGameTestTemplate(false)
public final class DungeonBossGameTests {
   static DungeonBoss boss(GameTestHelper h, DungeonKind kind) {
      DungeonBoss b = DungeonBosses.TYPES.get(kind).get().create(h.getLevel());
      b.setPos(h.absolutePos(new BlockPos(4, 3, 4)).getCenter());
      return b;
   }

   static Cow dummy(GameTestHelper h, Vec3 pos) {
      Cow cow = EntityType.COW.create(h.getLevel());
      cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
      cow.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
      cow.setHealth(200.0F);
      cow.setPos(pos);
      cow.setNoAi(true);
      return cow;
   }

   static ServerLevel realm(GameTestHelper h, DungeonKind kind) {
      return h.getLevel().getServer().getLevel(kind.dimension());
   }

   static void pattern(DungeonBoss boss, int previous) {
      CompoundTag tag = new CompoundTag();
      boss.saveWithoutId(tag);
      tag.putInt("Pattern", previous);
      boss.load(tag);
   }

   @GameTest(
      template = "arena"
   )
   public static void profilesAndWoundedNbt(GameTestHelper h) {
      for (DungeonKind kind : DungeonKind.values()) {
         DungeonBoss b = boss(h, kind);
         h.assertTrue(
            b.getMaxHealth() > 900.0F && b.getMaxHealth() <= 1024.0F && b.getAttributeValue(Attributes.ATTACK_DAMAGE) >= 20.0,
            "Profiles fit real vanilla attribute limits"
         );
         b.setHealth(321.0F);
         CompoundTag tag = new CompoundTag();
         b.saveWithoutId(tag);
         DungeonBoss restored = boss(h, kind);
         restored.load(tag);
         h.assertTrue(restored.getHealth() == 321.0F && restored.dungeon == kind, "Exact wounds and model profile survive NBT");
      }

      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 300
   )
   public static void actualRoomsUnlockSpawnOnceAndRememberVictory(GameTestHelper h) {
      for (DungeonKind kind : DungeonKind.values()) {
         ServerLevel l = realm(h, kind);
         XuanYueData data = XuanYueData.get(l);
         XuanYueLayout layout = data.layout(l);
         XuanYueData.Room room = data.allocate("boss-room:" + UUID.randomUUID(), kind);
         room.ready = true;
         h.assertTrue(DungeonBosses.spawn(l, room) == null, "Cannot spawn before three objectives");
         room.seals = 7;
         h.assertTrue(DungeonBosses.spawn(l, room) == null, "Inner guards must also be cleared");

         for (XuanYueLayout.Group g : layout.groups) {
            if (g.id().equals("inner_elites")) {
               room.group(g.id()).spawned = g.count();
            }
         }

         int x = layout.bossSpawn.getX() / 16;
         int z = layout.bossSpawn.getZ() / 16;
         BlockPos origin = room.origin().offset(x * 16, 0, z * 16);
         StructureTemplate template = l.getStructureManager().get(new ResourceLocation("xiuxian:" + kind.id + "/chunks/" + x + "_" + z)).orElseThrow();
         template.placeInWorld(l, origin, origin, new StructurePlaceSettings().setKnownShape(true), RandomSource.create(1L), 2);
         DungeonBoss b = DungeonBosses.spawn(l, room);
         h.assertTrue(b != null && b.roomId() == room.id && DungeonBosses.spawn(l, room) == null, "Boss fits the actual room chunk and cannot duplicate");
         b.hurt(b.damageSources().genericKill(), 10000.0F);
         h.assertTrue(room.bossDefeated && DungeonBosses.spawn(l, room) == null, "Confirmed death permanently finishes only this expedition");
         XuanYueData copy = XuanYueData.load(data.save(new CompoundTag()));
         h.assertTrue(
            copy.rooms.get(room.id).bossDefeated && copy.rooms.get(room.id).boss.equals(b.getUUID()), "Victory and identity persist through saved data"
         );
      }

      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void earthSlamHasFullWarningBeforeDamage(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      DungeonBoss b = boss(h, DungeonKind.XUANYUE);
      Cow target = dummy(h, b.position().add(3.0, 0.0, 0.0));
      l.addFreshEntity(target);
      b.setTarget(target);
      h.assertTrue(b.beginCast(), "Hammer cast starts");

      for (int i = 0; i < 31; i++) {
         b.advanceCast();
      }

      h.assertTrue(target.getHealth() == 200.0F, "No damage during 31 warning ticks");
      b.advanceCast();
      h.assertTrue(target.getHealth() == 176.0F, "32nd tick lands the actual 24-damage slam");
      target.discard();
      b.discard();
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void waterRecoveryCanBeInterrupted(GameTestHelper h) {
      DungeonBoss b = boss(h, DungeonKind.CANG_LAN);
      b.setHealth(800.0F);
      pattern(b, 2);
      b.setTarget(dummy(h, b.position().add(8.0, 0.0, 0.0)));
      h.assertTrue(b.beginCast() && b.attack() == 3, "Water recovery cast begins");
      b.hurt(b.damageSources().generic(), 70.0F);
      h.assertTrue(b.attack() == 0 && b.getAbsorptionAmount() == 0.0F, "Heavy damage cancels recovery before shield or heal");
      DungeonBoss c = boss(h, DungeonKind.CANG_LAN);
      c.setHealth(800.0F);
      pattern(c, 2);
      c.setTarget(dummy(h, c.position().add(8.0, 0.0, 0.0)));
      c.beginCast();

      for (int i = 0; i < 40; i++) {
         c.advanceCast();
      }

      h.assertTrue(
         c.getHealth() == 840.0F && c.getAbsorptionAmount() == 30.0F, "An uninterrupted cast restores only the configured forty health and thirty shield"
      );
      b.discard();
      c.discard();
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void projectileEffectsExpiryAndNoBuildingDamage(GameTestHelper h) {
      for (DungeonKind kind : DungeonKind.values()) {
         DungeonBoss b = boss(h, kind);
         DungeonBossProjectile shot = DungeonBosses.PROJECTILE.get().create(h.getLevel());
         shot.setOwner(b);
         shot.configure(kind, 22.0F, kind == DungeonKind.CHI_XIAO ? 2 : 3);
         Cow target = dummy(h, b.position().add(3.0, 0.0, 0.0));
         h.assertTrue(shot.damage(target) && target.getHealth() == 178.0F, "Projectile applies exact real damage");
         if (kind == DungeonKind.CHI_XIAO) {
            h.assertTrue(target.hasEffect(MobEffects.POISON), "Toxic pill applies poison");
         }

         if (kind == DungeonKind.WAN_JIAN) {
            h.assertTrue(target.getTicksFrozen() == 80, "Frost swords increase freeze progress without instant full freezing");
         }

         BlockPos p = h.absolutePos(new BlockPos(1, 4, 1));
         h.getLevel().setBlock(p, Blocks.OAK_PLANKS.defaultBlockState(), 2);
         shot.onHit(new BlockHitResult(p.getCenter(), Direction.UP, p, false));
         h.assertTrue(
            h.getLevel().getBlockState(p).is(Blocks.OAK_PLANKS) && !h.getLevel().getBlockState(p.above()).is(Blocks.FIRE),
            "Impact cannot destroy or ignite the room"
         );
         DungeonBossProjectile expired = DungeonBosses.PROJECTILE.get().create(h.getLevel());
         expired.setOwner(b);
         expired.setPos(b.position().add(0.0, 10.0, 0.0));
         expired.tickCount = 80;
         expired.tick();
         h.assertTrue(expired.isRemoved(), "Projectile lifetime is bounded");
         b.discard();
      }

      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void resetDoesNotCreateASecondBoss(GameTestHelper h) {
      ServerLevel l = realm(h, DungeonKind.CHI_XIAO);
      XuanYueData data = XuanYueData.get(l);
      XuanYueData.Room room = data.allocate("reset:" + UUID.randomUUID(), DungeonKind.CHI_XIAO);
      DungeonBoss b = DungeonBosses.TYPES.get(room.kind).get().create(l);
      b.initialize(room, data.layout(l));
      room.boss = b.getUUID();
      room.ready = true;
      room.seals = 7;
      b.setHealth(200.0F);
      b.setAbsorptionAmount(20.0F);
      room.resetBoss = true;
      b.resetEncounter();
      h.assertTrue(
         b.getHealth() == 980.0F && b.getAbsorptionAmount() == 0.0F && !room.resetBoss && !room.bossDefeated,
         "Abandoned encounter resets without granting victory"
      );
      h.assertTrue(DungeonBosses.spawn(l, room) == null, "Missing/unloaded recorded boss is never duplicated");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void memberAndArenaPermissions(GameTestHelper h) {
      ServerLevel l = realm(h, DungeonKind.WAN_JIAN);
      l.getServer().setDifficulty(Difficulty.NORMAL, true);
      XuanYueData data = XuanYueData.get(l);
      XuanYueData.Room room = data.allocate("permission:" + UUID.randomUUID(), DungeonKind.WAN_JIAN);
      DungeonBoss b = DungeonBosses.TYPES.get(room.kind).get().create(l);
      b.initialize(room, data.layout(l));
      b.setPos(b.home().getCenter());
      FakePlayer member = FakePlayerFactory.get(l, new GameProfile(UUID.randomUUID(), "BossMember"));
      member.setPos(b.position().add(1.0, 0.0, 0.0));
      room.members.add(member.getUUID());
      FakePlayer stranger = FakePlayerFactory.get(l, new GameProfile(UUID.randomUUID(), "BossStranger"));
      stranger.setPos(member.position());
      h.assertTrue(b.participant(member) && !b.participant(stranger), "Only living members inside this room are participants");
      float hp = b.getHealth();
      h.assertTrue(!b.hurt(b.damageSources().playerAttack(stranger), 30.0F) && b.getHealth() == hp, "Outsiders cannot chip away at a bound boss");
      member.setPos(b.position().add(100.0, 0.0, 0.0));
      h.assertTrue(!b.participant(member), "Outside shots cannot exploit the boss-room boundary");
      h.succeed();
   }
}
