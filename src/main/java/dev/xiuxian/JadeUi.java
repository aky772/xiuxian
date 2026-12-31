package dev.xiuxian;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

record JadeUi(GuiGraphics g, Font font, float opacity) {
    static final int GOLD=0xf1d39b, JADE=0x83e4bf, WATER=0x8ddcf3, IVORY=0xf1f4df, MUTED=0xacc8bf;
    int ink(int rgb) { return (Math.round(255*opacity)<<24) | (rgb&0xffffff); }
    void rect(int x,int y,int w,int h,int rgb) {
        if (w>0 && h>0) g.fill(x,y,x+w,y+h,ink(rgb));
    }
    void diamond(int x,int y,int r,int rgb) {
        for(int i=-r;i<=r;i++) {
            int dx=r-Math.abs(i);
            rect(x-dx,y+i,2*dx+1,1,rgb);
        }
    }
    void frame(int x,int y,int w,int h) {
        rect(x,y,w,1,0x456c64);
        rect(x,y+h-1,w,1,0x456c64);
        rect(x,y,1,h,0x456c64);
        rect(x+w-1,y,1,h,0x456c64);
        g.fillGradient(x+1,y+1,x+w-1,y+h-1,ink(0x142f30),ink(0x091719));
        for(int a:new int[]{x,x+w-1}) for(int b:new int[]{y,y+h-1}) {
            rect(a==x?a:a-10,b,11,1,GOLD);
            rect(a,b==y?b:b-7,1,8,GOLD);
            diamond(a==x?a+3:a-3,b==y?b+3:b-3,1,0xb79b66);
        }
    }
    void cloud(int x,int y,int direction,int color){
        for(int i=0;i<3;i++){
            int dx=x+direction*(i*6);
            rect(dx-3,y-i,7,1,color);
            rect(dx-1,y-i-1,4,1,color);
        }
        rect(x+direction*5-8,y+2,17,1,color);
    }
    void meter(int x,int y,int width,double fraction,int color) {
        diamond(x-1,y+2,2,0xb29363);
        diamond(x+width,y+2,2,0xb29363);
        rect(x,y,width,5,0x30494a);
        int fill=(int)Math.round(width*Math.max(0,Math.min(1,fraction)));
        rect(x,y,fill,5,color);
        if(fill>1){
            rect(x,y+3,fill,2,0x326666);
            rect(x+fill-2,y,2,5,IVORY);
        }
        for(int i=1;i<4;i++) rect(x+width*i/4,y,1,2,0x24403c);
    }
    void label(Component msg,int x,int y,int limit,int color,boolean centered) {
        // Minecraft treats text alpha below four as opaque.
        if (opacity<.02f) return;
        int w=font.width(msg);
        float scale=Math.min(1f,(float)limit/Math.max(1,w));
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,msg,centered?-w/2:0,0,ink(color),false);
        g.pose().popPose();
    }
}
