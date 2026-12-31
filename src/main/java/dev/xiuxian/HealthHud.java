package dev.xiuxian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.gui.overlay.ForgeGui;

final class HealthHud {
    private static final ResourceLocation ICONS = new ResourceLocation("minecraft","textures/gui/icons.png");
    private static final int[] COLORS = {0xff5252,0xff8629,0xffdf38,0x46ed67,0x26e5e1,0x428aff,0xc365ff};
    private static final String[] MASK = {
        ".........","..##.##..",".#######.",".#######.",".#######.",
        "..#####..","...###...","....#....","........."
    };

    static boolean draw(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        if (!(mc.gui instanceof ForgeGui gui) || mc.options.hideGui || mc.gameMode == null
            || !mc.gameMode.canHurtPlayer() || !(mc.getCameraEntity() instanceof Player p)) return false;
        float hp = p.getHealth(), extra = p.getAbsorptionAmount();
        int tier = HealthBands.tier(hp);
        int x = g.guiWidth()/2 - 91, y = g.guiHeight() - gui.leftHeight;
        gui.leftHeight += extra > 0 ? 20 : 10;
        label(g, mc, tier + "×", x, y, COLORS[tier-1]);
        row(g, x, y, HealthBands.hearts(hp), tier, 10, p.level().getLevelData().isHardcore());
        if (extra > 0) {
            float hearts = HealthBands.hearts(extra);
            row(g, x, y-10, hearts, 4, (int)Math.ceil(hearts), false);
            if (extra > 20) label(g, mc, "+" + (int)Math.ceil(extra), x, y-10, COLORS[3]);
        }
        return true;
    }

    private static void label(GuiGraphics g, Minecraft mc, String text, int x, int y, int color) {
        g.drawString(mc.font, text, x - mc.font.width(text) - 3, y+1, color, true);
    }

    private static void row(GuiGraphics g, int x, int y, float count, int tier, int slots, boolean hardcore) {
        int v = hardcore ? 45 : 0;
        int color = COLORS[tier-1];
        for (int i=0; i<slots; i++, x+=8) {
            g.blit(ICONS,x,y,16,v,9,9);
            if (count <= i) continue;
            if (tier == 1) {
                g.blit(ICONS,x,y,count-i > .5f ? 52 : 61,v,9,9);
                continue;
            }
            int width = Math.min(9, Math.max(2, Math.round((count-i)*9)));
            for (int r=1; r<8; r++) {
                for (int c=1; c<Math.min(8,width); c++) {
                    if (MASK[r].charAt(c) != '#') continue;
                    int rgb = r==2 && c==2 ? 0xffffff : r>=5 || c==7 ? (color & 0xfefefe) >> 1 : color;
                    g.fill(x+c,y+r,x+c+1,y+r+1,0xff000000 | rgb);
                }
            }
        }
    }
}
