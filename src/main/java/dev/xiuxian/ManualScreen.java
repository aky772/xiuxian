package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;

public class ManualScreen extends JadeScreen {
    private int page;
    public ManualScreen() { super(Component.translatable("screen.xiuxian.manuals")); }
    @Override public boolean isPauseScreen() { return false; }
    private List<String> learned() {
        var state=ClientState.foundation;
        return state == null || state.known().isEmpty() ? List.of() : List.of(state.known().split(","));
    }
    @Override protected void init() {
        super.init();
        populate();
    }
    private void populate() {
        clearWidgets();
        int x=width/2,y=height/2;
        var ids=learned();
        page=Math.max(0,Math.min(page,Math.max(0,(ids.size()-1)/5)));
        for(int i=page*5;i<Math.min(ids.size(),page*5+5);i++) {
            String id=ids.get(i); var manual=ManualDefinition.find(id); if(manual==null)continue;
            action(Component.literal(manual.name()+" · "+(manual.sword()?"剑修":"术修")+(manual.foundation()?"":" · 1—"+manual.coverage())),
                x-138,y-43+(i%5)*23,276,20,()->Cultivation.CHANNEL.sendToServer(new CultivationFoundation.Select(id)));
        }
        action(Component.literal("上一页"),x-138,y+80,34,20,()->{page--;populate();}).active=page>0;
        action(Component.translatable("gui.back"),x-95,y+80,190,20,this::onClose);
        action(Component.literal("下一页"),x+104,y+80,34,20,()->{page++;populate();}).active=(page+1)*5<ids.size();
    }
    @Override public void onClose() { leave(new ClientSetup.StatusScreen()); }
    @Override void drawHover(GuiGraphics g,int mx,int my){
        var state=ClientState.foundation;
        if(state!=null && Math.abs(mx-width/2)<138 && my>=height/2-91 && my<height/2-65)
            RootLore.show(g,font,width,mx,my,state.roots().replace("、",""),state.grade());
    }
    @Override void drawPanel(GuiGraphics g) {
        int x=width/2,y=height/2;
        ui.frame(x-151,y-112,302,224);
        ui.label(title,x,y-100,184,JadeUi.GOLD,true);
        ui.label(Component.literal((page+1)+" / "+Math.max(1,(learned().size()+4)/5)),x+108,y-100,50,JadeUi.MUTED,true);
        var state=ClientState.foundation;
        if(state!=null) {
            ui.label(Component.translatable("message.xiuxian.roots",state.roots(),Component.translatable("roots.xiuxian.grade_"+state.grade())),x,y-88,276,JadeUi.JADE,true);
            ui.label(Component.literal(SpiritRoots.description(state.roots().replace("、",""))),x,y-76,276,JadeUi.MUTED,true);
            var manual=ManualDefinition.find(state.active());
            ui.label(Component.translatable("message.xiuxian.manual_active",manual==null?Component.translatable("manual.xiuxian.tier_"+ClientState.technique):Component.literal(manual.name())),x,y-63,276,JadeUi.IVORY,true);
        }
        ui.rect(x-138,y-51,276,1,0x35534f);
        if(learned().isEmpty()) ui.label(Component.translatable("screen.xiuxian.no_manuals"),x,y+10,276,JadeUi.MUTED,true);
    }
}

