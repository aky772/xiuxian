package dev.xiuxian;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="xiuxian")
public final class RealmRewards {
    @SubscribeEvent
    public static void attack(LivingHurtEvent e){
        if(e.getSource().is(DamageTypes.PLAYER_ATTACK) && e.getSource().getEntity() instanceof ServerPlayer p
            && (p.getMainHandItem().getItem() instanceof SwordItem || p.getPersistentData().getBoolean("xiuxian_forging_projectile_hit")))
            e.setAmount(InnerArts.swordDamage(p,e.getAmount()));
    }

    static int boss(LivingEntity e){
        if(e instanceof AncientSoul soul)return soul.tier()==7?300:900;
        if(e instanceof SwordImmortalBoss || e instanceof EnderDragon || e instanceof WitherBoss)return 900;
        if(e instanceof DungeonBoss b)return b.roomId()<0?900:0; // real rooms settle once for all members
        return e.getType()==Beasts.TYPES.get(BeastKind.KING).get()?300:0;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent e){
        if(e.getSource().getEntity() instanceof ServerPlayer p && !p.isSpectator()){
            int value=boss(e.getEntity());
            if(value>0) award(p,"首领",value);
        }
    }
    static void award(ServerPlayer p,String source,int value){
        var before=Cultivation.currentProgress(p);
        int base=Cultivation.currentProgressBase(p);
        if(!Cultivation.addProgress(p,value))return;
        var after=Cultivation.currentProgress(p);
        int actual=after.points()-before.points();
        for(int n=before.level();n<after.level();n++)actual+=base*n;
        if(actual>0)p.sendSystemMessage(Component.literal(source+" · 修为 +"+actual));
    }
    static int next(ServerPlayer p,String key,long day){
        var tag=CultivationFoundation.data(p);
        var runs=tag.getCompound("RealDailyRuns");
        if(runs.getLong("Day")!=day){
            runs=new net.minecraft.nbt.CompoundTag();
            runs.putLong("Day",day);
        }
        int prior=runs.getInt(key);
        runs.putInt(key,Math.min(2,prior+1));
        tag.put("RealDailyRuns",runs);
        CultivationFoundation.save(p,tag);
        return prior==0?100:prior==1?75:20;
    }
    static int clear(ServerPlayer p,String key,int base){
        int pct=next(p,key,java.time.LocalDate.now().toEpochDay());
        award(p,"通关 "+pct+"%",base*pct/100);
        return pct;
    }
}
