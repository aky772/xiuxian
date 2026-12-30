package dev.xiuxian;

import com.mojang.serialization.Codec;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class XuanYueWorldgen {
   private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, "xiuxian");
   private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, "xiuxian");
   public static final RegistryObject<StructureType<XuanYueWorldgen.Gateway>> TYPE = TYPES.register(
      "xuanyue_gateway", () -> () -> XuanYueWorldgen.Gateway.CODEC
   );
   public static final RegistryObject<StructurePieceType> PIECE = PIECES.register(
      "xuanyue_gateway", () -> (context, tag) -> new XuanYueWorldgen.GatewayPiece(context.structureTemplateManager(), tag)
   );
   static final ResourceLocation TEMPLATE = new ResourceLocation("xiuxian", "xuanyue/entrance");

   static void register(IEventBus bus) {
      TYPES.register(bus);
      PIECES.register(bus);
   }

   private XuanYueWorldgen() {
   }

   public static final class Gateway extends Structure {
      static final Codec<XuanYueWorldgen.Gateway> CODEC = simpleCodec(XuanYueWorldgen.Gateway::new);

      public Gateway(StructureSettings settings) {
         super(settings);
      }

      @Override
      protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
         int x = c.chunkPos().getMiddleBlockX() - 13;
         int z = c.chunkPos().getMiddleBlockZ() - 9;
         int y = c.chunkGenerator().getFirstOccupiedHeight(x + 13, z + 9, Types.OCEAN_FLOOR_WG, c.heightAccessor(), c.randomState());
         y = Math.max(c.chunkGenerator().getSeaLevel(), Math.min(c.heightAccessor().getMaxBuildHeight() - 25, y));
         BlockPos p = new BlockPos(x, y, z);
         return Optional.of(
            new GenerationStub(
               p.offset(13, 3, 8), (Consumer<StructurePiecesBuilder>)(b -> b.addPiece(new XuanYueWorldgen.GatewayPiece(c.structureTemplateManager(), p)))
            )
         );
      }

      @Override
      public StructureType<?> type() {
         return XuanYueWorldgen.TYPE.get();
      }
   }

   public static final class GatewayPiece extends TemplateStructurePiece {
      private static StructurePlaceSettings settings() {
         return new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).setIgnoreEntities(true);
      }

      public GatewayPiece(StructureTemplateManager manager, BlockPos p) {
         super(XuanYueWorldgen.PIECE.get(), 0, manager, XuanYueWorldgen.TEMPLATE, XuanYueWorldgen.TEMPLATE.toString(), settings(), p);
      }

      public GatewayPiece(StructureTemplateManager manager, CompoundTag tag) {
         super(XuanYueWorldgen.PIECE.get(), tag, manager, id -> settings());
      }

      @Override
      protected void handleDataMarker(String marker, BlockPos p, ServerLevelAccessor l, RandomSource random, BoundingBox box) {
      }

      @Override
      public void postProcess(
         WorldGenLevel l, StructureManager manager, ChunkGenerator generator, RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos pivot
      ) {
         for (int x = Math.max(this.templatePosition.getX() + 1, clip.minX()); x <= Math.min(this.templatePosition.getX() + 25, clip.maxX()); x++) {
            for (int z = Math.max(this.templatePosition.getZ() + 1, clip.minZ()); z <= Math.min(this.templatePosition.getZ() + 17, clip.maxZ()); z++) {
               for (int dy = 1; dy <= 8; dy++) {
                  BlockPos p = new BlockPos(x, this.templatePosition.getY() - dy, z);
                  if (!clip.isInside(p) || p.getY() <= l.getMinBuildHeight()) {
                     break;
                  }

                  BlockState s = l.getBlockState(p);
                  if (!s.isAir() && s.getFluidState().isEmpty()) {
                     break;
                  }

                  l.setBlock(p, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
               }
            }
         }

         super.postProcess(l, manager, generator, random, clip, chunk, pivot);
      }
   }
}
