package dev.xiuxian;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ElementalGateway {
   private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, "xiuxian");
   private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, "xiuxian");
   public static final RegistryObject<StructureType<ElementalGateway.Gateway>> TYPE = TYPES.register(
      "elemental_gateway", () -> () -> ElementalGateway.Gateway.CODEC
   );
   public static final RegistryObject<StructurePieceType> PIECE = PIECES.register(
      "elemental_gateway", () -> (context, tag) -> new ElementalGateway.Piece(context.structureTemplateManager(), tag)
   );

   static void register(IEventBus bus) {
      TYPES.register(bus);
      PIECES.register(bus);
   }

   private ElementalGateway() {
   }

   public static final class Gateway extends Structure {
      static final Codec<ElementalGateway.Gateway> CODEC = RecordCodecBuilder.create(
         i -> i.group(settingsCodec(i), Codec.STRING.fieldOf("dungeon").forGetter(g -> g.dungeon.id))
               .apply(i, (settings, id) -> new ElementalGateway.Gateway(settings, DungeonKind.byId(id)))
      );
      final DungeonKind dungeon;

      Gateway(StructureSettings settings, DungeonKind dungeon) {
         super(settings);
         this.dungeon = dungeon;
      }

      @Override
      protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
         int x = c.chunkPos().getMiddleBlockX() - 17;
         int z = c.chunkPos().getMiddleBlockZ() - 13;
         int y = Math.max(
            c.chunkGenerator().getSeaLevel(),
            Math.min(
               c.heightAccessor().getMaxBuildHeight() - 31,
               c.chunkGenerator().getFirstOccupiedHeight(x + 17, z + 13, Types.OCEAN_FLOOR_WG, c.heightAccessor(), c.randomState())
            )
         );
         BlockPos p = new BlockPos(x, y, z);
         return Optional.of(
            new GenerationStub(
               p.offset(17, 4, 12),
               (Consumer<StructurePiecesBuilder>)(b -> b.addPiece(new ElementalGateway.Piece(c.structureTemplateManager(), p, this.dungeon)))
            )
         );
      }

      @Override
      public StructureType<?> type() {
         return ElementalGateway.TYPE.get();
      }
   }

   public static final class Piece extends TemplateStructurePiece {
      private final DungeonKind dungeon;

      private static StructurePlaceSettings settings() {
         return new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).setIgnoreEntities(true);
      }

      Piece(StructureTemplateManager manager, BlockPos p, DungeonKind kind) {
         super(
            ElementalGateway.PIECE.get(), 0, manager, new ResourceLocation("xiuxian", kind.id + "/entrance"), "xiuxian:" + kind.id + "/entrance", settings(), p
         );
         this.dungeon = kind;
      }

      Piece(StructureTemplateManager manager, CompoundTag t) {
         super(ElementalGateway.PIECE.get(), t, manager, id -> settings());
         this.dungeon = DungeonKind.byId(t.getString("Dungeon"));
      }

      @Override
      protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {
         super.addAdditionalSaveData(c, t);
         t.putString("Dungeon", this.dungeon.id);
      }

      @Override
      protected void handleDataMarker(String marker, BlockPos p, ServerLevelAccessor l, RandomSource random, BoundingBox clip) {
      }

      @Override
      public void postProcess(WorldGenLevel l, StructureManager m, ChunkGenerator g, RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos pivot) {
         for (int x = Math.max(this.templatePosition.getX() + 1, clip.minX()); x <= Math.min(this.templatePosition.getX() + 33, clip.maxX()); x++) {
            for (int z = Math.max(this.templatePosition.getZ() + 1, clip.minZ()); z <= Math.min(this.templatePosition.getZ() + 25, clip.maxZ()); z++) {
               for (int dy = 1; dy <= 16; dy++) {
                  BlockPos p = new BlockPos(x, this.templatePosition.getY() - dy, z);
                  if (p.getY() <= l.getMinBuildHeight() || !clip.isInside(p)) {
                     break;
                  }

                  BlockState state = l.getBlockState(p);
                  if (!state.isAir() && state.getFluidState().isEmpty()) {
                     break;
                  }

                  l.setBlock(p, Blocks.STONE_BRICKS.defaultBlockState(), 2);
               }
            }
         }

         super.postProcess(l, m, g, random, clip, chunk, pivot);
      }
   }
}
