package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

public final class SectSoilBlock extends BaseEntityBlock {
   public SectSoilBlock() {
      super(Properties.copy(Blocks.DIRT).strength(0.8F));
   }

   @Override
   public RenderShape getRenderShape(BlockState state) {
      return RenderShape.MODEL;
   }

   @Override
   public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
      return new SectSoilBlock.SoilEntity(pos, state);
   }

   public static final class SoilEntity extends BlockEntity {
      public SoilEntity(BlockPos pos, BlockState state) {
         super(SectContent.SOIL_ENTITY.get(), pos, state);
      }
   }
}
