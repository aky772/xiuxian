package dev.xiuxian;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.gametest.*;

@GameTestHolder("qi_test")
@PrefixGameTestTemplate(false)
public class WuxingSpawnTests {
    @GameTest(template="empty")
    public static void wildPools(GameTestHelper h) {
        var biomes=h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var seen=new java.util.HashSet<>();
        int count=0;
        for(var key:biomes.keySet()){
            if(!key.getNamespace().equals("xiuxian")) continue;
            count++;
            var pool=biomes.get(key).getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
            int total=0;
            for(var e:pool){
                h.assertTrue(Beasts.TYPES.values().stream().anyMatch(t->t.get()==e.type),"unexpected spawn "+key);
                seen.add(e.type);
                total+=e.getWeight().asInt();
            }
            h.assertTrue(total==(key.getPath().equals("cangming_abyss")?0:100),"weights "+key);
        }
        h.assertTrue(count==23 && seen.size()==14,"biomes and species");
        BeastGameTests.biomeSpawnListsAreRegistered(h);
    }
}
