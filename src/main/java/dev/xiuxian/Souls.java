package dev.xiuxian;

import java.util.*;
import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

final class Souls {
    static final String ELEMENTS="金木水火土雷";
    static final String[] IDS={"metal","wood","water","fire","earth","thunder"};
    static final int[] COLORS={0xffd45c,0x55d98a,0x49bfff,0xff543d,0xc68b48,0xb567ff};
    static final Map<String,RegistryObject<Item>> ALL=new HashMap<>();
    static class Orb extends Item {
        final int element;
        Orb(int i){super(new Properties());element=i;}
        public Component getName(ItemStack s){return Component.translatable(getDescriptionId()).withStyle(v->v.withColor(COLORS[element]));}
    }
    static void register(){
        for(int i=0;i<6;i++){
            final int index=i;
            for(String prefix:List.of("qi_","foundation_")){
                if(i==5 && prefix.equals("qi_"))continue;
                String id=prefix+IDS[i]+"_soul";
                ALL.put(id,Xiuxian.ITEMS.register(id,()->new Orb(index)));
            }
        }
    }
    static Item qi(char c){return ALL.get("qi_"+IDS[ELEMENTS.indexOf(c)]+"_soul").get();}
    static Item forKind(BeastKind k){
        int e=switch(k){
            case EAGLE,BONE_SERPENT->0;
            case MIRE_TOAD,PEACH->1;
            case PYTHON,SPIDER->2;
            case ASH_HOUND,CINDER_BOAR->3;
            case BOAR,KING->4;
            case LIZARD->5;
            default->-1;
        };
        return e<0?Items.AIR:ALL.get((k.health<40?"qi_":"foundation_")+IDS[e]+"_soul").get();
    }
    static Item material(String id){
        int i=switch(id){
            case "wind_feather","eagle_talon","bone_scale"->0;
            case "peach_branch","peach_blossom","toad_gall"->1;
            case "jade_scale","beast_marrow","frost_silk","frost_gland"->2;
            case "ashen_hide","cinder_tusk"->3;
            case "rockhide_plate","curved_tusk","thick_rock_plate","king_tusk"->4;
            case "thunder_scale","charged_spine"->5;
            default->-1;
        };
        return new Item(new Item.Properties()){
            public void appendHoverText(ItemStack s,Level l,List<Component> lines,TooltipFlag f){
                if(i>=0)lines.add(Component.literal(ELEMENTS.charAt(i)+"属性").withStyle(v->v.withColor(COLORS[i])));
            }
        };
    }
}
