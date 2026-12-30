package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_trial_entry")
@PrefixGameTestTemplate(false)
public class TrialEntryGameTests {
   private static TrialEntryGameTests.Fixture fixture(GameTestHelper h, boolean member, boolean foundation) {
      ServerLevel level = h.getLevel();
      FakePlayer p = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "TrialEntry"));
      BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
      level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
      p.setPos(at.getCenter());
      CompoundTag tag = new CompoundTag();
      tag.putInt("xiuxian_level", 9);
      tag.putBoolean("xiuxian_initiated", true);
      tag.putInt("xiuxian_schema", 2);
      tag.putInt("xiuxian_progress_base", Cultivation.progressBase());
      tag.putInt("xiuxian_progress", Cultivation.progressBase() * 9);
      p.getPersistentData().put("PlayerPersisted", tag);
      CultivationFoundation.ensure(p);
      SectContext context = new SectContext(UUID.randomUUID(), level.dimension().location().toString(), p.chunkPosition().x, p.chunkPosition().z, 42L);
      SectData.Sect sect = new SectData.Sect(context, "试剑宗", "lone_sword");
      sect.initialized = true;
      SectData.get(level).sects.put(context.id(), sect);
      SectData.get(level).anchor(sect, at);
      if (member) {
         SectMembership.join(p, sect);
      }

      CultivationFoundation.learn(p, "lone_sword");
      CompoundTag data = CultivationFoundation.data(p);
      data.putBoolean("FoundationEstablished", foundation);
      CultivationFoundation.save(p, data);
      SectCultivator deacon = SectContent.CULTIVATOR.get().create(level);
      deacon.initialize(context, 1);
      deacon.setNoAi(true);
      deacon.setNoGravity(true);
      deacon.setPos(p.position().add(2.0, 0.0, 0.0));
      level.addFreshEntity(deacon);
      return new TrialEntryGameTests.Fixture(p, sect, deacon);
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 200
   )
   public static void deaconTransfersWithoutGateAndArenaStoneControls(GameTestHelper h) {
      TrialEntryGameTests.Fixture f = fixture(h, true, true);
      ServerPlayer p = f.player;
      h.assertTrue(!SwordTrials.enterFromDeacon(p), "A qualified player cannot remotely enter without talking to a deacon");
      SwordTrials.openFromDeacon(p, f.deacon);
      h.assertTrue(
         SwordTrials.enterFromDeacon(p) && p.level().dimension().equals(SwordTrials.DIMENSION), "Deacon reception enters directly without a physical gate"
      );
      SwordTrials.Session session = SwordTrials.SESSIONS.get(p.getUUID());
      BlockPos stone = session.center.offset(0, 0, -11);
      BlockState state = p.level().getBlockState(stone);
      state.use(p.level(), p, InteractionHand.MAIN_HAND, new BlockHitResult(stone.getCenter(), Direction.UP, stone, false));
      h.assertTrue(SwordTrials.running(p), "Arena stone opens controls instead of instantly ending the run");
      h.assertTrue(SwordTrials.next(p), "Next layer remains available from the trial interface");
      SwordTrials.finish(p, false);
      h.assertTrue(p.serverLevel() == h.getLevel() && !SwordTrials.running(p), "Exit still returns safely to the original world");
      f.deacon.discard();
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void entryRechecksDistanceAndHostility(GameTestHelper h) {
      TrialEntryGameTests.Fixture far = fixture(h, true, true);
      SwordTrials.openFromDeacon(far.player, far.deacon);
      far.player.setPos(far.deacon.position().add(12.0, 0.0, 0.0));
      h.assertTrue(!SwordTrials.enterFromDeacon(far.player), "Walking away invalidates entry");
      far.deacon.discard();
      TrialEntryGameTests.Fixture enemy = fixture(h, true, true);
      SwordTrials.openFromDeacon(enemy.player, enemy.deacon);
      enemy.sect.account(enemy.player.getUUID()).enemy = true;
      h.assertTrue(!SwordTrials.enterFromDeacon(enemy.player), "Hostility gained after opening the page is checked again");
      enemy.deacon.discard();
      TrialEntryGameTests.Fixture dead = fixture(h, true, true);
      SwordTrials.openFromDeacon(dead.player, dead.deacon);
      dead.deacon.discard();
      h.assertTrue(!SwordTrials.enterFromDeacon(dead.player), "A missing deacon cannot authorize a stale page");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void outsiderQiPlayerAndMasterCannotAuthorize(GameTestHelper h) {
      TrialEntryGameTests.Fixture outsider = fixture(h, false, true);
      SwordTrials.openFromDeacon(outsider.player, outsider.deacon);
      h.assertTrue(!SwordTrials.enterFromDeacon(outsider.player), "Outsiders cannot enter another sect's trial");
      outsider.deacon.discard();
      TrialEntryGameTests.Fixture qi = fixture(h, true, false);
      SwordTrials.openFromDeacon(qi.player, qi.deacon);
      h.assertTrue(!SwordTrials.enterFromDeacon(qi.player), "Qi realm remains below the trial threshold");
      qi.deacon.discard();
      TrialEntryGameTests.Fixture master = fixture(h, true, true);
      master.deacon.initialize(master.sect.context, 0);
      SwordTrials.openFromDeacon(master.player, master.deacon);
      h.assertTrue(!SwordTrials.enterFromDeacon(master.player), "A master is not the reception deacon");
      master.deacon.discard();
      h.succeed();
   }

   private static record Fixture(ServerPlayer player, SectData.Sect sect, SectCultivator deacon) {
   }
}
