package dev.xiuxian;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

public final class FoundationItems {
   public static final Map<String, RegistryObject<Item>> MANUALS = new LinkedHashMap<>();
   public static final RegistryObject<Item> BLANK = Xiuxian.ITEMS.register("blank_manual", () -> new Item(new Properties()));
   public static final RegistryObject<Item> TESTER = Xiuxian.ITEMS
      .register(
         "root_testing_stone",
         () -> new Item(new Properties().stacksTo(1)) {
               @Override
               public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
                  if (player instanceof ServerPlayer server) {
                     CultivationFoundation.ensure(server);
                     CompoundTag tag = CultivationFoundation.data(player);
                     player.displayClientMessage(
                        Component.translatable(
                           "message.xiuxian.roots",
                           String.join("、", CultivationFoundation.roots(player)),
                           Component.translatable("roots.xiuxian.grade_" + tag.getInt("Grade"))
                        ),
                        false
                     );
                     Cultivation.sync(server);
                  }

                  return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
               }
            }
      );

   public static void register() {
   }

   static {
      for(int i=0;i<3;i++){
         final int grade=i;
         Xiuxian.ITEMS.register("root_pill_"+i,()->new Item(new Item.Properties()){
            @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
               var stack=player.getItemInHand(hand);
               if(player instanceof ServerPlayer p){
                  if(SpiritRoots.upgrade(p,grade)){
                     if(!p.getAbilities().instabuild)stack.shrink(1);
                  }else p.sendSystemMessage(Component.literal("仅限炼气期 · 需要"+SpiritRoots.GRADES[grade]+"灵根"));
               }
               return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
            }
         });
      }
      for (ManualDefinition definition : ManualDefinition.ALL) {
         MANUALS.put(definition.id(), Xiuxian.ITEMS.register(definition.id(), () -> new FoundationItems.ManualItem(definition)));
      }
   }

   static class ManualItem extends Item {
      final ManualDefinition manual;

      ManualItem(ManualDefinition manual) {
         super(manual.foundation() ? new Properties().stacksTo(1).rarity(Rarity.RARE) : new Properties());
         this.manual = manual;
      }

      @Override
      public boolean isFoil(ItemStack stack) {
         return this.manual.foundation() || super.isFoil(stack);
      }

      @Override
      public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
         ItemStack stack = player.getItemInHand(hand);
         if (player instanceof ServerPlayer server) {
            if(TrainingBar.BOOKS.contains(manual.id())){
               if(CultivationFoundation.learn(server,manual.id()))
                  server.sendSystemMessage(Component.literal("已激活《"+manual.name()+"》 · 按 K 配招，V 切换技能栏"));
               else server.sendSystemMessage(Component.literal("请先引气并确认灵根"));
            } else if(QiTraining.active(player))server.sendSystemMessage(Component.literal("筑基后可用"));
            else SpellManuals.open(server, this.manual.id(), hand);
         }

         return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
      }
   }
}
