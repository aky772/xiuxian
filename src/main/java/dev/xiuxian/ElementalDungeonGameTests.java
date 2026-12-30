package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_elemental")
@PrefixGameTestTemplate(false)
public final class ElementalDungeonGameTests {
   static ServerPlayer player(ServerLevel l) {
      return FakePlayerFactory.get(l, new GameProfile(UUID.randomUUID(), "ElementalTester"));
   }

   static ServerLevel realm(GameTestHelper h, DungeonKind kind) {
      ServerLevel l = h.getLevel().getServer().getLevel(kind.dimension());
      h.assertTrue(l != null, "Dimension exists: " + kind.id);
      return l;
   }

   static void buildAndTransfer(GameTestHelper h, DungeonKind kind) {
      ServerLevel source = h.getLevel();
      ServerLevel l = realm(h, kind);
      ServerPlayer p = player(source);
      FoundationTestPill.complete(p);
      BlockPos back = h.absolutePos(new BlockPos(2, 2, 2));
      source.setBlock(back.below(), Blocks.STONE.defaultBlockState(), 2);
      p.setPos((double)back.getX() + 0.5, (double)back.getY(), (double)back.getZ() + 0.5);
      BlockPos portal = back.offset(1, 0, 0);
      source.setBlock(portal, kind.portal().defaultBlockState(), 2);
      XuanYueDungeon.interact(p, portal, XuanYueContent.Role.PORTAL, 0, kind);
      XuanYueData data = XuanYueData.get(l);
      XuanYueData.Room room = data.allocate(XuanYueDungeon.party(p), kind);
      XuanYueLayout layout = data.layout(l);
      int total = XuanYueDungeon.chunkCount(layout);

      for (int i = 0; i < total; i++) {
         XuanYueDungeon.buildStep(l, room);
      }

      h.assertTrue(room.ready && room.cursor == total, "Full themed chunk construction completes");
      h.assertTrue(
         XuanYueDungeon.enterReady(p, room) && p.serverLevel() == l && p.blockPosition().equals(room.origin().offset(layout.entry)),
         "Correct theme portal transfers into its own dimension and entry"
      );

      for (XuanYueLayout.Group g : layout.groups) {
         h.assertTrue(
            l.getBlockState(room.origin().offset(g.pos())).getCollisionShape(l, room.origin().offset(g.pos())).isEmpty(),
            "Encounter center has clearance: " + g.id()
         );
      }

      h.assertTrue(l.getBlockState(room.origin().offset(layout.mainGate.get(0))).is(XuanYueContent.GATE.get()), "Main door remains locked initially");
      XuanYueDungeon.leave(p);
      h.assertTrue(p.serverLevel() == source && p.blockPosition().equals(back), "Personal return point preserved across dimensions");
      h.succeed();
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 600
   )
   public static void canglanActualBuildAndTransfer(GameTestHelper h) {
      buildAndTransfer(h, DungeonKind.CANG_LAN);
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 600
   )
   public static void chixiaoActualBuildAndTransfer(GameTestHelper h) {
      buildAndTransfer(h, DungeonKind.CHI_XIAO);
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 600
   )
   public static void wanjianActualBuildAndTransfer(GameTestHelper h) {
      buildAndTransfer(h, DungeonKind.WAN_JIAN);
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 400
   )
   public static void legacyXuanyueStillBuildsAndReturns(GameTestHelper h) {
      XuanYueGameTests.fullIncrementalBuildTeleportAndReturn(h);
   }

