package dev.xiuxian;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_core")
@PrefixGameTestTemplate(false)
public class GoldenCoreGameTests {
    @GameTest(template="empty")
    public static void coreGrowth(GameTestHelper h) {
        var p=StarTests.player(h);
        h.assertTrue(!GoldenCore.attempt(p,false,0),"No skipping Foundation");
        FoundationTestPill.complete(p);
        CultivationFoundation.learn(p,"lone_sword_foundation");
        double mana=CultivationFoundation.mana(p);
        float max=p.getMaxHealth();
        h.assertTrue(!GoldenCore.attempt(p,true,0),"Missing pill");
        p.getInventory().setItem(0,new ItemStack(RealmPills.UNITY.item.get(),2));
        h.assertTrue(GoldenCore.attempt(p,true,74) && GoldenCore.active(p),"Pill-assisted Core");
        h.assertTrue(!GoldenCore.attempt(p,true,0) && p.getInventory().getItem(0).getCount()==1,"Single payment");
        h.assertTrue(CultivationFoundation.mana(p)==mana-200 && p.getMaxHealth()>max,"Core stats");
        h.assertTrue(RealmProgression.layer(p)==9 && Cultivation.currentProgress(p).level()==1,"Preserve skill access");
        Cultivation.addProgress(p,Integer.MAX_VALUE);
        h.assertTrue(GoldenCore.progress(p).level()==9 && CultivationFoundation.blocked(p),"Core capped");
        var copy=StarTests.player(h);
        CultivationFoundation.clone(p,copy);
        h.assertTrue(GoldenCore.active(copy) && GoldenCore.progress(copy).equals(GoldenCore.progress(p)),"Core survives clone");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void coreGuards(GameTestHelper h) {
        var p=StarTests.player(h);
        FoundationTestPill.complete(p);
        p.getInventory().add(new ItemStack(RealmPills.UNITY.item.get()));
        h.assertTrue(!GoldenCore.attempt(p,false,0),"Cannot bypass pill");
        CultivationFoundation.learn(p,"lone_sword");
        CultivationFoundation.spendMana(p,CultivationFoundation.mana(p));
        h.assertTrue(!GoldenCore.attempt(p,true,0),"Missing mana");
        CultivationFoundation.restoreMana(p,1000);
        h.assertTrue(GoldenCore.attempt(p,true,79) && GoldenCore.active(p),"Direct Core breakthrough");
        h.assertTrue(GoldenCore.cumulativeLayer(p)==19,"Core I is cumulative layer 19");
        var before=GoldenCore.progress(p);
        CultivationFoundation.data(p).remove("Active");
        h.assertTrue(!Cultivation.addProgress(p,1000) && before.equals(GoldenCore.progress(p)),"Pause with incomplete manual");
        CultivationFoundation.select(p,"lone_sword");
        h.assertTrue(Cultivation.addProgress(p,GoldenCore.base()) && GoldenCore.progress(p).level()==2,"Resume with complete manual");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void coreFailure(GameTestHelper h) {
        var p=StarTests.player(h);
        FoundationTestPill.complete(p);
        CultivationFoundation.learn(p,"lone_sword");
        p.getInventory().add(new ItemStack(RealmPills.UNITY.item.get(),2));
        int full=RealmProgression.progress(p).points();
        h.assertTrue(GoldenCore.attempt(p,true,80) && !GoldenCore.active(p),"Core failure");
        h.assertTrue(RealmProgression.progress(p).points()==full*9L/10 && GoldenCore.rest(p)==60,"Loss and rest");
        Cultivation.addProgress(p,Integer.MAX_VALUE);
        CultivationFoundation.restoreMana(p,1000);
        h.assertTrue(!GoldenCore.attempt(p,true,0),"Rest prevents early retry");
        h.succeed();
    }
}
