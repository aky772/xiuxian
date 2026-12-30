package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.BlockEvent.BreakEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_xuanyue")
@PrefixGameTestTemplate(false)
public final class XuanYueGameTests {
   static ServerLevel realm(GameTestHelper h) {
      ServerLevel l = h.getLevel().getServer().getLevel(XuanYueContent.DIMENSION);
      h.assertTrue(l != null, "Dedicated realm is loaded");
      return l;
   }

   static ServerPlayer player(ServerLevel l) {
      return FakePlayerFactory.get(l, new GameProfile(UUID.randomUUID(), "XuanyueTester"));
   }

   static void floor(ServerLevel l, BlockPos center) {
      for (int x = -4; x <= 4; x++) {
         for (int z = -4; z <= 4; z++) {
            l.setBlock(center.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
         }
      }
   }

   @GameTest(
      template = "empty"
   )
   public static void partyAllocationPersistenceAndNoFalseKills(GameTestHelper h) {
      ServerLevel l = realm(h);
      XuanYueData data = XuanYueData.get(l);
      ServerPlayer a = player(l);
      ServerPlayer b = player(l);
      XuanYueData.Room room = data.allocate(XuanYueDungeon.party(a));
      h.assertTrue(data.allocate(XuanYueDungeon.party(a)) == room, "Repeat entry resumes same solo instance");
      h.assertTrue(data.allocate(XuanYueDungeon.party(b)).id != room.id, "Different players have independent instances");
      PlayerTeam team = l.getScoreboard().addPlayerTeam("xy_" + room.id);
      l.getScoreboard().addPlayerToTeam(a.getScoreboardName(), team);
      l.getScoreboard().addPlayerToTeam(b.getScoreboardName(), team);
      h.assertTrue(data.allocate(XuanYueDungeon.party(a)) == data.allocate(XuanYueDungeon.party(b)), "Scoreboard teammates share an expedition");
      room.cursor = 17;
      room.seals = 3;
      room.members.add(a.getUUID());
      XuanYueLayout.Group group = data.layout(l).groups.get(0);
      XuanYueData.GroupState state = room.group(group.id());
      state.spawned = group.count();
      state.alive.add(UUID.randomUUID());
      XuanYueData copy = XuanYueData.load(data.save(new CompoundTag()));
      XuanYueData.Room restored = copy.rooms.get(room.id);
      h.assertTrue(
         restored.cursor == 17 && restored.seals == 3 && restored.members.contains(a.getUUID()) && !restored.group(group.id()).cleared(group),
         "Build cursor, seals, membership and missing/unloaded enemy UUIDs persist"
      );
      h.succeed();
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 400
   )
   public static void fullIncrementalBuildTeleportAndReturn(GameTestHelper h) {
      ServerLevel source = h.getLevel();
      ServerLevel l = realm(h);
      ServerPlayer p = player(source);
      FoundationTestPill.complete(p);
      BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
      floor(source, origin);
      p.setPos((double)origin.getX() + 0.5, (double)origin.getY(), (double)origin.getZ() + 0.5);
      BlockPos gate = origin.offset(1, 0, 0);
      source.setBlock(gate, XuanYueContent.PORTAL.get().defaultBlockState(), 2);
      XuanYueDungeon.interact(p, gate, XuanYueContent.Role.PORTAL, 0);
      XuanYueData data = XuanYueData.get(l);
      XuanYueData.Room room = data.allocate(XuanYueDungeon.party(p));
      int total = XuanYueDungeon.chunkCount(data.layout(l));

      for (int i = 0; i < total; i++) {
         XuanYueDungeon.buildStep(l, room);
      }

      h.assertTrue(room.ready && room.cursor == 100, "One hundred chunk templates complete the dungeon");
      h.assertTrue(XuanYueDungeon.enterReady(p, room) && p.serverLevel() == l, "Real server player transfer reaches the separate realm");
      h.assertTrue(
         l.getBlockState(room.origin().offset(72, 5, 138)).is(XuanYueContent.EXIT.get())
            && l.getBlockState(room.origin().offset(data.layout(l).mainGate.get(0))).is(XuanYueContent.GATE.get()),
         "Exit exists and inner route starts locked"
      );

      for (BlockPos q : new BlockPos[]{new BlockPos(122, 5, 69), new BlockPos(23, 9, 73), new BlockPos(20, 1, 40)}) {
         h.assertTrue(l.getBlockState(room.origin().offset(q)).is(XuanYueContent.RUNE.get()), "All three seals are physically present");
      }

      h.assertTrue(
         l.getEntitiesOfClass(SwordImmortalBoss.class, new AABB(room.origin(), room.origin().offset(145, 30, 145))).isEmpty(),
         "No placeholder boss was spawned"
      );
      XuanYueDungeon.leave(p);
      h.assertTrue(
         p.serverLevel() == source && p.blockPosition().equals(origin) && room.ready,
         "Exit returns to the player's own safe origin without resetting the dungeon"
      );
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void guardedSealsConfirmedDeathsAndNoRespawn(GameTestHelper h) {
      ServerLevel l = realm(h);
      l.getServer().setDifficulty(Difficulty.NORMAL, true);
      ServerPlayer p = player(l);
      XuanYueData data = XuanYueData.get(l);
      XuanYueData.Room room = data.allocate("test:" + UUID.randomUUID());
      room.ready = true;
      h.assertTrue(!XuanYueDungeon.activate(p, room, 0), "Cannot activate a seal before its guards die");
      HashMap<UUID, XuanYueMob> spawned = new HashMap<>();
      Consumer<EntityJoinLevelEvent> capture = event -> {
         if (event.getLevel() == l && event.getEntity() instanceof XuanYueMob mobx) {
            spawned.put(mobx.getUUID(), mobx);
         }
      };
      MinecraftForge.EVENT_BUS.addListener(capture);

      try {
         for (XuanYueLayout.Group group : data.layout(l).groups) {
            if (group.branch() >= 0) {
               floor(l, room.origin().offset(group.pos()));
               h.assertTrue(XuanYueDungeon.spawnGroup(l, room, group) == group.count(), "Entire guarded encounter spawns");

               for (UUID id : List.copyOf(room.group(group.id()).alive)) {
                  XuanYueMob mob = spawned.get(id);
                  h.assertTrue(mob != null, "Spawn event carries each recorded enemy UUID even before its remote chunk becomes entity-visible");
                  mob.hurt(mob.damageSources().genericKill(), 10000.0F);
               }

               h.assertTrue(
                  room.group(group.id()).cleared(group) && XuanYueDungeon.spawnGroup(l, room, group) == 0, "Confirmed deaths clear the group permanently"
               );
            }
         }
      } finally {
         MinecraftForge.EVENT_BUS.unregister(capture);
      }

      for (int var15 = 0; var15 < 3; var15++) {
         h.assertTrue(XuanYueDungeon.activate(p, room, var15), "Cleared branch releases its own seal");
      }

      XuanYueData.Room restored = XuanYueData.load(data.save(new CompoundTag())).rooms.get(room.id);
      h.assertTrue(restored.seals == 7, "All three branch completions persist");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void eliteProfileAndWoundsPersist(GameTestHelper h) {
      ServerLevel l = realm(h);
      XuanYueMob mob = XuanYueContent.MOBS.get(QinglanMob.Kind.SWORD).get().create(l);
      h.assertTrue(mob.getMaxHealth() == 480.0F && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == 18.0, "Elite has real upgraded attributes");
      mob.initialize(123, "elite", new BlockPos(4, 69, 4));
      mob.setHealth(410.0F);
      CompoundTag tag = new CompoundTag();
      mob.saveWithoutId(tag);
      XuanYueMob restored = XuanYueContent.MOBS.get(QinglanMob.Kind.SWORD).get().create(l);
      restored.load(tag);
      h.assertTrue(
         restored.getHealth() == 410.0F && restored.getMaxHealth() == 480.0F && restored.bound(), "Elite wounds above ordinary guardian max survive reloading"
      );
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void malformedOrRemoteEntryCannotStart(GameTestHelper h) {
      ServerPlayer p = player(h.getLevel());
      h.assertTrue(!XuanYueDungeon.request(p), "Forged network request without a local gateway is rejected");
      BlockPos pos = h.absolutePos(new BlockPos(1, 2, 1));
      h.getLevel().setBlock(pos, XuanYueContent.PORTAL.get().defaultBlockState(), 2);
      p.setPos((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5);
      XuanYueDungeon.interact(p, pos, XuanYueContent.Role.PORTAL, 0);
      h.assertTrue(!XuanYueDungeon.request(p), "Mortal cannot enter");
      FoundationTestPill.complete(p);
      p.setPos(p.position().add(30.0, 0.0, 0.0));
      h.assertTrue(!XuanYueDungeon.request(p), "Walking away invalidates entry confirmation");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void gatewayIsIndependentAndProtectionApplies(GameTestHelper h) {
      ServerLevel l;
      boolean var10001;
      label21: {
         l = realm(h);
         Registry<Structure> registry = h.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
         h.assertTrue(
            registry.get(new ResourceLocation("xiuxian:xuanyue_gateway")) instanceof XuanYueWorldgen.Gateway
               && registry.get(new ResourceLocation("xiuxian:qinglan_retreat")) instanceof QinglanWorldgen.Retreat,
            "Gateway and outdoor retreat are independent structures"
         );
         StructureSet set = h.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(new ResourceLocation("xiuxian:xuanyue_gateway"));
         if (set.placement() instanceof ConcentricRingsStructurePlacement ring && ring.count() == 1) {
            var10001 = true;
            break label21;
         }

         var10001 = false;
      }

      h.assertTrue(var10001, "One gateway is selected per normal world");
      ServerPlayer p = player(l);
      BreakEvent event = new BreakEvent(l, BlockPos.ZERO, Blocks.STONE.defaultBlockState(), p);
      XuanYueDungeon.breakBlock(event);
      h.assertTrue(event.isCanceled(), "Ordinary players cannot mine through sealed dungeon walls");
      BreakEvent ore = new BreakEvent(l, BlockPos.ZERO, CultivationResources.ORE.get().defaultBlockState(), p);
      XuanYueDungeon.breakBlock(ore);
      h.assertTrue(!ore.isCanceled(), "Finite scattered spirit ore remains mineable");
      validatePalettes(h);
      h.succeed();
   }

   private static void validatePalettes(GameTestHelper h) {
      Registry<Block> blocks = h.getLevel().registryAccess().registryOrThrow(Registries.BLOCK);

      for (String name : List.of("dungeon", "entrance")) {
         try (InputStream input = h.getLevel().getServer().getResourceManager().open(new ResourceLocation("xiuxian:structures/xuanyue/" + name + ".nbt"))) {
            CompoundTag raw = NbtIo.readCompressed(input);

            for (Tag value : raw.getList("palette", 10)) {
               CompoundTag row = (CompoundTag)value;
               ResourceLocation id = new ResourceLocation(row.getString("Name"));
               h.assertTrue(blocks.containsKey(id), "Template block exists: " + id);
               Block block = blocks.get(id);
               CompoundTag props = row.getCompound("Properties");

               for (String key : props.getAllKeys()) {
                  Property<? extends Comparable<?>> property = (Property<? extends Comparable<?>>)block.getStateDefinition().getProperty(key);
                  h.assertTrue(property != null && property.getValue(props.getString(key)).isPresent(), "Template block state is legal: " + id + "/" + key);
               }
            }
         } catch (IOException var17) {
            throw new IllegalStateException("Cannot verify Xuanyue template palette", var17);
         }
      }
   }
}
