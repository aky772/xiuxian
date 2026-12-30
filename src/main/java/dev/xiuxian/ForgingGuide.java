package dev.xiuxian;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class ForgingGuide {
   private static final String RECEIVED = "xiuxian_forging_guide_received";

   public static ItemStack create() {
      ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
      CompoundTag tag = book.getOrCreateTag();
      tag.putString("title", "炼器指南");
      tag.putString("author", "Xiuxian");
      ListTag pages = new ListTag();

      for (int page = 1; page <= 5; page++) {
         pages.add(StringTag.valueOf(Serializer.toJson(Component.translatable("guide.xiuxian.forging_" + page))));
      }

      tag.put("pages", pages);
      book.setHoverName(Component.translatable("guide.xiuxian.forging_title"));
      return book;
   }

   private static boolean give(ServerPlayer player) {
      ItemStack book = create();
      if (!player.getInventory().add(book) && player.drop(book, false) == null) {
         return false;
      } else {
         CompoundTag persisted = player.getPersistentData().getCompound("PlayerPersisted");
         persisted.putBoolean("xiuxian_forging_guide_received", true);
         player.getPersistentData().put("PlayerPersisted", persisted);
         return true;
      }
   }

   @SubscribeEvent
   public static void login(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player
         && Cultivation.GIVE_GUIDE_ON_FIRST_JOIN.get()
         && !player.getPersistentData().getCompound("PlayerPersisted").getBoolean("xiuxian_forging_guide_received")) {
         give(player);
      }
   }

   @SubscribeEvent
   public static void commands(RegisterCommandsEvent event) {
      event.getDispatcher()
         .register(
            (LiteralArgumentBuilder)Commands.literal("xiuxian")
               .then(Commands.literal("forging_guide").executes(context -> !give(((CommandSourceStack)context.getSource()).getPlayerOrException()) ? 0 : 1))
         );
   }
}
