package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FormationFlagBlock extends Block {
   public FormationFlagBlock() {
      super(Properties.copy(Blocks.OAK_PLANKS).strength(1.5F).noOcclusion());
   }

   @Override
   public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return Block.box(5.0, 0.0, 5.0, 11.0, 16.0, 11.0);
   }

   @Override
   public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
      if (!state.is(old.getBlock()) && level instanceof ServerLevel server) {
         FormationIndex.get(server).flagChanged(pos);
      }
   }

   @Override
   public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
      if (!state.is(next.getBlock())) {
         SectEvents.removed(level, pos, state.getBlock());
      }

      if (!state.is(next.getBlock()) && level instanceof ServerLevel server) {
         FormationIndex.get(server).flagChanged(pos);
      }

      super.onRemove(state, level, pos, next, moving);
   }
}
