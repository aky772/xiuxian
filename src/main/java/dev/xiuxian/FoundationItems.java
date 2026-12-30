package dev.xiuxian;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

public final class FoundationItems {
   public static final Map<String, RegistryObject<Item>> MANUALS = new LinkedHashMap<>();
   public static final RegistryObject<Item> BLANK = Xiuxian.ITEMS.register("blank_manual", () -> new Item(new Properties()));
   public static final RegistryObject<Item> TESTER = Xiuxian.ITEMS
      .register(
         "root_testing_stone",
         () -> new Item(new Properties().stacksTo(1)) {
               @Override
               public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
                  if (player instanceof ServerPlayer server) {
                     CultivationFoundation.ensure(server);
                     CompoundTag tag = CultivationFoundation.data(player);
                     player.displayClientMessage(
                        Component.translatable(
                           "message.xiuxian.roots",
                           String.join("、", CultivationFoundation.roots(player)),
                           Component.translatable("roots.xiuxian.grade_" + tag.getInt("Grade"))
                        ),
                        false
                     );
                     Cultivation.sync(server);
                  }

                  return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
               }
            }
      );

   public static void register() {
   }

   static {
      for (ManualDefinition definition : ManualDefinition.ALL) {
         MANUALS.put(definition.id(), Xiuxian.ITEMS.register(definition.id(), () -> new FoundationItems.ManualItem(definition)));
      }
   }

   static class ManualItem extends Item {
      final ManualDefinition manual;

      ManualItem(ManualDefinition manual) {
         super(manual.foundation() ? new Properties().stacksTo(1).rarity(Rarity.RARE) : new Properties());
         this.manual = manual;
      }

      @Override
      public boolean isFoil(ItemStack stack) {
         return this.manual.foundation() || super.isFoil(stack);
      }

      @Override
      public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
         ItemStack stack = player.getItemInHand(hand);
         if (player instanceof ServerPlayer server) {
            SpellManuals.open(server, this.manual.id(), hand);
         }

         return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
      }
   }
}
