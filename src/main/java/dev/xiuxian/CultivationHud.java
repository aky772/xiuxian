package dev.xiuxian;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;

final class CultivationHud {
    private static long shown, last;
    private static float initial, health;
    private static int level, realm;
    private static boolean full;
    private static double mana, displayedMana, displayedProgress;
    static void reset() { last=0; shown=0; initial=0; }
    static void draw(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        var mc=Minecraft.getInstance();
        var p=mc.player;
        var state=ClientState.foundation;
        if(p==null || state==null || RealmView.layer()==0 || !p.isAlive() || p.isSpectator()) {
            reset();
            return;
        }
        if(mc.options.hideGui || mc.options.renderDebug || mc.screen!=null) return;
        long now=Util.getMillis();
        double ratio=ClientState.required>0?(double)ClientState.points/ClientState.required:0;
        boolean nextFull=ratio>=1;
        boolean promoted=level!=RealmView.layer() || realm!=RealmView.realm();
        if(last==0 || promoted || p.getHealth()<health || state.mana()<mana
                || (mana<state.maximum() && state.mana()>=state.maximum()) || nextFull!=full) {
            initial=last==0?0:HudMotion.visibility(now-shown,initial);
            shown=now;
        }
        displayedMana=last==0?state.mana():HudMotion.approach(displayedMana,state.mana(),now-last);
        displayedProgress=last==0 || promoted?ratio:HudMotion.approach(displayedProgress,ratio,now-last);
        last=now;
        level=RealmView.layer();
        realm=RealmView.realm();
        mana=state.mana();
        health=p.getHealth();
        full=nextFull;
        float alpha=HudMotion.visibility(now-shown,initial);
        if(alpha<.02f) return;
        int y=9-Math.round(4*(1-alpha));
        var ui=new JadeUi(g,mc.font,alpha*.94f);
        ui.frame(9,y,148,50);
        ui.cloud(94,y+12,1,0x41736a);
        ui.diamond(20,y+11,4,JadeUi.GOLD);
        ui.diamond(20,y+11,1,0x15302d);
        ui.label(RealmView.title(),28,y+7,62,JadeUi.IVORY,false);
        ui.label(Component.literal((int)Math.min(100,ratio*100)+"%"),132,y+7,34,JadeUi.JADE,true);
        ui.meter(17,y+19,132,displayedProgress,JadeUi.JADE);
        ui.label(Component.translatable("screen.xiuxian.mana",(int)mana,(int)state.maximum()),17,y+28,132,JadeUi.WATER,false);
        ui.meter(17,y+39,132,state.maximum()>0?displayedMana/state.maximum():0,JadeUi.WATER);
    }
}
