package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_foundation_arts")
@PrefixGameTestTemplate(false)
public final class FoundationArtGameTests {
   static ServerPlayer player(GameTestHelper h, ManualDefinition manual, double x) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FoundationArts"));
      FoundationTestPill.complete(p);
      CompoundTag t = CultivationFoundation.data(p);
      ListTag roots = new ListTag();
      ManualDefinition.ELEMENTS.forEach(e -> roots.add(StringTag.valueOf(e)));
      t.put("Roots", roots);
      CultivationFoundation.save(p, t);
      BlockPos pos = h.absolutePos(new BlockPos(0, 2, 1));
      p.setPos((double)pos.getX() + x, (double)pos.getY(), (double)pos.getZ() + 0.5);
      p.setYRot(0.0F);
      p.setXRot(0.0F);
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(FoundationItems.MANUALS.get(manual.id()).get()));
      h.assertTrue(CultivationFoundation.learn(p, manual.id()), "Activate Foundation chapter");

      for (int i = 1; i <= manual.skillPageCount(); i++) {
         h.assertTrue(SpellManuals.bookAction(p, new SpellManuals.BookAction(manual.id(), InteractionHand.MAIN_HAND, i)), "Learn real page " + i);
      }

      if (manual.sword()) {
         p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
      }

      return p;
   }

   static Zombie target(GameTestHelper h, ServerPlayer p) {
      Zombie z = EntityType.ZOMBIE.create(h.getLevel());
      z.setPos(p.getX(), p.getY(), p.getZ() + 16.0);
      z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024.0);
      z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
      z.setHealth(1024.0F);
      z.setNoAi(true);
      z.setPersistenceRequired();
      z.setNoGravity(true);
      z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
      h.getLevel().addFreshEntity(z);
      return z;
   }

   @GameTest(
      template = "arena"
   )
   public static void catalogueItemsAndOldIdentityRemainCorrect(GameTestHelper h) {
      h.assertTrue(
         ManualDefinition.ALL.size() == 88
            && ManualDefinition.ALL.stream().filter(ManualDefinition::foundation).count() == 22L
            && FoundationSkills.ALL.size() == 44
            && CombatSkills.ALL.size() == 100,
         "22 chapters, 44 new arts and 100 stable named bindings"
      );

      for (ManualDefinition base : ManualDefinition.BASE) {
         ManualDefinition chapter = ManualDefinition.find(base.family() + "_foundation");
         h.assertTrue(
            chapter != null && chapter.family().equals(base.family()) && chapter.skillPageCount() == 4 && base.skillPageCount() == 2,
            "Every family gets one four-page Foundation chapter"
         );
         h.assertTrue(
            FoundationItems.MANUALS.containsKey(chapter.id()) && new ItemStack(FoundationItems.MANUALS.get(chapter.id()).get()).hasFoil(),
            "Chapter is registered and visibly distinguished"
         );

         for (int page = 0; page < 4; page++) {
            h.assertTrue(CombatSkills.page(chapter, page) != null, "Every chapter page has a stable skill ID for the slot loadout");
         }
      }

      h.assertTrue(
         SectData.fullManuals().size() == 22 && SectData.fullManuals().stream().noneMatch(ManualDefinition::foundation),
         "Village sect pool remains the same 22 Qi families"
      );
      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 100
   )
   public static void eightSwordFamiliesUseBothFoundationArts(GameTestHelper h) {
      ArrayList<ServerPlayer> players = new ArrayList<>();
      ArrayList<Entity> targets = new ArrayList<>();
      int i = 0;

      for (ManualDefinition base : ManualDefinition.BASE) {
         if (base.sword()) {
            ManualDefinition m = ManualDefinition.find(base.family() + "_foundation");
            ServerPlayer p = player(h, m, 1.5 + (double)(i++) * 2.5);
            players.add(p);
            targets.add(target(h, p));
            h.assertTrue(CombatSkills.cast(p, CombatSkills.page(m, 2).id()), "First Foundation sword art executes: " + m.id());
         }
      }

      h.runAfterDelay(
         10L,
         () -> {
            for (ServerPlayer px : players) {
               ManualDefinition mx = CultivationFoundation.active(px);
               double mana = CultivationFoundation.mana(px);
               h.assertTrue(
                  CombatSkills.cast(px, CombatSkills.page(mx, 3).id()) && CultivationFoundation.mana(px) < mana,
                  "Second Foundation sword art executes separately: " + mx.id()
               );
               FoundationSkills.Definition def = FoundationSkills.find(mx.family(), 3);
               if (def.kind() == FoundationSkills.Kind.GUARD) {
                  h.assertTrue(px.hasEffect(MobEffects.DAMAGE_RESISTANCE) && px.getAbsorptionAmount() > 0.0F, "Ward gives real native defense");
               }

               if (def.kind() == FoundationSkills.Kind.RETURN) {
                  h.assertTrue(SwordCombat.current(px) != null && SwordCombat.current(px).returning, "Return art alters the existing flying sword");
               }

               if (def.kind() == FoundationSkills.Kind.SURGE) {
                  h.assertTrue(px.hasEffect(MobEffects.DAMAGE_BOOST), "Focus grants real attack enhancement");
               }

               FlyingSword sword = SwordCombat.current(px);
               if (sword != null) {
                  sword.discard();
               }
            }

            targets.forEach(Entity::discard);
            h.succeed();
         }
      );
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 100
   )
   public static void fourteenSpellFamiliesUseBothFoundationArts(GameTestHelper h) {
      ArrayList<ServerPlayer> players = new ArrayList<>();
      ArrayList<Entity> targets = new ArrayList<>();
      int i = 0;

      for (ManualDefinition base : ManualDefinition.BASE) {
         if (!base.sword()) {
            ManualDefinition m = ManualDefinition.find(base.family() + "_foundation");
            ServerPlayer p = player(h, m, 1.5 + (double)(i++) * 1.5);
            players.add(p);
            targets.add(target(h, p));
            h.assertTrue(CombatSkills.cast(p, CombatSkills.page(m, 2).id()), "First Foundation spell executes: " + m.id());
         }
      }

      h.runAfterDelay(12L, () -> {
         for (ServerPlayer px : players) {
            ManualDefinition mx = CultivationFoundation.active(px);
            px.setHealth(px.getMaxHealth() - 12.0F);
            px.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
            double mana = CultivationFoundation.mana(px);
            h.assertTrue(CombatSkills.cast(px, CombatSkills.page(mx, 3).id()), "Second Foundation spell executes: " + mx.id());
            FoundationSkills.Definition def = FoundationSkills.find(mx.family(), 3);
            if (def.kind() == FoundationSkills.Kind.RECOVER) {
               h.assertTrue(CultivationFoundation.mana(px) > mana, "Recovery restores actual spiritual energy");
            } else {
               h.assertTrue(CultivationFoundation.mana(px) < mana, "Other arts pay their configured cost");
            }

            if (def.kind() == FoundationSkills.Kind.HEAL) {
               h.assertTrue(px.getHealth() > px.getMaxHealth() - 12.0F, "Healing changes real health");
            }

            if (def.kind() == FoundationSkills.Kind.CLEANSE) {
               h.assertTrue(!px.hasEffect(MobEffects.POISON), "Cleanse removes poison");
            }

            if (def.kind() == FoundationSkills.Kind.DASH) {
               h.assertTrue(px.getDeltaMovement().horizontalDistance() > 0.0, "Movement art applies real velocity");
            }
         }

         targets.forEach(Entity::discard);
         h.succeed();
      });
   }

   @GameTest(
      template = "arena"
   )
   public static void chapterUpgradePreservesPracticeKnowledgeAndClone(GameTestHelper h) {
      ManualDefinition base = ManualDefinition.find("basic_sword");
      ServerPlayer p = player(h, base, 2.0);
      ManualPractice.promote(p, 4);
      int rank = ManualPractice.rank(p);
      h.assertTrue(SpellManuals.learned(p, base.id()) == 3, "Old two pages learned");
      h.assertTrue(
         CultivationFoundation.learn(p, "basic_sword_foundation") && ManualPractice.rank(p) == rank && SpellManuals.learned(p, base.id()) == 3,
         "Same-family chapter upgrade preserves old practice and page bits"
      );
      CompoundTag t = CultivationFoundation.data(p);
      t.putInt("SpellPages_basic_sword", 15);
      CultivationFoundation.save(p, t);
      FakePlayer copy = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FoundationClone"));
      CultivationFoundation.clone(p, copy);
      h.assertTrue(
         SpellManuals.learned(copy, "basic_sword_foundation") == 15 && ManualPractice.rank(copy) == rank, "All four learned pages and practice survive cloning"
      );
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void realmChapterLearningAndMissingPageGates(GameTestHelper h) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FoundationGate"));
      CultivationFoundation.ensure(p);
      Cultivation.initiate(p);
      h.assertTrue(!CultivationFoundation.learn(p, "basic_sword_foundation"), "Qi players cannot activate Foundation chapters");
      FoundationTestPill.complete(p);
      ManualDefinition m = ManualDefinition.find("basic_sword_foundation");
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(FoundationItems.MANUALS.get(m.id()).get()));
      h.assertTrue(CultivationFoundation.learn(p, m.id()), "Foundation can activate");
      RealmProgression.save(p, new CultivationProgress(1, 0));
      h.assertTrue(SpellManuals.bookAction(p, new SpellManuals.BookAction(m.id(), InteractionHand.MAIN_HAND, 3)), "Foundation I can learn first new art");
      h.assertTrue(
         !SpellManuals.bookAction(p, new SpellManuals.BookAction(m.id(), InteractionHand.MAIN_HAND, 4)), "Second new art remains locked until Foundation VI"
      );
      double mana = CultivationFoundation.mana(p);
      h.assertTrue(!CombatSkills.cast(p, CombatSkills.page(m, 3).id()) && CultivationFoundation.mana(p) == mana, "Locked direct keys consume no mana");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void nativeBuffsArmorAndWallProtection(GameTestHelper h) {
      ManualDefinition m = ManualDefinition.find("metal_origin_foundation");
      ServerPlayer p = player(h, m, 2.0);
      Cow cow = EntityType.COW.create(h.getLevel());
      cow.setPos(p.getX(), p.getY(), p.getZ() + 3.0);
      cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024.0);
      cow.getAttribute(Attributes.ARMOR).setBaseValue(12.0);
      cow.setHealth(1024.0F);
      FoundationSkills.Definition def = FoundationSkills.find(m.family(), 2);
      h.assertTrue(FoundationCombat.magicHit(p, cow, def) && cow.getAttributeValue(Attributes.ARMOR) == 6.0, "Armor weakening changes actual armor");
      cow.getPersistentData().putLong("xiuxian_foundation_armor_until", h.getLevel().getGameTime());
      FoundationCombat.expire(new LivingTickEvent(cow));
      h.assertTrue(cow.getAttributeValue(Attributes.ARMOR) == 12.0, "Armor expiry restores the original value");
      ManualDefinition fire = ManualDefinition.find("scarlet_fire_foundation");
      ServerPlayer q = player(h, fire, 10.0);
      Zombie enemy = target(h, q);
      float hp = enemy.getHealth();
      BlockPos wall = BlockPos.containing(q.getX(), q.getY(), q.getZ() + 5.0);
      h.getLevel().setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
      h.getLevel().setBlock(wall.above(), Blocks.STONE.defaultBlockState(), 2);
      h.assertTrue(
         CombatSkills.cast(q, CombatSkills.page(fire, 2).id()) && enemy.getHealth() == hp && h.getLevel().getBlockState(wall).is(Blocks.STONE),
         "Breath stops at walls without damaging terrain"
      );
      enemy.discard();
      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 100
   )
   public static void oldSwordTwoKeyRegression(GameTestHelper h) {
      CombatSkillKeyGameTests.allSwordManualsCastBothPagesWithoutSelecting(h);
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 100
   )
   public static void oldSpellTwoKeyRegression(GameTestHelper h) {
      CombatSkillKeyGameTests.allSpellManualsCastBothPagesWithoutSelecting(h);
   }
}
