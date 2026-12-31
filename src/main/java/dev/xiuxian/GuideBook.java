package dev.xiuxian;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public class GuideBook {
   static final net.minecraft.resources.ResourceLocation ID=new net.minecraft.resources.ResourceLocation("xiuxian","mortal");
   private static final String RECEIVED="xiuxian_mortal_received";

   public static ItemStack create() {
      return vazkii.patchouli.api.PatchouliAPI.get().getBookStack(ID).copy();
   }

   static boolean give(ServerPlayer player) {
      ItemStack book = create();
      if (book.isEmpty())return false;
      if (!player.getInventory().add(book) && player.drop(book, false) == null) {
         return false;
      } else {
         CompoundTag persistent = player.getPersistentData().getCompound("PlayerPersisted");
         persistent.putBoolean(RECEIVED, true);
         player.getPersistentData().put("PlayerPersisted", persistent);
         return true;
      }
   }

   static boolean needsBook(ServerPlayer player){
      return !player.getPersistentData().getCompound("PlayerPersisted").getBoolean(RECEIVED);
   }

   @SubscribeEvent
   public static void firstJoin(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player
         && Cultivation.GIVE_GUIDE_ON_FIRST_JOIN.get()
         && needsBook(player)) {
         give(player);
      }
   }

   @SubscribeEvent
   public static void commands(RegisterCommandsEvent event) {
      event.getDispatcher().register((LiteralArgumentBuilder)Commands.literal("xiuxian").then(Commands.literal("guide").executes(context -> {
         if (!give(((CommandSourceStack)context.getSource()).getPlayerOrException())) {
            ((CommandSourceStack)context.getSource()).sendFailure(Component.translatable("message.xiuxian.guide_failed"));
            return 0;
         } else {
            return 1;
         }
      })));
   }
}
