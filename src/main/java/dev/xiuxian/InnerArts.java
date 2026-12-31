package dev.xiuxian;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.RegistryObject;

final class InnerArts {
    static final RegistryObject<Item> SWORD = book("sword_heart");
    static final RegistryObject<Item> MANA = book("spirit_ocean");
    static final String[] STARS = {"天枢","天璇","天玑","天权","玉衡","开阳","摇光"};
    static final int[] LIMIT = {0,1080,3240,7560,14040,23760,36720,54000};
    static final int[] COST = {2,4,6,8,2,4,6};
    static final int[] BODY = {0,2,4,6,8,10,12,15};
    static final int[] CRIT = {0,5,10,15,20,25,30,40};
    static final int[] POOL = {0,5,10,15,20,30,40,50};
    static final int[] REGEN = {0,5,10,15,20,25,35,50};

    static void register() {}
    static RegistryObject<Item> book(String id) {
        return Xiuxian.ITEMS.register(id,()->new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    }
    static int kind(ItemStack s) { return s.is(SWORD.get()) ? 1 : s.is(MANA.get()) ? 2 : 0; }
    static Item material(int rank) {
        return rank<4 ? CultivationResources.STONE.get() : CultivationResources.STONE_2.get();
    }
    static CompoundTag data(Player p) {return CultivationFoundation.data(p);}
    static int rank(Player p,int k) {return Math.max(0,Math.min(7,data(p).getInt("StarRank"+k)));}
    static int active(Player p,int k) {return data(p).getInt("StarBook")==k ? rank(p,k) : 0;}
    static int points(Player p,int k) {return data(p).getInt("StarXP"+k);}
    // Fixed-point tenths per second. Only realm progression affects this rate.
    static int speed(Player p) {
        if(!Cultivation.initiated(p)||SpiritRoots.pending(p)) return 0;
        if(GoldenCore.active(p)) return 600;
        int level=GoldenCore.cumulativeLayer(p);
        return switch(level) {case 16->60;case 17->100;case 18->150;default->10+2*level;};
    }
    static void equip(ServerPlayer p,ItemStack book) {
        var t=data(p);
        t.put("StarStack",book.save(new CompoundTag()));
        t.putInt("StarBook",kind(book));
        CultivationFoundation.save(p,t);
        Cultivation.applyAttributes(p);
        t.putDouble("Mana",CultivationFoundation.mana(p));
        CultivationFoundation.save(p,t);
        Cultivation.sync(p);
    }
    static void tick(ServerPlayer p) {
        int k=data(p).getInt("StarBook");
        if(k==0||p.isSpectator()) return;
        int r=rank(p,k);
        if(r==7 || points(p,k)>=LIMIT[r+1]*10)return;
        var t=data(p);
        int next=Math.min(LIMIT[r+1]*10,points(p,k)+speed(p));
        t.putInt("StarXP"+k,next);
        CultivationFoundation.save(p,t);
        if(next==LIMIT[r+1]*10) p.displayClientMessage(net.minecraft.network.chat.Component.literal("✦ "+STARS[r]+" 已就绪 · K → 内功"),true);
    }
    static float swordDamage(ServerPlayer p,float amount) {
        int r=active(p,1);
        return r>0 && p.getRandom().nextInt(100)<BODY[r] ? amount*(1.5f+CRIT[r]/100f) : amount;
    }
}
