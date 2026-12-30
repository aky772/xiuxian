package dev.xiuxian;

public class HudMotionTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }
    public static void main(String[] args) {
        check(HudMotion.visibility(0,0)==0);
        check(HudMotion.visibility(110,0)==.5f);
        check(HudMotion.visibility(220,0)==1);
        check(HudMotion.visibility(3500,0)==1);
        check(HudMotion.visibility(3875,0)==.5f);
        check(HudMotion.visibility(4250,0)==0);
        check(HudMotion.visibility(0,.5f)==.5f);
        check(HudMotion.visibility(220,.5f)==1);
        check(HudMotion.ease(200,200)==1 && HudMotion.ease(140,140)==1);
        double value=1;
        for(int i=0;i<25;i++) value=HudMotion.approach(value,0,10);
        check(Math.abs(value-HudMotion.approach(1,0,250))<1e-10);
        check(HudMotion.approach(0,1,500)>.98);
        System.out.println("11 HUD motion checks passed.");
    }
}
