package dev.xiuxian;

import com.mojang.serialization.Codec;
import java.util.Arrays;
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

public final class QinglanWorldgen {
   private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, "xiuxian");
   private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, "xiuxian");
   public static final RegistryObject<StructureType<QinglanWorldgen.Retreat>> TYPE = TYPES.register(
      "qinglan_retreat", () -> () -> QinglanWorldgen.Retreat.CODEC
   );
   public static final RegistryObject<StructurePieceType> PIECE = PIECES.register(
      "qinglan_retreat", () -> (context, tag) -> new QinglanWorldgen.RetreatPiece(context.structureTemplateManager(), tag)
   );
   static final ResourceLocation TEMPLATE = new ResourceLocation("xiuxian", "qinglan/exploration");
   static final int WIDTH = 83;
   static final int DEPTH = 125;
   static final int HEIGHT = 30;

   public static void register(IEventBus bus) {
      TYPES.register(bus);
      PIECES.register(bus);
   }

   private QinglanWorldgen() {
   }

   public static final class Retreat extends Structure {
      static final Codec<QinglanWorldgen.Retreat> CODEC = simpleCodec(QinglanWorldgen.Retreat::new);

      public Retreat(StructureSettings settings) {
         super(settings);
      }

      @Override
      protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
         int x = context.chunkPos().getMiddleBlockX() - 41;
         int z = context.chunkPos().getMiddleBlockZ() - 62;
         int[] heights = new int[9];
         int index = 0;

         for (int dx : new int[]{0, 41, 82}) {
            for (int dz : new int[]{0, 62, 124}) {
               heights[index++] = context.chunkGenerator()
                  .getFirstOccupiedHeight(x + dx, z + dz, Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
            }
         }

         Arrays.sort(heights);
         int base = Math.max(context.chunkGenerator().getSeaLevel(), heights[4]);
         base = Math.max(context.heightAccessor().getMinBuildHeight() + 5, Math.min(context.heightAccessor().getMaxBuildHeight() - 30 - 1, base));
         BlockPos origin = new BlockPos(x, base, z);
         return Optional.of(
            new GenerationStub(
               origin.offset(41, 3, 62),
               (Consumer<StructurePiecesBuilder>)(pieces -> pieces.addPiece(new QinglanWorldgen.RetreatPiece(context.structureTemplateManager(), origin)))
            )
         );
      }

      @Override
      public StructureType<?> type() {
         return QinglanWorldgen.TYPE.get();
      }
   }

   public static final class RetreatPiece extends TemplateStructurePiece {
      private static StructurePlaceSettings settings() {
         return new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).setIgnoreEntities(true);
      }

      public RetreatPiece(StructureTemplateManager manager, BlockPos origin) {
         super(QinglanWorldgen.PIECE.get(), 0, manager, QinglanWorldgen.TEMPLATE, QinglanWorldgen.TEMPLATE.toString(), settings(), origin);
      }

      public RetreatPiece(StructureTemplateManager manager, CompoundTag tag) {
         super(QinglanWorldgen.PIECE.get(), tag, manager, id -> settings());
      }

      @Override
      protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox clip) {
      }

      @Override
      public void postProcess(
         WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos pivot
      ) {
         int minX = Math.max(this.templatePosition.getX(), clip.minX());
         int maxX = Math.min(this.templatePosition.getX() + 83 - 1, clip.maxX());
         int minZ = Math.max(this.templatePosition.getZ(), clip.minZ());
         int maxZ = Math.min(this.templatePosition.getZ() + 125 - 1, clip.maxZ());

         for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
               boolean pier = Math.floorMod(x - this.templatePosition.getX(), 8) == 0 && Math.floorMod(z - this.templatePosition.getZ(), 8) == 0;
               int depth = pier ? 128 : 4;

               for (int dy = 1; dy <= depth; dy++) {
                  BlockPos p = new BlockPos(x, this.templatePosition.getY() - dy, z);
                  if (p.getY() <= level.getMinBuildHeight() || !clip.isInside(p)) {
                     break;
                  }

                  BlockState state = level.getBlockState(p);
                  if (!state.isAir() && state.getFluidState().isEmpty()) {
                     break;
                  }

                  level.setBlock(p, (dy == 1 ? Blocks.STONE_BRICKS : Blocks.STONE).defaultBlockState(), 2);
               }
            }
         }

         super.postProcess(level, structures, generator, random, clip, chunk, pivot);
      }
   }
}
