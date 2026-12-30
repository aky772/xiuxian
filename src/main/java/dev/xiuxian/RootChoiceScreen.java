package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class RootChoiceScreen extends Screen {
    private int selected=-1;
    RootChoiceScreen(){super(Component.literal("灵根觉醒"));}
    public boolean shouldCloseOnEsc(){return false;}
    public boolean isPauseScreen(){return false;}
    protected void init(){
        int x=width/2,y=height/2;
        for(int i=0;i<3;i++){
            int index=i;
            addRenderableWidget(Button.builder(Component.literal("选择"),b->selected=index).bounds(x+90,y-65+i*52,52,20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("确认灵根 · 永久绑定"),b->{
            if(selected>=0)CombatSkillKeys.send(0,selected,"");
        }).bounds(x-78,y+80,156,20).build());
    }
    public void tick(){
        if(!TrainingBar.client.contains("Option0"))onClose();
    }
    public void render(GuiGraphics g,int mx,int my,float dt){
        renderBackground(g);
        int x=width/2,y=height/2;
        String hover=""; int rank=0;
        g.fill(x-155,y-107,x+155,y+107,0xf0091c21);
        g.drawCenteredString(font,"灵 根 觉 醒    ·    悬停查看灵根命理",x,y-98,0xffefd29b);
        for(int i=0;i<3;i++){
            String opt=TrainingBar.client.getString("Option"+i);
            if(opt.length()<2)continue;
            int grade=opt.charAt(0)-48,top=y-80+52*i;
            String r=opt.substring(1);
            boolean over=mx>=x-149 && mx<x+149 && my>=top && my<top+48;
            if(over){hover=r;rank=grade;}
            g.fill(x-149,top,x+149,top+48,selected==i?0xff26524d:over?0xff204144:0xff142d32);
            g.fill(x-149,top,x-147,top+48,selected==i?0xffffd783:0xff478681);
            g.drawString(font,r+"灵根",x-141,top+5,0xffb0f5de);
            g.drawString(font,SpiritRoots.gradeText(grade),x-141,top+17,new int[]{0xfff4f4ef,0xff92df99,0xffd9aeff,0xffffcf56}[grade]);
            var lines=font.split(Component.literal(SpiritRoots.description(r)),222);
            for(int j=0;j<Math.min(2,lines.size());j++)g.drawString(font,lines.get(j),x-141,top+28+9*j,0xffc4d1ce);
        }
        super.render(g,mx,my,dt);
        RootLore.show(g,font,width,mx,my,hover,rank);
    }
}

