package dev.xiuxian;

import java.util.Set;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootPool.Builder;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public class ManualLoot {
   @SubscribeEvent public static void remap(net.minecraftforge.registries.MissingMappingsEvent event){
      for(var e:event.getMappings(net.minecraftforge.registries.ForgeRegistries.Keys.ENTITY_TYPES,"xiuxian"))
         if(e.getKey().getPath().startsWith("demonic_"))e.ignore();
      for(var mapping:event.getMappings(net.minecraftforge.registries.ForgeRegistries.Keys.ITEMS,"xiuxian")){
         String id=mapping.getKey().getPath();
         if(id.startsWith("demonic_")){mapping.ignore();continue;}
         if(id.startsWith("radiant_sword_fragment")){
            mapping.remap(FoundationItems.MANUALS.get(id.endsWith("_foundation")?"radiant_sword_foundation":"radiant_sword").get());continue;
         }
         if(id.matches(".*_fragment_[36]")){
            var book=FoundationItems.MANUALS.get(id.replaceFirst("_fragment_[36]$",""));
            mapping.remap(book==null?FoundationItems.BLANK.get():book.get());continue;
         }
         if(id.matches("(wind|thunder|frost|wind_thunder|ice_water)(_fragment_[36]|_foundation)?"))
            mapping.remap(FoundationItems.BLANK.get());
      }
   }
   @SubscribeEvent public static void onMonster(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(e.getEntity() instanceof net.minecraft.world.entity.monster.Monster mob &&
         e.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer && mob.getRandom().nextFloat()<.02f)
         e.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(mob.level(),mob.getX(),mob.getY(),mob.getZ(),
            new net.minecraft.world.item.ItemStack(FoundationItems.MANUALS.get("piercing_sword").get())));
   }
   static final Set<String> CHESTS = Set.of(
      "chests/simple_dungeon",
      "chests/abandoned_mineshaft",
      "chests/desert_pyramid",
      "chests/jungle_temple",
      "chests/igloo_chest",
      "chests/shipwreck_treasure",
      "chests/underwater_ruin_small",
      "chests/underwater_ruin_big",
      "chests/stronghold_library",
      "chests/woodland_mansion",
      "chests/pillager_outpost",
      "chests/ancient_city",
      "chests/nether_bridge",
      "chests/bastion_treasure",
      "chests/end_city_treasure",
      "chests/buried_treasure",
      "chests/stronghold_corridor",
      "chests/stronghold_crossing",
      "chests/bastion_other",
      "chests/bastion_bridge",
      "chests/bastion_hoglin_stable",
      "chests/ruined_portal"
   );

   static Builder pool() {
      Builder pool = LootPool.lootPool()
         .name("xiuxian_cultivation_manuals")
         .setRolls(ConstantValue.exactly(1.0F))
         .when(LootItemRandomChanceCondition.randomChance(0.35F));

      for (ManualDefinition manual : ManualDefinition.ALL) {
         if (TrainingBar.BOOKS.contains(manual.id()) && !manual.sword()) {
            pool.add(
               LootItem.lootTableItem(FoundationItems.MANUALS.get(manual.id()).get())
                  .setWeight((manual.speed() <= 1.25 ? 4 : (manual.speed() < 1.75 ? 2 : 1)))
            );
         }
      }

      return pool;
   }

   @SubscribeEvent
   public static void load(LootTableLoadEvent event) {
      String path = event.getName().getPath();
      if (event.getName().getNamespace().equals("minecraft")) {
         if (Set.of("chests/simple_dungeon", "chests/abandoned_mineshaft", "chests/stronghold_corridor", "chests/ancient_city").contains(path)) {
            event.getTable()
               .addPool(
                  LootPool.lootPool()
                     .name("xiuxian_foundation_marrow")
                     .setRolls(ConstantValue.exactly(1.0F))
                     .when(LootItemRandomChanceCondition.randomChance(0.18F))
                     .add(LootItem.lootTableItem(FoundationContent.MARROW.get()))
                     .build()
               );
         }

         if (Set.of("chests/desert_pyramid", "chests/jungle_temple", "chests/woodland_mansion", "chests/ancient_city").contains(path)) {
            event.getTable()
               .addPool(
                  LootPool.lootPool()
                     .name("xiuxian_foundation_treasure")
                     .setRolls(ConstantValue.exactly(1.0F))
                     .when(LootItemRandomChanceCondition.randomChance(0.08F))
                     .add(LootItem.lootTableItem(FoundationContent.FORMULA.get()).setWeight(3))
                     .add(LootItem.lootTableItem(FoundationContent.PILL.get()))
                     .build()
               );
         }
      }

      if (event.getName().getNamespace().equals("minecraft") && CHESTS.contains(event.getName().getPath())) {
         event.getTable().addPool(pool().build());
      }
   }
}
