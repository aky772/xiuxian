package dev.xiuxian;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;

final class QiTraining {
    static boolean active(Player p) {
        return Cultivation.initiated(p) && !FoundationBreakthrough.founded(p);
    }

    static int ceiling(Player p, int level) {
        var data = CultivationFoundation.data(p);
        if (level <= 3 && !data.getBoolean("HerbGate3")) return 3;
        if (level <= 6 && !data.getBoolean("HerbGate6")) return 6;
        return 9;
    }

    static boolean gate(Player p) {
        if (!active(p)) return false;
        var s = Cultivation.progress(p);
        return s.level() < 9 && ceiling(p,s.level()) == s.level() && s.full(Cultivation.progressBase());
    }

    static String element(HerbKind k) {
        return switch(k) {
            case STONE -> "金";
            case WOOD -> "木";
            case TIDE -> "水";
            case SUN -> "火";
            case MARSH -> "土";
            case FROST -> "冰";
            case MOSS -> "雷";
            case QI -> "风";
        };
    }

    static boolean unlock(ServerPlayer p, ItemStack stack) {
        if (!gate(p) || !p.isAlive() || p.isSpectator() || !(stack.getItem() instanceof QiHerbItem herb)) return false;
        int level = Cultivation.progress(p).level();
        if (CultivationFoundation.coverage(p) <= level) {
            p.sendSystemMessage(Component.literal("请先装备覆盖下一层的功法"));
        } else if (stack.getCount()<5 || !CultivationFoundation.roots(p).contains(element(herb.kind()))) {
            p.sendSystemMessage(Component.literal("请手持同种一阶灵草 ×5，属性须匹配任一灵根。当前药草属"+element(herb.kind())));
        } else {
            var data = CultivationFoundation.data(p);
            data.putBoolean("HerbGate"+level,true);
            CultivationFoundation.save(p,data);
            stack.shrink(5);
            Cultivation.reconcileManual(p);
            Cultivation.sync(p);
            return true;
        }
        return false;
    }

    static double factor(int value) {
        return value>=100?1.3:value>=80?1.2:value>=50?1.1:1;
    }

    static double multiplier(Player p,String skill) {
        return Cultivation.initiated(p)?factor(CultivationFoundation.data(p).getInt("Practice_"+skill)/4):1;
    }

    // One cast grants one quarter immediately, the remaining three quarters on first hit.
    static void gain(ServerPlayer p,String skill,int cost,int quarters) {
        if (!Cultivation.initiated(p) || cost<=0 || quarters<=0) return;
        var data=CultivationFoundation.data(p);
        String key="Practice_"+skill;
        int before=data.getInt(key);
        int halves=quarters*(SpiritRoots.roots(p).length()==1 && skill.startsWith(SpiritRoots.roots(p))?3:2)+data.getInt(key+"Half");
        data.putInt(key+"Half",halves%2);
        int after=Math.min(400,before+halves/2);
        data.putInt(key,after);
        double amount=data.getDouble("SkillFraction")+cost*quarters/8.0*CultivationFoundation.aptitude(p);
        data.putDouble("SkillFraction",amount-Math.floor(amount));
        CultivationFoundation.save(p,data);
        if (factor(before/4)!=factor(after/4))
            p.sendSystemMessage(Component.literal("技能熟练度 "+after/4+"%  伤害 ×"+factor(after/4)));
        if (active(p) && amount>=1) Cultivation.addProgress(p,(int)amount);
    }

    static void discover(ServerPlayer p) {
        if (!active(p) || p.isSpectator() || CultivationFoundation.blocked(p)) return;
        var pos=SpiritVeins.get(p.serverLevel()).nearestLoadedCore(p.serverLevel(),p.position(),12);
        if (pos==null) return;
        var data=CultivationFoundation.data(p);
        String key="QiVein_"+p.level().dimension().location()+"_"+pos.asLong();
        if(data.getBoolean(key) || data.getInt("QiVeins")>=6) return;
        data.putBoolean(key,true);
        data.putInt("QiVeins",data.getInt("QiVeins")+1);
        CultivationFoundation.save(p,data);
        Cultivation.addProgress(p,150);
        p.sendSystemMessage(Component.literal("机缘 · 初识灵脉，获得修为"));
    }

    static void quest(ServerPlayer player) {
        if (active(player) && Cultivation.addProgress(player,300))
            player.sendSystemMessage(Component.literal("宗门历练 · 获得修为奖励"));
    }
}

