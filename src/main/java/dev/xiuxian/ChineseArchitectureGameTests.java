package dev.xiuxian;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinPieces.OceanRuinPiece;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinStructure.Type;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@GameTestHolder("xiuxian_architecture")
@PrefixGameTestTemplate(false)
public class ChineseArchitectureGameTests {
   private static JsonObject manifest() {
      try {
         JsonObject var1;
         try (InputStream in = ChineseArchitectureGameTests.class.getResourceAsStream("/data/xiuxian/chinese_ruins_manifest.json")) {
            if (in == null) {
               throw new IllegalStateException("Missing ruin manifest");
            }

            var1 = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
         }

         return var1;
      } catch (IOException var5) {
         throw new UncheckedIOException(var5);
      }
   }

   private static BlockPos base(GameTestHelper h) {
      return h.absolutePos(new BlockPos(16, 10, 16));
   }

   private static BoundingBox area(GameTestHelper h) {
      BlockPos p = h.absolutePos(BlockPos.ZERO);
      return new BoundingBox(p.getX(), h.getLevel().getMinBuildHeight(), p.getZ(), p.getX() + 95, h.getLevel().getMaxBuildHeight() - 1, p.getZ() + 95);
   }

   private static void ground(GameTestHelper h) {
      BlockPos p = base(h);

      for (int x = 0; x < 38; x++) {
         for (int z = 0; z < 38; z++) {
            h.getLevel().setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
         }
      }
   }

   private static void place(GameTestHelper h, StructurePiece piece) {
      ServerLevel l = h.getLevel();
      piece.postProcess(
         l,
         l.structureManager(),
         l.getChunkSource().getGenerator(),
         RandomSource.create(42L),
         area(h),
         new ChunkPos(piece.getBoundingBox().getCenter()),
         BlockPos.ZERO
      );
   }

   private static int count(GameTestHelper h, Function<BlockPos, BlockPos> transform, Block block, int width, int depth, int minY, int maxY) {
      int n = 0;

      for (int x = 0; x < width; x++) {
         for (int z = 0; z < depth; z++) {
            for (int y = minY; y <= maxY; y++) {
               if (h.getLevel().getBlockState(transform.apply(new BlockPos(x, y, z))).is(block)) {
                  n++;
               }
            }
         }
      }

      return n;
   }

   @GameTest(
      template = "arena"
   )
   public static void blocksRecipesAndWaterlogging(GameTestHelper h) {
      h.assertTrue(ChineseArchitecture.BLOCKS.size() == 8, "Eight building components registered");

      for (Entry<String, RegistryObject<Block>> entry : ChineseArchitecture.BLOCKS.entrySet()) {
         ResourceLocation id = new ResourceLocation("xiuxian", entry.getKey());
         h.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof BlockItem, "Every block can be given and placed");
         h.assertTrue(h.getLevel().getRecipeManager().byKey(id).isPresent(), "Survival crafting recipe exists: " + id);
      }

