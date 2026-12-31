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
      var jade=new JadeUi(g,mc.font,a);
      jade.rect(left-5,y+12,count*28+8,1,0xb99b67);
      for(int side:new int[]{-1,1}){
         int anchor=side<0?left-6:left+count*28+4;
         jade.diamond(anchor,y+12,3,JadeUi.GOLD);
         jade.diamond(anchor,y+12,1,0x143334);
         jade.cloud(anchor+side*7,y+12,side,0x69998a);
      }
      for(int i=0;i<count;i++){
         int x=left+28*i;
         String id=CombatSkillKeys.skillAt(i);
         var s=CombatSkills.byId(id);
         g.fill(x,y,x+26,y+26,color(s==null?0x49655f:0xbf985a,a));
         g.fill(x+1,y+1,x+25,y+25,color(0x102421,a*.96f));
         if(s!=null){
            int tone=switch(s.family()){
                case "metal_origin" -> 0xffdf9f;
                case "greenwood" -> 0x83e4ad;
                case "dark_water" -> 0x78d6ff;
                case "scarlet_fire" -> 0xff8657;
                case "thick_earth" -> 0xe4ac6d;
                default -> JadeUi.IVORY;
            };
            jade.rect(x+5,y,16,1,tone);
            jade.diamond(x+13,y,2,tone);
            g.renderItem(ClientSkillState.icon(s),x+5,y+2);
            if(a<1)g.fill(x+4,y+1,x+22,y+19,color(0x102421,1-a));
            String name=ClientSkillState.name(s);
            if(!name.isEmpty())g.drawString(mc.font,name.substring(0,1),x+2,y+2,color(0xf6eace,a));
            boolean spike=id.equals("manual:metal_origin:0");
            if(spike||id.equals("manual:thick_earth:1")){
               int capacity=spike?2:3,interval=spike?MetalArts.RECHARGE:100;
               long full=TrainingBar.client.getLong(spike?"MetalFull":"SpearFull"),gameTick=mc.player.level().getGameTime();
               int stacks=spike?MetalArts.charges(full,gameTick):NatureArts.charges(full,gameTick);
               for(int k=0;k<capacity;k++){
                  int pipLeft=x+(spike?6:3)+k*7;
                  g.fill(pipLeft,y+20,pipLeft+6,y+22,color(0x403a31,a));
                  int fill=k<stacks?6:k==stacks?(int)(6*(1-((full-gameTick-1)%interval+1)/(double)interval)):0;
                  if(fill>0)g.fill(pipLeft,y+20,pipLeft+fill,y+22,color(0xffda83,a));
               }
               g.drawString(mc.font,""+stacks,x+19,y+2,color(0xffda83,a));
            }
            long end=TrainingBar.client.getLong("until"+id);
            double remaining=end-mc.player.level().getGameTime()-mc.getFrameTime();
            if(remaining>0){
               double ticks=spike?MetalArts.RECHARGE:Math.max(1,ClientSkillState.cooldownSeconds(s)*20);
               float charge=(float)Math.max(0,1-remaining/ticks);
               int edge=y+25-Math.round(24*charge);
               g.fill(x+1,y+1,x+25,edge,color(0x020912,a*(.96f-.32f*charge)));
               g.fill(x+1,edge-1,x+25,edge,color(0x94ffe1,a));
               g.fill(x+2,y+23,x+24,y+25,color(0x12202c,a));
               g.fill(x+2,y+23,x+2+Math.round(22*charge),y+25,color(0x71ffcc,a));
               g.drawCenteredString(mc.font,""+(int)Math.ceil(remaining/20),x+13,y+6,color(0xffdf92,a));
            }else if(end>0&&remaining> -8){
               float flash=a*(1+(float)remaining/8);
               g.fill(x,y,x+26,y+26,color(0xffed9c,flash*.42f));
               g.renderOutline(x-1,y-1,28,28,color(0xffdc71,flash));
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
