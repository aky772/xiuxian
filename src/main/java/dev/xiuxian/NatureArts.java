package dev.xiuxian;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import static dev.xiuxian.FireArts.fx;

final class NatureArts {
    static final int BRANCH=5, SEED=6, FLOWER=7, QUAKE=8, SPEAR=9, CLEAR=10;
    private static final int HOLD=10;
    private record Cast(ManualDefinition book,int page,long start){}
    private static final Map<ServerPlayer,Cast> pending=new WeakHashMap<>();
    private static final Map<ServerPlayer,List<Shot>> shots=new WeakHashMap<>();
    private static int serial;
    private static class Shot {
        final int id=++serial;
        final boolean seed;
        final float damage;
        Vec3 pos,velocity;
        int age,repeat;
        boolean awarded;
        Shot(ServerPlayer p,ManualDefinition book,boolean seed,boolean planted){
            this.seed=seed;
            damage=SpellManuals.damageFor(p,seed?1:0,book);
            pos=planted?p.position().add(0,.25,0):p.getEyePosition();
            velocity=planted?Vec3.ZERO:p.getLookAngle().scale(seed?2.5:2);
        }
    }
    private static BlockHitResult clip(ServerPlayer p,Vec3 a,Vec3 b){
        return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    }
    static boolean grounded(ServerPlayer p){
        return !p.level().noCollision(p,p.getBoundingBox().deflate(.001).move(0,-.05,0));
    }
    private static boolean fail(ServerPlayer p,String msg){
        p.displayClientMessage(Component.literal(msg),true);
        return false;
    }
    static boolean start(ServerPlayer p,ManualDefinition book,int page){
        boolean wood=book.family().equals("greenwood");
        if(pending.containsKey(p))return false;
        if(CultivationFoundation.mana(p)<(page==0?8:22))return fail(p,"灵气不足");
        Cast cast=new Cast(book,page,p.level().getGameTime());
        if(wood==(page==1)){
            if(!wood&&!grounded(p))return fail(p,"地动需要脚下有方块");
            pending.put(p,cast);
            if(!wood)FireArts.sound(p,SoundEvents.STONE_HIT,.8f,.55f);
            return true;
        }
        return perform(p,cast,false);
    }
    static void release(ServerPlayer p,boolean cancel){
        Cast c=pending.get(p);
        if(c==null||c.page!=1)return;
        pending.remove(p);
        if(!cancel)perform(p,c,p.level().getGameTime()-c.start>=HOLD);
    }
    static int charges(long full,long now){
        return 3-(int)Math.min(3,(Math.max(0,full-now)+99)/100);
    }
    static int height(int previous,long gap){
        if(previous<3||gap>=40||gap<0)return 3;
        return gap<=20?Math.min(5,previous+1):previous;
    }
    private static boolean perform(ServerPlayer p,Cast c,boolean plant){
        boolean wood=c.book.family().equals("greenwood");
        if(!TrainingBar.allowed(p,CombatSkills.page(c.book,c.page)))return false;
        BlockHitResult face=null;
        if(!wood){
            if(c.page==0&&!grounded(p))return fail(p,"地动需要脚下有方块");
            if(c.page==1){
                Vec3 eye=p.getEyePosition();
                face=clip(p,eye,eye.add(p.getLookAngle().scale(5)));
                if(face.getType()!=HitResult.Type.BLOCK)return fail(p,"请瞄准五格内的方块表面");
            }
        }
        long now=p.level().getGameTime();
        String key="SpellUntil_"+(wood?"木":"土")+"_"+c.page;
        var tag=CultivationFoundation.data(p);
        int cost=c.page==0?8:22;
        if(face!=null&&charges(tag.getLong("SpearFull"),now)==0)return false;
        if(now<tag.getLong(key)||now<tag.getLong("SpellGlobalUntil")||!CultivationFoundation.spendMana(p,cost))return false;
        tag=CultivationFoundation.data(p);
        int length=3;
        if(face!=null){
            long full=Math.max(now,tag.getLong("SpearFull"))+100;
            tag.putLong("SpearFull",full);
            length=height(tag.getInt("SpearHeight"),now-tag.getLong("SpearLast"));
            tag.putLong("SpearLast",now);
            tag.putInt("SpearHeight",length);
            tag.putLong(key,charges(full,now)==0?full-200:now);
        }else tag.putLong(key,now+(c.page==0?25:100));
        tag.putLong("Untilmanual:"+c.book.family()+":"+c.page,tag.getLong(key));
        tag.putLong("SpellGlobalUntil",now+10);
        CultivationFoundation.save(p,tag);
        if(wood){
            Shot s=new Shot(p,c.book,c.page==1,plant);
            shots.computeIfAbsent(p,k->new ArrayList<>()).add(s);
            FireArts.sound(p,SoundEvents.SNOWBALL_THROW,.6f,plant?.6f:1.35f);
        }else{
            float damage=SpellManuals.damageFor(p,c.page,c.book);
            boolean hit=face==null?quake(p,damage):spear(p,face,damage,length);
            QiTraining.gain(p,"土"+c.page,cost,hit?4:1);
        }
        TrainingBar.sync(p);
        return true;
    }
    private static boolean valid(ServerPlayer p,LivingEntity e){
        return !e.isSpectator()&&e.isPickable()&&SwordCombat.validTarget(p,e);
    }
    static List<LivingEntity> enemies(ServerPlayer p,Vec3 center){
        return p.level().getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(3),e->
            valid(p,e)&&(e instanceof Enemy||e instanceof ServerPlayer||e instanceof Mob mob&&mob.getTarget()==p)
            &&e.getBoundingBox().distanceToSqr(center)<=9
            &&clip(p,center,e.getBoundingBox().getCenter()).getType()==HitResult.Type.MISS);
    }
    private static boolean hit(ServerPlayer p,LivingEntity e,float damage){
        if(!e.hurt(p.damageSources().indirectMagic(p,p),damage))return false;
        p.setLastHurtMob(e);
        return true;
    }
    static boolean quake(ServerPlayer p,float damage){
        Vec3 center=p.position().add(0,.03,0);
        fx(p,QUAKE,center,Vec3.ZERO,0);
        FireArts.sound(p,SoundEvents.GENERIC_EXPLODE,.65f,.65f);
        boolean any=false;
        for(var e:enemies(p,center)){
            if(!hit(p,e,damage))continue;
            Vec3 v=e.getDeltaMovement();
            e.setDeltaMovement(v.x,.55,v.z);
            e.hurtMarked=true;
            any=true;
        }
        return any;
    }
    static boolean spear(ServerPlayer p,BlockHitResult face,float damage,int length){
        Vec3 normal=Vec3.atLowerCornerOf(face.getDirection().getNormal());
        Vec3 base=face.getLocation().add(normal.scale(.025));
        LivingEntity target=null;
        Vec3 direction=normal;
        double best=Double.MAX_VALUE;
        for(var e:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(base,base).inflate(length),e->WaterArts.valid(p,e))){
            var box=e.getBoundingBox();
            double dist=box.distanceToSqr(base);
            Vec3 aim=box.getCenter().subtract(base).normalize();
            if(dist>length*length||aim.dot(normal)<=0)continue;
            if(target!=null){
                int rank=Integer.compare(WaterArts.priority(e),WaterArts.priority(target));
                if(rank>0||rank==0&&dist>=best)continue;
            }
            Vec3 tip=clip(p,base,base.add(aim.scale(length))).getLocation();
            if(!box.contains(base)&&box.clip(base,tip).isEmpty())continue;
            target=e;
            direction=aim;
            best=dist;
        }
        Vec3 end=clip(p,base,base.add(direction.scale(length))).getLocation();
        fx(p,SPEAR,base,end,0);
        FireArts.sound(p,SoundEvents.STONE_BREAK,1,.65f);
        return target!=null&&hit(p,target,damage);
    }
    private static boolean update(ServerPlayer p,Shot s){
        if(s.repeat>0){
            if(--s.repeat>0)return false;
            return bloom(p,s,enemies(p,s.pos));
        }
        if(!s.seed){
            var c=FireArts.trace(p,s.pos,s.pos.add(s.velocity));
            fx(p,BRANCH,s.pos,c.end(),s.id);
            s.pos=c.end();
            if(c.entity()==null&&!c.blocked()&&++s.age<5)return false;
            boolean ok=c.entity()!=null&&hit(p,c.entity(),s.damage);
            if(ok)c.entity().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,16,0));
            QiTraining.gain(p,"木0",8,ok?4:1);
            return true;
        }
        Vec3 from=s.pos;
        if(s.velocity.lengthSqr()>0){
            var wall=clip(p,from,from.add(s.velocity));
            boolean stop=wall.getType()==HitResult.Type.BLOCK;
            Vec3 end=stop?wall.getLocation().add(Vec3.atLowerCornerOf(wall.getDirection().getNormal()).scale(.05)):wall.getLocation();
            // Sample the swept path so a fast seed cannot skip a nearby foe.
            for(int i=0;i<=5;i++){
                s.pos=from.lerp(end,i/5.0);
                var targets=enemies(p,s.pos);
                if(!targets.isEmpty())return bloom(p,s,targets);
            }
            s.velocity=stop||s.age>=15?Vec3.ZERO:s.velocity.add(0,-.025,0);
            fx(p,SEED,from,s.pos,s.id);
        }else{
            var targets=enemies(p,s.pos);
            if(!targets.isEmpty())return bloom(p,s,targets);
            if(s.age%8==0)fx(p,SEED,s.pos,s.pos,s.id);
        }
        if(++s.age<600)return false;
        fx(p,CLEAR,s.pos,s.pos,s.id);
        QiTraining.gain(p,"木1",22,1);
        return true;
    }
    private static boolean bloom(ServerPlayer p,Shot s,List<LivingEntity> targets){
        fx(p,FLOWER,s.pos,s.pos,s.id);
        p.level().playSound(null,s.pos.x,s.pos.y,s.pos.z,SoundEvents.AMETHYST_BLOCK_CHIME,
            net.minecraft.sounds.SoundSource.PLAYERS,1.4f,.75f);
        boolean any=false;
        for(var e:targets)any|=hit(p,e,s.damage);
        if(any&&!s.awarded){QiTraining.gain(p,"木1",22,4);s.awarded=true;}
        if(p.getRandom().nextFloat()<.3f){s.repeat=12;return false;}
        if(!s.awarded)QiTraining.gain(p,"木1",22,1);
        return true;
    }
    static void advance(ServerPlayer p){
        Cast c=pending.get(p);
        if(c!=null){
            if(c.page==0&&!grounded(p))pending.remove(p);
            else if(p.level().getGameTime()-c.start>=HOLD){
                pending.remove(p);
                perform(p,c,true);
            }
        }
        var list=shots.get(p);
        if(list!=null){
            list.removeIf(s->update(p,s));
            if(list.isEmpty())shots.remove(p);
        }
    }
    static void clear(ServerPlayer p){
        pending.remove(p);
        shots.remove(p);
    }
}
