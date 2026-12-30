package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

public final class ForgingTableBlock extends BaseEntityBlock {
   public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
   private static final VoxelShape SHAPE = Shapes.or(
      box(1.0, 10.0, 1.0, 15.0, 13.0, 15.0),
      box(3.0, 2.0, 3.0, 13.0, 10.0, 13.0),
      box(2.0, 0.0, 2.0, 5.0, 10.0, 5.0),
      box(11.0, 0.0, 2.0, 14.0, 10.0, 5.0),
      box(2.0, 0.0, 11.0, 5.0, 10.0, 14.0),
      box(11.0, 0.0, 11.0, 14.0, 10.0, 14.0),
      box(6.0, 13.0, 6.0, 10.0, 14.0, 10.0)
   );

   public ForgingTableBlock() {
      super(Properties.copy(Blocks.SMITHING_TABLE).strength(3.5F).noOcclusion());
      this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
      builder.add(FACING);
   }

   @Override
   public BlockState getStateForPlacement(BlockPlaceContext context) {
      return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
   }

   @Override
   public BlockState rotate(BlockState state, Rotation rotation) {
      return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
   }

   @Override
   public BlockState mirror(BlockState state, Mirror mirror) {
      return this.rotate(state, mirror.getRotation(state.getValue(FACING)));
   }

   @Override
   public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return SHAPE;
   }

   @Override
   public RenderShape getRenderShape(BlockState state) {
      return RenderShape.MODEL;
   }

   @Override
   public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
      return new ForgingTableEntity(pos, state);
   }

   @Override
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
      return level.isClientSide ? null : createTickerHelper(type, ForgingContent.ENTITY.get(), ForgingTableEntity::tick);
   }

   @Override
   public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
      if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof ForgingTableEntity table) {
         NetworkHooks.openScreen(server, table, buffer -> {
            buffer.writeBlockPos(pos);
            buffer.writeVarInt(ForgingSkill.level(server));
         });
      }

      return InteractionResult.sidedSuccess(level.isClientSide);
   }

   @Override
   public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
      if (!state.is(next.getBlock())) {
         SectEvents.removed(level, pos, state.getBlock());
         if (level.getBlockEntity(pos) instanceof ForgingTableEntity table) {
            table.dropPending();
            Containers.dropContents(level, pos, table);
         }

         super.onRemove(state, level, pos, next, moving);
      }
   }
}
