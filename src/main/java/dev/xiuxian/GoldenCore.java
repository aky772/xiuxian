package dev.xiuxian;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

/** Foundation remains at IX for skill, quest and manual eligibility. */
final class GoldenCore {
    record State(int layer, int rest) {}
    record Attempt(boolean pill) {}
    static final int COST = 200;
    static int chance(boolean pill) { return pill ? 80 : 0; }
    static boolean active(Player p) {
        return FoundationBreakthrough.founded(p) && CultivationFoundation.data(p).getInt("CoreLayer") > 0;
    }
    static int cumulativeLayer(Player p) {
        return Cultivation.progress(p).level()+RealmProgression.layer(p)+(active(p)?progress(p).level():0);
    }
    static int base() { return RealmProgression.base(FoundationBreakthrough.CORE_HOURS.get()*3.0); }
    static CultivationProgress progress(Player p) {
        var t=CultivationFoundation.data(p);
        int level=Math.max(1,Math.min(9,t.getInt("CoreLayer")));
        int prior=t.contains("CoreBase")?t.getInt("CoreBase"):base();
        return new CultivationProgress(level,RealmProgression.rescale(t.getInt("CoreProgress"),prior,base(),level));
    }
    static void advance(ServerPlayer p,int points) {
        if (!active(p) || CultivationFoundation.coverage(p)<9) return;
        var before=progress(p);
        var after=before.advance(points,base(),9);
        if (before.equals(after)) return;
        var t=CultivationFoundation.data(p);
        t.putInt("CoreLayer",after.level());
        t.putInt("CoreProgress",after.points());
        t.putInt("CoreBase",base());
        CultivationFoundation.save(p,t);
        if (after.level()>before.level()) {
            promote(p,after.level()-before.level());
            p.sendSystemMessage(Component.translatable("core.xiuxian.layer_up",after.level()));
        }
    }
    private static void promote(ServerPlayer p,int amount) {
        float old=p.getMaxHealth();
        Cultivation.applyAttributes(p);
        ManualPractice.promote(p,amount);
        p.setHealth(Math.min(p.getMaxHealth(),p.getHealth()+Math.max(0,p.getMaxHealth()-old)));
    }
    static int rest(ServerPlayer p) {
        long ticks=CultivationFoundation.data(p).getLong("CoreRestUntil")-p.level().getGameTime();
        return (int)((Math.max(0,Math.min(1200,ticks))+19)/20);
    }
    static ItemStack pill(Player p) {
        for(var stack:p.getInventory().items) if(stack.is(RealmPills.UNITY.item.get())) return stack;
        return p.getOffhandItem().is(RealmPills.UNITY.item.get())?p.getOffhandItem():ItemStack.EMPTY;
    }
    static boolean attempt(ServerPlayer p,boolean assisted,int roll) {
        if(!assisted || !p.isAlive() || p.isSpectator() || !FoundationBreakthrough.founded(p) || active(p)
                || FoundationBreakthrough.weakness(p)>0 || rest(p)>0 || roll<0 || roll>=100
                || CultivationFoundation.coverage(p)<9) return false;
        var before=RealmProgression.progress(p);
        int base=RealmProgression.foundationBase();
        double mana=CultivationFoundation.mana(p);
        if(before.level()!=9 || !before.full(base) || !Double.isFinite(mana) || mana<COST) return false;
        ItemStack aid=assisted?pill(p):ItemStack.EMPTY;
        if(assisted && aid.isEmpty()) return false;
        if(assisted && !p.getAbilities().instabuild) aid.shrink(1);
        var tag=CultivationFoundation.data(p);
        tag.putDouble("Mana",mana-COST);
        if(roll<chance(assisted)) {
            tag.putInt("CoreLayer",1);
            tag.putInt("CoreProgress",0);
            tag.putInt("CoreBase",base());
            tag.remove("CoreRestUntil");
            CultivationFoundation.save(p,tag);
            promote(p,1);
            p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                p.getX(),p.getY()+1,p.getZ(),45,.6,.9,.6,.07);
            p.level().playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP,
                net.minecraft.sounds.SoundSource.PLAYERS,1,1);
            p.sendSystemMessage(Component.translatable("realm.xiuxian.success",Component.translatable("realm.xiuxian.stage_2")));
        } else {
            tag.putLong("CoreRestUntil",p.level().getGameTime()+1200);
            CultivationFoundation.save(p,tag);
            RealmProgression.save(p,new CultivationProgress(9,(int)(before.required(base)*9L/10)));
            p.sendSystemMessage(Component.translatable("realm.xiuxian.failed"));
        }
        Cultivation.sync(p);
        return true;
    }
    static void sync(ServerPlayer p) {
        Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new State(active(p)?progress(p).level():0,rest(p)));
    }
    static void network() {
        Cultivation.CHANNEL.messageBuilder(State.class,24,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.writeVarInt(m.layer());b.writeVarInt(m.rest());})
            .decoder(b->new State(b.readVarInt(),b.readVarInt()))
            .consumerMainThread((m,c)->{ClientState.coreLayer=m.layer();ClientState.rest=m.rest();c.get().setPacketHandled(true);}).add();
        Cultivation.CHANNEL.messageBuilder(Attempt.class,25,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->b.writeBoolean(m.pill())).decoder(b->new Attempt(b.readBoolean()))
            .consumerMainThread((m,c)->{
                var p=c.get().getSender();
                if(p!=null) attempt(p,m.pill(),p.getRandom().nextInt(100));
                c.get().setPacketHandled(true);
            }).add();
    }
}
