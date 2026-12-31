package dev.xiuxian;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import static dev.xiuxian.FireArts.fx;

final class WaterArts {
    static final int ORB=11,BOLT=12,POOL=13,END=14;
    static int priority(LivingEntity e){
        if(e instanceof Player)return 2;
        return e instanceof Enemy||e instanceof Mob m&&m.getTarget()!=null?0:1;
    }
    static Comparator<LivingEntity> order(Vec3 center){
        return Comparator.comparingInt(WaterArts::priority).thenComparingDouble(e->e.distanceToSqr(center));
    }
    static boolean valid(ServerPlayer p,LivingEntity e){
        return e.isPickable()&&!e.isSpectator()&&!(e instanceof Player q&&q.isCreative())&&SwordCombat.validTarget(p,e);
    }
    private static BlockHitResult clip(ServerPlayer p,Vec3 from,Vec3 to){
        return p.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    }
    static LivingEntity find(ServerPlayer p,Vec3 from){
        return p.level().getEntitiesOfClass(LivingEntity.class,new AABB(from,from).inflate(20),
            e->valid(p,e)&&e.distanceToSqr(from)<=400&&clip(p,from,e.getBoundingBox().getCenter()).getType()==HitResult.Type.MISS)
            .stream().min(order(from)).orElse(null);
    }
    static Vec3 hand(LivingEntity p,float partial){
        Vec3 right=Vec3.directionFromRotation(0,p.getViewYRot(partial)+90);
        return p.getEyePosition(partial).add(right.scale(.38)).add(p.getViewVector(partial).scale(.58)).add(0,-.36,0);
    }
    private static final Map<ServerPlayer,Channel> casts=new WeakHashMap<>();
    private static final Map<ServerPlayer,Pool> pools=new WeakHashMap<>();
    private static final Map<ServerPlayer,List<Bolt>> bolts=new WeakHashMap<>();
    private static class Channel {
        final long start;
        final int page;
        final float damage;
        int sent,inFlight;
        boolean hit,finished,credited;
        Channel(ServerPlayer p,ManualDefinition m,int page){
            start=p.level().getGameTime();
            this.page=page;
            damage=SpellManuals.damageFor(p,page,m);
        }
        void credit(ServerPlayer p){
            if(finished&&inFlight==0&&!credited){
                credited=true;
                QiTraining.gain(p,"水"+page,page==0?8:22,hit?4:1);
            }
        }
    }
    private record Bolt(Channel source,int target,Vec3 position,Vec3 direction,int life){}
    private record Pool(Channel source,Vec3 center,long until,Set<UUID> struck){}
    static boolean start(ServerPlayer p,ManualDefinition book,int page){
        if(casts.containsKey(p))return false;
        if(CultivationFoundation.mana(p)<(page==0?8:22)){
            p.displayClientMessage(Component.literal("灵气不足"),true);
            return false;
        }
        var c=new Channel(p,book,page);
        casts.put(p,c);
        if(page==0)fx(p,ORB,p.position(),Vec3.ZERO,0);
        return true;
    }
    private static boolean pay(ServerPlayer p,Channel c){
        long now=p.level().getGameTime();
        var data=CultivationFoundation.data(p);
        String timer="SpellUntil_水_"+c.page;
        if(data.getLong(timer)>now||data.getLong("SpellGlobalUntil")>now||
            !TrainingBar.allowed(p,CombatSkills.byId("manual:dark_water:"+c.page))||
            !CultivationFoundation.spendMana(p,c.page==0?8:22))return false;
        data=CultivationFoundation.data(p);
        data.putLong(timer,now+(c.page==0?25:100));
        data.putLong("Untilmanual:dark_water:"+c.page,data.getLong(timer));
        data.putLong("SpellGlobalUntil",now+10);
        CultivationFoundation.save(p,data);
        TrainingBar.sync(p);
        return true;
    }
    static void release(ServerPlayer p,int page,boolean cancel){
        var c=casts.get(p);
        if(c==null||c.page!=page)return;
        if(!cancel)channel(p,c);
        if(casts.get(p)==c)stop(p,c);
    }
    private static void stop(ServerPlayer p,Channel c){
        casts.remove(p);
        if(c.page==0){
            fx(p,END,p.position(),Vec3.ZERO,0);
            c.finished=true;
            if(c.sent>0)c.credit(p);
        }
    }
    private static void channel(ServerPlayer p,Channel c){
        long now=p.level().getGameTime(),elapsed=now-c.start;
        if(c.page==1){
            if(elapsed<10)return;
            casts.remove(p);
            Vec3 eye=p.getEyePosition();
            var face=clip(p,eye,eye.add(p.getLookAngle().scale(16)));
            if(face.getType()!=HitResult.Type.BLOCK){
                p.displayClientMessage(Component.literal("请瞄准十六格内的方块"),true);
                return;
            }
            var pos=face.getBlockPos();
            double top=p.level().getBlockState(pos).getCollisionShape(p.level(),pos).max(net.minecraft.core.Direction.Axis.Y);
            Vec3 center=Vec3.atBottomCenterOf(pos).add(0,top+.03,0);
            if(!pay(p,c))return;
            pools.put(p,new Pool(c,center,now+60,new HashSet<>()));
            fx(p,POOL,center,Vec3.ZERO,0);
            return;
        }
        if(elapsed<20L*(c.sent+1))return;
        if(c.sent==0&&!pay(p,c)){stop(p,c);return;}
        Vec3 start=hand(p,1);
        if(clip(p,p.getEyePosition(),start).getType()!=HitResult.Type.MISS)start=p.getEyePosition();
        var target=find(p,start);
        c.sent++;
        c.inFlight++;
        bolts.computeIfAbsent(p,k->new ArrayList<>()).add(new Bolt(c,target==null?-1:target.getId(),start,p.getLookAngle(),14));
        FireArts.sound(p,net.minecraft.sounds.SoundEvents.PLAYER_SPLASH,.45f,1.6f);
        if(c.sent>=5)stop(p,c);
    }
    private static void fly(ServerPlayer p,Bolt b,ListIterator<Bolt> it){
        LivingEntity target=p.level().getEntity(b.target) instanceof LivingEntity e&&valid(p,e)?e:null;
        Vec3 a=b.position,dir=target==null?b.direction:target.getBoundingBox().getCenter().subtract(a).normalize();
        var wall=clip(p,a,a.add(dir.scale(2.6)));
        Vec3 end=wall.getLocation();
        if(target==null){
            var contact=FireArts.trace(p,a,end);
            target=contact.entity();
        }
        if(target!=null){
            var box=target.getBoundingBox().inflate(.09);
            Vec3 impact=box.contains(a)?a:box.clip(a,end).orElse(null);
            if(impact!=null){
                end=impact;
                if(target.hurt(p.damageSources().indirectMagic(p,p),b.source.damage)){
                    b.source.hit=true;p.setLastHurtMob(target);
                }
            }else target=null;
        }
        fx(p,BOLT,a,end,0);
        if(target==null&&wall.getType()==HitResult.Type.MISS&&b.life>1){
            it.set(new Bolt(b.source,b.target,end,dir,b.life-1));
            return;
        }
        p.serverLevel().sendParticles(ParticleTypes.SPLASH,end.x,end.y,end.z,14,.18,.18,.18,.12);
        it.remove();
        b.source.inFlight--;
        b.source.credit(p);
    }
    static void advance(ServerPlayer p){
        var c=casts.get(p);
        if(c!=null)channel(p,c);
        var list=bolts.get(p);
        if(list!=null){
            for(var it=list.listIterator();it.hasNext();)fly(p,it.next(),it);
            if(list.isEmpty())bolts.remove(p);
        }
        Pool pool=pools.get(p);
        if(pool==null)return;
        if(p.level().getGameTime()>=pool.until){
            pools.remove(p);
            pool.source.finished=true;
            pool.source.credit(p);
            return;
        }
        Vec3 center=pool.center;
        for(var e:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(1.5,1,1.5),
            e->valid(p,e)&&Math.abs(e.getX()-center.x)<=1.5&&Math.abs(e.getZ()-center.z)<=1.5
                &&clip(p,center,e.getBoundingBox().getCenter()).getType()==HitResult.Type.MISS)){
            if(!pool.struck.contains(e.getUUID())){
                if(!e.hurt(p.damageSources().indirectMagic(p,p),pool.source.damage))continue;
                pool.struck.add(e.getUUID());
                pool.source.hit=true;
            }
            Vec3 diff=center.subtract(e.position()).multiply(1,0,1);
            Vec3 pull=diff.normalize().scale(Math.min(.09,diff.length()*.25));
            e.setDeltaMovement(pull.x,e.getDeltaMovement().y,pull.z);
            e.hurtMarked=true;
        }
    }
    static void clear(ServerPlayer p){
        var c=casts.get(p);
        if(c!=null)stop(p,c);
        pools.remove(p);bolts.remove(p);
    }
}
