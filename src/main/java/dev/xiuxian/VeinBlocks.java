package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraftforge.registries.RegistryObject;

public final class VeinBlocks {
   public static final RegistryObject<Block> CORE = Xiuxian.BLOCKS.register("spirit_vein_core", VeinBlocks.CoreBlock::new);
   public static final RegistryObject<Block> DEPLETED = Xiuxian.BLOCKS.register("depleted_spirit_ore", () -> new Block(Properties.copy(Blocks.IRON_ORE)));
   public static final RegistryObject<Block> DEEP_DEPLETED = Xiuxian.BLOCKS
      .register("depleted_deepslate_spirit_ore", () -> new Block(Properties.copy(Blocks.DEEPSLATE_IRON_ORE)));
   public static final RegistryObject<Item> CORE_ITEM = Xiuxian.ITEMS
      .register("spirit_vein_core", () -> new BlockItem(CORE.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<Item> DEPLETED_ITEM = Xiuxian.ITEMS
      .register("depleted_spirit_ore", () -> new BlockItem(DEPLETED.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<Item> DEEP_DEPLETED_ITEM = Xiuxian.ITEMS
      .register("depleted_deepslate_spirit_ore", () -> new BlockItem(DEEP_DEPLETED.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<BlockEntityType<VeinBlocks.CoreEntity>> ENTITY = Xiuxian.ENTITIES
      .register("spirit_vein_core", () -> Builder.of(VeinBlocks.CoreEntity::new, CORE.get()).build(null));

   static void register() {
   }

   static final class CoreBlock extends BaseEntityBlock {
      CoreBlock() {
         super(Properties.copy(Blocks.IRON_ORE).strength(5.0F).lightLevel(s -> 7));
      }

      @Override
      public RenderShape getRenderShape(BlockState state) {
         return RenderShape.MODEL;
      }

      @Override
      public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
         return new VeinBlocks.CoreEntity(pos, state);
      }

      @Override
      public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
         if (!state.is(next.getBlock())) {
            SectEvents.removed(level, pos, state.getBlock());
         }

         if (!state.is(next.getBlock()) && level instanceof ServerLevel server) {
            SpiritVeins.get(server).remove(pos);
         }

         super.onRemove(state, level, pos, next, moving);
      }
   }

   public static final class CoreEntity extends BlockEntity {
      CompoundTag generated = new CompoundTag();

      CoreEntity(BlockPos pos, BlockState state) {
         super(VeinBlocks.ENTITY.get(), pos, state);
      }

      @Override
      public void load(CompoundTag tag) {
         super.load(tag);
         this.generated = tag.getCompound("vein");
      }

      @Override
      protected void saveAdditional(CompoundTag tag) {
         super.saveAdditional(tag);
         tag.put("vein", this.generated);
      }

      @Override
      public void onLoad() {
         super.onLoad();
         if (this.level instanceof ServerLevel server && this.generated.contains("cores")) {
            server.getServer().execute(() -> {
               if (server.getBlockState(this.worldPosition).is(VeinBlocks.CORE.get())) {
                  SpiritVeins saved = SpiritVeins.get(server);

                  for (Tag value : this.generated.getList("cores", 10)) {
                     CompoundTag tag = (CompoundTag)value;
                     SpiritVeins.Core core = new SpiritVeins.Core(BlockPos.of(tag.getLong("pos")), tag.getInt("tier"), tag.getInt("surface"));

                     for (Tag ore : tag.getList("ores", 10)) {
                        CompoundTag entry = (CompoundTag)ore;
                        core.ores.put(BlockPos.of(entry.getLong("pos")), 0);
                     }

                     saved.add(core);
                  }
               }
            });
         }
      }
   }

   public static final class Ore extends Block {
      public Ore(boolean deep) {
         super(Properties.copy(deep ? Blocks.DEEPSLATE_IRON_ORE : Blocks.IRON_ORE));
      }

      @Override
      public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity entity, ItemStack tool) {
         super.playerDestroy(level, player, pos, state, entity, tool);
         if (level instanceof ServerLevel server) {
            SpiritVeins data = SpiritVeins.get(server);
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0) {
               data.forget(pos);
            } else if (data.deplete(pos)) {
               server.setBlockAndUpdate(
                  pos, (state.is(CultivationResources.DEEP_ORE.get()) ? VeinBlocks.DEEP_DEPLETED : VeinBlocks.DEPLETED).get().defaultBlockState()
               );
            }
         }
      }
   }
}
