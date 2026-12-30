package dev.xiuxian;

import net.minecraft.network.chat.Component;

final class RealmView {
    static int realm() {
        return ClientState.coreLayer>0?2:FoundationBreakthrough.client.founded()?1:0;
    }
    static int layer() {
        return switch(realm()) {
            case 2 -> ClientState.coreLayer;
            case 1 -> FoundationBreakthrough.client.layer();
            default -> ClientState.level;
        };
    }
    static Component name(int realm) { return Component.translatable("realm.xiuxian.stage_"+realm); }
    static Component title() {
        if (layer()==0) return Component.translatable("screen.xiuxian.mortal");
        if (realm()==2) return Component.translatable("realm.xiuxian.layer",name(2),layer());
        return Component.translatable("realm.xiuxian."+(realm()==1?"foundation_":"qi_")+layer());
    }
}
