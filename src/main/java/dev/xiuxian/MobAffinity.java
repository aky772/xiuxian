package dev.xiuxian;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="xiuxian")
public final class MobAffinity {
    public static String of(EntityType<?> type){
        var key=EntityType.getKey(type);
        if(!"xiuxian".equals(key.getNamespace()))return "";
        String id=key.getPath();
        if(id.startsWith("canglan_"))return "水";
        if(id.startsWith("chixiao_"))return "火";
        if(id.startsWith("wanjian_"))return "金";
        if(id.startsWith("xuanyue_"))return "土";
        return switch(id){
            case "rockhide_boar","rockhide_beast_king","qinglan_stone_sentinel" -> "土";
            case "marsh_viper","jade_scale_python","mire_toad","qinglan_talisman_guard" -> "木";
            case "frostback_spider" -> "水";
            case "ash_hound","cinder_boar" -> "火";
            case "bone_serpent","thundercrest_lizard","qinglan_sword_sentinel","qinglan_sword_immortal","sword_trial_projection" -> "金";
            default -> "";
        };
    }
    @SubscribeEvent public static void tooltip(ItemTooltipEvent e){
        if(e.getItemStack().getItem() instanceof SpawnEggItem egg){
            String element=of(egg.getType(e.getItemStack().getTag()));
            if(!element.isEmpty())e.getToolTip().add(Component.literal("五行 · "+element).withStyle(switch(element){
                case "金" -> ChatFormatting.GOLD;
                case "木" -> ChatFormatting.GREEN;
                case "水" -> ChatFormatting.AQUA;
                case "火" -> ChatFormatting.RED;
                default -> ChatFormatting.YELLOW;
            }));
        }
    }
}
