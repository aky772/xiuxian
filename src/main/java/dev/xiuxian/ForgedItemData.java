package dev.xiuxian;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.registries.ForgeRegistries;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class ForgedItemData {
   private static final String KEY = "XiuxianForged";

   private ForgedItemData() {
   }

   public static boolean isInfused(ItemStack stack) {
      return !materials(stack).isEmpty();
   }

   public static List<String> materials(ItemStack stack) {
      CompoundTag data = stack.getTagElement("XiuxianForged");
      if (data == null) {
         return List.of();
      } else {
         List<String> result = new ArrayList<>();

         for (Tag tag : data.getList("Materials", 8)) {
            String id = tag.getAsString();
            if (ForgingRules.materialLayer(id) > 0 && !result.contains(id)) {
               result.add(id);
            }
         }

         return result.stream().sorted().toList();
      }
   }

   public static int tier(ItemStack stack) {
      CompoundTag data = stack.getTagElement("XiuxianForged");
      return data == null ? 0 : Math.max(0, Math.min(3, data.getInt("Tier")));
   }

   public static ItemStack infuse(ItemStack original, String materialId) {
      ItemStack result = original.copyWithCount(1);
      CompoundTag data = result.getOrCreateTagElement("XiuxianForged");
      if (data.getBoolean("GeneratedName") && !data.getString("GeneratedNameJson").equals(Serializer.toJson(result.getHoverName()))) {
         data.putBoolean("GeneratedName", false);
      }

      List<String> materials = new ArrayList<>(materials(result));
      if (!materials.contains(materialId) && materials.size() < 2) {
         materials.add(materialId);
         materials.sort(String::compareTo);
         int maxLayer = materials.stream().mapToInt(ForgingRules::materialLayer).max().orElse(1);
         ListTag list = new ListTag();
         materials.forEach(id -> list.add(StringTag.valueOf(id)));
         data.put("Materials", list);
         data.putInt("Tier", ForgingRules.qualityTier(maxLayer));
         if (!data.getBoolean("GeneratedName") && !result.hasCustomHoverName()) {
            data.putBoolean("GeneratedName", true);
         }

         if (data.getBoolean("GeneratedName")) {
            updateGeneratedName(result, materials);
         }

         return result;
      } else {
         return ItemStack.EMPTY;
      }
   }

   private static void updateGeneratedName(ItemStack stack, List<String> materials) {
      ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
      String path = key == null ? "" : key.getPath();
      String preset = presetName(path, materials);
      if (!preset.isEmpty()) {
         stack.setHoverName(Component.translatable("forging.xiuxian.name." + preset));
         stack.getOrCreateTagElement("XiuxianForged").putString("GeneratedNameJson", Serializer.toJson(stack.getHoverName()));
      } else {
         Component base = Component.translatable(key == null ? stack.getDescriptionId() : "item." + key.getNamespace() + "." + key.getPath());
         Component first = materialName(materials.get(0));
         Component name = materials.size() == 1
            ? Component.translatable("forging.xiuxian.forged_name_one", base, first)
            : Component.translatable("forging.xiuxian.forged_name_two", base, first, materialName(materials.get(1)));
         stack.setHoverName(name);
         stack.getOrCreateTagElement("XiuxianForged").putString("GeneratedNameJson", Serializer.toJson(name));
      }
   }

   private static String presetName(String equipment, List<String> materials) {
      if (equipment.equals("spirit_gold_sword") && materials.contains("curved_tusk")) {
         return materials.contains("rockhide_plate") ? "heavy_rock_fang_sword" : "rock_fang_sword";
      } else if (equipment.equals("spirit_gold_sword") && materials.containsAll(List.of("wind_feather", "eagle_talon"))) {
         return "windfeather_returning_sword";
      } else if (equipment.equals("spirit_gold_boots") && materials.contains("wind_feather")) {
         return "falling_cloud_boots";
      } else {
         return equipment.equals("spirit_gold_chestplate") && materials.contains("rockhide_plate") ? "rockhide_chestplate" : "";
      }
   }

   public static Component materialName(String id) {
      Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("xiuxian", id));
      return item == null ? Component.literal(id) : Component.translatable(item.getDescriptionId());
   }

   @SubscribeEvent
   public static void tooltip(ItemTooltipEvent event) {
      ItemStack stack = event.getItemStack();
      List<String> materials = materials(stack);
      if (!materials.isEmpty()) {
         event.getToolTip().add(Component.translatable("forging.xiuxian.quality", ForgingRules.qualityName(tier(stack))));
         ForgingRules.Slot slot = ForgingRules.slot(stack);

         for (String id : materials) {
            event.getToolTip().add(Component.translatable("forging.xiuxian.infused_material", materialName(id)));
            if (slot != null) {
               event.getToolTip().add(Component.translatable(ForgingRules.effectKey(id, slot)));
            }
         }
      }
   }
}
