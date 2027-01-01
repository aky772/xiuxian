package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;

@GameTestHolder("qi_test")
@PrefixGameTestTemplate(false)
public class StarTests {
    static ServerPlayer player(GameTestHelper h){
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"StarTest"));
        Cultivation.initiate(p);SpiritRoots.choose(p,0);
        CultivationFoundation.learn(p,"basic_sword");
        return p;
    }
    @GameTest(template="empty")
    public static void stars(GameTestHelper h){
        var p=player(h);
        var menu=new StarMenu(1,p.getInventory(),null);
        menu.getSlot(0).set(new ItemStack(InnerArts.SWORD.get()));
        float hp=p.getMaxHealth();
        h.assertTrue(InnerArts.speed(p)==12 && !menu.clickMenuButton(p,10),"locked star");
        for(int i=0;i<901;i++)InnerArts.tick(p);
        menu.broadcastChanges();
        h.assertTrue(menu.ready() && menu.xp()==10800 && menu.clickMenuButton(p,10),"first star ready");
        h.assertTrue(!menu.getSlot(1).mayPlace(new ItemStack(Items.DIRT)) && !menu.clickMenuButton(p,0),"missing stones");
        menu.getSlot(1).set(new ItemStack(InnerArts.material(0),2));
        h.assertTrue(!menu.getSlot(0).mayPickup(p) && menu.clickMenuButton(p,0) && !menu.clickMenuButton(p,0),"single payment");
        h.assertTrue(p.getMaxHealth()==hp+2 && menu.inputs.getItem(1).isEmpty(),"body");
        menu.getSlot(0).set(new ItemStack(InnerArts.MANA.get()));
        h.assertTrue(menu.rank()==0 && menu.xp()==0 && p.getMaxHealth()==hp,"independent paths");
        menu.getSlot(0).set(new ItemStack(InnerArts.SWORD.get()));
        var reopen=new StarMenu(2,p.getInventory(),null);
        h.assertTrue(reopen.kind()==1 && reopen.rank()==1 && reopen.xp()==10800,"persistent book");
        FoundationTestPill.complete(p);
        h.assertTrue(InnerArts.speed(p)==150,"foundation IX");
        int seconds=0;
        for(int r=1;r<7;r++){
            while(InnerArts.points(p,1)<InnerArts.LIMIT[r+1]*10 && seconds<3601){InnerArts.tick(p);seconds++;}
            h.assertTrue(reopen.clickMenuButton(p,r+10),"select "+r);
            reopen.getSlot(1).set(new ItemStack(InnerArts.material(r),InnerArts.COST[r]));
            h.assertTrue(reopen.clickMenuButton(p,r),"submit "+r);
        }
        h.assertTrue(seconds==3528 && reopen.rank()==7 && reopen.xp()==540000,"full hour minus first star");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void progression(GameTestHelper h){
        var p=player(h);
        FoundationTestPill.complete(p);
        RealmProgression.save(p,new CultivationProgress(1,0));
        h.assertTrue(Cultivation.cultivationRate(p)>0,"foundation breathing");
        for(int r:new int[]{3,6}){
            Cultivation.addProgress(p,1000000);
            h.assertTrue(RealmProgression.layer(p)==r && RealmPills.gate(p) && !RealmPills.cross(p),"gate at "+r);
            p.getInventory().add(new ItemStack((r==3?RealmPills.YIN:RealmPills.YANG).item.get()));
            h.assertTrue(RealmPills.cross(p) && RealmProgression.layer(p)==r+1 && !RealmPills.cross(p),"promote "+r);
        }
        Cultivation.addProgress(p,1000000);
        CultivationFoundation.restoreMana(p,1000);
        h.assertTrue(!GoldenCore.attempt(p,false,0)&&!GoldenCore.attempt(p,true,0),"unity mandatory");
        p.getInventory().add(new ItemStack(RealmPills.UNITY.item.get()));
        h.assertTrue(GoldenCore.attempt(p,true,79)&&GoldenCore.active(p),"core");
        var menu=new StarMenu(3,p.getInventory(),null);
        menu.getSlot(0).set(new ItemStack(InnerArts.MANA.get()));
        double mana=CultivationFoundation.maxMana(p);
        int seconds=0;
        for(int r=0;r<7;r++){
            while(InnerArts.points(p,2)<InnerArts.LIMIT[r+1]*10 && seconds<901){InnerArts.tick(p);seconds++;}
            h.assertTrue(menu.clickMenuButton(p,10+r),"mana star");
            menu.getSlot(1).set(new ItemStack(InnerArts.material(r),InnerArts.COST[r]));
            h.assertTrue(menu.clickMenuButton(p,r),"mana material");
        }
        h.assertTrue(seconds==900 && CultivationFoundation.maxMana(p)==mana*1.5,"15 minute mastery");
        h.assertTrue(InnerArts.speed(p)==600 && Cultivation.cultivationRate(p)==0,"core rate");
        QiTraining.gain(p,"金0",8,4);
        h.assertTrue(GoldenCore.progress(p).points()>0,"active skill");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void recipes(GameTestHelper h){
        var p=player(h);
        FoundationTestPill.complete(p);
        for(var f:RealmPills.values()){
            var c=new AlchemyEntity(p.blockPosition(),Alchemy.FURNACE.get().defaultBlockState());
            c.setLevel(h.getLevel());
            c.setItem(1,new ItemStack(Xiuxian.HERB_ITEMS.get(f.base).get(),f.main));
            c.setItem(6,new ItemStack(f.b.block.get(),f.count));
            c.setItem(7,new ItemStack(f.a.block.get(),f.count));
            h.assertTrue(!c.start(p),"no fuel");
            c.setItem(4,new ItemStack(Items.COAL));
            h.assertTrue(c.start(p) && !c.start(p) && c.pending.is(f.item.get()) && c.isEmpty(),"recipe "+f.title);
            h.assertTrue(c.chance==.85 && c.totalTicks==300,"brew rate");c.chance=1;c.elapsed=299;
            AlchemyEntity.tick(h.getLevel(),c.getBlockPos(),c.getBlockState(),c);
            h.assertTrue(c.getItem(5).is(f.item.get()),"output");
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void foundationSkill(GameTestHelper h){
        var p=player(h);
        FoundationTestPill.complete(p);
        RealmProgression.save(p,new CultivationProgress(7,0));
        CultivationFoundation.learn(p,"basic_sword_foundation");
        CultivationFoundation.data(p).putInt("SpellPages_basic_sword",8);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
        h.assertTrue(FoundationCombat.cast(p,3) && RealmProgression.progress(p).points()>0,"guard earns progress");
        int earned=RealmProgression.progress(p).points();
        h.assertTrue(!FoundationCombat.cast(p,3) && RealmProgression.progress(p).points()==earned,"cooldown no award");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void returnStone(GameTestHelper h){
        var p=player(h);
        var m=new StarMenu(9,p.getInventory(),null);
        p.getInventory().setItem(9,new ItemStack(InnerArts.SWORD.get()));
        m.quickMoveStack(p,2);
        h.assertTrue(m.kind()==1 && p.getInventory().getItem(9).isEmpty(),"insert book");
        InnerArts.data(p).putInt("StarXP1",10800);
        h.assertTrue(m.clickMenuButton(p,10),"open");
        p.getInventory().setItem(10,new ItemStack(InnerArts.material(0),5));
        m.quickMoveStack(p,3);
        h.assertTrue(m.getSlot(1).getItem().getCount()==2,"only required amount");
        m.removed(p);
        h.assertTrue(p.getInventory().countItem(InnerArts.material(0))==5 && InnerArts.rank(p,1)==0,"return on cancel");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void daily(GameTestHelper h){
        var p=player(h);
        for(int pct:new int[]{100,75,20,20})h.assertTrue(RealmRewards.next(p,"xuanyue",45)==pct,"daily "+pct);
        h.assertTrue(RealmRewards.boss(h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE,new net.minecraft.core.BlockPos(1,2,1)))==0,"ordinary mob");
        h.assertTrue(RealmRewards.next(p,"canglan",45)==100 && RealmRewards.next(p,"xuanyue",46)==100,"separate counters");
        h.succeed();
    }
}
