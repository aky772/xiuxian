package dev.xiuxian;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class JadeScreen extends Screen {
    private long opened, closing;
    private float exitAlpha;
    private Screen destination;
    JadeUi ui;
    JadeScreen(Component title) { super(title); }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() {
        opened=Util.getMillis();
        closing=0;
        destination=null;
    }
    protected final void leave(Screen next) {
        if(closing!=0) return;
        closing=Util.getMillis();
        exitAlpha=HudMotion.ease(closing-opened,200);
        destination=next;
    }
    @Override public void onClose() { leave(null); }
    @Override public void tick() {
        if (closing!=0 && Util.getMillis()-closing>=140 && minecraft.screen==this)
            minecraft.setScreen(destination);
    }
    @Override public final void render(GuiGraphics g,int mx,int my,float partial) {
        long now=Util.getMillis();
        float alpha=closing==0?HudMotion.ease(now-opened,200):exitAlpha*(1-HudMotion.ease(now-closing,140));
        ui=new JadeUi(g,font,alpha);
        g.fill(0,0,width,height,(Math.round(alpha*140)<<24)|0x030c10);
        drawPanel(g);
        super.render(g,mx,my,partial);
        if(acceptsInput()) drawHover(g,mx,my);
    }
    void drawHover(GuiGraphics g,int mx,int my) {}
    abstract void drawPanel(GuiGraphics g);
    protected boolean acceptsInput() { return closing==0 && Util.getMillis()-opened>=100; }
    Button action(Component label,int x,int y,int w,int h,Runnable click) {
        return addRenderableWidget(new Button(x,y,w,h,label,b -> {
            if(acceptsInput()) click.run();
        },supplier -> supplier.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
                boolean focus=active && isHoveredOrFocused();
                int edge=!active?0x354849:focus?JadeUi.GOLD:0x589688;
                int left=getX(),top=getY();
                ui.rect(left,top,w,h,edge);
                ui.rect(left+1,top+1,w-2,h-2,!active?0x182627:focus?0x275447:0x163b37);
                if(focus) ui.diamond(left+6,top+h/2,2,JadeUi.GOLD);
                ui.label(getMessage(),left+w/2,top+(h-8)/2,w-20,
                    !active?0x869895:focus?JadeUi.GOLD:JadeUi.IVORY,true);
            }
        });
    }
}

