package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class MeridianScreen extends AbstractContainerScreen<MeridianMenu>{
    static final String[] NAMES={"剑气伤害","暴击率","暴击伤害","法术伤害","元素效能"};
    static final String[] STEP={"+1","+5%","+10%","+1","+5%"};
    final JadeButton[] buttons=new JadeButton[7];
    MeridianScreen(MeridianMenu m,Inventory inv,Component title){super(m,inv,title);imageWidth=274;imageHeight=212;}
    protected void init(){
        super.init();
        for(int i=0;i<7;i++){
            final int id=i;
            buttons[i]=addRenderableWidget(JadeButton.of(Component.literal(i<5?STEP[i]:i==5?"剑心诀":"沧海诀"),
                b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id))
                .bounds(leftPos+(i<5?209:101+(i-5)*79),topPos+(i<5?33+25*i:182),i<5?49:73,18).build());
        }
    }
    protected void renderLabels(GuiGraphics g,int x,int y){}
    protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        int l=leftPos,t=topPos;
        var v=menu.values;
        g.fill(l,t,l+274,t+212,0xffaf965a);
        g.fillGradient(l+1,t+1,l+273,t+211,0xff163936,0xff081624);
        g.drawString(font,"修 行 属 性",l+15,t+12,0xffefd299,false);
        g.drawString(font,"可用点数  "+v.get(5),l+188,t+12,0xff94f0ce,false);
        int rate=Math.min(100,v.get(1)*5+v.get(7)),extra=v.get(2)*10+v.get(8);
        String[] shown={"+"+v.get(0),rate+"%",(100+extra)+"%","+"+v.get(3),(100+5*v.get(4))+"%"};
        for(int i=0;i<5;i++){
            int y=t+31+i*25;
            g.fill(l+10,y,l+264,y+22,0x55396965);
            g.drawString(font,NAMES[i],l+17,y+7,0xffe4eddc,false);
            g.drawString(font,v.get(i)+" 点",l+85,y+7,0xff95b8b9,false);
            g.drawString(font,shown[i],l+143,y+7,0xffffdb93,false);
        }
        g.drawString(font,"法术暴击 "+rate*7/10.0+"%    暴伤 "+(100+extra*7/10.0)+"%    穿甲 50%",l+15,t+161,0xff9bdfd2,false);
        g.drawString(font,v.get(6)>0?"择一·关闭即弃":"剑气与法术显示加点增量 · 按 Esc 退出",l+15,t+187,0xffdcc18c,false);
    }
    public void render(GuiGraphics g,int x,int y,float delta){
        for(int i=0;i<5;i++)buttons[i].active=menu.values.get(5)>0&&(i!=1||menu.values.get(1)<20);
        buttons[5].visible=buttons[6].visible=menu.values.get(6)>0;
        renderBackground(g);super.render(g,x,y,delta);
    }
}
