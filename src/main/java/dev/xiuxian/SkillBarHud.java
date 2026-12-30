package dev.xiuxian;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class SkillBarHud {
   private static boolean visible;
   private static long changed;
   private static float start;
   private static float alpha(long now){
      float f=HudMotion.ease(now-changed,155);
      return start+((visible?1:0)-start)*f;
   }
   private static int color(int rgb,float alpha){
      return Math.round(alpha*255)<<24 | rgb;
   }
   public static void render(GuiGraphics g,int width,int height){
      var mc=Minecraft.getInstance();
      if(mc.player==null||mc.options.hideGui||mc.screen!=null||mc.player.isSpectator())return;
      long now=Util.getMillis();
      if(visible!=CombatSkillKeys.enabled){
         start=alpha(now);
         changed=now;
         visible=CombatSkillKeys.enabled;
      }
      float a=alpha(now);
      if(a<.04)return;
      int count=CombatSkillKeys.count(),left=(width-count*28)/2,y=height-68+Math.round(6*(1-a));
      for(int i=0;i<count;i++){
         int x=left+28*i;
         String id=CombatSkillKeys.skillAt(i);
         var s=CombatSkills.byId(id);
         g.fill(x,y,x+26,y+26,color(s==null?0x49655f:0xbf985a,a));
         g.fill(x+1,y+1,x+25,y+25,color(0x102421,a*.96f));
         if(s!=null){
            g.renderItem(ClientSkillState.icon(s),x+5,y+2);
            if(a<1)g.fill(x+4,y+1,x+22,y+19,color(0x102421,1-a));
            String name=ClientSkillState.name(s);
            if(!name.isEmpty())g.drawString(mc.font,name.substring(0,1),x+2,y+2,color(0xf6eace,a));
            int cd=TrainingBar.client.getInt("cd"+id);
            if(cd>0){
               g.fill(x+1,y+1,x+25,y+25,color(0x04131b,a*.78f));
               g.drawCenteredString(mc.font,""+((cd+19)/20),x+13,y+5,color(0xffd796,a));
            }
         }
         g.pose().pushPose();
         g.pose().translate(x+13,y+17,0);
         String key=CombatSkillKeys.slotKeyShort(i);
         float scale=Math.min(.85f,23f/Math.max(1,mc.font.width(key)));
         g.pose().scale(scale,scale,1);
         g.drawCenteredString(mc.font,key,0,0,color(0xffe4a7,a));
         g.pose().popPose();
      }
   }
   private SkillBarHud(){}
}
