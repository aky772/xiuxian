package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class RealmScreen extends JadeScreen {
    private final Screen parent;
    private Button normal, assisted;
    private int lock;
    RealmScreen(Screen parent) { super(text("path")); this.parent = parent; }
    private static Component text(String key, Object... args) {
        return Component.translatable("realm.xiuxian." + key, args);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { leave(parent); }
    @Override protected void init() {
        super.init();
        int x = width/2, y = height/2;
        normal = action(text("try"),x-140,y+57,137,20,()->send(false));
        assisted = action(text("aid"),x+3,y+57,137,20,()->send(true));
        action(Component.translatable("gui.back"),x-54,y+83,108,20,this::onClose);
        normal.active = assisted.active = false;
    }
    private void send(boolean pill) {
        if (lock > 0) return;
        lock = 20;
        if(RealmView.realm()==0 && (ClientState.level==3||ClientState.level==6)) CombatSkillKeys.send(4,0,"");
        else if (RealmView.realm()==0) Cultivation.CHANNEL.sendToServer(new FoundationBreakthrough.Attempt());
        else if (RealmView.realm()==1) Cultivation.CHANNEL.sendToServer(new GoldenCore.Attempt(pill));
    }
    @Override public void tick() { super.tick(); if (lock > 0) lock--; }

    private void line(GuiGraphics g, Component msg, int y, int color) {
        ui.label(msg,width/2,height/2+y,278,color,true);
    }
    @Override void drawPanel(GuiGraphics g) {
        int x=width/2, y=height/2, realm=RealmView.realm();
        int current = ClientState.level == 0 ? -1 : realm;
        var state = ClientState.foundation;
        var manual = state == null ? null : ManualDefinition.find(state.active());
        boolean complete = manual == null ? ClientState.technique > 0 : manual.coverage() == 9;
        boolean capped = realm == 2;
        boolean full = RealmView.layer() == 9 && ClientState.required > 0 && ClientState.points >= ClientState.required;
        boolean energy = state != null && state.mana() >= GoldenCore.COST;
        boolean hasPill = !GoldenCore.pill(minecraft.player).isEmpty();
        int gold=JadeUi.GOLD, jade=JadeUi.JADE, dim=JadeUi.MUTED;
        ui.frame(x-151,y-112,302,224);
        line(g,title,-102,gold);
        ui.rect(x-112,y-80,224,2,0x38594e);
        if(current>0) ui.rect(x-112,y-80,56*current,2,jade);
        for (int i=0;i<5;i++) {
            int cx=x-112+i*56;
            int color=i==current?gold:i<current?jade:i>2?0x7b9089:dim;
            ui.diamond(cx,y-79,i==current?7:4,color);
            ui.diamond(cx,y-79,i==current?5:2,0x102425);
            if(i<=current) ui.diamond(cx,y-79,i==current?3:2,color);
            ui.label(RealmView.name(i),cx,y-68,52,color,true);
        }

        double fraction = ClientState.required==0?0:Math.min(1,(double)ClientState.points/ClientState.required);
        line(g,text("progress",RealmView.title(),ClientState.points,ClientState.required,(int)(fraction*100)),-49,jade);
        ui.meter(x-137,y-35,274,fraction,jade);
        line(g,text("perk_"+realm),-22,dim);
        var foundation=FoundationBreakthrough.client;
        boolean free=lock==0 && !minecraft.player.isSpectator() && foundation.weakness()==0;
        normal.visible=!capped;
        assisted.visible=realm==1;
        normal.setX(realm==0?x-68:x-140);
        normal.active=assisted.active=false;
        Component hint;
        if(realm==0) {
            line(g,Component.translatable("foundation.xiuxian.chance",(int)Math.round(foundation.chance()*100)),-5,gold);
            line(g,text("foundation_risk"),11,dim);
            hint=current<0?text("init"):foundation.weakness()>0?
                Component.translatable("foundation.xiuxian.weak_time",(foundation.weakness()+19)/20):
                !foundation.full()?text("train"):text(foundation.medicine()?"protected":"medicine");
            normal.active=free && foundation.full() && foundation.medicine();
            boolean gate=(ClientState.level==3 || ClientState.level==6) && fraction>=1;
            normal.setMessage(gate?Component.literal("放入突破材料"):text("try"));
            if(gate){
                normal.active=free;
                hint=Component.literal(ClientState.level==3?"聚气丹 ×1":"聚气丹 ×1 · 每种灵根对应草药 ×"+GateMenu.amount(state==null?0:state.roots().replace("、","").length()));
            }
        } else if (!capped) {
            line(g,text("target",RealmView.name(2),GoldenCore.COST,GoldenCore.chance(false),GoldenCore.chance(true)),-5,gold);
            line(g,text("risk"),11,dim);
            hint=ClientState.rest>0?text("rest",ClientState.rest):!complete?text("book"):!full?text("train"):
                !energy?text("mana"):text(hasPill?"ready":"no_pill");
            normal.active=free && full && complete && energy && ClientState.rest==0;
            assisted.active=normal.active && hasPill;
        } else {
            line(g,text("future"),2,gold);
            hint=full?text("cap"):!complete?text("book"):text("core_train");
        }
        line(g,hint,33,jade);
    }
}
