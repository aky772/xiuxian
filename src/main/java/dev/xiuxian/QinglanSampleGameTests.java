package dev.xiuxian;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_qinglan_samples")
@PrefixGameTestTemplate(false)
public final class QinglanSampleGameTests {
   private static void sample(GameTestHelper h, String name, Rotation rotation) {
      JsonObject manifest;
      try (InputStream input = QinglanSampleGameTests.class.getResourceAsStream("/data/xiuxian/qinglan_samples.json")) {
         if (input == null) {
            throw new IllegalStateException("Missing sample manifest");
         }

         manifest = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
      } catch (IOException var18) {
         throw new UncheckedIOException(var18);
      }

      JsonObject data = manifest.getAsJsonObject(name);
      StructureTemplate template = h.getLevel().getStructureManager().get(new ResourceLocation(data.get("id").getAsString())).orElseThrow();
      CompoundTag raw = template.save(new CompoundTag());

      for (Tag value : raw.getList("palette", 10)) {
         CompoundTag state = (CompoundTag)value;
         ResourceLocation id = new ResourceLocation(state.getString("Name"));
         Registry<Block> registry = h.getLevel().registryAccess().registryOrThrow(Registries.BLOCK);
         h.assertTrue(registry.containsKey(id), "Block exists: " + id);
         Block block = registry.get(id);

         for (String key : state.getCompound("Properties").getAllKeys()) {
            Property<? extends Comparable<?>> property = (Property<? extends Comparable<?>>)block.getStateDefinition().getProperty(key);
            h.assertTrue(property != null && property.getValue(state.getCompound("Properties").getString(key)).isPresent(), "Valid state: " + id + "/" + key);
         }
      }

      BlockPos origin = h.absolutePos(new BlockPos(12, 1, 12));
      StructurePlaceSettings settings = new StructurePlaceSettings();
      h.assertTrue(template.placeInWorld(h.getLevel(), origin, origin, settings, RandomSource.create(42L), 2), "Actual template placement succeeds: " + name);
      JsonArray entry = data.getAsJsonArray("entry");
      JsonArray goal = data.getAsJsonArray("goal");

      for (JsonArray at : new JsonArray[]{entry, goal}) {
         BlockPos p = origin.offset(at.get(0).getAsInt(), at.get(1).getAsInt(), at.get(2).getAsInt());
         h.assertTrue(
            h.getLevel()
               .noCollision(
                  new AABB(
                     (double)p.getX() + 0.2, (double)p.getY(), (double)p.getZ() + 0.2, (double)p.getX() + 0.8, (double)p.getY() + 1.8, (double)p.getZ() + 0.8
                  )
               ),
            "Player-sized clearance at entrance and destination"
         );
      }

      if (name.equals("gate")) {
         StructurePlaceSettings turned = new StructurePlaceSettings().setRotation(rotation);
         BlockPos second = origin.offset(52, 0, 25);
         h.assertTrue(template.placeInWorld(h.getLevel(), second, second, turned, RandomSource.create(42L), 2), "Rotated mountain gate places correctly");
      }

      h.assertTrue(raw.getList("entities", 10).isEmpty(), "Architecture sample does not create mobs or bosses");
      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 200
   )
   public static void mountainGate(GameTestHelper h) {
      sample(h, "gate", Rotation.CLOCKWISE_90);
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 200
   )
   public static void courtyard(GameTestHelper h) {
      sample(h, "courtyard", Rotation.NONE);
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 200
   )
   public static void mainHall(GameTestHelper h) {
      sample(h, "main_hall", Rotation.NONE);
   }
}
