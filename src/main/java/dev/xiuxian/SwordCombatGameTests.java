package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public class SwordCombatGameTests {
   private static FakePlayer player(GameTestHelper h) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "SwordTest"));
      CultivationFoundation.ensure(p);
      Cultivation.initiate(p);
      CultivationFoundation.learn(p, "basic_sword");
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
      CompoundTag tag = CultivationFoundation.data(p);
      tag.putDouble("Mana", 100.0);
      CultivationFoundation.save(p, tag);
      BlockPos pos = h.absolutePos(new BlockPos(1, 1, 0));
      p.setPos((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5);
      p.setYRot(0.0F);
      p.setXRot(0.0F);
      return p;
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 80
   )
   public static void vanillaSwordActuallyHits(GameTestHelper h) {
      FakePlayer p = player(h);
      SwordCombat.learn(p, "drive");
      Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 2));
      zombie.setNoAi(true);
      zombie.setNoGravity(true);
      zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
      h.assertTrue(SwordCombat.target(p) == zombie, "Ray must select the intended test target");
      h.assertTrue(SwordCombat.cast(p), "Learned art must launch with vanilla iron sword");
      FlyingSword sword = SwordCombat.current(p);
      h.assertTrue(sword != null && sword.getItem().is(Items.IRON_SWORD), "Projection uses held sword appearance");
      h.assertTrue(p.getMainHandItem().is(Items.IRON_SWORD) && p.getMainHandItem().getCount() == 1, "Weapon stays in inventory");
      h.assertTrue(CultivationFoundation.mana(p) == 94.0, "Launch spends energy");
      h.assertTrue(!SwordCombat.cast(p), "Repeated cast respects cooldown");
      h.runAfterDelay(16L, () -> {
         h.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "Real projectile must damage target");
         h.assertTrue(p.getLastHurtMob() == zombie, "Remote sword hit must enter combat recovery state");
         h.succeed();
      });
   }

   @GameTest(
      template = "empty"
   )
   public static void eligibilityAndArmorRecovery(GameTestHelper h) {
      FakePlayer p = player(h);
      SwordCombat.learn(p, "armor_break");
      Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 2));
      zombie.setNoAi(true);
      zombie.setNoGravity(true);
      double armor = zombie.getAttributeValue(Attributes.ARMOR);
      SwordCombat.strike(p, zombie, "armor_break", 1.0);
      h.assertTrue(zombie.getAttributeValue(Attributes.ARMOR) < armor, "Armor break modifies real armor");
      zombie.getPersistentData().putLong("xiuxian_armor_until", h.getLevel().getGameTime());
      SwordCombat.armorExpiry(new LivingTickEvent(zombie));
      h.assertTrue(zombie.getAttributeValue(Attributes.ARMOR) == armor, "Armor penalty expires without stacking");

      for (Item item : List.of(Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD)) {
         p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
         h.assertTrue(SwordCombat.swordReady(p), "Every vanilla sword supported");
      }

      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
      h.assertTrue(!SwordCombat.swordReady(p), "Reject non-sword");
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
      CompoundTag tag = CultivationFoundation.data(p);
      tag.putString("Active", "");
      CultivationFoundation.save(p, tag);
      h.assertTrue(!SwordCombat.cast(p), "No sword manual cannot cast");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void wallBlocksTargeting(GameTestHelper h) {
      FakePlayer p = player(h);
      SwordCombat.learn(p, "drive");
      Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 2));
      zombie.setNoAi(true);
      zombie.setNoGravity(true);
      h.setBlock(new BlockPos(1, 2, 1), Blocks.STONE);
      h.assertTrue(SwordCombat.target(p) == null, "Cannot select target through wall");
      h.assertTrue(!SwordCombat.cast(p) && CultivationFoundation.mana(p) == 100.0, "Invalid target must not spend energy");
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void allArtsHaveExecutableActions(GameTestHelper h) {
      Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 2));
      zombie.setNoAi(true);
      zombie.setNoGravity(true);

      for (SwordArt art : SwordArt.ALL) {
         FakePlayer p = player(h);
         p.setOnGround(true);
         if (art.id().equals("recall") || art.id().equals("return_strike")) {
            SwordCombat.learn(p, "drive");
            h.assertTrue(SwordCombat.cast(p), "Set up outgoing sword");
         }

         Arrow arrow = null;
         if (art.id().equals("intercept")) {
            arrow = EntityType.ARROW.create(h.getLevel());
            arrow.setOwner(zombie);
            arrow.setPos(p.getX(), p.getEyeY(), p.getZ() + 2.0);
            arrow.setDeltaMovement(0.0, 0.0, -1.0);
            h.getLevel().addFreshEntity(arrow);
         }

         SwordCombat.learn(p, art.id());
         h.assertTrue(SwordCombat.cast(p), "Art must execute: " + art.id());
         h.assertTrue(CultivationFoundation.mana(p) < 100.0, "Art spends spiritual energy");
         if (arrow != null) {
            h.assertTrue(arrow.isRemoved(), "Intercept removes incoming projectile");
         }

         if (art.id().equals("step")) {
            h.assertTrue(p.getDeltaMovement().horizontalDistance() > 0.0, "Step imparts movement");
         }

         if (art.id().equals("charge")) {
            SwordCombat.guard(new LivingHurtEvent(p, p.damageSources().generic(), 1.0F));
            h.assertTrue(!CultivationFoundation.data(p).contains("SwordPreparingUntil"), "Damage interrupts preparation");
         }

         FlyingSword projection = SwordCombat.current(p);
         if (projection != null) {
            projection.discard();
         }
      }

      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void bookRequiresConfirmationAndIsRetained(GameTestHelper h) {
      FakePlayer p = player(h);
      ItemStack stack = new ItemStack(SwordItems.BOOKS.get("drive").get());
      p.setItemSlot(EquipmentSlot.MAINHAND, stack);
      stack.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
      h.assertTrue(!SwordCombat.known(p).contains("drive"), "Opening book must not learn automatically");
      h.assertTrue(stack.getCount() == 1, "Reading must keep the book");
      h.assertTrue(!SwordBookNetwork.learn(p, "pierce", InteractionHand.MAIN_HAND), "Wrong held book must not unlock another art");
      h.assertTrue(SwordBookNetwork.learn(p, "drive", InteractionHand.MAIN_HAND), "Confirmation learns the held book");
      h.assertTrue(stack.getCount() == 1 && SwordCombat.known(p).contains("drive"), "Learning keeps the actual book");
      h.assertTrue(!SwordBookNetwork.learn(p, "drive", InteractionHand.MAIN_HAND) && stack.getCount() == 1, "Duplicate confirmation is harmless");
      ItemStack offhand = new ItemStack(SwordItems.BOOKS.get("recall").get());
      p.setItemSlot(EquipmentSlot.OFFHAND, offhand);
      h.assertTrue(SwordBookNetwork.learn(p, "recall", InteractionHand.OFF_HAND) && offhand.getCount() == 1, "Offhand books also remain");
      h.succeed();
   }
}
