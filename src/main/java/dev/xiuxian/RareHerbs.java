package dev.xiuxian;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.level.block.Block;

enum RareHerbs {
    GOLD("gold_orchid",2,"金",HerbKind.STONE),
    JADE("jade_conk",2,"木",HerbKind.WOOD),
    DEW("dew_lotus",2,"水",HerbKind.TIDE),
    EMBER("ember_root",3,"火",HerbKind.SUN),
    EARTH("earth_seal",3,"土",HerbKind.SUN),
    SKY("sky_blossom",3,"木",HerbKind.WOOD),
    ICE("soul_lotus",3,"水",HerbKind.FROST);

    final String id;
    final int rank;
    final String element;
    final HerbKind habitat;
    RegistryObject<Block> block;

    RareHerbs(String id, int rank, String element, HerbKind habitat) {
        this.id=id;
        this.rank=rank;
        this.element=element;
        this.habitat=habitat;
    }

    static void register() {
        for (RareHerbs herb : values()) {
            herb.block = Xiuxian.BLOCKS.register(herb.id, () -> new QiHerb(herb.habitat));
            Xiuxian.ITEMS.register(herb.id, () -> new BlockItem(herb.block.get(),
                new Item.Properties().rarity(herb.rank == 2 ? Rarity.UNCOMMON : Rarity.RARE)) {
                @Override
                public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
                    super.appendHoverText(stack,level,tips,flag);
                    tips.add(Component.translatable("tooltip.xiuxian." + herb.id));
                }
            });
        }
    }
}
