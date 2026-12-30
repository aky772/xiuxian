package dev.xiuxian;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;

public final class FoundationTestPill extends Item {
   public FoundationTestPill() {
      super(new Properties().stacksTo(16).rarity(Rarity.EPIC));
   }

   @Override
   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      player.startUsingItem(hand);
      return InteractionResultHolder.consume(player.getItemInHand(hand));
   }

   @Override
   public int getUseDuration(ItemStack stack) {
      return 32;
   }

   @Override
   public UseAnim getUseAnimation(ItemStack stack) {
      return UseAnim.EAT;
   }

   @Override
   public boolean isFoil(ItemStack stack) {
      return true;
   }

   @Override
   public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
      lines.add(Component.translatable("item.xiuxian.foundation_completion_test_pill.desc"));
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
      if (entity instanceof ServerPlayer player && player.isAlive() && !GoldenCore.active(player)) {
         complete(player);
         if (!player.getAbilities().instabuild) {
            stack.shrink(1);
         }

         player.sendSystemMessage(Component.translatable("message.xiuxian.foundation_test_complete"));
      }

      return stack;
   }

   static void complete(ServerPlayer player) {
      if (GoldenCore.active(player)) return;
      CultivationFoundation.ensure(player);
      Cultivation.save(player, new CultivationProgress(9, Math.multiplyExact(Cultivation.progressBase(), 9)));
      CompoundTag tag = CultivationFoundation.data(player);
      tag.putBoolean("FoundationEstablished", true);
      tag.remove("FoundationMedicine");
      tag.remove("BreakthroughWeakness");
      CultivationFoundation.save(player, tag);
      RealmProgression.save(player, new CultivationProgress(9, Math.multiplyExact(RealmProgression.foundationBase(), 9)));
      Cultivation.applyAttributes(player);
      player.setHealth(player.getMaxHealth());
      tag = CultivationFoundation.data(player);
      tag.putDouble("Mana", CultivationFoundation.maxMana(player));
      CultivationFoundation.save(player, tag);
      Cultivation.sync(player);
   }
}
