package dev.xiuxian;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;

@GameTestHolder("qi_test")
@PrefixGameTestTemplate(false)
public class QiTrainingTests {
    @GameTest(template="empty")
    public static void tabs(GameTestHelper h){CreativeTabGameTests.tabIsVisibleOnFirstPageAndContainsModItems(h);}
    @GameTest(template="empty")
    public static void materials(GameTestHelper h){
        for(int n=1;n<=5;n++){
            var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"RootTest"+n));
            Cultivation.initiate(p);
            SpiritRoots.choose(p,0);
            var data=CultivationFoundation.data(p);
            String r="金木水火土".substring(0,n);
            SpiritRoots.set(data,"1"+r);
            data.putBoolean("HerbGate3",true);
            CultivationFoundation.save(p,data);
            Cultivation.save(p,new CultivationProgress(6,Cultivation.progressBase()*6));
            GateMenu gate=new GateMenu(1,p.getInventory(),6,r);
            int need=new int[]{0,10,5,3,2,1}[n];
            h.assertTrue(gate.count==need&&gate.herbs==n,"cost"+n);
            p.getInventory().setItem(9,new ItemStack(gate.expected(1),need+1));
            gate.quickMoveStack(p,n+1);
            h.assertTrue(gate.materials.getItem(1).getCount()==need && p.getInventory().getItem(9).getCount()==1,"shift limit");
            gate.removed(p);
            h.assertTrue(p.getInventory().countItem(gate.expected(1))==need+1,"refund");
            p.getInventory().clearContent();
            gate=new GateMenu(2,p.getInventory(),6,r);
            for(int i=1;i<=n;i++)gate.materials.setItem(i,new ItemStack(gate.expected(i),need));
            h.assertTrue(!gate.clickMenuButton(p,0)&&gate.materials.getItem(1).getCount()==need,"pill missing");
            gate.materials.setItem(0,new ItemStack(CultivationResources.PILL.get()));
            gate.materials.getItem(1).shrink(1);
            h.assertTrue(!gate.clickMenuButton(p,0)&&!gate.materials.getItem(0).isEmpty(),"short");
            gate.materials.setItem(1,new ItemStack(gate.expected(1),need));
            h.assertTrue(gate.clickMenuButton(p,0)&&!gate.clickMenuButton(p,0)&&gate.materials.isEmpty(),"consume once");
        }
        for(var m:ManualDefinition.ALL)h.assertTrue(m.coverage()==9 && !m.id().contains("fragment"),"complete");
        var elements=new java.util.HashSet<String>();
        for(var type:Beasts.TYPES.values())elements.add(MobAffinity.of(type.get()));
        h.assertTrue(elements.containsAll(java.util.List.of("金","木","水","火","土","")),"beast types");
        h.assertTrue(MobAffinity.of(Beasts.TYPES.get(BeastKind.WOLF).get()).isEmpty(),"neutral wolf");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void skills(GameTestHelper h){
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"SkillCheck"));
        Cultivation.initiate(p);
        SpiritRoots.choose(p,0);
        var t=CultivationFoundation.data(p);
        SpiritRoots.set(t,"3火");
        CultivationFoundation.save(p,t);
        h.assertTrue(Math.abs(SpiritRoots.damage(p,"金")-.77)<.0001 && Math.abs(SpiritRoots.damage(p,"火")-1.21)<.0001,"fire");
        h.assertTrue(CultivationFoundation.learn(p,"dark_water"),"unrestricted water");
        var water=CombatSkills.byId("manual:dark_water:0");
        var other=CombatSkills.byId("manual:dark_water:1");
        TrainingBar.equip(p,2,other.id());
        h.assertTrue(CultivationFoundation.data(p).getString("Bar2").isEmpty(),"slot limit");
        for(int i=0;i<80;i++)QiTraining.gain(p,"水0",8,4);
        h.assertTrue(CultivationFoundation.learn(p,"basic_sword"),"switch");
        h.assertTrue(TrainingBar.allowed(p,water)&&!TrainingBar.allowed(p,other),"mastery");
        h.assertTrue(CultivationFoundation.data(p).getString("Bar0").equals(water.id()) && CultivationFoundation.data(p).getString("Bar1").isEmpty(),"retain");
        CultivationFoundation.restoreMana(p,100);
        h.assertTrue(!TrainingBar.cast(p,other),"unlearned cast");
        h.assertTrue(TrainingBar.cast(p,water),"cross book cast");
        h.assertTrue(CultivationFoundation.mana(p)==92,"cost");
        h.assertTrue(CultivationFoundation.learn(p,"piercing_sword"),"dash");
        h.assertTrue(CultivationFoundation.learn(p,"basic_sword"),"return");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        h.assertTrue(TrainingBar.cast(p,CombatSkills.byId("manual:basic_sword:0")),"stab");
        h.assertTrue(!TrainingBar.cast(p,CombatSkills.byId("manual:basic_sword:0")),"cooldown");
        for(String family:TrainingBar.BOOKS) h.assertTrue(CultivationFoundation.learn(p,family),"all books");
        h.assertTrue(CombatSkills.ALL.stream().filter(TrainingBar::basic).count()==13,"13 skills");
        for(int i=0;i<5;i++)h.assertTrue(TrainingBar.size(i)==new int[]{2,4,5,6,7}[i],"slots");
        h.assertTrue(ManualDefinition.find("wind")==null && ManualDefinition.find("ice_water")==null,"retired");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void qiGates(GameTestHelper h) {
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"QiCheck"));
        CultivationFoundation.ensure(p);
        Cultivation.initiate(p);
        h.assertTrue(SpiritRoots.pending(p),"options");
        SpiritRoots.choose(p,1);
        var saved=SpiritRoots.roots(p);
        SpiritRoots.choose(p,0);
        h.assertTrue(saved.equals(SpiritRoots.roots(p)) && !SpiritRoots.pending(p),"locked");
        CultivationFoundation.learn(p,"basic_sword");
        var gradeData=CultivationFoundation.data(p);
        gradeData.putInt("Grade",0);
        CultivationFoundation.save(p,gradeData);
        for(int g=0;g<3;g++)h.assertTrue(SpiritRoots.upgrade(p,g),"upgrade");
        h.assertTrue(!SpiritRoots.upgrade(p,2)&&saved.equals(SpiritRoots.roots(p)),"grade cap");
        h.assertTrue(Cultivation.progressBase()==267,"base");
        h.assertTrue(QiTraining.factor(49)==1 && QiTraining.factor(50)==1.1 && QiTraining.factor(80)==1.2 && QiTraining.factor(100)==1.3,"tiers");
        for(int i=0;i<200;i++) QiTraining.gain(p,"test",1,1);
        h.assertTrue(QiTraining.multiplier(p,"test")==1.1,"quarter casts");
        int before=Cultivation.progress(p).points();
        QiTraining.quest(p);
        h.assertTrue(Cultivation.progress(p).level()==2 && Cultivation.progress(p).points()==before+300-267,"quest");
        for(int level:new int[]{3,6}) {
            Cultivation.addProgress(p,Integer.MAX_VALUE);
            h.assertTrue(QiTraining.gate(p)&&Cultivation.progress(p).level()==level,"gate"+level);
            GateMenu gate=new GateMenu(1,p.getInventory(),level,saved);
            h.assertTrue(!gate.ready(),"empty");
            gate.materials.setItem(0,new ItemStack(CultivationResources.PILL.get()));
            if(level==6){
                gate.materials.setItem(1,new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.QI).get(),gate.count));
                h.assertTrue(!gate.ready(),"wrong herb");
                for(int i=1;i<=gate.herbs;i++)gate.materials.setItem(i,new ItemStack(gate.expected(i),gate.count));
            }
            h.assertTrue(gate.ready() && gate.clickMenuButton(p,0) && gate.materials.isEmpty() && Cultivation.progress(p).level()==level+1,"breakthrough");
        }
        Cultivation.addProgress(p,Integer.MAX_VALUE);
        h.assertTrue(!FoundationBreakthrough.attempt(p,0),"pill required");
        h.assertTrue(FoundationBreakthrough.takeMedicine(p)&&FoundationBreakthrough.attempt(p,.99)&&FoundationBreakthrough.founded(p),"foundation");
        h.succeed();
    }
}



