package dev.xiuxian;

import java.util.*;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import static dev.xiuxian.FireArts.*;
import static dev.xiuxian.NatureArts.*;

@Mod.EventBusSubscriber(modid="xiuxian",value=Dist.CLIENT)
public final class FireRenderer {
    private static ResourceLocation tex(String id){return new ResourceLocation("xiuxian","textures/fx/scarlet_"+id+".png");}
    private static final ResourceLocation SHEET=tex("ball"), WAVE=tex("ring"), FLAMES=tex("wrap"), STREAM=tex("beam");
    private record Visual(Fx fx,long start){}
    private static final List<Visual> active=new ArrayList<>();
    static void accept(Fx f){
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        if(f.kind()==WaterArts.END||f.kind()==WaterArts.ORB){
            active.removeIf(v->v.fx.caster()==f.caster()&&v.fx.kind()==WaterArts.ORB);
            if(f.kind()==WaterArts.END)return;
        }
        if(f.kind()>=BRANCH&&f.kind()<=CLEAR){
            active.removeIf(v->v.fx.caster()==f.caster()&&v.fx.age()==f.age()&&
                (v.fx.kind()==SEED||v.fx.kind()==BRANCH));
            if(f.kind()==CLEAR)return;
        }
        if(f.kind()==STOP||f.kind()==CHARGE||f.kind()==BALL)
            active.removeIf(v->v.fx.caster()==f.caster()&&v.fx.kind()==(f.kind()==BALL?BALL:CHARGE));
        if(f.kind()!=STOP)active.add(new Visual(f,level.getGameTime()));
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel().isClientSide())active.clear();}
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||active.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var camera=e.getCamera();
        Vec3 eye=camera.getPosition();
        Vec3 right=new Vec3(camera.getLeftVector()).scale(-1),up=new Vec3(camera.getUpVector());
        var matrix=e.getPoseStack().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        try{
            for(var it=active.iterator();it.hasNext();){
                var v=it.next();
                Fx f=v.fx;
                float t=(mc.level.getGameTime()-v.start)+e.getPartialTick();
                int life=switch(f.kind()){case MetalArts.SPIKE->2;case MetalArts.GUARD->MetalArts.DURATION;case MetalArts.FLASH->7;case WaterArts.ORB->103;case WaterArts.BOLT->1;case WaterArts.POOL->60;case QUAKE->22;case BRANCH->2;case SEED->10;case FLOWER->16;case SPEAR->14;case CHARGE->44;case BALL->2;case BEAM->4;default->12;};
                if(t>=life||t<0){it.remove();continue;}
                Vec3 a=f.a().subtract(eye), b=f.b().subtract(eye);
                if(f.kind()>=MetalArts.SPIKE){
                    if(f.kind()==MetalArts.SPIKE){
                        Vec3 d=b.subtract(a).normalize();
                        Vec3 tip=a.lerp(b,Math.min(1,t));
                        Vec3 side=d.cross(Math.abs(d.y)>.98?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
                        int alpha=(int)(245*Math.min(1,2-t));
                        var buf=begin(NEEDLE);
                        for(Vec3 axis:new Vec3[]{side,d.cross(side)}){
                            Vec3 tail=tip.subtract(d.scale(.65+.85*Math.min(1,t*3))),w=axis.scale(.34);
                            vertex(buf,matrix,tail.add(w),0,0,alpha);
                            vertex(buf,matrix,tail.subtract(w),0,1,alpha);
                            vertex(buf,matrix,tip.subtract(w),1,1,alpha);
                            vertex(buf,matrix,tip.add(w),1,0,alpha);
                        }
                        BufferUploader.drawWithShader(buf.end());
                    }else{
                        var p=mc.level.getEntity(f.caster());
                        if(p==null||!p.isAlive()){it.remove();continue;}
                        Vec3 base=p.getPosition(e.getPartialTick()).subtract(eye);
                        boolean self=p==camera.getEntity()&&!camera.isDetached();
                        boolean flash=f.kind()==MetalArts.FLASH;
                        double angle=t*.048;
                        float fade=flash?1-t/7:Math.min(1,(MetalArts.DURATION-t)/8);
                        if(!flash)wrap(matrix,base,.78,self?.91:2.25,t*.014f,(int)(135*fade),ARMOR);
                        sprite(matrix,STAR,base.add(0,flash&&!self?.83:.055,0),
                            new Vec3(Math.cos(angle),0,Math.sin(angle)),new Vec3(-Math.sin(angle),0,Math.cos(angle)),
                            flash?.82+t*.23:1.42,-1,(int)((flash?255:115)*fade));
                    }
                    continue;
                }
                if(f.kind()>=BRANCH){
                    nature(matrix,f,a,b,t,right,up);
                    continue;
                }
                switch(f.kind()){
                    case CHARGE -> {
                        var p=mc.level.getEntity(f.caster());
                        if(p==null||!p.isAlive()){it.remove();continue;}
                        Vec3 origin=p.getPosition(e.getPartialTick()).subtract(eye);
                        float power=Math.min(1,t/MAX);
                        boolean self=p==camera.getEntity()&&!camera.isDetached();
                        float height=self?.55f+.37f*power:1.15f+1.55f*power;
                        wrap(matrix,origin,.72,height,t*.022f,(int)(65+power*95));
                        wrap(matrix,origin,.93,height*.78,-t*.032f,(int)(40+power*60));
                    }
                    case BALL -> {
                        Vec3 pos=a.lerp(b,Math.min(t,1));
                        Vec3 dir=b.subtract(a).normalize();
                        double length=Math.min(1.6,pos.distanceTo(a)+f.age()*2.5);
                        if(length>.1)beam(matrix,pos.subtract(dir.scale(length)),pos,.32f,110,(f.age()+t)*-.18f);
                        int frame=f.age()<4?f.age():4+f.age()%4;
                        sprite(matrix,SHEET,pos,right,up,.49,frame,255);
                    }
                    case BEAM -> {
                        float fade=1-t/4;
                        Vec3 start=a.add(b.subtract(a).normalize().scale(Math.min(.65,a.distanceTo(b)*.4))).add(0,-.27,0);
                        beam(matrix,start,b,.52f+fade*.32f,(int)(fade*210),-t*.24f);
                        sprite(matrix,WAVE,b,right,up,.35+t*.13,-1,(int)(170*fade));
                    }
                    case BURST -> {
                        Vec3 center=a.subtract(f.b().scale(.13));
                        sprite(matrix,SHEET,center,right,up,1.05+t*.055,8+(int)(t*8/12),(int)(255*(1-t/15)));
                        sprite(matrix,WAVE,center,new Vec3(1,0,0),new Vec3(0,0,1),.48+t*.18,-1,(int)(185*(1-t/12)));
                        if(t<4)sprite(matrix,WAVE,center,right,up,.6+t*.17,-1,(int)(135*(1-t/4)));
                    }
                }
            }
        }finally{
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }
    private static ResourceLocation asset(String name){
        return new ResourceLocation("xiuxian","textures/fx/"+name+".png");
    }
    private static final ResourceLocation TWIG=asset("branch"),BLOOM=asset("flower"),HALO=asset("wave"),
        DUST=asset("quake"),ROCK=asset("spear");
    private static void additive(){
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
    }
    private static final ResourceLocation WATER=asset("water_orb"),JET=asset("water_bolt"),WHIRL=asset("vortex");
    private static void ringPoint(BufferBuilder buf,Matrix4f m,Vec3 pos,double scale,double angle,double u,double radius,int alpha){
        Vec3 point=pos.add(Math.cos(angle+u)*radius*scale,0,Math.sin(angle+u)*radius*scale);
        vertex(buf,m,point,(float)(.5+.5*Math.cos(u)*radius),(float)(.5+.5*Math.sin(u)*radius),alpha);
    }
    private static void quakeRing(Matrix4f m,Vec3 pos,float age){
        var buf=begin(DUST);
        double scale=.4+2.9*(1-Math.pow(1-Math.min(1,age/5),3));
        int alpha=(int)(255*Math.min(1,(22-age)/10));
        for(int ring=0;ring<2;ring++){
            double lo=ring==0?.18:.45,hi=ring==0?.45:1,angle=age*(ring==0?-.041:.029);
            for(int i=0;i<96;i++){
                double u=i*Math.PI/48,v=(i+1)*Math.PI/48;
                ringPoint(buf,m,pos,scale,angle,u,lo,alpha);
                ringPoint(buf,m,pos,scale,angle,u,hi,alpha);
                ringPoint(buf,m,pos,scale,angle,v,hi,alpha);
                ringPoint(buf,m,pos,scale,angle,v,lo,alpha);
            }
        }
        BufferUploader.drawWithShader(buf.end());
    }
    private static void nature(Matrix4f m,Fx f,Vec3 a,Vec3 b,float t,Vec3 right,Vec3 up){
        RenderSystem.defaultBlendFunc();
        Vec3 pos=a.lerp(b,Math.min(1,t));
        switch(f.kind()){
            case WaterArts.ORB -> {
                var mc=Minecraft.getInstance();
                if(mc.level.getEntity(f.caster()) instanceof net.minecraft.world.entity.LivingEntity p&&p.isAlive()){
                    float partial=mc.getFrameTime();
                    Vec3 origin=WaterArts.hand(p,partial).subtract(mc.gameRenderer.getMainCamera().getPosition());
                    double r=.33*Math.min(1,t/7)*(1+.25*Math.max(0,1-Math.abs(t%20-18)/2));
                    if(p==mc.player&&!mc.gameRenderer.getMainCamera().isDetached()){
                        origin=right.scale(.36).add(up.scale(-.23))
                            .add(new Vec3(mc.gameRenderer.getMainCamera().getLookVector()).scale(.73));
                        r*=.55;
                    }
                    sprite(m,WATER,origin.add(0,.035*Math.sin(t*.15),0),right,up,r,(int)(t/2)%16,255);
                }
            }
            case WaterArts.POOL -> {
                for(int i=0;i<2;i++){
                    double angle=t*(i==0?.30:.45);
                    sprite(m,WHIRL,a.add(0,i*.014,0),new Vec3(Math.cos(angle),0,Math.sin(angle)),
                        new Vec3(-Math.sin(angle),0,Math.cos(angle)),(i==0?1.5:.975)*Math.min(1,t/3),-1,
                        (int)((i==0?230:130)*Math.min(1,(60-t)/6)));
                }
            }
            case SEED -> sprite(m,BLOOM,pos,right,up,.47,0,255);
            case FLOWER -> {
                float scale=Math.min(1,t/7);
                sprite(m,BLOOM,a.add(0,scale*.65,0),right,up,.48+scale*1.05,(int)t,255);
                if(t>=4){
                    additive();
                    double angle=t*.08;
                    Vec3 x=new Vec3(Math.cos(angle),0,Math.sin(angle));
                    sprite(m,HALO,a,x,new Vec3(-x.z,0,x.x),.2+Math.min(1,(t-4)/5)*2.8,-1,
                        (int)(220*Math.min(1,(16-t)/6)));
                }
            }
            case QUAKE -> quakeRing(m,a,t);
            case SPEAR,BRANCH,WaterArts.BOLT -> {
                boolean rock=f.kind()==SPEAR;
                Vec3 d=b.subtract(a).normalize();
                Vec3 side=d.cross(Math.abs(d.y)>.98?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
                var buf=begin(rock?ROCK:f.kind()==WaterArts.BOLT?JET:TWIG);
                for(Vec3 axis:new Vec3[]{side,d.cross(side)}){
                    if(rock){
                        int frame=t<3?(int)t:t<9?3:t<11?4:5;
                        float u=frame/6f,v=(frame+1)/6f;
                        Vec3 w=axis.scale(.5);
                        vertex(buf,m,a.subtract(w),u,.823f,255);
                        vertex(buf,m,b.subtract(w),u,.19f,255);
                        vertex(buf,m,b.add(w),v,.19f,255);
                        vertex(buf,m,a.add(w),v,.823f,255);
                    }else{
                        Vec3 tail=pos.subtract(d.scale(2.3)),w=axis.scale(.66);
                        vertex(buf,m,tail.add(w),0,0,255);
                        vertex(buf,m,tail.subtract(w),0,1,255);
                        vertex(buf,m,pos.subtract(w),1,1,255);
                        vertex(buf,m,pos.add(w),1,0,255);
                    }
                }
                BufferUploader.drawWithShader(buf.end());
            }
        }
        additive();
    }
    private static BufferBuilder begin(ResourceLocation tex){
        RenderSystem.setShaderTexture(0,tex);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        return b;
    }
    private static void vertex(BufferBuilder b,Matrix4f m,Vec3 p,float u,float v,int alpha){
        b.vertex(m,(float)p.x,(float)p.y,(float)p.z).uv(u,v).color(255,255,255,alpha).endVertex();
    }
    private static void sprite(Matrix4f m,ResourceLocation texture,Vec3 pos,Vec3 x,Vec3 y,double r,int frame,int alpha){
        var b=begin(texture);
        x=x.scale(r);y=y.scale(r);
        float u=frame<0?0:(frame%4)*.25f,v=frame<0?0:(frame/4)*.25f,w=frame<0?1:.25f;
        vertex(b,m,pos.subtract(x).add(y),u,v,alpha);
        vertex(b,m,pos.subtract(x).subtract(y),u,v+w,alpha);
        vertex(b,m,pos.add(x).subtract(y),u+w,v+w,alpha);
        vertex(b,m,pos.add(x).add(y),u+w,v,alpha);
        BufferUploader.drawWithShader(b.end());
    }
    private static void wrap(Matrix4f m,Vec3 pos,double radius,double h,float scroll,int alpha){
        wrap(m,pos,radius,h,scroll,alpha,FLAMES);
    }
    private static final ResourceLocation NEEDLE=asset("metal_spike"),ARMOR=asset("metal_guard"),STAR=asset("metal_flash");
    private static void wrap(Matrix4f m,Vec3 pos,double radius,double h,float scroll,int alpha,ResourceLocation texture){
        var b=begin(texture);
        for(int i=0;i<32;i++){
            double a=i*Math.PI/16,c=(i+1)*Math.PI/16;
            Vec3 x=pos.add(radius*Math.cos(a),.025,radius*Math.sin(a));
            Vec3 y=pos.add(radius*Math.cos(c),.025,radius*Math.sin(c));
            float u=i/16f+scroll;
            vertex(b,m,x,u,.999f,alpha);
            vertex(b,m,x.add(0,h,0),u,0,alpha);
            vertex(b,m,y.add(0,h,0),u+.0625f,0,alpha);
            vertex(b,m,y,u+.0625f,.999f,alpha);
        }
        BufferUploader.drawWithShader(b.end());
    }
    private static void beam(Matrix4f m,Vec3 a,Vec3 end,float width,int alpha,float scroll){
        Vec3 d=end.subtract(a).normalize();
        Vec3 side=d.cross(Math.abs(d.y)>.98?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        float u=scroll+(float)a.distanceTo(end)/4;
        var b=begin(STREAM);
        for(Vec3 axis:new Vec3[]{side,d.cross(side)}){
            Vec3 w=axis.scale(width);
            vertex(b,m,a.add(w),scroll,0,alpha);
            vertex(b,m,a.subtract(w),scroll,1,alpha);
            vertex(b,m,end.subtract(w),u,1,alpha);
            vertex(b,m,end.add(w),u,0,alpha);
        }
        BufferUploader.drawWithShader(b.end());
    }
}
