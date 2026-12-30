package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.RegistryObject;

public final class FoundationContent {
   public static final RegistryObject<Block> PLANT = Xiuxian.BLOCKS.register("condensing_fruit_plant", FoundationContent.FruitPlant::new);
   public static final RegistryObject<Item> SEED = Xiuxian.ITEMS.register("condensing_fruit_seed", () -> new BlockItem(PLANT.get(), new Properties()));
   public static final RegistryObject<Item> FRUIT = Xiuxian.ITEMS.register("condensing_fruit", () -> new Item(new Properties()));
   public static final RegistryObject<Item> MARROW = Xiuxian.ITEMS.register("earth_vein_marrow", () -> new Item(new Properties()));
   public static final RegistryObject<Item> PILL = Xiuxian.ITEMS.register("foundation_pill", FoundationContent.Pill::new);
   public static final RegistryObject<Item> FORMULA = Xiuxian.ITEMS.register("foundation_formula", () -> new Item(new Properties().stacksTo(1)));
   public static final RegistryObject<Item> TEST_PILL = Xiuxian.ITEMS.register("foundation_completion_test_pill", FoundationTestPill::new);

   public static void register() {
   }

   private FoundationContent() {
   }

   public static class FruitPlant extends BushBlock implements BonemealableBlock {
      public static final IntegerProperty AGE = BlockStateProperties.AGE_3;

      FruitPlant() {
         super(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.SWEET_BERRY_BUSH).noCollission().randomTicks());
         this.registerDefaultState(this.stateDefinition.any().setValue(AGE, Integer.valueOf(0)));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
         b.add(AGE);
      }

      @Override
      protected boolean mayPlaceOn(BlockState s, BlockGetter l, BlockPos p) {
         return SpiritualFarming.isSoil(s) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.FARMLAND) || s.is(Blocks.PODZOL);
      }

      @Override
      public boolean isRandomlyTicking(BlockState s) {
         return s.getValue(AGE) < 3;
      }

      @Override
      public void randomTick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
         if (l.getRawBrightness(p, 0) >= 9 && r.nextInt(SpiritualFarming.isSoil(l.getBlockState(p.below())) ? 12 : 24) == 0) {
            l.setBlock(p, s.setValue(AGE, Integer.valueOf(s.getValue(AGE) + 1)), 2);
         }
      }

      @Override
      public InteractionResult use(BlockState s, Level l, BlockPos p, Player player, InteractionHand h, BlockHitResult hit) {
         if (s.getValue(AGE) != 3) {
            return InteractionResult.PASS;
         } else {
            if (!l.isClientSide) {
               popResource(l, p, new ItemStack(FoundationContent.FRUIT.get()));
               l.setBlock(p, s.setValue(AGE, Integer.valueOf(1)), 3);
            }

            return InteractionResult.sidedSuccess(l.isClientSide);
         }
      }

      @Override
      public boolean isValidBonemealTarget(LevelReader l, BlockPos p, BlockState s, boolean client) {
         return false;
      }

      @Override
      public boolean isBonemealSuccess(Level l, RandomSource r, BlockPos p, BlockState s) {
         return false;
      }

      @Override
      public void performBonemeal(ServerLevel l, RandomSource r, BlockPos p, BlockState s) {
      }
   }

   static class Pill extends Item {
      Pill() {
         super(new Properties().stacksTo(16));
      }

      @Override
      public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
         if (!l.isClientSide && (!FoundationBreakthrough.eligible(p) || FoundationBreakthrough.medicine(p))) {
            p.displayClientMessage(Component.translatable("foundation.xiuxian.cannot_eat"), true);
            return InteractionResultHolder.fail(p.getItemInHand(h));
         } else {
            p.startUsingItem(h);
            return InteractionResultHolder.consume(p.getItemInHand(h));
         }
      }

      @Override
      public int getUseDuration(ItemStack s) {
         return 32;
      }

      @Override
      public UseAnim getUseAnimation(ItemStack s) {
         return UseAnim.EAT;
      }

      @Override
      public ItemStack finishUsingItem(ItemStack s, Level l, LivingEntity e) {
         if (e instanceof ServerPlayer p && FoundationBreakthrough.takeMedicine(p) && !p.getAbilities().instabuild) {
            s.shrink(1);
         }

         return s;
      }
   }
}
