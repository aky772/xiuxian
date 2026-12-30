package dev.xiuxian;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;

final class SpiritRoots {
    static final String CYCLE="金水木火土";
    static final String[] GRADES={"下品","中品","上品","极品"};
    static int count(int r){return r<10?1:r<40?2:r<80?3:r<90?4:5;}
    static int grade(int r){return r<40?0:r<75?1:r<95?2:3;}
    static String roll(ServerPlayer p){
        var list=new ArrayList<>(ManualDefinition.ELEMENTS);
        Collections.shuffle(list,new Random(p.getRandom().nextLong()));
        return grade(p.getRandom().nextInt(100))+String.join("",list.subList(0,count(p.getRandom().nextInt(100))));
    }
    static void set(CompoundTag t,String value){
        ListTag roots=new ListTag();
        for(int i=1;i<value.length();i++)roots.add(StringTag.valueOf(value.substring(i,i+1)));
        t.put("Roots",roots);
        t.putInt("Grade",value.charAt(0)-48);
    }
    static String whole(String id){
        return id.replaceFirst("_fragment_[36]$","").replace("radiant_sword_fragment_complete","radiant_sword").replace("radiant_sword_fragment","radiant_sword");
    }
    static void ensure(ServerPlayer p){
        var t=CultivationFoundation.data(p);
        if(!t.contains("WholeBooks")){
            ListTag known=new ListTag();
            for(Tag id:t.getList("Known",8)){
                String full=whole(id.getAsString());
                if(ManualDefinition.find(full)!=null&&!known.contains(StringTag.valueOf(full)))known.add(StringTag.valueOf(full));
            }
            t.put("Known",known);
            t.putString("Active",whole(t.getString("Active")));
            if(t.contains("SpellPages_radiant_sword_fragment"))t.putInt("SpellPages_radiant_sword",t.getInt("SpellPages_radiant_sword_fragment"));
            t.putBoolean("WholeBooks",true);
            CultivationFoundation.save(p,t);
        }
        if(t.contains("FiveElements"))return;
        if(t.contains("Roots") && Cultivation.initiated(p)){
            String old=String.join("",CultivationFoundation.roots(p)).replace("冰","水").replace("风","木").replace("雷","金");
            StringBuilder value=new StringBuilder(""+Math.min(3,Math.max(0,t.getInt("Grade"))));
            old.chars().distinct().filter(c->CYCLE.indexOf(c)>=0).forEach(c->value.append((char)c));
            set(t,value.length()>1?value.toString():roll(p));
        } else {
            t.remove("Roots");
            for(int i=0;i<3;i++)t.putString("Option"+i,roll(p));
        }
        String active=t.getString("Active");
        if(!active.isEmpty() && (ManualDefinition.find(active)==null || (QiTraining.active(p)&&!TrainingBar.BOOKS.contains(active))))t.remove("Active");
        t.putBoolean("FiveElements",true);
        CultivationFoundation.save(p,t);
    }
    static boolean pending(Player p){
        return Cultivation.initiated(p)&&CultivationFoundation.data(p).contains("Option0");
    }
    static void choose(ServerPlayer p,int i){
        if(!pending(p)||i<0||i>2)return;
        var t=CultivationFoundation.data(p);
        set(t,t.getString("Option"+i));
        for(int j=0;j<3;j++)t.remove("Option"+j);
        CultivationFoundation.save(p,t);
        Cultivation.sync(p);
    }
    static boolean upgrade(ServerPlayer p,int from){
        var t=CultivationFoundation.data(p);
        if(!QiTraining.active(p)||pending(p)||from<0||from>2||t.getInt("Grade")!=from)return false;
        t.putInt("Grade",from+1);
        CultivationFoundation.save(p,t);
        Cultivation.sync(p);
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal("灵根已升至"+GRADES[from+1]));
        return true;
    }
    static String roots(Player p){return String.join("",CultivationFoundation.roots(p));}
    static String next(String r,int n){return ""+CYCLE.charAt((CYCLE.indexOf(r.charAt(0))+n)%5);}
    static String pair(String r){
        if(r.length()!=2)return "";
        String b=r.substring(1);
        return next(r,1).equals(b)||next(r,2).equals(b)?r:b+r.charAt(0);
    }
    static boolean feeds(String pair){return pair.length()==2 && next(pair,1).equals(pair.substring(1));}
    static double regen(Player p){
        String a=pair(roots(p));
        return a.isEmpty()?1:feeds(a)?1.2:.9;
    }
    static double speed(Player p){
        int g=CultivationFoundation.data(p).getInt("Grade");
        return (g==0?.9:g==1?1:1.1)*(roots(p).length()==5?.5:1);
    }
    static double damage(Player p,String element){
        String r=roots(p),a=pair(r);
        int realm=GoldenCore.active(p)?3:FoundationBreakthrough.founded(p)?2:1;
        double f=CultivationFoundation.data(p).getInt("Grade")==3?1.1:1;
        if(r.length()==1) return f*(r.equals(element)?1+realm*.1:next(r,2).equals(element)?.7:1);
        if(!a.isEmpty()&&a.substring(1).equals(element))return f*(feeds(a)?1.05:.9);
        return r.length()==4?f*.8:f;
    }
    static String description(String r){
        String a=pair(r);
        return switch(r.length()){
            case 1->"天灵根 · "+r+"系熟练度 +50%，同系法伤随境界 +10% 至 +50%，"+next(r,2)+"系 ×0.7";
            case 2->feeds(a)?a.charAt(0)+"生"+a.charAt(1)+" · 回复 ×1.2，"+a.charAt(1)+"系 ×1.05":a.charAt(0)+"克"+a.charAt(1)+" · 回复与"+a.charAt(1)+"系伤害 ×0.9，另有机缘";
            case 3->"三灵根 · 三气平衡，无额外增减";
            case 4->"四灵根 · 灵力杂糅，五行法术伤害 ×0.8";
            case 5->"五灵根 · 五气同修，修炼速度 ×0.5";
            default->"尚未觉醒";
        };
    }
    static String gradeText(int g){return GRADES[g]+" · 修炼 ×"+(g==0?"0.9":g==1?"1.0":"1.1")+(g==3?"，法术 ×1.1":"");}
}
