package dev.xiuxian;

import java.util.ArrayList;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

record RootLore(String title, String verse, String story) {
    static RootLore of(String r) {
        return switch (r.length()) {
            case 1 -> new RootLore("天灵根 · "+r,"一气独清，万法归源。",
                "天生亲和一方天地，修习同属术法事半功倍。然五行有制，亦有所短。");
            case 2 -> SpiritRoots.feeds(SpiritRoots.pair(r))
                ? new RootLore("双灵根 · 相生","二气相辅，生生不息。",
                    "体内灵力循环往复，彼此滋养，吐纳之间自有天地助益。")
                : new RootLore("双灵根 · 相克","二气相争，阴阳未济。",
                    "灵力相互冲撞，行功多有阻滞。然天地万物，相克亦可相成，若得机缘，或能另辟大道。");
            case 3 -> new RootLore("三灵根 · 平衡","三气并存，各循其道。",
                "资质平和，根基稳固，无先天之偏，亦无五行之困。");
            case 4 -> new RootLore("四灵根 · 杂糅","四气交织，灵力难凝。",
                "虽能感应诸般天地灵气，施展术法时却难免有所损耗。");
            default -> new RootLore("五灵根 · 五行俱全","五行俱备，清浊未分。",
                "天地灵气皆可纳入体内，然五气同修，道途漫长。世人皆言其驳杂，却少有人知其尽头。");
        };
    }

    static void show(GuiGraphics g, Font font, int width, int mx, int my, String r, int grade) {
        if (r.isEmpty() || grade<0 || grade>3) return;
        var lore=of(r);
        var lines=new ArrayList<FormattedCharSequence>();
        int wrap=Math.min(210, Math.max(mx,width-mx)-25);
        lines.addAll(font.split(Component.literal("✦ "+lore.title+"  ·  "+SpiritRoots.GRADES[grade])
            .withStyle(s->s.withColor(0xffd483).withBold(true)),wrap));
        lines.addAll(font.split(Component.literal(lore.verse).withStyle(s->s.withColor(0x89eed3)),wrap));
        lines.addAll(font.split(Component.literal(lore.story).withStyle(s->s.withColor(0xe1dfd3)),wrap));
        lines.add(FormattedCharSequence.EMPTY);
        lines.addAll(font.split(Component.literal(SpiritRoots.description(r)).withStyle(s->s.withColor(0xa2ccea)),wrap));
        lines.addAll(font.split(Component.literal(SpiritRoots.gradeText(grade)).withStyle(s->s.withColor(0xe6be81)),wrap));
        g.renderTooltip(font,lines,mx,my);
    }
}
