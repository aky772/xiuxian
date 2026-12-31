package dev.xiuxian;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.button.GuiButtonBookArrow;

@Mod.EventBusSubscriber(modid="xiuxian",value=Dist.CLIENT)
public final class JadeBookNavigation {
    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event){
        if(!(event.getScreen() instanceof GuiBook book)||!GuideBook.ID.equals(book.book.id))return;
        for(var listener:List.copyOf(event.getListenersList())){
            if(!(listener instanceof GuiButtonBookArrow arrow))continue;
            event.removeListener(arrow);
            event.addListener(new GuiButtonBookArrow(book,arrow.getX(),arrow.getY(),arrow.left){
                @Override public void renderWidget(GuiGraphics g,int mx,int my,float partial){
                    JadeButton.drawArrow(g,getX(),getY(),getWidth(),getHeight(),left,isHoveredOrFocused());
                    if(isHoveredOrFocused())book.setTooltip(getMessage());
                }
            });
        }
    }
}
