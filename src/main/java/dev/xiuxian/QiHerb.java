package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class QiHerb extends BushBlock {
   public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 2);
   private final HerbKind kind;

   public QiHerb(HerbKind kind) {
      super(Properties.copy(Blocks.POPPY).randomTicks().lightLevel(state -> kind == HerbKind.MOSS ? 3 : 0));
      this.kind = kind;
      this.registerDefaultState(this.stateDefinition.any().setValue(AGE, Integer.valueOf(0)));
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
      builder.add(AGE);
   }

   @Override
   protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
      if (!SpiritualFarming.isSoil(state) && !state.is(BlockTags.DIRT)) {
         return switch (this.kind) {
            case FROST -> state.is(Blocks.SNOW_BLOCK);
            case STONE, MOSS -> state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.CALCITE);
            case SUN -> state.is(BlockTags.SAND) || state.is(BlockTags.TERRACOTTA);
            case TIDE -> state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.STONE);
            case MARSH -> state.is(Blocks.MUD) || state.is(Blocks.MOSS_BLOCK);
            default -> false;
         };
      } else {
         return true;
      }
   }

   @Override
   public boolean isRandomlyTicking(BlockState state) {
      return state.getValue(AGE) < 2;
   }

   @Override
   public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
      int chances = SpiritualFarming.isSoil(level.getBlockState(pos.below())) ? 2 : 1;
      if ((this.kind == HerbKind.MOSS || level.getRawBrightness(pos.above(), 0) >= 9) && random.nextInt(5) < chances) {
         level.setBlock(pos, state.setValue(AGE, Integer.valueOf(state.getValue(AGE) + 1)), 2);
      }
   }

   @Override
   public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity entity, ItemStack tool) {
      super.playerDestroy(level, player, pos, state, entity, tool);
      if (!level.isClientSide
         && !player.getAbilities().instabuild
         && SpiritualFarming.isSoil(level.getBlockState(pos.below()))
         && level.random.nextFloat() < 0.3F) {
         popResource(level, pos, new ItemStack(this.asItem(), 1 + level.random.nextInt(2)));
      }
   }
}
