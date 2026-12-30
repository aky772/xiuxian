package dev.xiuxian;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.SinglePieceStructure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidStructure;
import net.minecraft.world.level.levelgen.structure.structures.JungleTemplePiece;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ChineseTemples {
   private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, "xiuxian");
   private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, "xiuxian");
   public static final RegistryObject<StructureType<ChineseTemples.Desert>> DESERT = TYPES.register(
      "chinese_desert_temple", () -> () -> ChineseTemples.Desert.CODEC
   );
   public static final RegistryObject<StructureType<ChineseTemples.Jungle>> JUNGLE = TYPES.register(
      "chinese_jungle_temple", () -> () -> ChineseTemples.Jungle.CODEC
   );
   public static final RegistryObject<StructurePieceType> DESERT_PIECE = PIECES.register(
      "chinese_desert_temple", () -> (context, tag) -> new ChineseTemples.DesertPiece(tag)
   );
   public static final RegistryObject<StructurePieceType> JUNGLE_PIECE = PIECES.register(
      "chinese_jungle_temple", () -> (context, tag) -> new ChineseTemples.JunglePiece(tag)
   );

   static void register(IEventBus bus) {
      TYPES.register(bus);
      PIECES.register(bus);
   }

   private ChineseTemples() {
   }

   public static class Desert extends SinglePieceStructure {
      static final Codec<ChineseTemples.Desert> CODEC = simpleCodec(ChineseTemples.Desert::new);
      private final DesertPyramidStructure archaeology;

      Desert(StructureSettings settings) {
         super(ChineseTemples.DesertPiece::new, 21, 21, settings);
         this.archaeology = new DesertPyramidStructure(settings);
      }

      @Override
      public StructureType<?> type() {
         return ChineseTemples.DESERT.get();
      }

      @Override
      public void afterPlace(
         WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, PiecesContainer pieces
      ) {
         this.archaeology.afterPlace(level, manager, generator, random, box, chunk, pieces);
      }
   }

   public static class DesertPiece extends DesertPyramidPiece {
      public DesertPiece(RandomSource random, int x, int z) {
         super(random, x, z);
      }

      public DesertPiece(CompoundTag tag) {
         super(tag);
      }

      @Override
      public StructurePieceType getType() {
         return ChineseTemples.DESERT_PIECE.get();
      }

      public BlockPos local(int x, int y, int z) {
         return this.getWorldPos(x, y, z);
      }

      @Override
      public void postProcess(WorldGenLevel l, StructureManager m, ChunkGenerator g, RandomSource r, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
         super.postProcess(l, m, g, r, box, chunk, pivot);
         if (this.heightPosition >= 0) {
            TempleShell.build((state, x, y, z) -> this.placeBlock(l, state, x, y, z, box), false);
            RuinBosses.placeAltar(l, box, this.local(10, 1, 17), 0);
         }
      }
   }

   public static class Jungle extends SinglePieceStructure {
      static final Codec<ChineseTemples.Jungle> CODEC = simpleCodec(ChineseTemples.Jungle::new);

      Jungle(StructureSettings settings) {
         super(ChineseTemples.JunglePiece::new, 12, 15, settings);
      }

      @Override
      public StructureType<?> type() {
         return ChineseTemples.JUNGLE.get();
      }
   }

   public static class JunglePiece extends JungleTemplePiece {
      public JunglePiece(RandomSource random, int x, int z) {
         super(random, x, z);
      }

      public JunglePiece(CompoundTag tag) {
         super(tag);
      }

      @Override
      public StructurePieceType getType() {
         return ChineseTemples.JUNGLE_PIECE.get();
      }

      public BlockPos local(int x, int y, int z) {
         return this.getWorldPos(x, y, z);
      }

      @Override
      public void postProcess(WorldGenLevel l, StructureManager m, ChunkGenerator g, RandomSource r, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
         super.postProcess(l, m, g, r, box, chunk, pivot);
         if (this.heightPosition >= 0) {
            TempleShell.build((state, x, y, z) -> this.placeBlock(l, state, x, y, z, box), true);
            RuinBosses.placeAltar(l, box, this.local(5, 1, 12), 1);
         }
      }
   }
}
