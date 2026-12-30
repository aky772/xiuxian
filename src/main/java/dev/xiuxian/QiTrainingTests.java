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
    public static void qiGates(GameTestHelper h) {
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"QiCheck"));
        CultivationFoundation.ensure(p);
        Cultivation.initiate(p);
        CultivationFoundation.learn(p,"basic_sword");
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
            HerbKind herb=java.util.Arrays.stream(HerbKind.values()).filter(k->CultivationFoundation.roots(p).contains(QiTraining.element(k))).findFirst().orElseThrow();
            var wrong=java.util.Arrays.stream(HerbKind.values()).filter(k->!CultivationFoundation.roots(p).contains(QiTraining.element(k))).findFirst().orElseThrow();
            var invalid=new ItemStack(Xiuxian.HERB_ITEMS.get(wrong).get(),5);
            h.assertTrue(!QiTraining.unlock(p,invalid)&&invalid.getCount()==5,"wrong root");
            var stack=new ItemStack(Xiuxian.HERB_ITEMS.get(herb).get(),4);
            h.assertTrue(!QiTraining.unlock(p,stack)&&stack.getCount()==4,"short stack");
            stack.grow(2);
            h.assertTrue(QiTraining.unlock(p,stack)&&stack.getCount()==1&&Cultivation.progress(p).level()==level+1,"unlock"+level);
        }
        Cultivation.addProgress(p,Integer.MAX_VALUE);
        h.assertTrue(!FoundationBreakthrough.attempt(p,0),"pill required");
        h.assertTrue(FoundationBreakthrough.takeMedicine(p)&&FoundationBreakthrough.attempt(p,.99)&&FoundationBreakthrough.founded(p),"foundation");
        h.succeed();
    }
}


