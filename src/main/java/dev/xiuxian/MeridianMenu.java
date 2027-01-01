package dev.xiuxian;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraftforge.network.NetworkHooks;

final class MeridianMenu extends AbstractContainerMenu {
    final Player owner;
    final SimpleContainerData values=new SimpleContainerData(9);
    private boolean offer;
    static void open(ServerPlayer p){open(p,false);}
    static void open(ServerPlayer p,boolean admission){
        if(!p.isAlive()||p.isSpectator()||p.containerMenu!=p.inventoryMenu)return;
        NetworkHooks.openScreen(p,new SimpleMenuProvider((id,inv,user)->new MeridianMenu(id,inv,admission),Component.literal("修行属性")),b->b.writeByte(0));
    }
    MeridianMenu(int id,Inventory inv,FriendlyByteBuf buf){
        super(Xiuxian.MERIDIANS.get(),id);
        owner=inv.player;
        if(buf!=null)buf.readByte();
        addDataSlots(values);
        refresh();
    }
    MeridianMenu(int id,Inventory inv,boolean admission){
        this(id,inv,null);
        offer=admission;
        refresh();
    }
    @Override public void removed(Player p){
        offer=false;
        refresh();
        super.removed(p);
    }
    static int earned(int qi,int foundation){
        return qi+2*(qi/3)+(foundation>0?5+foundation-1+4*(foundation/3):0);
    }
    static int total(Player p){
        if(!Cultivation.initiated(p))return 0;
        int f=GoldenCore.active(p)?9:RealmProgression.layer(p);
        return earned(f>0?9:Cultivation.progress(p).level(),f);
    }
    static int points(Player p,int i){return Math.max(0,InnerArts.data(p).getInt("Meridian"+i));}
    boolean choice(Player p){return offer&&SectMembership.current(p)!=null&&!InnerArts.data(p).getBoolean("InnerClaimed");}
    void refresh(){
        if(!(owner instanceof ServerPlayer))return;
        int left=total(owner);
        for(int i=0;i<5;i++){int v=points(owner,i);values.set(i,v);left-=v;}
        values.set(5,Math.max(0,left));
        values.set(6,choice(owner)?1:0);
        int rank=InnerArts.active(owner,1);
        values.set(7,InnerArts.BODY[rank]);values.set(8,InnerArts.CRIT[rank]);
    }
    public boolean stillValid(Player p){return p==owner&&p.isAlive()&&!p.isSpectator();}
    public ItemStack quickMoveStack(Player p,int index){return ItemStack.EMPTY;}
    public boolean clickMenuButton(Player p,int id){
        if(!(p instanceof ServerPlayer sp)||!stillValid(p))return false;
        refresh();
        var data=InnerArts.data(p);
        if(id>=0&&id<5&&values.get(5)>0&&(id!=1||points(p,1)<20)){
            data.putInt("Meridian"+id,points(p,id)+1);
            CultivationFoundation.save(p,data);
        }else if((id==5||id==6)&&choice(p)){
            offer=false;
            data.putBoolean("InnerClaimed",true);
            CultivationFoundation.save(p,data);
            SectMembership.give(sp,new ItemStack((id==5?InnerArts.SWORD:InnerArts.MANA).get()));
        }else return false;
        refresh();broadcastChanges();return true;
    }
}