      BlockState state = ChineseArchitecture.WINDOW.get().defaultBlockState().setValue(ChineseArchitecture.Ornament.WATERLOGGED, Boolean.valueOf(true));
      h.assertTrue(state.getFluidState().isSource(), "Submerged window retains water");
      h.assertTrue(
         state.rotate(Rotation.CLOCKWISE_90).getValue(HorizontalDirectionalBlock.FACING) == Direction.EAST, "Decorative components rotate with structures"
      );
      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 200
   )
   public static void desertKeepsTreasuryAndSerializes(GameTestHelper h) {
      ground(h);
      BlockPos p = base(h);
      ChineseTemples.DesertPiece piece = new ChineseTemples.DesertPiece(RandomSource.create(42L), p.getX(), p.getZ());
      place(h, piece);
      ChineseTemples.Desert structure = (ChineseTemples.Desert)h.getLevel()
         .registryAccess()
         .registryOrThrow(Registries.STRUCTURE)
         .get(new ResourceLocation("minecraft:desert_pyramid"));
      structure.afterPlace(
         h.getLevel(),
         h.getLevel().structureManager(),
         h.getLevel().getChunkSource().getGenerator(),
         RandomSource.create(42L),
         area(h),
         new ChunkPos(p),
         new PiecesContainer(List.of(piece))
      );
      h.assertTrue(
         count(h, b -> piece.local(b.getX(), b.getY(), b.getZ()), Blocks.SUSPICIOUS_SAND, 21, 21, -6, 14) > 0,
         "Original archaeology still places suspicious sand"
      );
      h.assertTrue(
         count(h, b -> piece.local(b.getX(), b.getY(), b.getZ()), Blocks.CHEST, 21, 21, -16, 0) == 4, "All four underground desert treasure chests remain"
      );
      h.assertTrue(count(h, b -> piece.local(b.getX(), b.getY(), b.getZ()), Blocks.TNT, 21, 21, -16, 0) == 9, "Nine-block TNT trap remains");
      h.assertTrue(h.getLevel().getBlockState(piece.local(10, -11, 10)).is(Blocks.STONE_PRESSURE_PLATE), "Central pressure plate still functions");
      h.assertTrue(
         count(h, b -> piece.local(b.getX(), b.getY(), b.getZ()), ChineseArchitecture.STAIRS.get(), 21, 21, 1, 14) > 100,
         "Exterior is a tiled hall, not only a palette swap"
      );
      StructurePieceSerializationContext ctx = StructurePieceSerializationContext.fromLevel(h.getLevel());
      CompoundTag tag = piece.createTag(ctx);
      h.assertTrue(tag.getString("id").equals("xiuxian:chinese_desert_temple"), "Future chunks retain custom piece identity");
      StructurePiece loaded = ChineseTemples.DESERT_PIECE.get().load(ctx, tag);
      h.assertTrue(loaded instanceof ChineseTemples.DesertPiece, "Reload preserves custom shell generation");
      export("desert", false);
      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 200
   )
   public static void jungleKeepsPuzzlesAndSplitChunks(GameTestHelper h) {
      ground(h);
      BlockPos p = base(h);
      ChineseTemples.JunglePiece piece = new ChineseTemples.JunglePiece(RandomSource.create(13L), p.getX(), p.getZ());
      ServerLevel l = h.getLevel();
      BoundingBox bounds = piece.getBoundingBox();

      for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
         for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
            piece.postProcess(
               l,
               l.structureManager(),
               l.getChunkSource().getGenerator(),
               RandomSource.create(42L),
               new BoundingBox(x * 16, l.getMinBuildHeight(), z * 16, x * 16 + 15, l.getMaxBuildHeight() - 1, z * 16 + 15),
               new ChunkPos(x, z),
               BlockPos.ZERO
            );
         }
      }

      h.assertTrue(count(h, b -> piece.local(b.getX(), b.getY(), b.getZ()), Blocks.CHEST, 12, 15, -5, 0) == 2, "Main and secret chests remain");
      h.assertTrue(count(h, b -> piece.local(b.getX(), b.getY(), b.getZ()), Blocks.DISPENSER, 12, 15, -5, 0) == 2, "Both dispenser traps remain");
      h.assertTrue(count(h, b -> piece.local(b.getX(), b.getY(), b.getZ()), Blocks.LEVER, 12, 15, -5, 0) == 3, "Three-lever puzzle retained");
      h.assertTrue(
         count(h, b -> piece.local(b.getX(), b.getY(), b.getZ()), ChineseArchitecture.COLUMN.get(), 12, 15, 1, 9) >= 12, "Pillars survive per-chunk assembly"
      );
      StructurePieceSerializationContext ctx = StructurePieceSerializationContext.fromLevel(l);
      h.assertTrue(ChineseTemples.JUNGLE_PIECE.get().load(ctx, piece.createTag(ctx)) instanceof ChineseTemples.JunglePiece, "Jungle piece reloads");
      export("jungle", true);
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void everyOceanTemplatePreservesMarkers(GameTestHelper h) {
      int count = 0;
      int markers = 0;

      for (Entry<String, JsonElement> entry : manifest().entrySet()) {
         StructureTemplate template = h.getLevel().getStructureManager().get(new ResourceLocation("minecraft", entry.getKey())).orElseThrow();
         CompoundTag tag = template.save(new CompoundTag());
         ListTag palette = tag.getList("palette", 10);
         ListTag blocks = tag.getList("blocks", 10);
         int decorated = 0;

         for (Tag block : blocks) {
            CompoundTag b = (CompoundTag)block;
            CompoundTag state = palette.getCompound(b.getInt("state"));
            String id = state.getString("Name");
            if (id.startsWith("xiuxian:")) {
               decorated++;
               Block registered = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
               h.assertTrue(registered != null, "Template block is registered");

               for (String key : state.getCompound("Properties").getAllKeys()) {
                  h.assertTrue(registered.getStateDefinition().getProperty(key) != null, "Template property is legal: " + id + "/" + key);
               }
            }
         }

         for (JsonElement expected : entry.getValue().getAsJsonObject().getAsJsonArray("markers")) {
            JsonArray xyz = expected.getAsJsonObject().getAsJsonArray("pos");
            boolean found = false;

            for (Tag blockx : blocks) {
               CompoundTag b = (CompoundTag)blockx;
               ListTag pos = b.getList("pos", 3);
               if (pos.getInt(0) == xyz.get(0).getAsInt()
                  && pos.getInt(1) == xyz.get(1).getAsInt()
                  && pos.getInt(2) == xyz.get(2).getAsInt()
                  && b.contains("nbt")) {
                  found = true;
                  markers++;
               }
            }

            h.assertTrue(found, "Chest/drowned marker remains at original position: " + entry.getKey());
         }

         h.assertTrue(decorated >= 8, "Every ocean variant has new architectural features");
         count++;
      }

      h.assertTrue(count == 48 && markers >= 48, "All cold/warm and large/small templates validated");
      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 200
   )
   public static void oceanPieceStillCreatesTreasure(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      BlockPos origin = base(h);
      int chests = 0;

      for (Type type : Type.values()) {
         BlockPos p = origin.offset(type == Type.WARM ? 0 : 30, 0, 0);

         for (int x = -1; x <= 17; x++) {
            for (int z = -1; z <= 17; z++) {
               l.setBlock(p.offset(x, -1, z), Blocks.SAND.defaultBlockState(), 2);
            }
         }

         OceanRuinPiece piece = new OceanRuinPiece(
            l.getStructureManager(),
            new ResourceLocation("minecraft:underwater_ruin/" + (type == Type.WARM ? "warm_1" : "brick_1")),
            p,
            Rotation.NONE,
            1.0F,
            type,
            false
         );
         place(h, piece);
         BoundingBox box = piece.getBoundingBox();

         for (BlockPos q : BlockPos.betweenClosed(box.minX(), box.minY() - 2, box.minZ(), box.maxX(), box.maxY() + 2, box.maxZ())) {
            if (l.getBlockEntity(q) instanceof ChestBlockEntity chest) {
               h.assertTrue(
                  chest.saveWithoutMetadata().getString("LootTable").equals("minecraft:chests/underwater_ruin_small"), "Original ocean treasure table retained"
               );
               chests++;
            }
         }
      }

      h.assertTrue(chests == 2, "Vanilla ocean piece converts preserved markers into both treasure chests");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void replacementWiringAndOldPieceCompatibility(GameTestHelper h) {
      ServerLevel l = h.getLevel();
      Registry<Structure> registry = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
      h.assertTrue(
         registry.get(new ResourceLocation("minecraft:desert_pyramid")).type() == ChineseTemples.DESERT.get(),
         "Original desert structure ID now generates Chinese shell"
      );
      h.assertTrue(
         registry.get(new ResourceLocation("minecraft:jungle_pyramid")).type() == ChineseTemples.JUNGLE.get(),
         "Original jungle structure ID now generates Chinese shell"
      );
      DesertPyramidPiece old = new DesertPyramidPiece(RandomSource.create(1L), 0, 0);
      StructurePieceSerializationContext ctx = StructurePieceSerializationContext.fromLevel(l);
      CompoundTag tag = old.createTag(ctx);
      h.assertTrue(
         tag.getString("id").equals(BuiltInRegistries.STRUCTURE_PIECE.getKey(StructurePieceType.DESERT_PYRAMID_PIECE).toString()),
         "Old saved pieces retain their vanilla ID"
      );
      h.assertTrue(
         StructurePieceType.DESERT_PYRAMID_PIECE.load(ctx, tag).getClass() == DesertPyramidPiece.class,
         "Existing serialized vanilla pieces do not become replacement pieces"
      );
      FlatLevelGeneratorSettings settings = new FlatLevelGeneratorSettings(
         Optional.empty(), l.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS), List.of()
      );
      settings.getLayersInfo().add(new FlatLayerInfo(144, Blocks.STONE));
      settings.updateLayers();
      FlatLevelSource generator = new FlatLevelSource(settings);
      RandomState random = l.getChunkSource().randomState();

      for (String id : List.of("desert_pyramid", "jungle_pyramid")) {
         Structure structure = registry.get(new ResourceLocation("minecraft", id));
         StructureStart start = null;

         for (int i = 0; i < 16; i++) {
            StructureStart trial = structure.generate(
               l.registryAccess(), generator, generator.getBiomeSource(), random, l.getStructureManager(), 42L, new ChunkPos(500 + i, 500), 0, l, b -> true
            );
            if (trial.isValid()) {
               start = trial;
               break;
            }
         }

         h.assertTrue(start != null && start.getPieces().size() == 1, "Replacement participates in real structure start generation: " + id);
         h.assertTrue(
            start.getPieces().get(0) instanceof ChineseTemples.DesertPiece || start.getPieces().get(0) instanceof ChineseTemples.JunglePiece,
            "Generated piece carries custom identity"
         );
      }

      h.succeed();
   }

   private static void export(String name, boolean jungle) {
      JsonArray rows = new JsonArray();
      TempleShell.build((state, x, y, z) -> {
         if (!state.isAir()) {
            JsonArray row = new JsonArray();
            row.add(x);
            row.add(y);
            row.add(z);
            row.add(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
            rows.add(row);
         }
      }, jungle);

      try {
         Path dir = Path.of("../../previews");
         Files.createDirectories(dir);
         Files.writeString(dir.resolve("chinese_" + name + ".json"), rows.toString());
      } catch (IOException var4) {
         throw new UncheckedIOException(var4);
      }
   }
}
