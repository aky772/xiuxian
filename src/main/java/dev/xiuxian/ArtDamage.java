package dev.xiuxian;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;

final class ArtDamage {
    static final ResourceKey<DamageType> MAGIC=ResourceKey.create(Registries.DAMAGE_TYPE,new ResourceLocation("xiuxian","art_magic"));
    static int bonus(ServerPlayer p,boolean spell){return MeridianMenu.points(p,spell?3:0);}
    static double factor(boolean spell,int rate,int extra,int efficacy,double roll){
        double scale=spell?.7:1;
        boolean crit=roll<Math.min(100,rate)*scale/100;
        return (1+efficacy/100.0)*(crit?1+extra*scale/100:1);
    }
    static float resolve(ServerPlayer p,float raw,boolean spell,String element){
        int rank=InnerArts.active(p,1);
        int rate=5*MeridianMenu.points(p,1)+InnerArts.BODY[rank];
        int extra=10*MeridianMenu.points(p,2)+InnerArts.CRIT[rank];
        return (float)(raw*factor(spell,rate,extra,element.isBlank()?0:5*MeridianMenu.points(p,4),p.getRandom().nextDouble()));
    }
    static boolean spell(ServerPlayer p,LivingEntity victim,float raw,String element){
        var type=p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(MAGIC);
        return spell(p,victim,raw,element,new DamageSource(type,p,p));
    }
    static boolean spell(ServerPlayer p,LivingEntity victim,float raw,String element,DamageSource source){
        float damage=resolve(p,raw,true,element);
        float reduced=CombatRules.getDamageAfterAbsorb(damage,victim.getArmorValue()*.5f,(float)victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        return victim.hurt(source,reduced);
    }
}
