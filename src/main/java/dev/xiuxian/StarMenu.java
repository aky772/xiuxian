package dev.xiuxian;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraftforge.network.NetworkHooks;

final class StarMenu extends AbstractContainerMenu {
    final SimpleContainer inputs=new SimpleContainer(2);
    final Player owner;
    final ContainerData sync=new SimpleContainerData(6);
    boolean expanded;
    static void open(ServerPlayer p) {
        if(p.containerMenu!=p.inventoryMenu || !p.isAlive() || p.isSpectator())return;
        NetworkHooks.openScreen(p,new SimpleMenuProvider((id,inv,user)->new StarMenu(id,inv,null),Component.literal("内功心法")),b->b.writeByte(0));
    }
    StarMenu(int id,Inventory inv,FriendlyByteBuf buf) {
        super(Xiuxian.STAR_MENU.get(),id);
        owner=inv.player;
        if(buf!=null)buf.readByte();
        if(owner instanceof ServerPlayer) inputs.setItem(0,ItemStack.of(InnerArts.data(owner).getCompound("StarStack")));
        addSlot(new Slot(inputs,0,24,31){
            public boolean mayPlace(ItemStack s){return InnerArts.kind(s)>0 && inputs.getItem(1).isEmpty();}
            public boolean mayPickup(Player p){return inputs.getItem(1).isEmpty();}
            public int getMaxStackSize(){return 1;}
        });
        addSlot(new Slot(inputs,1,228,76){
            public boolean isActive(){return sync.get(5)==1 && ready();}
            public boolean mayPlace(ItemStack s){return isActive() && s.is(InnerArts.material(rank()));}
            public int getMaxStackSize(){return ready()?InnerArts.COST[rank()]:0;}
        });
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)
            addSlot(new Slot(inv,9+row*9+col,64+18*col,134+row*18));
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,64+18*i,192));
        addDataSlots(sync);
        if(owner instanceof ServerPlayer p) {
            refresh();
            inputs.addListener(c->{
                var book=c.getItem(0);
                if(!ItemStack.matches(book,ItemStack.of(InnerArts.data(p).getCompound("StarStack")))) {
                    expanded=false;
                    InnerArts.equip(p,book);
                    refresh();
                }
            });
        }
    }
    void refresh(){
        int k=InnerArts.kind(inputs.getItem(0)),xp=InnerArts.points(owner,k);
        sync.set(0,k);sync.set(1,InnerArts.rank(owner,k));
        sync.set(2,xp&32767);sync.set(3,xp>>15);
        sync.set(4,InnerArts.speed(owner));
        sync.set(5,expanded?1:0);
    }
    @Override public void broadcastChanges(){if(owner instanceof ServerPlayer)refresh();super.broadcastChanges();}
    int kind(){return sync.get(0);}
    int rank(){return sync.get(1);}
    int xp(){return sync.get(2)+(sync.get(3)<<15);}
    boolean ready(){return kind()>0 && rank()<7 && xp()>=InnerArts.LIMIT[rank()+1]*10;}
    public boolean stillValid(Player p){return p==owner && p.isAlive() && !p.isSpectator();}
    public boolean clickMenuButton(Player player,int id) {
        if(!(player instanceof ServerPlayer p)|| !stillValid(p))return false;
        refresh();
        if(!ready()||kind()!=InnerArts.data(p).getInt("StarBook")||!Cultivation.initiated(p)||SpiritRoots.pending(p))return false;
        if(id==10+rank()){expanded=true;refresh();return true;}
        int r=rank(),k=kind();
        var mat=inputs.getItem(1);
        if(!expanded || id!=r || !mat.is(InnerArts.material(r)) || mat.getCount()!=InnerArts.COST[r])return false;
        inputs.removeItem(1,InnerArts.COST[r]);
        var t=InnerArts.data(p);
        t.putInt("StarRank"+k,r+1);
        CultivationFoundation.save(p,t);
        expanded=false;
        refresh();
        Cultivation.applyAttributes(p);
        Cultivation.sync(p);
        p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,1,1);
        return true;
    }
    public ItemStack quickMoveStack(Player p,int i){
        if(i<0||i>=slots.size())return ItemStack.EMPTY;
        Slot slot=slots.get(i);
        if(!slot.mayPickup(p))return ItemStack.EMPTY;
        var s=slot.getItem();
        var old=s.copy();
        if(i<2){
            if(!moveItemStackTo(s,2,slots.size(),true))return ItemStack.EMPTY;
        }else{
            int target=InnerArts.kind(s)>0?0:1;
            if(target==1 && sync.get(5)==0)return ItemStack.EMPTY;
            if(!slots.get(target).mayPlace(s))return ItemStack.EMPTY;
            slots.get(target).safeInsert(s);
            if(old.getCount()==s.getCount())return ItemStack.EMPTY;
        }
        if(s.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,s);
        return old;
    }
    public void removed(Player p){
        super.removed(p);
        if(p instanceof ServerPlayer server){
            var mat=inputs.removeItemNoUpdate(1);
            if(!mat.isEmpty()){
                if(!p.isAlive()||server.hasDisconnected())p.drop(mat,false);
                else p.getInventory().placeItemBackInInventory(mat);
            }
        }
    }
}
