package dev.xiuxian;

import java.util.List;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootPool.Builder;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent.Applicable;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.Event.Result;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public class AlchemyEvents {
   @SubscribeEvent
   public static void poison(Applicable event) {
      if (event.getEffectInstance().getEffect() == MobEffects.POISON && event.getEntity().hasEffect(Alchemy.ANTIDOTE.get())) {
         event.setResult(Result.DENY);
      }
   }

   @SubscribeEvent
   public static void loot(LootTableLoadEvent event) {
      String path = event.getName().getPath();
      if (event.getName().getNamespace().equals("minecraft") && (path.equals("chests/simple_dungeon") || path.equals("chests/abandoned_mineshaft"))) {
         Builder pool = LootPool.lootPool()
            .name("xiuxian_formulas")
            .setRolls(ConstantValue.exactly(1.0F))
            .when(LootItemRandomChanceCondition.randomChance(0.15F));

         for (String id : List.of("healing", "cleansing", "nourishing")) {
            pool.add(LootItem.lootTableItem(Alchemy.item(id + "_formula")));
         }

         event.getTable().addPool(pool.build());
      }
   }
}
