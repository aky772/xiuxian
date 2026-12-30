package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

public final class FormationBlock extends BaseEntityBlock {
   public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;

   public FormationBlock() {
      super(Properties.copy(Blocks.STONE).strength(3.0F).lightLevel(s -> s.getValue(ACTIVE) ? 7 : 0));
      this.registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, Boolean.valueOf(false)));
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
      builder.add(ACTIVE);
   }

   @Override
   public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);
   }

   @Override
   public RenderShape getRenderShape(BlockState state) {
      return RenderShape.MODEL;
   }

   @Override
   public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
      return new FormationEntity(pos, state);
   }

   @Override
   public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity entity, ItemStack stack) {
      if (level.getBlockEntity(pos) instanceof FormationEntity plate && entity instanceof Player player) {
         plate.assignOwner(player.getUUID());
      }
   }

   @Override
   public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
      if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof FormationEntity plate) {
         plate.invalidate();
      }
   }

   @Override
   public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
      if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof FormationEntity plate) {
         if (plate.canManage(player)) {
            NetworkHooks.openScreen(server, plate, pos);
         } else {
            player.displayClientMessage(Component.translatable("formation.xiuxian.denied"), true);
         }
      }

      return InteractionResult.sidedSuccess(level.isClientSide);
   }

   @Override
   public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
      if (!state.is(next.getBlock())) {
         SectEvents.removed(level, pos, state.getBlock());
         if (level instanceof ServerLevel server) {
            FormationIndex.get(server).remove(pos);
         }

         if (level.getBlockEntity(pos) instanceof FormationEntity plate) {
            if (plate.sectOwned()) {
               plate.clearContent();
            }

            Containers.dropContents(level, pos, plate);
         }

         super.onRemove(state, level, pos, next, moving);
      }
   }
}
