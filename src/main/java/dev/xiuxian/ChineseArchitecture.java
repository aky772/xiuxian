package dev.xiuxian;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;

public final class ChineseArchitecture {
   public static final Map<String, RegistryObject<Block>> BLOCKS = new LinkedHashMap<>();
   public static final RegistryObject<Block> TILE = block("grey_roof_tiles", () -> new Block(Properties.copy(Blocks.DEEPSLATE_TILES)));
   public static final RegistryObject<Block> STAIRS = block(
      "grey_tile_stairs", () -> new StairBlock(() -> TILE.get().defaultBlockState(), Properties.copy(Blocks.DEEPSLATE_TILE_STAIRS))
   );
   public static final RegistryObject<Block> SLAB = block("grey_tile_slab", () -> new SlabBlock(Properties.copy(Blocks.DEEPSLATE_TILE_SLAB)));
   public static final RegistryObject<Block> RIDGE = block("grey_roof_ridge", () -> new ChineseArchitecture.Ornament(ChineseArchitecture.Part.RIDGE));
   public static final RegistryObject<Block> EAVES = block("upturned_eaves", () -> new ChineseArchitecture.Ornament(ChineseArchitecture.Part.EAVES));
   public static final RegistryObject<Block> COLUMN = block("vermilion_pillar", () -> new RotatedPillarBlock(Properties.copy(Blocks.OAK_LOG)));
   public static final RegistryObject<Block> WINDOW = block("lattice_window", () -> new ChineseArchitecture.Ornament(ChineseArchitecture.Part.WINDOW));
   public static final RegistryObject<Block> LAMP = block("stone_lantern", () -> new ChineseArchitecture.Ornament(ChineseArchitecture.Part.LAMP));

   private static RegistryObject<Block> block(String name, Supplier<Block> factory) {
      RegistryObject<Block> block = Xiuxian.BLOCKS.register(name, factory);
      BLOCKS.put(name, block);
      Xiuxian.ITEMS.register(name, () -> new BlockItem(block.get(), new net.minecraft.world.item.Item.Properties()));
      return block;
   }

   public static void register(IEventBus bus) {
      ChineseTemples.register(bus);
   }

   private ChineseArchitecture() {
   }

   public static class Ornament extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
      public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
      final ChineseArchitecture.Part part;

      Ornament(ChineseArchitecture.Part part) {
         super(
            Properties.copy(part == ChineseArchitecture.Part.WINDOW ? Blocks.OAK_PLANKS : Blocks.STONE_BRICKS)
               .noOcclusion()
               .lightLevel(s -> part == ChineseArchitecture.Part.LAMP ? 12 : 0)
         );
         this.part = part;
         this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, Boolean.valueOf(false)));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
         b.add(FACING, WATERLOGGED);
      }

      @Override
      public BlockState getStateForPlacement(BlockPlaceContext c) {
         return this.defaultBlockState()
            .setValue(FACING, c.getHorizontalDirection().getOpposite())
            .setValue(WATERLOGGED, Boolean.valueOf(c.getLevel().getFluidState(c.getClickedPos()).getType() == Fluids.WATER));
      }

      @Override
      public FluidState getFluidState(BlockState s) {
         return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
      }

      @Override
      public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos q) {
         if (s.getValue(WATERLOGGED)) {
            l.scheduleTick(p, Fluids.WATER, Fluids.WATER.getTickDelay(l));
         }

         return super.updateShape(s, d, n, l, p, q);
      }

      @Override
      public BlockState rotate(BlockState s, Rotation r) {
         return s.setValue(FACING, r.rotate(s.getValue(FACING)));
      }

      @Override
      public BlockState mirror(BlockState s, Mirror m) {
         return s.rotate(m.getRotation(s.getValue(FACING)));
      }

      @Override
      public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
         return switch (this.part) {
            case WINDOW -> s.getValue(FACING).getAxis() == Axis.Z ? Block.box(0.0, 0.0, 6.0, 16.0, 16.0, 10.0) : Block.box(6.0, 0.0, 0.0, 10.0, 16.0, 16.0);
            case RIDGE -> s.getValue(FACING).getAxis() == Axis.Z ? Block.box(4.0, 0.0, 0.0, 12.0, 12.0, 16.0) : Block.box(0.0, 0.0, 4.0, 16.0, 12.0, 12.0);
            case EAVES -> Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);
            case LAMP -> Shapes.or(
            Block.box(2.0, 0.0, 2.0, 14.0, 3.0, 14.0), Block.box(6.0, 3.0, 6.0, 10.0, 9.0, 10.0), Block.box(3.0, 9.0, 3.0, 13.0, 16.0, 13.0)
         );
         };
      }
   }

   static enum Part {
      RIDGE,
      EAVES,
      WINDOW,
      LAMP;
   }
}
