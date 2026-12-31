package dev.xiuxian;

import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="xiuxian")
public final class ForgingGuide {
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("xiuxian")
            .then(Commands.literal("forging_guide").executes(ctx ->
                GuideBook.give(ctx.getSource().getPlayerOrException())?1:0)));
    }
}
