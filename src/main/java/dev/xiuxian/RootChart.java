package dev.xiuxian;

import net.minecraft.network.chat.Component;

/** Five nodes in the generating cycle. Coordinates are in scaled GUI pixels. */
final class RootChart {
    private static final String CYCLE = "金水木火土";
    private static final int[] INK = {0xffdb77, 0x67baff, 0x77eaae, 0xff8265, 0xdca472};
    private static final int[] X = {0, 35, 22, -22, -35};
    private static final int[] Y = {-37, -11, 30, 30, -11};

    static String current() {
        var state = ClientState.foundation;
        return state == null || ClientState.level <= 0 ? "" : state.roots().replace("、", "");
    }

    static void draw(JadeUi ui, int x, int y) {
        String roots = current();
        ui.frame(x-50,y-67,101,134);
        ui.label(Component.literal("五 行 灵 根"),x,y-60,76,JadeUi.GOLD,true);
        for (int i=0; i<5; i++) {
            int next=(i+1)%5;
            boolean lit=roots.indexOf(CYCLE.charAt(i))>=0;
            line(ui,x,y,x+X[i],y+Y[i],lit ? tint(INK[i],.65) : 0x274442);
            line(ui,x+X[i],y+Y[i],x+X[next],y+Y[next],0x54736a);
            line(ui,x+X[i]/2,y+Y[i]/2,x+X[next]/2,y+Y[next]/2,0x385851);
        }
        ui.diamond(x,y,9,0x122826);
        ui.diamond(x,y,6,roots.isEmpty()?0x465f59:JadeUi.GOLD);
        ui.diamond(x,y,5,0x153531);
        ui.diamond(x,y,2,roots.isEmpty()?0x465f59:JadeUi.IVORY);
        for (int i=0; i<5; i++) {
            int a=x+X[i], b=y+Y[i];
            boolean lit=roots.indexOf(CYCLE.charAt(i))>=0;
            int color=lit ? INK[i] : 0x526860;
            ui.diamond(a,b,13,lit?tint(color,.37):0x142c2b);
            ui.diamond(a,b,11,color);
            ui.diamond(a,b,10,lit?tint(color,.24):0x102221);
            ui.label(Component.literal(CYCLE.substring(i,i+1)),a,b-4,11,lit?color:0x738884,true);
            if (lit) ui.diamond(a,b-11,1,JadeUi.IVORY);
        }
        String caption = ClientState.foundation==null ? "同步中" : roots.isEmpty() ? "尚未觉醒"
            : SpiritRoots.GRADES[ClientState.foundation.grade()]+" · "+roots.length()+" 灵根";
        ui.label(Component.literal(caption),x,y+51,87,roots.isEmpty()?JadeUi.MUTED:JadeUi.GOLD,true);
    }

    private static int tint(int c,double k) {
        return ((int)((c>>16)*k)<<16) | ((int)(((c>>8)&255)*k)<<8) | (int)((c&255)*k);
    }

    private static void line(JadeUi ui,int x,int y,int a,int b,int color) {
        int steps=Math.max(Math.abs(a-x),Math.abs(b-y));
        for (int i=0;i<=steps;i++)
            ui.rect(x+Math.round((a-x)*i/(float)steps),y+Math.round((b-y)*i/(float)steps),1,1,color);
    }
}
