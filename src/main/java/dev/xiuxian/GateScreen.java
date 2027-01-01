package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class GateScreen extends AbstractContainerScreen<GateMenu>{
    private Button confirm;
    GateScreen(GateMenu m,Inventory inv,Component title){
        super(m,inv,title);imageWidth=194;imageHeight=181;
    }
    protected void init(){
        super.init();
        confirm=addRenderableWidget(JadeButton.of(Component.literal("确认突破"),b->{
            if(menu.ready()&&minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        }).bounds(leftPos+52,topPos+70,90,19).build());
    }
    protected void renderLabels(GuiGraphics g,int x,int y){}
    protected void renderBg(GuiGraphics g,float dt,int x,int y){
        int l=leftPos,t=topPos;
        g.fill(l,t,l+194,t+181,0xffb99555);
        g.fill(l+1,t+1,l+193,t+180,0xff102425);
        g.drawCenteredString(font,title,l+97,t+7,0xfff5d38c);
        g.drawCenteredString(font,"按住 Shift 点击放入 · 关闭退回",l+97,t+18,0xffb5d6cb);
        for(var slot:menu.slots){
            int a=l+slot.x,b=t+slot.y;
            g.fill(a-1,b-1,a+17,b+17,0xff41635b);
            g.fill(a,b,a+16,b+16,0xff0a1519);
        }
        for(int i=menu.prepaid?1:0;i<=menu.herbs;i++){
            int a=l+menu.slotX(i);
            g.drawCenteredString(font,i==0?(menu.layer==9?"筑基丹":"聚气丹"):""+menu.roots.charAt(i-1)+(menu.layer==9?"魄":""),a+8,t+29,0xffffd98b);
            if(menu.materials.getItem(i).isEmpty()){
                g.renderItem(new ItemStack(menu.expected(i)),a,t+40);
                g.fill(a,t+40,a+16,t+56,0xad0a1519);
            }
            int n=menu.materials.getItem(i).getCount();
            g.drawCenteredString(font,n+"/"+menu.needed(i),a+8,t+59,n==menu.needed(i)?0xff71eabb:0xffefd5a1);
        }
    }
    public void render(GuiGraphics g,int x,int y,float dt){
        renderBackground(g);
        confirm.active=menu.ready();
        super.render(g,x,y,dt);
        renderTooltip(g,x,y);
        for(int i=menu.prepaid?1:0;i<=menu.herbs;i++)if(menu.materials.getItem(i).isEmpty()&&isHovering(menu.slotX(i),40,16,16,x,y))
            g.renderTooltip(font,new ItemStack(menu.expected(i)),x,y);
    }
}
