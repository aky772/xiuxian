package dev.xiuxian;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

final class HealthBands {
    private static final int[] LIMITS = {20, 50, 100, 200, 500, 1000, 2000};

    static int tier(float health) {
        int i = 0;
        while (i < LIMITS.length - 1 && health > LIMITS[i]) i++;
        return i + 1;
    }

    static float hearts(float health) {
        return Math.min(10, Math.max(0, health) * 10 / LIMITS[tier(health) - 1]);
    }

    // Forge 1.20.1 clamps generic.max_health to 1024 even for larger base values.
    static void enableTopTier() {
        if (Attributes.MAX_HEALTH instanceof RangedAttribute range && range.getMaxValue() < 2000) {
            ObfuscationReflectionHelper.setPrivateValue(RangedAttribute.class, range, 2000D, "f_22308_");
        }
    }
}
