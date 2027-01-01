package dev.xiuxian;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.ThornsEnchantment;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="xiuxian")
public final class MetalArts {
    static final int SPIKE=15, GUARD=16, FLASH=17, RECHARGE=15, DURATION=60;
    private static final ResourceKey<DamageType> NEEDLE=ResourceKey.create(Registries.DAMAGE_TYPE,new ResourceLocation("xiuxian","metal_spike"));
    private record Spike(Vec3 pos,Vec3 step,float damage,int remaining){}
    private static final Map<ServerPlayer,Spike> shots=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> guards=new WeakHashMap<>();

    static int charges(long full,long now){
        return 2-(int)Math.min(2,(Math.max(0,full-now)+RECHARGE-1)/RECHARGE);
    }
    static boolean cast(ServerPlayer p,ManualDefinition book,int page){
        long now=p.level().getGameTime();
        var data=CultivationFoundation.data(p);
        boolean spike=page==0;
        long full=data.getLong("MetalFull");
        if(spike&&charges(full,now)==0)return false;
        if(!CultivationFoundation.spendMana(p,spike?8:22)){
            p.displayClientMessage(Component.translatable("message.xiuxian.not_enough_mana"),true);
            return false;
        }
        data=CultivationFoundation.data(p);
        long until=now+100;
        if(spike){
            full=Math.max(now,full)+RECHARGE;
            data.putLong("MetalFull",full);
            until=charges(full,now)==0?full-RECHARGE:now;
        }
        data.putLong("SpellUntil_金_"+page,until);
        data.putLong("Untilmanual:metal_origin:"+page,until);
        data.putLong("SpellGlobalUntil",now+(spike?4:10));
        CultivationFoundation.save(p,data);
        if(spike){
            shots.put(p,new Spike(p.getEyePosition(),p.getLookAngle().scale(5),SpellManuals.damageFor(p,0,book),4));
            FireArts.sound(p,SoundEvents.TRIDENT_THROW,.5f,1.9f);
        }else{
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,DURATION,0));
            guards.put(p,now+DURATION);
            FireArts.fx(p,GUARD,p.position(),Vec3.ZERO,0);
            FireArts.sound(p,SoundEvents.SHIELD_BLOCK,.65f,1.55f);
            QiTraining.gain(p,"金1",22,4);
        }
        TrainingBar.sync(p);
        return true;
    }
    static void advance(ServerPlayer p){
        if(guards.getOrDefault(p,Long.MAX_VALUE)<=p.level().getGameTime())guards.remove(p);
        Spike s=shots.get(p);
        if(s==null)return;
        var c=FireArts.trace(p,s.pos,s.pos.add(s.step));
        FireArts.fx(p,SPIKE,s.pos,c.end(),s.remaining);
        if(!c.blocked()&&c.entity()==null&&s.remaining>1){
            shots.put(p,new Spike(c.end(),s.step,s.damage,s.remaining-1));
            return;
        }
        shots.remove(p);
        boolean hit=false;
        if(c.entity()!=null){
            var type=p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(NEEDLE);
            hit=ArtDamage.spell(p,c.entity(),s.damage,"金",new DamageSource(type,p,p));
            if(hit)p.setLastHurtMob(c.entity());
        }
        QiTraining.gain(p,"金0",8,hit?4:1);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void reflect(LivingDamageEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||event.getAmount()<=0||
            guards.getOrDefault(p,0L)<=p.level().getGameTime()||
            event.getSource().is(DamageTypes.THORNS)||
            !(event.getSource().getEntity() instanceof LivingEntity attacker)||
            !SwordCombat.validTarget(p,attacker))return;
        var random=p.getRandom();
        if(ThornsEnchantment.shouldHit(2,random)&&
            attacker.hurt(p.damageSources().thorns(p),ThornsEnchantment.getDamage(2,random))){
            FireArts.fx(p,FLASH,p.position(),Vec3.ZERO,0);
        }
    }
    static void clear(ServerPlayer p){
        shots.remove(p);
        guards.remove(p);
    }
}
