package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.Util;

final class StarScreen extends AbstractContainerScreen<StarMenu> {
    private static final int[] X={264,248,206,198,164,131,98}, Y={23,54,52,23,31,51,46};
    StarScreen(StarMenu m,Inventory inv,Component title){super(m,inv,title);imageWidth=290;imageHeight=218;}
    protected void renderLabels(GuiGraphics g,int x,int y){}
    private void text(GuiGraphics g,String s,int x,int y,int color){g.drawString(font,s,leftPos+x,topPos+y,color,false);}
    private boolean over(int i,double x,double y){return Math.abs(x-leftPos-X[i])<10 && Math.abs(y-topPos-Y[i])<10;}
    protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        int l=leftPos,t=topPos,r=menu.rank(),k=menu.kind();
        menu.expanded=menu.sync.get(5)==1;
        int glow=k==1?0xffdf93:0x77e6ff;
        JadeUi u=new JadeUi(g,font,1);
        u.frame(l,t,290,218);
        g.fillGradient(l+5,t+5,l+285,t+123,0xff111b36,0xff081724);
        for(int i=0;i<75;i++)u.rect(l+82+i*29%198,t+9+i*i*17%64,1,1,0x324760);
        text(g,"内 功 心 法",11,11,JadeUi.GOLD);
        text(g,k==0?"放入心法":k==1?"剑心诀":"沧海诀",13,55,glow);
        for(int i=0;i<7;i++){
            int a=l+X[i],b=t+Y[i];
            boolean ready=i==r&&menu.ready();
            if(i>0)for(int n=6;n<40;n++)
                u.rect(a+(X[i-1]-X[i])*n/45,b+(Y[i-1]-Y[i])*n/45,1,1,i<r?glow:0x43536e);
            if(ready)u.diamond(a,b,8+(int)(2*Math.sin(Util.getMillis()/180.)),0x855e30);
            if(i<r||ready){
                u.rect(a-7,b,15,1,glow);u.rect(a,b-7,1,15,glow);
            }
            u.diamond(a,b,4,i<r?glow:ready?0xffbc45:0x425777);
            u.diamond(a,b,2,i<r||ready?0xffffff:0x151f38);
            g.drawCenteredString(font,InnerArts.STARS[i],a,b+(i==0||i==3||i==4?-15:9),i<r?glow:ready?0xffdc70:0x96a8c7);
        }
        for(var slot:menu.slots)if(slot.isActive()){
            u.rect(l+slot.x-1,t+slot.y-1,18,18,0x476265);
            u.rect(l+slot.x,t+slot.y,16,16,0x0b191f);
        }
        int end=InnerArts.LIMIT[Math.min(7,r+1)], start=InnerArts.LIMIT[r];
        text(g,k==0?"可装备剑心诀或沧海诀":r==7?"七星圆满":(r==0?"未入门  ":"第"+r+"重  ")+(menu.xp()/10)+" / "+end+"   "+menu.sync.get(4)/10.0+" /秒",12,77,glow);
        u.meter(l+13,t+90,154,r==7?1:(menu.xp()/10.-start)/(end-start),glow);
        text(g,k==0?"同时只能运转一本心法":k==1?"暴击 "+InnerArts.BODY[r]+"%  暴伤 +"+InnerArts.CRIT[r]+"%  体魄 +"+InnerArts.BODY[r]:
            "灵力 +"+InnerArts.POOL[r]+"%  回复 +"+InnerArts.REGEN[r]+"%",12,103,JadeUi.IVORY);
        if(menu.ready()){
            if(menu.expanded){
                text(g,(r<4?"灵石":"二阶灵石")+" ×"+InnerArts.COST[r],177,80,JadeUi.GOLD);
                u.rect(l+185,t+99,85,17,0x31524f);
                text(g,"点亮 · "+InnerArts.STARS[r],199,103,menu.inputs.getItem(1).getCount()==InnerArts.COST[r]?0xffdf93:0x93a7a6);
            }else text(g,"点击高亮星宿突破",186,91,JadeUi.GOLD);
        }else if(k>0 && r<7)text(g,"下一星 · "+InnerArts.STARS[r],192,92,JadeUi.MUTED);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(ClientSetup.STATUS.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    public boolean mouseClicked(double x,double y,int button){
        if(menu.getCarried().isEmpty() && menu.ready() && button==0 && minecraft.gameMode!=null){
            int r=menu.rank();
            if(over(r,x,y)){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,10+r);return true;}
            if(menu.expanded && menu.inputs.getItem(1).getCount()==InnerArts.COST[r] && x-leftPos>=185 && x-leftPos<270 && y-topPos>=99 && y-topPos<116){
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,r);return true;
            }
        }
        return super.mouseClicked(x,y,button);
    }
    public void render(GuiGraphics g,int x,int y,float dt){
        renderBackground(g);super.render(g,x,y,dt);renderTooltip(g,x,y);
        for(int i=0;i<7;i++)if(over(i,x,y)){
            int n=i+1;
            String bonus=menu.kind()==1?"暴击 "+InnerArts.BODY[n]+"% · 暴伤 +"+InnerArts.CRIT[n]+"% · 体魄 +"+InnerArts.BODY[n]:
                menu.kind()==2?"灵力 +"+InnerArts.POOL[n]+"% · 回复 +"+InnerArts.REGEN[n]+"%":"请先装备心法";
            g.renderComponentTooltip(font,java.util.List.of(Component.literal(InnerArts.STARS[i]+" · "+InnerArts.LIMIT[n]+" 熟练度"),
                Component.literal(bonus),Component.literal((i<4?"灵石":"二阶灵石")+" ×"+InnerArts.COST[i])),x,y);
        }
    }
}
