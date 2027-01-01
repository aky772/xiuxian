package dev.xiuxian;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.*;

final class TrainingBar {
    static final Set<String> BOOKS=Set.of("basic_sword","piercing_sword","metal_origin","greenwood","dark_water","scarlet_fire","thick_earth");
    static CompoundTag client=new CompoundTag();
    static int size(int realm){return switch(realm){case 0->2;case 1->4;case 2->5;case 3->6;default->7;};}
    static int slots(ServerPlayer p){return size(GoldenCore.active(p)?2:FoundationBreakthrough.founded(p)?1:0);}
    static boolean basic(CombatSkills.Skill s){
        return s!=null && BOOKS.contains(s.family()) && s.page()>=0 && s.page()<2 && !(s.family().equals("piercing_sword")&&s.page()==1);
    }
    static String key(CombatSkills.Skill s){
        if(s.sword())return s.family().equals("piercing_sword")?"dash":s.page()==0?"stab":"sweep";
        return SpellManuals.element(ManualDefinition.find(s.family()),s.page())+s.page();
    }
    static int practice(Player p,CombatSkills.Skill s){return CultivationFoundation.data(p).getInt("Practice_"+key(s));}
    static boolean allowed(ServerPlayer p,CombatSkills.Skill s){
        if(s==null||!Cultivation.initiated(p)||SpiritRoots.pending(p))return false;
        var m=CultivationFoundation.active(p);
        if(basic(s))return practice(p,s)>=320 || m!=null && m.family().equals(s.family());
        if(s.family().equals("piercing_sword") && s.page()==1)return false;
        return FoundationBreakthrough.founded(p)&&m!=null&&s.activeFor(m)&&
            (s.legacy()?SwordCombat.available(p).contains(s.art()):CombatSkills.pageAvailable(p,m,s.page()));
    }
    static String slot(int i){return "Bar"+i;}
    static void update(ServerPlayer p,boolean reset){
        var t=CultivationFoundation.data(p);
        var m=CultivationFoundation.active(p);
        for(int i=0;i<7;i++){
            String k=slot(i);
            if(reset||i>=slots(p)||!allowed(p,CombatSkills.byId(t.getString(k))))t.remove(k);
        }
        if(m!=null && (reset||!t.getBoolean("BarReady")||java.util.stream.IntStream.range(0,slots(p)).allMatch(i->t.getString(slot(i)).isEmpty()))){
            for(int i=0;i<2;i++){
                var s=CombatSkills.page(m,i);
                if(allowed(p,s))t.putString(slot(i),s.id());
            }
            t.putBoolean("BarReady",true);
        }
        CultivationFoundation.save(p,t);
    }
    static void equip(ServerPlayer p,int i,String id){
        if(i<0||i>=slots(p)||(!id.isEmpty()&&!allowed(p,CombatSkills.byId(id))))return;
        var t=CultivationFoundation.data(p);
        for(int j=0;j<7;j++)if(id.equals(t.getString(slot(j))))t.remove(slot(j));
        t.putString(slot(i),id);
        CultivationFoundation.save(p,t);
    }
    static void sync(ServerPlayer p){
        var t=CultivationFoundation.data(p);
        var out=new CompoundTag();
        out.putLong("MetalFull",t.getLong("MetalFull"));
        out.putLong("SpearFull",t.getLong("SpearFull"));
        if(SpiritRoots.pending(p))for(int i=0;i<3;i++)out.putString("Option"+i,t.getString("Option"+i));
        for(int i=0;i<slots(p);i++)out.putString(slot(i),t.getString(slot(i)));
        for(var s:CombatSkills.ALL)if(allowed(p,s)){
            out.putInt(s.id(),basic(s)?practice(p,s)/4:100);
            String timer=basic(s)?"Until"+s.id():s.page()>=2?"FoundationUntil_"+s.family()+":"+s.page():s.sword()?"SwordUntil_"+s.art():"Until"+s.id();
            out.putLong("until"+s.id(),t.getLong(timer));
        }
        Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Snapshot(out));
    }
    record Snapshot(CompoundTag state){}
    record Request(int action,int index,String id){}
    static void network(){
        FireArts.network();
        Cultivation.CHANNEL.messageBuilder(Snapshot.class,201,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeNbt(m.state)).decoder(b->new Snapshot(b.readNbt()))
            .consumerMainThread((m,c)->{client=m.state;c.get().setPacketHandled(true);}).add();
        Cultivation.CHANNEL.messageBuilder(Request.class,202,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->{b.writeInt(m.action);b.writeInt(m.index);b.writeUtf(m.id,96);})
            .decoder(b->new Request(b.readInt(),b.readInt(),b.readUtf(96)))
            .consumerMainThread((m,c)->{
                var p=c.get().getSender();
                if(p!=null&&p.isAlive()&&!p.isSpectator()){
                    switch(m.action){
                        case 9 -> MeridianMenu.open(p);
                        case 7 -> StarMenu.open(p);
                        case 8 -> RealmPills.cross(p);
                        case 4 -> GateMenu.open(p);
                        case 5,6 -> {
                            if(m.id.equals("manual:dark_water:0")||m.id.equals("manual:dark_water:1"))
                                WaterArts.release(p,m.id.endsWith(":0")?0:1,m.action==6);
                            else if(m.id.equals("manual:greenwood:1"))NatureArts.release(p,m.action==6);
                            else FireArts.release(p,m.action==6);
                        }
                        case 0 -> SpiritRoots.choose(p,m.index);
                        case 1 -> equip(p,m.index,m.id);
                        case 2 -> update(p,true);
                        case 3 -> {
                            if(m.index>=0&&m.index<slots(p)){
                                String id=CultivationFoundation.data(p).getString(slot(m.index));
                                if(id.equals(m.id)&&allowed(p,CombatSkills.byId(id)))CombatSkills.cast(p,id);
                            }
                        }
                        default -> {}
                    }
                    sync(p);
                }
                c.get().setPacketHandled(true);
            }).add();
    }
    private static void trail(net.minecraft.server.level.ServerLevel level,net.minecraft.world.phys.Vec3 a,net.minecraft.world.phys.Vec3 b){
        int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)/2));
        for(int i=0;i<n;i++)SwordEffects.trail(level,a.lerp(b,(double)i/n),a.lerp(b,(double)(i+1)/n));
    }
    static boolean cast(ServerPlayer p,CombatSkills.Skill s){
        if(!allowed(p,s)||!p.isAlive()||p.isSpectator())return false;
        if(!s.sword())return SpellManuals.castBook(p,s.page(),ManualDefinition.find(s.family()));
        if(!(p.getMainHandItem().getItem() instanceof net.minecraft.world.item.SwordItem)){
            p.displayClientMessage(Component.literal("请先手持剑"),true);return false;
        }
        String art=key(s);
        boolean dash=art.equals("dash"),sweep=art.equals("sweep");
        int cost=dash?18:sweep?10:5;
        long now=p.level().getGameTime();
        var data=CultivationFoundation.data(p);
        if(data.getLong("Until"+s.id())>now||data.getLong("SwordGlobalUntil")>now){
            p.displayClientMessage(Component.translatable("message.xiuxian.art_cooldown"),true);
            return false;
        }
        if(!CultivationFoundation.spendMana(p,cost)){
            p.displayClientMessage(Component.translatable("message.xiuxian.not_enough_mana"),true);return false;
        }
        data=CultivationFoundation.data(p);
        data.putLong("Until"+s.id(),now+(dash?120:sweep?60:30));
        data.putLong("SwordGlobalUntil",now+8);
        CultivationFoundation.save(p,data);
        var level=p.serverLevel();
        var start=p.position();
        var dir=p.getLookAngle();
        if(dash){
            var horizontal=dir.multiply(1,0,1).normalize();
            var end=start;
            for(int i=1;i<=32;i++){
                var delta=horizontal.scale(i*.25);
                var box=p.getBoundingBox().move(delta);
                if(!level.getWorldBorder().isWithinBounds(box)||!level.noCollision(p,box)||
                    !level.getEntities(p,box.inflate(.45),e->e instanceof net.minecraft.world.entity.LivingEntity).isEmpty())break;
                end=start.add(delta);
            }
            p.connection.teleport(end.x,end.y,end.z,p.getYRot(),p.getXRot());
            trail(level,start.add(0,1,0),end.add(0,1,0));
        }
        boolean hit=false;
        double reach=sweep?3.5:dash?3:4.5;
        var eye=p.getEyePosition();
        var enemies=level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,p.getBoundingBox().inflate(reach),
            e->SwordCombat.validTarget(p,e)&&p.hasLineOfSight(e)&&p.distanceTo(e)<=reach);
        enemies.sort(WaterArts.order(p.position()));
        for(var e:enemies){
            var delta=e.getBoundingBox().getCenter().subtract(eye);
            if(sweep?delta.normalize().dot(dir)<.259:!e.getBoundingBox().inflate(.45).clip(eye,eye.add(dir.scale(reach))).isPresent()&&!e.getBoundingBox().inflate(.45).contains(eye))continue;
            float dmg=(float)(SwordCombat.attackBase(p,e)*(dash?1.8:sweep?1.2:1.5)*QiTraining.multiplier(p,art)*FoundationBreakthrough.power(p)*ForgingEffects.swordDamageMultiplier(p.getMainHandItem(),e));
            if(e.hurt(p.damageSources().playerAttack(p),ArtDamage.resolve(p,dmg,false,""))){
                hit=true;
                p.setLastHurtMob(e);
                ForgingEffects.onSwordHit(p,e);
                SwordEffects.hit(level,e.getBoundingBox().getCenter());
                if(!sweep)break;
            }
        }
        if(sweep)level.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,eye.x+dir.x,eye.y-.35,eye.z+dir.z,1,0,0,0,0);
        else trail(level,eye,eye.add(dir.scale(reach)));
        QiTraining.gain(p,art,cost,hit?4:1);
        return true;
    }
}

