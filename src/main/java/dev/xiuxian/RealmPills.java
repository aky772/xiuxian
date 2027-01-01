package dev.xiuxian;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.Container;
import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.RegistryObject;

enum RealmPills {
    YIN("yin_pill","阴丹",HerbKind.TIDE,5,RareHerbs.DEW,RareHerbs.JADE,2),
    YANG("yang_pill","阳丹",HerbKind.SUN,5,RareHerbs.GOLD,RareHerbs.JADE,3),
    UNITY("unity_pill","混元丹",HerbKind.MARSH,10,RareHerbs.GOLD,RareHerbs.DEW,5);

    final String title;
    final HerbKind base;
    final RareHerbs a,b;
    final int main,count;
    final RegistryObject<Item> item;
    RealmPills(String id,String title,HerbKind base,int main,RareHerbs a,RareHerbs b,int count){
        this.title=title;this.base=base;this.main=main;this.a=a;this.b=b;this.count=count;
        item=Xiuxian.ITEMS.register(id,()->new Item(new Item.Properties().rarity(Rarity.RARE)));
    }
    static void register(){}
    static boolean secondary(ItemStack s) {
        return s.is(RareHerbs.DEW.block.get().asItem()) || s.is(RareHerbs.JADE.block.get().asItem()) || s.is(RareHerbs.GOLD.block.get().asItem());
    }
    static RealmPills recipe(Container c){
        if(!c.getItem(0).isEmpty() || !c.getItem(2).isEmpty() || !c.getItem(3).isEmpty())return null;
        for(var f:values())if(c.getItem(1).is(Xiuxian.HERB_ITEMS.get(f.base).get()))return f;
        return null;
    }
    boolean brew(AlchemyEntity c,Player p){
        if(c.getLevel()==null || c.getLevel().isClientSide || !FoundationBreakthrough.founded(p) ||
            !c.pending.isEmpty() || !c.getItem(5).isEmpty() || c.getItem(1).getCount()<main ||
            !(c.getItem(4).is(Items.COAL)||c.getItem(4).is(Items.CHARCOAL)))return false;
        var x=c.getItem(6);var y=c.getItem(7);
        var first=a.block.get().asItem();var second=b.block.get().asItem();
        if(x.getCount()<count||y.getCount()<count||!(x.is(first)&&y.is(second)||x.is(second)&&y.is(first)))return false;
        x.shrink(count);y.shrink(count);c.getItem(1).shrink(main);c.getItem(4).shrink(1);
        c.elapsed=0;c.totalTicks=300;c.chance=FormulaPage.rate(p);c.pending=new ItemStack(item.get());c.setChanged();
        return true;
    }
    static int ceiling(Player p,int level){
        var t=CultivationFoundation.data(p);
        if(level<=3 && !t.getBoolean("YinPassed"))return 3;
        if(level<=6 && !t.getBoolean("YangPassed"))return 6;
        return 9;
    }
    static boolean gate(Player p){
        if(!FoundationBreakthrough.founded(p)||GoldenCore.active(p))return false;
        var s=RealmProgression.progress(p);
        return s.level()<9 && s.level()==ceiling(p,s.level()) && s.full(RealmProgression.foundationBase());
    }
    static ItemStack find(Player p,RealmPills pill){
        for(var s:p.getInventory().items)if(s.is(pill.item.get()))return s;
        return p.getOffhandItem().is(pill.item.get())?p.getOffhandItem():ItemStack.EMPTY;
    }
    static boolean cross(ServerPlayer p) {
        if(!gate(p)||!p.isAlive()||p.isSpectator()||CultivationFoundation.coverage(p)<9)return false;
        var f=RealmProgression.layer(p)==3?YIN:YANG;
        var s=find(p,f);
        if(s.isEmpty()){p.sendSystemMessage(Component.literal("突破需要"+f.title+" ×1"));return false;}
        if(!p.getAbilities().instabuild)s.shrink(1);
        var t=CultivationFoundation.data(p);
        t.putBoolean(f==YIN?"YinPassed":"YangPassed",true);
        CultivationFoundation.save(p,t);
        Cultivation.reconcileManual(p);Cultivation.sync(p);return true;
    }
}
