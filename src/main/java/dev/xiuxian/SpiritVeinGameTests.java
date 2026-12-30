package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public class SpiritVeinGameTests {
   private static CompoundTag ordered(CompoundTag tag) {
      List<CompoundTag> cores = tag.getList("cores", 10).stream().map(t -> (CompoundTag)t).sorted(Comparator.comparingLong(t -> t.getLong("pos"))).toList();
      ListTag sortedCores = new ListTag();

      for (CompoundTag core : cores) {
         ListTag ores = new ListTag();
         core.getList("ores", 10).stream().map(t -> (CompoundTag)t).sorted(Comparator.comparingLong(t -> t.getLong("pos"))).forEach(ores::add);
         core.put("ores", ores);
         sortedCores.add(core);
      }

      tag.put("cores", sortedCores);
      return tag;
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 100
   )
   public static void auraAndPersistence(GameTestHelper h) {
      ServerLevel level = h.getLevel();
      SpiritVeins data = SpiritVeins.load(new CompoundTag());
      BlockPos pos = h.absolutePos(new BlockPos(5, 2, 5));
      level.setBlockAndUpdate(pos, VeinBlocks.CORE.get().defaultBlockState());
      SpiritVeins.Core core = new SpiritVeins.Core(pos, 2, pos.getY() + 70);
      data.add(core);
      FakePlayer p = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "VeinTester"));
      p.setPos((double)pos.getX() + 0.5, (double)(pos.getY() + 70), (double)pos.getZ() + 0.5);
      h.assertTrue(Math.abs(data.multiplier(p) - 1.5) < 1.0E-5, "Deep core must reach surface");
      p.setPos((double)pos.getX() + 16.5, (double)(pos.getY() + 70), (double)pos.getZ() + 0.5);
      h.assertTrue(Math.abs(data.multiplier(p) - 1.25) < 1.0E-5, "Half radius must give half bonus");
      FakePlayer q = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "VeinOther"));
      q.setPos((double)pos.getX() + 32.5, (double)(pos.getY() + 70), (double)pos.getZ() + 0.5);
      h.assertTrue(data.multiplier(q) == 1.0, "Second player outside aura");
      SpiritVeins restored = SpiritVeins.load(data.save(new CompoundTag()));
      h.assertTrue(restored.multiplier(p) == data.multiplier(p), "Saved core must preserve aura");
      data.remove(pos);
      h.assertTrue(data.multiplier(p) == 1.0, "Removed core must stop aura");
      h.succeed();
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 100
   )
   public static void miningAndRegrowth(GameTestHelper h) {
      ServerLevel level = h.getLevel();
      SpiritVeins data = SpiritVeins.get(level);
      BlockPos pos = h.absolutePos(new BlockPos(4, 2, 4));
      BlockPos ore = pos.east();
      level.setBlockAndUpdate(pos, VeinBlocks.CORE.get().defaultBlockState());
      level.setBlockAndUpdate(ore, CultivationResources.ORE.get().defaultBlockState());
      SpiritVeins.Core core = new SpiritVeins.Core(pos, 1, pos.getY() + 20);
      core.ores.put(ore, 0);
      data.add(core);
      FakePlayer p = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Miner"));
      BlockState state = level.getBlockState(ore);
      level.removeBlock(ore, false);
      CultivationResources.ORE.get().playerDestroy(level, p, ore, state, null, new ItemStack(Items.STONE_PICKAXE));
      h.assertTrue(level.getBlockState(ore).is(VeinBlocks.DEPLETED.get()), "Mining must leave depleted ore");
      core.ores.put(ore, Cultivation.VEIN_REGEN_SECONDS.get() - 1);
      SpiritVeins restored = SpiritVeins.load(data.save(new CompoundTag()));
      h.assertTrue(ordered(restored.save(new CompoundTag())).equals(ordered(data.save(new CompoundTag()))), "Timer must survive NBT round trip");
      h.runAfterDelay(25L, () -> {
         h.assertTrue(level.getBlockState(ore).is(CultivationResources.ORE.get()), "Loaded ore must regenerate");
         level.removeBlock(pos, false);
         h.assertTrue(!data.deplete(ore), "Core removal must sever regeneration");
         h.succeed();
      });
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 100
   )
   public static void generatedCoreRegisters(GameTestHelper h) {
      for (int x = 0; x < 7; x++) {
         for (int y = 0; y < 7; y++) {
            for (int z = 0; z < 7; z++) {
               h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
         }
      }

      BlockPos pos = h.absolutePos(new BlockPos(3, 3, 3));
      FeaturePlaceContext<NoneFeatureConfiguration> context = new FeaturePlaceContext<>(
         Optional.empty(), h.getLevel(), h.getLevel().getChunkSource().getGenerator(), RandomSource.create(42L), pos, NoneFeatureConfiguration.INSTANCE
      );
      h.assertTrue(new SpiritVeinFeature(12, 16).place(context), "Vein generation must succeed");
      h.assertTrue(h.getLevel().getBlockState(pos).is(VeinBlocks.CORE.get()), "Generation must place a core");
      VeinBlocks.CoreEntity entity = (VeinBlocks.CoreEntity)h.getLevel().getBlockEntity(pos);
      h.assertTrue(entity.generated.getList("cores", 10).getCompound(0).getList("ores", 10).size() >= 11, "Generated ores must bind to core");
      entity.onLoad();
      h.runAfterDelay(
         2L,
         () -> {
            h.assertTrue(
               SpiritVeins.get(h.getLevel()).deplete(pos.east()) || SpiritVeins.get(h.getLevel()).save(new CompoundTag()).getList("cores", 10).size() > 0,
               "Loaded generated core must register"
            );
            h.getLevel().removeBlock(pos, false);
            h.succeed();
         }
      );
   }
}