   @GameTest(
      template = "empty"
   )
   public static void legacySaveAndPerDungeonPartyIsolation(GameTestHelper h) {
      XuanYueData data = new XuanYueData();
      XuanYueData.Room old = data.allocate("team:friends");
      old.ready = true;
      old.seals = 5;
      CompoundTag saved = data.save(new CompoundTag());
      ((CompoundTag)saved.getList("Rooms", 10).get(0)).remove("Kind");
      XuanYueData loaded = XuanYueData.load(saved);
      h.assertTrue(
         loaded.allocate("team:friends").id == old.id && loaded.allocate("team:friends").seals == 5,
         "Old saves without a dungeon kind retain Xuanyue identity and progress"
      );
      HashSet<Integer> ids = new HashSet<>();
      ids.add(old.id);

      for (DungeonKind kind : DungeonExtensions.KINDS) {
         XuanYueData.Room r = loaded.allocate("team:friends", kind);
         h.assertTrue(r.kind == kind && loaded.allocate("team:friends", kind) == r, "Same team resumes the same theme");
         ids.add(r.id);
      }

      h.assertTrue(ids.size() == 4, "Four dungeons never share a team's encounter state");
      XuanYueData restored = XuanYueData.load(loaded.save(new CompoundTag()));
      h.assertTrue(restored.allocate("team:friends", DungeonKind.WAN_JIAN).kind == DungeonKind.WAN_JIAN, "New kind survives NBT");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void waterDrainingBridgeAndPrerequisites(GameTestHelper h) {
      ServerLevel l = realm(h, DungeonKind.CANG_LAN);
      XuanYueData data = XuanYueData.get(l);
      XuanYueData.Room room = data.allocate("mechanic:" + UUID.randomUUID(), DungeonKind.CANG_LAN);
      room.ready = true;
      XuanYueLayout layout = data.layout(l);
      ServerPlayer p = player(l);
      h.assertTrue(!XuanYueDungeon.activate(p, room, 2), "Mirror controller cannot skip the first two sluices");
      BlockPos water = room.origin().offset(layout.actions.get(0).remove().get(100));
      l.setBlock(water, Blocks.WATER.defaultBlockState(), 2);

      for (XuanYueLayout.Group g : layout.groups) {
         if (g.branch() == 0) {
            room.group(g.id()).spawned = g.count();
         }
      }

      h.assertTrue(XuanYueDungeon.activate(p, room, 0) && l.getBlockState(water).isAir(), "Actual first sluice drains its water cells");

      for (XuanYueLayout.Group gx : layout.groups) {
         if (gx.branch() == 1) {
            room.group(gx.id()).spawned = gx.count();
         }
      }

      BlockPos bridge = room.origin().offset(layout.actions.get(1).bridge().get(0));
      h.assertTrue(
         XuanYueDungeon.activate(p, room, 1) && l.getBlockState(bridge).is(Blocks.POLISHED_DIORITE), "Second sluice physically raises the specified bridge"
      );
      h.assertTrue(room.seals == 3, "Objective bits remain separate");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void elementalHitsAndHazardTelegraphs(GameTestHelper h) {
      for (DungeonKind dungeon : DungeonExtensions.KINDS) {
         ElementalDungeonMob owner = DungeonExtensions.MOBS.get(dungeon).get(QinglanMob.Kind.TALISMAN).get().create(h.getLevel());
         ElementalDungeonProjectile shot = DungeonExtensions.PROJECTILE.get().create(h.getLevel());
         shot.setOwner(owner);
         shot.configure(dungeon, false);
         Cow target = EntityType.COW.create(h.getLevel());
         target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
         target.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
         target.setHealth(200.0F);
         target.setPos(5.0, 80.0, 5.0);
         h.assertTrue(shot.damage(target) && target.getHealth() == 182.0F, "Elemental projectile retains real 18-point damage");
         if (dungeon == DungeonKind.CANG_LAN) {
            h.assertTrue(target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && owner.canBreatheUnderwater(), "Water enemies slow and breathe underwater");
         }

         if (dungeon == DungeonKind.CHI_XIAO) {
            h.assertTrue(target.hasEffect(MobEffects.POISON), "Alchemists apply poison");
         }
      }

      XuanYueLayout.Hazard hazard = new XuanYueLayout.Hazard(new BoundingBox(0, 0, 0, 5, 5, 5), "fire", 0, 100, 40, 6.0F);
      h.assertTrue(
         !hazard.warning(19L) && hazard.warning(20L) && hazard.warning(39L) && !hazard.warning(40L) && hazard.striking(40L) && hazard.striking(140L),
         "Hazards give twenty ticks of warning before each strike"
      );
      Zombie immune = EntityType.ZOMBIE.create(h.getLevel());
      immune.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100));
      float hp = immune.getHealth();
      DungeonMechanics.hit(immune, hazard);
      h.assertTrue(immune.getHealth() == hp, "Fire resistance counters vent damage");
      h.succeed();
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 400
   )
   public static void independentGatewaysAndLegalTemplatePalettes(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      Registry<Block> blocks = l.registryAccess().registryOrThrow(Registries.BLOCK);
      Registry<Structure> structures = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
      Registry<StructureSet> sets = l.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);

      for (DungeonKind kind : DungeonExtensions.KINDS) {
         ResourceLocation id;
         boolean var10001;
         label54: {
            id = new ResourceLocation("xiuxian:" + kind.id + "_gateway");
            if (structures.get(id) instanceof ElementalGateway.Gateway gateway && gateway.dungeon == kind) {
               var10001 = true;
               break label54;
            }

            var10001 = false;
         }

         label59: {
            h.assertTrue(var10001, "Gateway points to the correct theme");
            if (sets.get(id).placement() instanceof ConcentricRingsStructurePlacement ring && ring.count() == 1) {
               var10001 = true;
               break label59;
            }

            var10001 = false;
         }

         h.assertTrue(var10001, "Each gateway has its own single-world slot");

         for (String name : List.of("dungeon", "entrance")) {
            try (InputStream input = l.getServer().getResourceManager().open(new ResourceLocation("xiuxian:structures/" + kind.id + "/" + name + ".nbt"))) {
               CompoundTag raw = NbtIo.readCompressed(input);

               for (Tag value : raw.getList("palette", 10)) {
                  CompoundTag row = (CompoundTag)value;
                  ResourceLocation key = new ResourceLocation(row.getString("Name"));
                  h.assertTrue(blocks.containsKey(key), "Template block registered: " + key);
                  Block block = blocks.get(key);
                  CompoundTag props = row.getCompound("Properties");

                  for (String field : props.getAllKeys()) {
                     Property<? extends Comparable<?>> property = (Property<? extends Comparable<?>>)block.getStateDefinition().getProperty(field);
                     h.assertTrue(property != null && property.getValue(props.getString(field)).isPresent(), "Template state legal: " + key + "/" + field);
                  }
               }
            } catch (IOException var23) {
               throw new IllegalStateException(var23);
            }
         }
      }

      h.succeed();
   }
}
