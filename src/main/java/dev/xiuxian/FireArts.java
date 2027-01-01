package dev.xiuxian;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;

@Mod.EventBusSubscriber(modid="xiuxian")
public final class FireArts {
    static final int BALL=0, BURST=1, CHARGE=2, STOP=3, BEAM=4;
    static final int INTERVAL=5, MAX=40;
    static final ResourceKey<DamageType> PULSE=ResourceKey.create(Registries.DAMAGE_TYPE,new ResourceLocation("xiuxian","flame_pulse"));
    record Fx(int kind,int caster,Vec3 a,Vec3 b,int age){}
    static void network(){
        Cultivation.CHANNEL.messageBuilder(Fx.class,203,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{
                b.writeByte(m.kind).writeInt(m.caster);
                b.writeDouble(m.a.x).writeDouble(m.a.y).writeDouble(m.a.z);
                b.writeDouble(m.b.x).writeDouble(m.b.y).writeDouble(m.b.z).writeInt(m.age);
            }).decoder(b->new Fx(b.readByte(),b.readInt(),
                new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),
                new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readInt()))
            .consumerMainThread((m,c)->{FireRenderer.accept(m);c.get().setPacketHandled(true);}).add();
    }
    static void fx(ServerPlayer p,int kind,Vec3 a,Vec3 b,int age){
        Cultivation.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new Fx(kind,p.getId(),a,b,age));
    }
    private static final Map<ServerPlayer,Ball> balls=new WeakHashMap<>();
    private static final Map<ServerPlayer,Volley> volleys=new WeakHashMap<>();
    private record Ball(Vec3 pos,Vec3 velocity,float damage,int age){}
    private static class Volley {
        final ManualDefinition book;
        final long start;
        long next;
        int left;
        float damage;
        boolean hit;
        Volley(ManualDefinition m,long now){book=m;start=now;}
    }
    record Contact(Vec3 end,LivingEntity entity,boolean blocked){}
    static Contact trace(ServerPlayer p,Vec3 a,Vec3 b){
        var block=p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        Vec3 end=block.getLocation();
        LivingEntity nearest=null;
        for(var e:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(a,end).inflate(.25),
                e->!e.isSpectator()&&e.isPickable()&&SwordCombat.validTarget(p,e))){
            var box=e.getBoundingBox().inflate(.12);
            Vec3 point=box.contains(a)?a:box.clip(a,end).orElse(null);
            if(point!=null){end=point;nearest=e;}
        }
        return new Contact(end,nearest,block.getType()!=HitResult.Type.MISS);
    }
    static boolean hurt(ServerPlayer p,LivingEntity target,float damage,boolean pulse){
        if(target==null)return false;
        var source=pulse?new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(PULSE),p,p)
            :p.damageSources().indirectMagic(p,p);
        if(!(pulse?ArtDamage.spell(p,target,damage,"火",source):ArtDamage.spell(p,target,damage,"火")))return false;
        p.setLastHurtMob(target);
        target.setSecondsOnFire(2);
        return true;
    }
    static boolean launch(ServerPlayer p,ManualDefinition m){
        balls.put(p,new Ball(p.getEyePosition(),p.getLookAngle().scale(2.5),SpellManuals.damageFor(p,0,m),0));
        sound(p,SoundEvents.FIRECHARGE_USE,.55f,1.3f);
        return true;
    }
    static void sound(ServerPlayer p,SoundEvent s,float volume,float pitch){
        p.level().playSound(null,p.blockPosition(),s,SoundSource.PLAYERS,volume,pitch);
    }
    static boolean charge(ServerPlayer p,ManualDefinition m){
        if(volleys.containsKey(p))return false;
        if(CultivationFoundation.mana(p)<22){
            p.displayClientMessage(Component.translatable("message.xiuxian.not_enough_mana"),true);
            return false;
        }
        volleys.put(p,new Volley(m,p.level().getGameTime()));
        fx(p,CHARGE,p.position(),Vec3.ZERO,0);
        return true;
    }
    static int count(long ticks){return 1+(int)Math.min(MAX,Math.max(0,ticks))/INTERVAL;}
    static void release(ServerPlayer p,boolean cancel){
        Volley v=volleys.get(p);
        if(v==null||v.left>0)return;
        fx(p,STOP,p.position(),Vec3.ZERO,0);
        long now=p.level().getGameTime();
        var tag=CultivationFoundation.data(p);
        if(cancel||!TrainingBar.allowed(p,CombatSkills.page(v.book,1))||now<tag.getLong("SpellGlobalUntil")
                ||now<tag.getLong("SpellUntil_火_1")||!CultivationFoundation.spendMana(p,22)){
            volleys.remove(p);
            return;
        }
        tag=CultivationFoundation.data(p);
        tag.putLong("SpellGlobalUntil",now+10);
        tag.putLong("SpellUntil_火_1",now+100);
        tag.putLong("Untilmanual:scarlet_fire:1",now+100);
        CultivationFoundation.save(p,tag);
        v.damage=SpellManuals.damageFor(p,1,v.book)*.4f;
        v.left=count(now-v.start);
        shoot(p,v,now);
        TrainingBar.sync(p);
    }
    private static void shoot(ServerPlayer p,Volley v,long now){
        Vec3 a=p.getEyePosition();
        Contact c=trace(p,a,a.add(p.getLookAngle().scale(30)));
        v.hit|=hurt(p,c.entity,v.damage,true);
        fx(p,BEAM,a,c.end,0);
        sound(p,SoundEvents.BLAZE_SHOOT,.25f,1.6f);
        v.next=now+INTERVAL;
        if(--v.left==0){
            volleys.remove(p);
            QiTraining.gain(p,"火1",22,v.hit?4:1);
        }
    }
    static void advance(ServerPlayer p){
        long now=p.level().getGameTime();
        Volley v=volleys.get(p);
        if(v!=null){
            if(v.left>0){if(now>=v.next)shoot(p,v,now);}
            else if(now-v.start>=MAX)release(p,false);
        }
        Ball b=balls.get(p);
        if(b==null)return;
        Contact c=trace(p,b.pos,b.pos.add(b.velocity));
        fx(p,BALL,b.pos,c.end,b.age);
        if(c.blocked||c.entity!=null||b.age>=15){
            balls.remove(p);
            boolean hit=hurt(p,c.entity,b.damage,false);
            fx(p,BURST,c.end,b.velocity.normalize(),0);
            p.level().playSound(null,c.end.x,c.end.y,c.end.z,SoundEvents.GENERIC_EXPLODE,SoundSource.PLAYERS,.4f,1.7f);
            QiTraining.gain(p,"火0",8,hit?4:1);
        }else balls.put(p,new Ball(c.end,b.velocity.add(0,-.025,0),b.damage,b.age+1));
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase==TickEvent.Phase.END&&e.player instanceof ServerPlayer p){
            if(p.isAlive()&&!p.isSpectator()){advance(p);NatureArts.advance(p);WaterArts.advance(p);MetalArts.advance(p);}else clear(p);
        }
    }
    private static void clear(ServerPlayer p){
        NatureArts.clear(p);WaterArts.clear(p);MetalArts.clear(p);
        balls.remove(p);
        Volley v=volleys.remove(p);
        if(v!=null&&v.left==0)fx(p,STOP,p.position(),Vec3.ZERO,0);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void death(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
}
