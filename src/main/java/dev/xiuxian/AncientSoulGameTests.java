package dev.xiuxian;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_souls")
@PrefixGameTestTemplate(false)
public final class AncientSoulGameTests {
   private static BlockPos pos(GameTestHelper h) {
      return h.absolutePos(new BlockPos(16, 12, 16));
   }

   private static AncientSoul boss(GameTestHelper h, int style, int tier) {
      AncientSoul b = RuinBosses.SOUL.get().create(h.getLevel());
      b.initialize(pos(h), style, tier);
      b.setPos(pos(h).getCenter());
      return b;
   }

   private static Zombie dummy(GameTestHelper h) {
      Zombie e = EntityType.ZOMBIE.create(h.getLevel());
      e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
      e.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
      e.setHealth(100.0F);
      e.setPos(pos(h).getCenter().add(4.0, 0.0, 0.0));
      return e;
   }

   @GameTest(
      template = "arena"
   )
   public static void tierStatsAndDamagePersistence(GameTestHelper h) {
      AncientSoul seven = boss(h, 0, 7);
      AncientSoul eight = boss(h, 1, 8);
      h.assertTrue(seven.getMaxHealth() == 900.0F && eight.getMaxHealth() == 1000.0F, "Boss endurance uses explicit VII/VIII templates");
      h.assertTrue(
         seven.getAttributeValue(Attributes.ATTACK_DAMAGE) == 18.0 && eight.getAttributeValue(Attributes.ATTACK_DAMAGE) == 20.0,
         "Real melee attributes match the tier"
      );
      eight.setHealth(321.0F);
      CompoundTag t = new CompoundTag();
      eight.saveWithoutId(t);
      AncientSoul loaded = RuinBosses.SOUL.get().create(h.getLevel());
      loaded.load(t);
      h.assertTrue(
         loaded.getHealth() == 321.0F && loaded.tier() == 8 && loaded.style() == 1 && loaded.home().equals(pos(h)),
         "Reload preserves damaged health, variant, realm and home"
      );
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void encounterLedgerSurvivesUnloadAndDeath(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      BlockPos p = pos(h);
      l.setBlockAndUpdate(p, RuinBosses.ALTAR.get().defaultBlockState());
      RuinBosses.AltarEntity altar = (RuinBosses.AltarEntity)l.getBlockEntity(p);
      h.assertTrue(RuinBosses.spawn(altar) == null, "Player-placed stone is inert");
      altar.natural = true;
      altar.style = 1;
      AncientSoul b = RuinBosses.spawn(altar);
      h.assertTrue(b != null && RuinBosses.spawn(altar) == null, "A natural encounter spawns exactly once");
      CompoundTag saved = new CompoundTag();
      b.saveWithoutId(saved);
      b.discard();
      h.assertTrue(RuinBosses.spawn(altar) == null, "An unloaded/missing entity is not treated as dead and respawned");
      AncientSoul restored = RuinBosses.SOUL.get().create(l);
      restored.load(saved);
      l.addFreshEntity(restored);
      restored.hurt(restored.damageSources().genericKill(), 100000.0F);
      h.assertTrue(RuinBosses.ledger(l).entries.get(RuinBosses.key(l, p)).defeated, "Confirmed death closes encounter");
      RuinBosses.Ledger copy = RuinBosses.Ledger.load(RuinBosses.ledger(l).save(new CompoundTag()));
      h.assertTrue(copy.entries.get(RuinBosses.key(l, p)).defeated, "World ledger round-trips through NBT");
      l.removeBlock(p, false);
      l.setBlockAndUpdate(p, RuinBosses.ALTAR.get().defaultBlockState());
      RuinBosses.AltarEntity replacement = (RuinBosses.AltarEntity)l.getBlockEntity(p);
      replacement.natural = true;
      h.assertTrue(RuinBosses.spawn(replacement) == null, "Replacing the stone cannot reset the defeat record");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void realSpellAndSwordDamage(GameTestHelper h) {
      AncientSoul owner = boss(h, 0, 7);
      SoulProjectile fire = new SoulProjectile(RuinBosses.PROJECTILE.get(), h.getLevel());
      fire.setOwner(owner);
      Zombie first = dummy(h);
      fire.configure(0, 7, first);
      h.assertTrue(fire.damage(first) && first.getHealth() == 78.0F && first.isOnFire(), "Fire spell deals 22 and ignites entity");
      SoulProjectile ice = new SoulProjectile(RuinBosses.PROJECTILE.get(), h.getLevel());
      ice.setOwner(owner);
      Zombie second = dummy(h);
      ice.configure(1, 8, second);
      h.assertTrue(
         ice.damage(second) && second.getHealth() == 78.0F && second.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && second.getTicksFrozen() > 0,
         "Tier VIII cold spell deals 22 and applies control"
      );
      SoulProjectile sword = new SoulProjectile(RuinBosses.PROJECTILE.get(), h.getLevel());
      sword.setOwner(owner);
      Zombie third = dummy(h);
      sword.configure(2, 8, third);
      h.assertTrue(
         sword.getItem().getItem() instanceof SwordItem && sword.damage(third) && third.getHealth() == 72.0F, "Visible flying sword deals its actual 28 damage"
      );
      h.assertTrue(!fire.damage(owner), "Owner cannot be hit by own spell");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void telegraphLeashAndProjectileLifetime(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      l.getServer().setDifficulty(Difficulty.NORMAL, true);
      AncientSoul b = boss(h, 1, 7);
      l.addFreshEntity(b);
      FakePlayer p = FakePlayerFactory.get(l, new GameProfile(UUID.randomUUID(), "SoulTarget"));
      p.setPos(pos(h).getCenter().add(5.0, 0.0, 0.0));
      b.setTarget(p);
      h.assertTrue(b.beginCast() && b.casting(), "Cast exposes a charge animation before damage");

      for (int i = 0; i < 23; i++) {
         b.advanceCast();
      }

      h.assertTrue(
         l.getEntitiesOfClass(SoulProjectile.class, b.getBoundingBox().inflate(30.0), s -> s.getOwner() == b).isEmpty(),
         "No instantaneous projectile before the wind-up finishes"
      );
      b.advanceCast();
      List<SoulProjectile> shots = l.getEntitiesOfClass(SoulProjectile.class, b.getBoundingBox().inflate(30.0), s -> s.getOwner() == b);
      h.assertTrue(shots.size() == 1 && shots.get(0).kind() == 2 && !b.casting(), "Wind-up releases a genuine sword entity");
      SoulProjectile shot = shots.get(0);
      shot.setPos(pos(h).getCenter().add(0.0, 12.0, 0.0));
      shot.setDeltaMovement(Vec3.ZERO);
      shot.tickCount = 80;
      shot.tick();
      h.assertTrue(shot.isRemoved(), "Projectile expires within 80 ticks");
      p.setPos(pos(h).getCenter().add(40.0, 0.0, 0.0));
      h.assertTrue(!b.validTarget(p), "Boss does not pursue players past its home boundary");
      b.discard();
      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 200
   )
   public static void templeAndLargeOceanAnchors(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      BlockPos p = pos(h);

      for (int x = 0; x < 28; x++) {
         for (int z = 0; z < 28; z++) {
            l.setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
         }
      }

      boolean var10001;
      label97: {
         ChineseTemples.DesertPiece piece = new ChineseTemples.DesertPiece(RandomSource.create(2L), p.getX(), p.getZ());
         BlockPos root = h.absolutePos(BlockPos.ZERO);
         BoundingBox box = new BoundingBox(root.getX(), l.getMinBuildHeight(), root.getZ(), root.getX() + 95, l.getMaxBuildHeight() - 1, root.getZ() + 95);
         piece.postProcess(l, l.structureManager(), l.getChunkSource().getGenerator(), RandomSource.create(2L), box, new ChunkPos(p), BlockPos.ZERO);
         if (l.getBlockEntity(piece.local(10, 1, 17)) instanceof RuinBosses.AltarEntity altar && altar.natural && altar.style == 0) {
            var10001 = true;
            break label97;
         }

         var10001 = false;
      }

      h.assertTrue(var10001, "Desert start installs a natural flame encounter");
      int large = 0;

      try (InputStream input = AncientSoulGameTests.class.getResourceAsStream("/data/xiuxian/chinese_ruins_manifest.json")) {
         JsonObject manifest = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();

         for (Entry<String, JsonElement> entry : manifest.entrySet()) {
            JsonObject metadata = entry.getValue().getAsJsonObject();
            if (metadata.has("altar")) {
               JsonObject a = metadata.getAsJsonObject("altar");
               JsonArray at = a.getAsJsonArray("pos");
               CompoundTag template = l.getStructureManager().get(new ResourceLocation("minecraft", entry.getKey())).orElseThrow().save(new CompoundTag());
               boolean found = false;

               for (Tag value : template.getList("blocks", 10)) {
                  CompoundTag block = (CompoundTag)value;
                  ListTag xyz = block.getList("pos", 3);
                  if (xyz.getInt(0) == at.get(0).getAsInt() && xyz.getInt(1) == at.get(1).getAsInt() && xyz.getInt(2) == at.get(2).getAsInt()) {
                     found = true;
                     if (a.get("primary").getAsBoolean()) {
                        h.assertTrue(
                           block.getCompound("nbt").getBoolean("Natural") && block.getCompound("nbt").getInt("Style") == 2,
                           "Large ocean primary has a tide encounter"
                        );
                        large++;
                     } else {
                        h.assertTrue(
                           template.getList("palette", 10).getCompound(block.getInt("state")).getString("Name").equals("minecraft:air"),
                           "Secondary cold layers cannot overwrite the seal"
                        );
                     }
                  }
               }

               h.assertTrue(found, "Canonical encounter cell exists");
            }
         }
      } catch (IOException var22) {
         throw new UncheckedIOException(var22);
      }

      h.assertTrue(large == 8, "Only eight large primary templates get bosses, not every satellite ruin");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void impactsDoNotDamageBuildings(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      BlockPos p = pos(h);
      l.setBlockAndUpdate(p, Blocks.OAK_PLANKS.defaultBlockState());
      l.setBlockAndUpdate(p.east(), CultivationResources.ORE.get().defaultBlockState());
      AncientSoul b = boss(h, 0, 8);
      SoulProjectile shot = new SoulProjectile(RuinBosses.PROJECTILE.get(), l);
      shot.setOwner(b);
      shot.configure(0, 8, dummy(h));
      shot.setPos(p.getCenter());
      shot.onHit(new BlockHitResult(p.getCenter(), Direction.UP, p, false));
      h.assertTrue(
         l.getBlockState(p).is(Blocks.OAK_PLANKS)
            && l.getBlockState(p.east()).is(CultivationResources.ORE.get())
            && !l.getBlockState(p.above()).is(Blocks.FIRE),
         "Fire visual impact leaves buildings and ore intact"
      );
      BlockPos water = p.above(6);
      l.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
      l.setBlockAndUpdate(water.east(), Blocks.WATER.defaultBlockState());
      SoulProjectile tide = new SoulProjectile(RuinBosses.PROJECTILE.get(), l);
      tide.setOwner(b);
      tide.configure(1, 8, dummy(h));
      tide.setPos(water.getCenter());
      tide.setDeltaMovement(1.1, 0.0, 0.0);
      tide.tick();
      h.assertTrue(tide.getDeltaMovement().length() > 1.0, "Spirit attacks retain useful speed underwater");
      h.succeed();
   }
}
