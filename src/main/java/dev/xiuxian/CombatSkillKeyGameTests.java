package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian_skill_keys")
@PrefixGameTestTemplate(false)
public final class CombatSkillKeyGameTests {
   static ManualDefinition complete(ManualDefinition base) {
      return ManualDefinition.ALL.stream().filter(m -> m.family().equals(base.family()) && m.coverage() == 9).findFirst().orElseThrow();
   }

   static ServerPlayer player(GameTestHelper h, ManualDefinition manual, double x) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "DirectSkill"));
      FoundationTestPill.complete(p);
      CompoundTag tag = CultivationFoundation.data(p);
      ListTag roots = new ListTag();
      ManualDefinition.ELEMENTS.forEach(e -> roots.add(StringTag.valueOf(e)));
      tag.put("Roots", roots);
      CultivationFoundation.save(p, tag);
      p.setPos((double)h.absolutePos(new BlockPos(0, 2, 1)).getX() + x, p.getY(), p.getZ());
      BlockPos pos = h.absolutePos(new BlockPos(0, 2, 1));
      p.setPos((double)pos.getX() + x, (double)pos.getY(), (double)pos.getZ() + 0.5);
      p.setYRot(0.0F);
      p.setXRot(0.0F);
      p.setOnGround(true);
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(FoundationItems.MANUALS.get(manual.id()).get()));
      h.assertTrue(CultivationFoundation.learn(p, manual.id()), "Activate actual complete manual");

      for (int action = 1; action <= 2; action++) {
         h.assertTrue(
            SpellManuals.bookAction(p, new SpellManuals.BookAction(manual.id(), InteractionHand.MAIN_HAND, action)),
            "Learn each page through the real book action"
         );
      }

      if (manual.sword()) {
         p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
      }

      return p;
   }

   static Zombie target(GameTestHelper h, ServerPlayer p) {
      Zombie z = EntityType.ZOMBIE.create(h.getLevel());
      z.setPos(p.getX(), p.getY(), p.getZ() + 16.0);
      z.setNoAi(true);
      z.setPersistenceRequired();
      z.setNoGravity(true);
      z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024.0);
      z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
      z.setHealth(1024.0F);
      z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
      h.getLevel().addFreshEntity(z);
      return z;
   }

   @GameTest(
      template = "arena"
   )
   public static void everySkillHasStableIdentityForNineSlotLoadout(GameTestHelper h) {
      h.assertTrue(
         CombatSkills.ALL.size() == 100 && CombatSkills.ALL.stream().map(CombatSkills.Skill::id).distinct().count() == 100L,
         "88 manual pages plus 12 standalone sword arts remain addressable by stable ID"
      );
      h.assertTrue(
         Arrays.equals(SkillLoadout.DEFAULT_SLOT_KEYS, new int[]{82, 71, 86, -1, -1, -1, -1, -1, -1}), "Nine shared slot keys: R/G/V defaults and six unbound"
      );

      for (ManualDefinition base : ManualDefinition.BASE) {
         for (int page = 0; page < 4; page++) {
            CombatSkills.Skill skill = CombatSkills.page(base, page);
            h.assertTrue(skill != null && base.family().equals(skill.family()) && skill.activeFor(base), "Every family page belongs to one stable skill ID");
         }

         String[] defaults = SkillLoadout.defaults(base.family());
         h.assertTrue(
            defaults[0].equals("manual:" + base.family() + ":0")
               && defaults[1].equals("manual:" + base.family() + ":1")
               && (base.sword() ? defaults[2].equals("legacy:recall") : defaults[2].isEmpty()),
            "Default layout puts Qi pages on slots one and two, recall on three for sword families"
         );

         for (int slot = 3; slot < 9; slot++) {
            h.assertTrue(defaults[slot].isEmpty(), "Remaining default slots stay empty");
         }
      }

      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void skillLoadoutPersistsPerFamilyMovesDuplicatesAndSanitizes(GameTestHelper h) {
      Path file = Path.of("skill-loadout-test-" + UUID.randomUUID() + ".json");

      try {
         Files.deleteIfExists(file);
         SkillLoadout loadout = new SkillLoadout(file);
         String[] sword = loadout.layout("basic_sword");
         h.assertTrue(
            sword[0].equals("manual:basic_sword:0")
               && sword[1].equals("manual:basic_sword:1")
               && sword[2].equals("legacy:recall")
               && !loadout.customized("basic_sword"),
            "Uncustomized sword family uses default layout"
         );
         String[] spell = loadout.layout("metal_origin");
         h.assertTrue(
            spell[0].equals("manual:metal_origin:0") && spell[1].equals("manual:metal_origin:1") && spell[2].isEmpty() && !loadout.customized("metal_origin"),
            "Spell families do not default-assign sword recall"
         );
         h.assertTrue(
            loadout.assign("basic_sword", 3, "manual:basic_sword:2") && loadout.assign("basic_sword", 4, "manual:basic_sword:2"),
            "Learned Foundation page can be placed and moved"
         );
         String[] moved = loadout.layout("basic_sword");
         h.assertTrue(moved[3].isEmpty() && moved[4].equals("manual:basic_sword:2"), "Same skill occupies only its newest slot");
         h.assertTrue(
            !loadout.assign("basic_sword", 5, "manual:metal_origin:0") && !loadout.assign("metal_origin", 3, "legacy:recall"),
            "Cross-family and non-sword legacy assignments are rejected"
         );
         h.assertTrue(loadout.assign("basic_sword", 5, "legacy:pierce"), "Learned standalone sword art can be assigned");
         SkillLoadout reloaded = new SkillLoadout(file);
         String[] saved = reloaded.layout("basic_sword");
         h.assertTrue(
            reloaded.customized("basic_sword")
               && saved[2].equals("legacy:recall")
               && saved[4].equals("manual:basic_sword:2")
               && saved[5].equals("legacy:pierce"),
            "Family layout persists through JSON save and load"
         );
         h.assertTrue(reloaded.clear("basic_sword", 5) && new SkillLoadout(file).layout("basic_sword")[5].isEmpty(), "Clearing a slot persists");
         h.assertTrue(
            new SkillLoadout(file).layout("greenwood")[0].equals("manual:greenwood:0") && !reloaded.customized("greenwood"),
            "Another family keeps its own layout"
         );
         reloaded.assign("basic_sword", 5, "legacy:pierce");
         reloaded.reset("basic_sword");
         h.assertTrue(
            !reloaded.customized("basic_sword")
               && new SkillLoadout(file).layout("basic_sword")[4].isEmpty()
               && new SkillLoadout(file).layout("basic_sword")[5].isEmpty(),
            "Reset falls back to defaults and persists"
         );
         String[] raw = new String[]{"manual:basic_sword:0", "manual:metal_origin:0", "manual:basic_sword:0", "legacy:recall"};
         String[] clean = SkillLoadout.sanitize("basic_sword", raw);
         h.assertTrue(
            clean[0].equals("manual:basic_sword:0") && clean[1].isEmpty() && clean[2].isEmpty() && clean[3].equals("legacy:recall"),
            "Foreign, duplicate and short raw entries are sanitized"
         );
         Files.writeString(file, "{broken");
         SkillLoadout corrupted = new SkillLoadout(file);
         h.assertTrue(
            corrupted.layout("basic_sword")[0].equals("manual:basic_sword:0") && !corrupted.customized("basic_sword"),
            "Malformed optional config falls back safely to defaults"
         );
      } catch (IOException var18) {
         throw new AssertionError(var18);
      } finally {
         try {
            Files.deleteIfExists(file);
         } catch (IOException var17) {
         }
      }

      h.succeed();
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 80
   )
   public static void allSwordManualsCastBothPagesWithoutSelecting(GameTestHelper h) {
      ArrayList<ServerPlayer> players = new ArrayList<>();
      ArrayList<Zombie> targets = new ArrayList<>();
      int index = 0;

      for (ManualDefinition base : ManualDefinition.BASE) {
         if (base.sword()) {
            ManualDefinition m = complete(base);
            ServerPlayer p = player(h, m, 1.5 + (double)(index++) * 2.5);
            players.add(p);
            targets.add(target(h, p));
            h.assertTrue(
               CombatSkills.cast(p, CombatSkills.page(m, 0).id()), "Direct first sword page casts even if old selected field points to page two: " + m.id()
            );
         }
      }

      h.runAfterDelay(
         10L,
         () -> {
            for (ServerPlayer px : players) {
               ManualDefinition mx = CultivationFoundation.active(px);
               px.setOnGround(true);
               double mana = CultivationFoundation.mana(px);
               h.assertTrue(
                  CombatSkills.cast(px, CombatSkills.page(mx, 1).id()) && CultivationFoundation.mana(px) < mana,
                  "Direct second sword page executes with its own real mana cost: " + mx.id()
               );
               String art = SwordPages.art(mx, 1);
               if (art.equals("guard")) {
                  h.assertTrue(SwordCombat.current(px) != null && SwordCombat.current(px).art.equals("guard"), "Guard creates its own projection");
               }

               if (art.equals("charge")) {
                  h.assertTrue(CultivationFoundation.data(px).contains("SwordPreparingUntil"), "Charge starts preparation instead of incorrectly firing drive");
               }

               if (art.equals("step")) {
                  h.assertTrue(px.getDeltaMovement().horizontalDistance() > 0.0, "Step has its actual movement effect");
               }

               FlyingSword projection = SwordCombat.current(px);
               if (projection != null) {
                  projection.discard();
               }
            }

            targets.forEach(Entity::discard);
            h.succeed();
         }
      );
   }

   @GameTest(
      template = "arena",
      timeoutTicks = 80
   )
   public static void allSpellManualsCastBothPagesWithoutSelecting(GameTestHelper h) {
      ArrayList<ServerPlayer> players = new ArrayList<>();
      ArrayList<Zombie> targets = new ArrayList<>();
      int index = 0;

      for (ManualDefinition base : ManualDefinition.BASE) {
         if (!base.sword()) {
            ManualDefinition m = complete(base);
            ServerPlayer p = player(h, m, 1.5 + (double)(index++) * 1.5);
            players.add(p);
            targets.add(target(h, p));
            CompoundTag tag = CultivationFoundation.data(p);
            tag.putInt("SelectedSpell", 1);
            CultivationFoundation.save(p, tag);
            h.assertTrue(CombatSkills.cast(p, CombatSkills.page(m, 0).id()), "First spell ignores an old page-two selection: " + m.id());
            double mana = CultivationFoundation.mana(p);
            h.assertTrue(
               !CombatSkills.cast(p, CombatSkills.page(m, 1).id()) && CultivationFoundation.mana(p) == mana,
               "Direct key cannot bypass the shared spell cooldown"
            );
         }
      }

      h.runAfterDelay(
         12L,
         () -> {
            for (ServerPlayer px : players) {
               ManualDefinition mx = CultivationFoundation.active(px);
               CompoundTag tagx = CultivationFoundation.data(px);
               tagx.putInt("SelectedSpell", 0);
               CultivationFoundation.save(px, tagx);
               double manax = CultivationFoundation.mana(px);
               h.assertTrue(
                  CombatSkills.cast(px, CombatSkills.page(mx, 1).id()) && CultivationFoundation.mana(px) == manax - 22.0,
                  "Second spell actually casts and spends 22 without selecting it: " + mx.id()
               );
               h.assertTrue(CultivationFoundation.data(px).getInt("SelectedSpell") == 0, "Direct casting does not mutate the legacy selection field");
            }

            targets.forEach(Entity::discard);
            h.succeed();
         }
      );
   }

   @GameTest(
      template = "arena"
   )
   public static void unavailableForeignAndForgedSkillsDoNotSpendMana(GameTestHelper h) {
      ManualDefinition m = ManualDefinition.find("metal_origin");
      ServerPlayer p = player(h, m, 3.0);
      target(h, p);
      CompoundTag tag = CultivationFoundation.data(p);
      tag.putInt("SpellPages_" + m.family(), 1);
      CultivationFoundation.save(p, tag);
      double mana = CultivationFoundation.mana(p);
      h.assertTrue(!CombatSkills.cast(p, CombatSkills.page(m, 1).id()), "Unlearned second page rejected");
      h.assertTrue(!CombatSkills.cast(p, "manual:scarlet_fire:0") && !CombatSkills.cast(p, "manual:not_a_skill:999"), "Foreign family and forged IDs rejected");
      h.assertTrue(CultivationFoundation.mana(p) == mana, "Rejected keys consume no spiritual energy");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void fragmentsRealmAndStandaloneArtsKeepTheirGates(GameTestHelper h) {
      ManualDefinition full = ManualDefinition.find("stone_sword");
      ServerPlayer p = player(h, full, 3.0);
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
      ManualDefinition fragment = ManualDefinition.find("stone_sword_fragment_3");
      h.assertTrue(CultivationFoundation.learn(p, fragment.id()), "Select a same-family fragment");
      double mana = CultivationFoundation.mana(p);
      h.assertTrue(
         !CombatSkills.cast(p, CombatSkills.page(fragment, 1).id()) && CultivationFoundation.mana(p) == mana, "Missing fragment page cannot be cast from a key"
      );
      h.assertTrue(!CombatSkills.cast(p, "legacy:intercept"), "Unlearned standalone art cannot be forged");
      CultivationFoundation.learn(p, full.id());
      SwordCombat.learn(p, "charge");
      h.assertTrue(CombatSkills.cast(p, "legacy:charge"), "Learned standalone art has its own directly castable ID");
      h.succeed();
   }

   @GameTest(
      template = "arena"
   )
   public static void reselectAndBookReadingNeverRequireCurrentSkillChoice(GameTestHelper h) {
      ManualDefinition manual = ManualDefinition.find("stone_sword");
      ServerPlayer p = player(h, manual, 3.0);
      CompoundTag tag = CultivationFoundation.data(p);
      tag.putString("SwordArt", "guard");
      CultivationFoundation.save(p, tag);
      int rank = ManualPractice.rank(p);
      h.assertTrue(
         CultivationFoundation.select(p, manual.id()) && CultivationFoundation.data(p).getString("SwordArt").equals("guard") && ManualPractice.rank(p) == rank,
         "Reselecting the same book preserves legacy data and practice"
      );
      p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(FoundationItems.MANUALS.get(manual.id()).get()));
      h.assertTrue(
         !SpellManuals.bookAction(p, new SpellManuals.BookAction(manual.id(), InteractionHand.MAIN_HAND, 3)), "No set-current operation was introduced"
      );
      h.succeed();
   }
}
