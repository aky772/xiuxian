package dev.xiuxian;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraftforge.network.NetworkHooks;
import java.util.*;

final class GateMenu extends AbstractContainerMenu {
    final SimpleContainer materials=new SimpleContainer(6);
    final String roots;
    final int herbs;
    final int count;
    final int layer;
    final boolean prepaid;
    private final Player owner;
    static int amount(int n){return switch(n){case 1->10;case 2->5;case 3->3;case 4->2;case 5->1;default->0;};}
    static Item herb(char element){
        for(var kind:HerbKind.values())if(QiTraining.element(kind).equals(""+element))return Xiuxian.HERB_ITEMS.get(kind).get();
        return Items.AIR;
    }
    static void open(ServerPlayer p){
        if(!(QiTraining.gate(p)||FoundationBreakthrough.eligible(p))||SpiritRoots.pending(p)||p.isSpectator()||!p.isAlive()||p.containerMenu!=p.inventoryMenu)return;
        int level=Cultivation.progress(p).level();
        if(level==9 && FoundationBreakthrough.medicine(p))level=10;
        final int code=level;
        String roots=SpiritRoots.roots(p);
        if(amount(roots.length())==0)return;
        NetworkHooks.openScreen(p,new SimpleMenuProvider((id,inv,user)->new GateMenu(id,inv,code,roots),Component.literal("炼气 · "+Math.min(code,9)+" 层突破")),
            b->{b.writeVarInt(code);b.writeUtf(roots);});
    }
    GateMenu(int id,Inventory inv,FriendlyByteBuf buf){this(id,inv,buf.readVarInt(),buf.readUtf(5));}
    GateMenu(int id,Inventory inv,int layer,String roots){
        super(Xiuxian.GATE_MENU.get(),id);
        prepaid=layer==10;this.layer=Math.min(layer,9);this.roots=roots;owner=inv.player;
        herbs=layer>=6?roots.length():0;count=amount(herbs);
        for(int i=prepaid?1:0;i<=herbs;i++){
            final int index=i;
            addSlot(new Slot(materials,i,slotX(i),40){
                public boolean mayPlace(ItemStack s){return s.is(expected(index));}
                public int getMaxStackSize(){return needed(index);}
            });
        }
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)
            addSlot(new Slot(inv,9+row*9+col,17+18*col,97+row*18));
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,17+18*i,155));
    }
    int slotX(int i){return 89-15*herbs+i*30;}
    int needed(int i){return i==0?1:count;}
    Item expected(int i){if(layer==9)return i==0?FoundationContent.PILL.get():Souls.qi(roots.charAt(i-1));
        return i==0?CultivationResources.PILL.get():herb(roots.charAt(i-1));}
    boolean ready(){
        for(int i=prepaid?1:0;i<=herbs;i++){
            ItemStack s=materials.getItem(i);
            if(!s.is(expected(i))||s.getCount()!=needed(i))return false;
        }
        return true;
    }
    public boolean stillValid(Player p){
        return owner==p && p.isAlive()&&!p.isSpectator()&&(p.level().isClientSide ||
            ((layer==9?FoundationBreakthrough.eligible(p)&&prepaid==FoundationBreakthrough.medicine(p):QiTraining.gate(p))&&Cultivation.progress(p).level()==layer&&SpiritRoots.roots(p).equals(roots)&&amount(roots.length())>0));
    }
    public boolean clickMenuButton(Player player,int id){
        if(id!=0||!(player instanceof ServerPlayer p)||!stillValid(p)||!ready())return false;
        if(layer==9){
            if(!prepaid&&!FoundationBreakthrough.takeMedicine(p))return false;
            if(!FoundationBreakthrough.attempt(p,0))return false;
        } else QiTraining.promote(p,layer);
        for(int i=prepaid?1:0;i<=herbs;i++)materials.removeItem(i,needed(i));
        p.closeContainer();
        return true;
    }
    public void removed(Player p){
        super.removed(p);
        if(!p.level().isClientSide)clearContainer(p,materials);
    }
    public ItemStack quickMoveStack(Player p,int index){
        if(index<0||index>=slots.size())return ItemStack.EMPTY;
        Slot slot=slots.get(index);
        ItemStack s=slot.getItem(),original=s.copy();
        if(s.isEmpty())return ItemStack.EMPTY;
        int inputs=herbs+(prepaid?0:1);
        if(index<inputs){
            if(!moveItemStackTo(s,inputs,slots.size(),true))return ItemStack.EMPTY;
        }else{
            for(int i=0;i<inputs;i++)if(slots.get(i).mayPlace(s)){
                slots.get(i).safeInsert(s);
                break;
            }
            if(s.getCount()==original.getCount())return ItemStack.EMPTY;
        }
        if(s.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,s);
        return original;
    }
}
