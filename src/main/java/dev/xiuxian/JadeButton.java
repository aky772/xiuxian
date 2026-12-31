package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Shared jade controls for screens, containers and compact page selectors. */
final class JadeButton extends Button {
    private JadeButton(int x,int y,int w,int h,Component label,OnPress press){
        super(x,y,w,h,label,press,s->s.get());
    }
    static Layout of(Component label,OnPress press){return new Layout(label,press);}
    record Layout(Component label,OnPress press){
        JadeButton bounds(int x,int y,int w,int h){return new JadeButton(x,y,w,h,label,press);}
    }
    JadeButton build(){return this;}
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
        draw(new JadeUi(g,Minecraft.getInstance().font,1),this);
    }
    static void drawArrow(GuiGraphics g,int x,int y,int w,int h,boolean left,boolean focus){
        var ui=new JadeUi(g,Minecraft.getInstance().font,1);
        int mid=y+h/2,d=left?-1:1,cx=x+w/2;
        int color=focus?JadeUi.GOLD:JadeUi.JADE;
        ui.rect(x+1,y,w-2,h,0x0c2e2e);
        ui.rect(x,y+1,w,h-2,0x0c2e2e);
        ui.rect(x+2,y,w-4,1,0xba9b64);
        ui.rect(x+2,y+h-1,w-4,1,0xba9b64);
        for(int i=-3;i<=3;i++)ui.rect(cx+d*(4-Math.abs(i)),mid+i,1,1,color);
        ui.rect(cx-4,mid,9,1,color);
        ui.diamond(cx-d*4,mid,1,color);
    }
    static void draw(JadeUi ui,Button button){
        int x=button.getX(),y=button.getY(),w=button.getWidth(),h=button.getHeight(),mid=y+h/2;
        boolean focus=button.active&&button.isHoveredOrFocused();
        int trim=!button.active?0x49615a:focus?JadeUi.GOLD:0x77baa8;
        int ink=!button.active?0x89a29b:focus?0xffe6af:JadeUi.IVORY;
        ui.rect(x+2,y,w-4,h,trim);
        ui.rect(x,y+2,w,h-4,trim);
        ui.rect(x+1,y+1,w-2,h-2,0x081b1e);
        ui.g().fillGradient(x+2,y+2,x+w-2,y+h-2,ui.ink(!button.active?0x223033:focus?0x376456:0x214944),
            ui.ink(focus?0x163930:0x0b2426));
        String text=button.getMessage().getString();
        int direction=switch(text){case "<","‹","←","上一页"->-1;case ">","›","→","下一页"->1;default->0;};
        if(direction!=0){
            int cx=x+w/2;
            for(int i=-4;i<=4;i++)ui.rect(cx+direction*(3-Math.abs(i)),mid+i,2,1,ink);
            ui.rect(cx-6,mid,13,1,ink);
            ui.diamond(cx-direction*6,mid,2,trim);
        }else{
            if(w>=46){
                ui.diamond(x+6,mid,2,trim);ui.diamond(x+w-7,mid,2,trim);
                ui.rect(x+6,mid,1,1,0x152e2c);ui.rect(x+w-7,mid,1,1,0x152e2c);
            }
            ui.label(button.getMessage(),x+w/2,mid-4,Math.max(5,w-(w>=46?20:6)),ink,true);
        }
    }
}
