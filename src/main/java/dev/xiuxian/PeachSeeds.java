package dev.xiuxian;

import java.util.ArrayList;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

final class PeachSeeds {
    private static final DustParticleOptions PINK=new DustParticleOptions(new org.joml.Vector3f(1,.36f,.62f),1.3f);
    private static class Seed {
        Vec3 pos,velocity;
        int age,repeat;
        Seed(Vec3 start,Vec3 target){pos=start;velocity=target.subtract(start).normalize().scale(2.5);}
    }
    private int cooldown=30;
    private final ArrayList<Seed> seeds=new ArrayList<>();
    void tick(SpiritBeast owner,ServerLevel level){
        if(!owner.isAlive()||owner.isNoAi())return;
        var target=owner.getTarget();
        if(cooldown>0)cooldown--;
        if(cooldown==0 && target instanceof ServerPlayer && target.isAlive() && owner.distanceToSqr(target)<400 && owner.hasLineOfSight(target)){
            cooldown=120;
            seeds.add(new Seed(owner.getEyePosition(),target.position().add(0,.5,0)));
        }
        seeds.removeIf(s->advance(owner,level,s));
    }
    private boolean advance(SpiritBeast mob,ServerLevel level,Seed s){
        if(++s.age>=600)return true;
        boolean again=s.repeat>0;
        if(again && --s.repeat>0)return false;
        Vec3 from=s.pos;
        var clip=level.clip(new ClipContext(from,from.add(s.velocity),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mob));
        Vec3 end=clip.getLocation();
        if(clip.getType()==HitResult.Type.BLOCK)end=end.add(Vec3.atLowerCornerOf(clip.getDirection().getNormal()).scale(.05));
        int steps=s.velocity.lengthSqr()==0?0:5;
        for(int i=0;i<=steps;i++){
            s.pos=from.lerp(end,steps==0?0:i/5.);
            Vec3 center=s.pos;
            if(steps>0||s.age%8==0)level.sendParticles(PINK,center.x,center.y,center.z,2,.1,.1,.1,.01);
            var players=level.getEntitiesOfClass(ServerPlayer.class,new AABB(center,center).inflate(3),p->
                p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.getBoundingBox().distanceToSqr(center)<=9 &&
                level.clip(new ClipContext(center,p.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mob)).getType()==HitResult.Type.MISS);
            if(again||!players.isEmpty()){
                level.sendParticles(ParticleTypes.CHERRY_LEAVES,center.x,center.y+.6,center.z,32,1,.6,1,.03);
                for(var p:players)p.hurt(mob.damageSources().indirectMagic(mob,mob),12);
                s.velocity=Vec3.ZERO;
                if(mob.getRandom().nextFloat()<.3f){s.repeat=12;return false;}
                return true;
            }
        }
        s.velocity=clip.getType()==HitResult.Type.BLOCK||s.age>=15?Vec3.ZERO:s.velocity.add(0,-.025,0);
        return false;
    }
}
