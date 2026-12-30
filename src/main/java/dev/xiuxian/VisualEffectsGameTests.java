package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@GameTestHolder("xiuxian_fx")
@PrefixGameTestTemplate(false)
public final class VisualEffectsGameTests {
   @GameTest(
      template = "empty"
   )
   public static void nineParticleTypesAndEightElements(GameTestHelper h) {
      h.assertTrue(FxParticles.TYPES.getEntries().size() == 9, "Nine custom particle types registered");
      HashSet<SimpleParticleType> types = new HashSet<>();

      for (String element : List.of("金", "木", "水", "火", "土", "冰", "雷", "风")) {
         types.add(FxParticles.element(element));
      }

      h.assertTrue(types.size() == 8, "Every element maps to its distinct particle");

      for (RegistryObject<ParticleType<?>> entry : FxParticles.TYPES.getEntries()) {
         h.assertTrue(ForgeRegistries.PARTICLE_TYPES.getValue(entry.getId()) == entry.get(), "Actual particle registry contains " + entry.getId());
      }

      h.succeed();
   }

   @GameTest(
      template = "empty",
      timeoutTicks = 80
   )
   public static void vanillaSwordStillHitsAndSpendsSameMana(GameTestHelper h) {
      SwordCombatGameTests.vanillaSwordActuallyHits(h);
   }

   @GameTest(
      template = "empty"
   )
   public static void existingElementalManualsAndBothPagesStillCast(GameTestHelper h) {
      SpellManualGameTests.booksUnlockTwoPagesAndAllManualsCast(h);
   }

   @GameTest(
      template = "empty"
   )
   public static void guardSyncAndForgedReturnRemainCorrect(GameTestHelper h) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FxGuard"));
      CultivationFoundation.ensure(p);
      Cultivation.initiate(p);
      CultivationFoundation.learn(p, "basic_sword");
      p.setPos(h.absolutePos(new BlockPos(1, 1, 0)).getCenter());
      ItemStack weapon = ForgedItemData.infuse(ForgedItemData.infuse(new ItemStack(Items.IRON_SWORD), "eagle_talon"), "wind_feather");
      weapon.enchant(Enchantments.SHARPNESS, 2);
      p.setItemSlot(EquipmentSlot.MAINHAND, weapon);
      CompoundTag tag = CultivationFoundation.data(p);
      tag.putDouble("Mana", 100.0);
      CultivationFoundation.save(p, tag);
      SwordCombat.learn(p, "guard");
      h.assertTrue(SwordCombat.cast(p), "Guard activates");
      FlyingSword sword = SwordCombat.current(p);
      h.assertTrue(
         sword != null && ItemStack.isSameItemSameTags(sword.getItem(), weapon) && sword.getItem().isEnchanted(),
         "Projection keeps full original model item, forging NBT and enchantment"
      );
      double before = CultivationFoundation.mana(p);
      sword.tick();
      h.assertTrue(sword.isGuarding() && CultivationFoundation.mana(p) == before - 4.0, "Synchronized guard flag does not change upkeep cost");
      h.assertTrue(
         Math.abs(SwordCombat.flightSpeed(p, "drive") - 1.265) < 1.0E-6 && Math.abs(SwordCombat.returnSpeed(p) - 1.375) < 1.0E-6,
         "Forged outgoing and return speeds retained"
      );
      before = CultivationFoundation.mana(p);
      h.assertTrue(SwordCombat.recall(p, false) && CultivationFoundation.mana(p) == before, "Eagle talon still makes ordinary recall free");
      sword.tick();
      h.assertTrue(!sword.isGuarding(), "Guard appearance clears on recall");
      sword.discard();
      h.succeed();
   }

   @GameTest(
      template = "empty"
   )
   public static void foundationSpellMultiplierAndCosmeticOnlyHelpers(GameTestHelper h) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FxFoundation"));
      CultivationFoundation.ensure(p);
      Cultivation.save(p, new CultivationProgress(9, Cultivation.progressBase() * 9));
      CompoundTag tag = CultivationFoundation.data(p);
      ListTag roots = new ListTag();
      roots.add(StringTag.valueOf("金"));
      tag.put("Roots", roots);
      CultivationFoundation.save(p, tag);
      CultivationFoundation.learn(p, "metal_origin");
      float before = SpellManuals.damage(p, 0);
      FoundationTestPill.complete(p);
      h.assertTrue(
         Math.abs((double)SpellManuals.damage(p, 0) - (double)before * FoundationBreakthrough.power(p)) < 0.001, "Port retains Foundation combat multiplier"
      );
      double mana = CultivationFoundation.mana(p);
      float health = p.getHealth();
      Vec3 pos = p.position();
      CompoundTag data = p.getPersistentData().copy();

      for (String element : List.of("金", "木", "水", "火", "土", "冰", "雷", "风")) {
         SpellEffects.hit(h.getLevel(), pos, pos.add(5.0, 0.0, 0.0), element);
         SpellEffects.shield(h.getLevel(), pos, element);
      }

      SwordEffects.trail(h.getLevel(), pos, pos.add(1.0, 0.0, 0.0));
      SwordEffects.guard(h.getLevel(), pos, 4);
      SwordEffects.hit(h.getLevel(), pos);
      h.assertTrue(
         CultivationFoundation.mana(p) == mana && p.getHealth() == health && p.getPersistentData().equals(data),
         "Visual helpers do not mutate energy, health or player persistence"
      );
      h.succeed();
   }
}
