package dev.xiuxian;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class FormulaPage extends Item {
    static final List<String> IDS=List.of("qi_gathering","healing","cleansing","nourishing","foundation");
    final int index;
    FormulaPage(int i){super(new Properties().stacksTo(1));index=i;}
    static int mask(Player p){return CultivationFoundation.data(p).getInt("KnownPills");}
    static boolean knows(Player p,int i){return i>=0 && i<5 && (mask(p)&(1<<i))!=0;}
    public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer p && !p.isSpectator()){
            if(knows(p,index))p.displayClientMessage(Component.literal("已学会此丹方"),true);
            else{
                var t=CultivationFoundation.data(p);
                t.putInt("KnownPills",mask(p)|(1<<index));
                CultivationFoundation.save(p,t);
                p.sendSystemMessage(Component.literal("已参悟 · ").append(stack.getHoverName()));
                if(!p.getAbilities().instabuild)stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    static double rate(Player p){return GoldenCore.active(p)?.95:FoundationBreakthrough.founded(p)?.85:.70;}
}
