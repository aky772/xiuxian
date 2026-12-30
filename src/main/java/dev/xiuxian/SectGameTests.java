package dev.xiuxian;

import com.mojang.authlib.GameProfile;
import java.util.Arrays;
import java.util.HashSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction.Plane;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;
import net.minecraftforge.event.level.BlockEvent.BreakEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xiuxian")
@PrefixGameTestTemplate(false)
public final class SectGameTests {
   static final BlockPos CENTER = new BlockPos(24, 7, 24);

   static ServerPlayer player(GameTestHelper h, int level) {
      FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "SectTest"));
      CompoundTag tag = new CompoundTag();
      tag.putInt("xiuxian_level", level);
      tag.putBoolean("xiuxian_initiated", level > 0);
      tag.putInt("xiuxian_schema", 1);
      p.getPersistentData().put("PlayerPersisted", tag);
      CultivationFoundation.ensure(p);
      p.setPos(h.absolutePos(CENTER).getCenter());
      return p;
   }

   static SectData.Sect sect(GameTestHelper h, int salt) {
      SectData data = SectData.get(h.getLevel());
      SectContext context = SectContext.create(
         h.getLevel().getSeed() + (long)salt, h.getLevel().dimension().location().toString(), new ChunkPos(h.absolutePos(CENTER))
      );
      SectData.Sect sect = data.touch(context);
      data.anchor(sect, h.absolutePos(CENTER));
      sect.initialized = true;
      return sect;
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void admissionAndPerSectRewardsAreIdempotent(GameTestHelper h) {
      ServerPlayer p = player(h, 3);
      SectData.Sect a = sect(h, 1);
      SectData.Sect b = sect(h, 2);
      h.assertTrue(SectMembership.join(p, a) == SectMembership.Result.JOINED, "First admission");
      h.assertTrue(a.account(p.getUUID()).contribution == 10, "First admission grants ten contribution");
      h.assertTrue(p.getInventory().countItem(CultivationResources.STONE.get()) == 0, "Admission no longer hands out spirit stones");
      h.assertTrue(
         SectMembership.claim(p, a) == SectMembership.Result.CLAIMED && a.account(p.getUUID()).contribution == 20,
         "Catch up II and III grants contribution once"
      );
      h.assertTrue(SectMembership.claim(p, a) == SectMembership.Result.EMPTY, "Repeated claim refused");
      h.assertTrue(SectMembership.join(p, b) == SectMembership.Result.JOINED, "Transfer spends old-sect contribution instead of spirit stones");
      h.assertTrue(a.account(p.getUUID()).contribution == 0 && b.account(p.getUUID()).contribution == 10, "Old sect pays the twenty-point transfer cost");
      SectMembership.claim(p, b);
      h.assertTrue(b.account(p.getUUID()).contribution == 20, "Each sect keeps its own contribution account");
      SectMembership.leave(p);
      h.assertTrue(SectMembership.join(p, b) == SectMembership.Result.JOINED && b.account(p.getUUID()).contribution == 20, "Free return without repeating gift");
      SectMembership.join(p, a);
      h.assertTrue(b.account(p.getUUID()).contribution == 0, "Switching away again spends the previous sect contribution");
      h.assertTrue(SectMembership.claim(p, a) == SectMembership.Result.EMPTY, "Original sect history retained");
      h.assertTrue(p.getInventory().countItem(CultivationResources.STONE.get()) == 0, "No sect path pays spirit stones anymore");
      h.assertTrue(CultivationFoundation.known(p).isEmpty() && CultivationFoundation.active(p) == null, "Admission does not auto-learn or select manual");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void membershipCloneAndWorldHistoryPersist(GameTestHelper h) {
      ServerPlayer p = player(h, 2);
      SectData.Sect s = sect(h, 4);
      SectMembership.join(p, s);
      SectMembership.claim(p, s);
      s.account(p.getUUID()).enemy = true;
      SectData copy = SectData.load(SectData.get(h.getLevel()).save(new CompoundTag()));
      h.assertTrue(
         copy.find(s.context.id()).account(p.getUUID()).enemy && copy.find(s.context.id()).account(p.getUUID()).claimedLevel == 2,
         "Enemy and reward history persist"
      );
      FakePlayer respawn = FakePlayerFactory.get(h.getLevel(), new GameProfile(p.getUUID(), "SectRespawnTest"));
      Cultivation.clone(new Clone(respawn, p, true));
      h.assertTrue(SectMembership.current(respawn).equals(s.context.id()), "Membership copied on death clone");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void mortalAndNegativeStandingAdmissionGuards(GameTestHelper h) {
      SectData.Sect s = sect(h, 5);
      ServerPlayer p = player(h, 0);
      h.assertTrue(SectMembership.join(p, s) == SectMembership.Result.MORTAL, "Mortal cannot join");
      ServerPlayer q = player(h, 1);
      s.account(q.getUUID()).relation = -1;
      h.assertTrue(SectMembership.join(q, s) == SectMembership.Result.SUSPICIOUS, "Negative standing blocks joining");
      s.account(q.getUUID()).enemy = true;
      h.assertTrue(SectMembership.join(q, s) == SectMembership.Result.ENEMY, "Permanent enemy refused");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void attacksDeduplicateAndHostilityNeverRecovers(GameTestHelper h) {
      SectData.Sect s = sect(h, 7);
      ServerPlayer p = player(h, 1);
      SectMembership.join(p, s);
      SectRelations.hurt(h.getLevel(), s, p, "one_area_attack");
      SectRelations.hurt(h.getLevel(), s, p, "one_area_attack");
      h.assertTrue(s.account(p.getUUID()).relation == 10 && s.account(p.getUUID()).attacks.size() == 1, "One area attack counted once");
      SectRelations.hurt(h.getLevel(), s, p, "second");
      SectRelations.hurt(h.getLevel(), s, p, "third");
      h.assertTrue(s.account(p.getUUID()).enemy, "Three incidents cause permanent enemy");
      SectMembership.expelIfNeeded(p);
      h.assertTrue(SectMembership.current(p) == null, "Expelled immediately");
      s.account(p.getUUID()).relation = 100;
      h.assertTrue(SectMembership.join(p, s) == SectMembership.Result.ENEMY, "Relation score cannot clear permanent flag");
      SectMembership.leave(p);
      h.assertTrue(s.account(p.getUUID()).enemy, "Leaving cannot clear hostility");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void exchangeQuotasDiscountAndContributionCurrency(GameTestHelper h) {
      SectData.Sect s = sect(h, 11);
      ServerPlayer p = player(h, 1);
      SectMarket.Offer offer = SectMarket.offers(s).stream().filter(o -> o.id().equals("qi_pill")).findFirst().orElseThrow();
      h.assertTrue(offer.price(p, s) == 6, "Visitor price");
      SectMembership.join(p, s);
      h.assertTrue(offer.price(p, s) == 5, "Member 80 percent rounded upward");
      SectData.Account account = s.account(p.getUUID());
      account.contribution = 100;
      int before = account.contribution;
      h.assertTrue(SectMarket.trade(p, s, null, "qi_pill"), "Purchase spends contribution");
      h.assertTrue(account.contribution == before - 5, "Contribution actually deducted");
      h.assertTrue(p.getInventory().countItem(CultivationResources.STONE.get()) == 0, "Exchange never deducts spirit stones");
      int left = SectMarket.remaining(p, s, offer);
      h.assertTrue(left == offer.quota() - 1 && SectMarket.remaining(p, s, offer) == left, "Same quota across NPC lookups");
      ServerPlayer other = player(h, 1);
      h.assertTrue(SectMarket.remaining(other, s, offer) == offer.quota(), "Each player has own quota");
      s.loadedTicks += 24000L;
      h.assertTrue(SectMarket.remaining(p, s, offer) == offer.quota(), "Loaded day refreshes quota");
      s.account(p.getUUID()).enemy = true;
      h.assertTrue(!SectMarket.trade(p, s, null, "qi_pill"), "Enemies cannot trade even with currency");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void exchangeBatchesAndReputationCaps(GameTestHelper h) {
      SectData.Sect s = sect(h, 13);
      ServerPlayer p = player(h, 1);
      SectMembership.join(p, s);
      SectData.Account account = s.account(p.getUUID());
      account.contribution = 100;

      for (int i = 0; i < 5; i++) {
         h.assertTrue(SectMarket.trade(p, s, null, "paper"), "Contribution exchange purchase");
      }

      h.assertTrue(
         p.getInventory().countItem(Talismans.PAPER.get()) == 20 && account.contribution == 90 && account.relation == 23,
         "Exchange spends contribution and daily trade reputation caps at three"
      );
      h.assertTrue(!SectMarket.trade(p, s, SectRole.COOK, "paper"), "Profession cannot impersonate deacon catalog");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void sectFormationsAreInfiniteButNotPortable(GameTestHelper h) {
      SectData.Sect s = sect(h, 17);
      ServerPlayer p = player(h, 1);
      h.setBlock(CENTER, Formations.PLATE.get());
      FormationEntity plate = (FormationEntity)h.getBlockEntity(CENTER);
      plate.getPersistentData().put("SectContext", s.context.save());
      SectData.get(h.getLevel()).register(s, plate.getBlockPos(), SectData.PropertyKind.PLATE);
      plate.setItem(0, new ItemStack(Formations.TOKENS.get(FormationKind.GATHERING).get()));

      for (Direction d : Plane.HORIZONTAL) {
         h.setBlock(CENTER.relative(d, 4), Formations.FLAG.get());
      }

      plate.setEnabled(true);
      h.assertTrue(plate.active() && plate.spend(10000.0) && plate.energy() == 0.0, "Sect formation requires no stones");
      h.assertTrue(Formations.gathering(p) == 1.0, "Visitor receives no sect gathering buff");
      SectMembership.join(p, s);
      h.assertTrue(Formations.gathering(p) == 1.35 && plate.canManage(p) && !plate.canConfigure(p), "Member buff and read-only management");
      FormationMenu menu = new FormationMenu(99, p.getInventory(), plate, new SimpleContainerData(5));
      h.assertTrue(!menu.slots.get(0).mayPickup(p) && !menu.clickMenuButton(p, 0), "Cannot extract token or toggle NPC plate");
      h.assertTrue(plate.getSlotsForFace(Direction.DOWN).length == 0, "No hopper extraction");
      SectData.get(h.getLevel()).destroyed(h.getLevel(), plate.getBlockPos());
      h.setBlock(CENTER, Blocks.AIR);
      h.setBlock(CENTER, Formations.PLATE.get());
      FormationEntity ordinary = (FormationEntity)h.getBlockEntity(CENTER);
      h.assertTrue(!ordinary.sectOwned() && !ordinary.spend(1.0), "Replaced ordinary plate inherits no infinite power");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void facilityAndFarmPermissionsFollowMembership(GameTestHelper h) {
      SectData.Sect s = sect(h, 19);
      ServerPlayer p = player(h, 1);
      h.setBlock(CENTER, Xiuxian.FURNACE.get());
      SectData.get(h.getLevel()).register(s, h.absolutePos(CENTER), SectData.PropertyKind.WORKSTATION);
      h.assertTrue(!SectAccess.canUse(p, h.getLevel(), h.absolutePos(CENTER)), "Visitor cannot use station");
      SectMembership.join(p, s);
      h.assertTrue(((FurnaceEntity)h.getBlockEntity(CENTER)).stillValid(p), "Member may use station");
      h.assertTrue(
         ((WorldlyContainer)h.getBlockEntity(CENTER)).getSlotsForFace(Direction.DOWN).length == 0,
         "Sect station cannot be used through ownerless hopper automation"
      );
      SectData.get(h.getLevel()).register(s, h.absolutePos(CENTER.east().below()), SectData.PropertyKind.FARM);
      h.assertTrue(SectAccess.canHarvest(p, h.getLevel(), h.absolutePos(CENTER.east())), "Member may harvest");
      SectMembership.leave(p);
      h.assertTrue(
         !((FurnaceEntity)h.getBlockEntity(CENTER)).stillValid(p) && !SectAccess.canHarvest(p, h.getLevel(), h.absolutePos(CENTER.east())),
         "Leaving invalidates open menu and farm rights"
      );
      h.assertTrue(SectAccess.canUse(p, h.getLevel(), h.absolutePos(CENTER.west(2))), "Unregistered player stations unaffected");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void destructionTriggersPermanentEnemyAfterActualBreak(GameTestHelper h) {
      SectData.Sect s = sect(h, 23);
      ServerPlayer p = player(h, 1);
      BlockPos pos = CENTER.east(3);
      h.setBlock(pos, Formations.FLAG.get());
      BlockPos world = h.absolutePos(pos);
      SectData.get(h.getLevel()).register(s, world, SectData.PropertyKind.FLAG);
      BreakEvent event = new BreakEvent(h.getLevel(), world, h.getLevel().getBlockState(world), p);
      SectEvents.breakBlock(event);
      h.setBlock(pos, Blocks.AIR);
      h.runAfterDelay(2L, () -> {
         h.assertTrue(s.account(p.getUUID()).enemy, "Actual facility break causes permanent enemy");
         h.assertTrue(SectData.get(h.getLevel()).property(h.getLevel(), world) == null, "Destroyed property removed");
         h.succeed();
      });
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void allManualFamiliesAreFullAndDeterministic(GameTestHelper h) {
      HashSet<String> seen = new HashSet<>();
      SectData data = SectData.get(h.getLevel());
      h.assertTrue(SectData.fullManuals().size() == 22, "Twenty-two full versions");

      for (int i = 0; i < 1200; i++) {
         SectContext context = SectContext.create((long)i, "test:catalog", new ChunkPos(i, -i));
         SectData.Sect sect = data.touch(context);
         seen.add(ManualDefinition.find(sect.manual).family());
         h.assertTrue(ManualDefinition.find(sect.manual).coverage() == 9, "Always full manual");
         h.assertTrue(data.touch(context).manual.equals(sect.manual), "Stable initialization");
      }

      h.assertTrue(seen.size() == 22, "All families reachable");
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void npcRealmsEquipmentAndProfessions(GameTestHelper h) {
      SectData.Sect s = sect(h, 29);
      int[] counts = new int[7];

      for (int i = 0; i < 100; i++) {
         counts[SectDisciple.initialRealm(i)]++;
      }

      h.assertTrue(Arrays.equals(counts, new int[]{0, 50, 25, 15, 6, 3, 1}), "Realm weights");
      SectCultivator npc = SectContent.CULTIVATOR.get().create(h.getLevel());
      npc.initialize(s.context, 0);
      h.assertTrue(npc.getMaxHealth() == 160.0F && npc.getMainHandItem().getItem() instanceof SwordItem, "Master life and sword");
      CompoundTag tag = new CompoundTag();
      npc.addAdditionalSaveData(tag);
      h.assertTrue(tag.getList("ArmorDropChances", 5).stream().allMatch(t -> ((FloatTag)t).getAsFloat() == 0.0F), "No armor drops");
      h.assertTrue(SectRole.profession(SectContent.mappedProfession(VillagerProfession.CLERIC)) == SectRole.ALCHEMY, "Cleric mapped to compatible job");
      SectDisciple child = SectContent.DISCIPLE.get().create(h.getLevel());
      child.setAge(-24000);
      child.initialize(s.context);
      h.assertTrue(child.realm() == 0 && !child.wantsToSpawnGolem(0L), "Child mortal; no sect golem summoning");
      npc.setPos(h.absolutePos(CENTER).getCenter());
      npc.setNoGravity(true);
      h.getLevel().addFreshEntity(npc);
      h.runAfterDelay(
         25L,
         () -> {
            try {
               h.assertTrue(
                  Math.abs(npc.getAttributeValue(Attributes.ATTACK_DAMAGE) - 16.0) < 0.001 && Math.abs(npc.getAttributeValue(Attributes.ARMOR) - 16.0) < 0.001,
                  "Final equipment-calibrated master stats"
               );
               npc.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
               npc.tickCount = 40;
               npc.customServerAiStep();
               h.assertTrue(Math.abs(npc.getAttributeValue(Attributes.ATTACK_DAMAGE) - 8.0) < 0.001, "Equipment calibration preserves external weakness");
               h.assertTrue(PoiTypes.forState(Xiuxian.FURNACE.get().defaultBlockState()).isPresent(), "Replacement workstation POI registered");
               Zombie monster = h.spawn(EntityType.ZOMBIE, CENTER.east(6));
               monster.setNoAi(true);
               SectDisciple disciple = SectContent.DISCIPLE.get().create(h.getLevel());
               disciple.initialize(s.context);
               disciple.setPos(h.absolutePos(CENTER.east(6)).getCenter());

               try {
                  npc.setTarget(null);
                  SectEvents.hurt(new LivingDamageEvent(disciple, monster.damageSources().mobAttack(monster), 1.0F));
                  h.assertTrue(npc.getTarget() == monster, "Guard help responds immediately when fellow NPC is attacked by monster");
                  monster.discard();
                  ServerPlayer victim = player(h, 1);
                  SectMembership.join(victim, s);
                  ServerPlayer attacker = player(h, 1);
                  npc.setTarget(null);
                  SectEvents.hurt(new LivingDamageEvent(victim, victim.damageSources().playerAttack(attacker), 1.0F));
                  h.assertTrue(npc.getTarget() == null, "Ordinary player PVP does not summon sect guards");
                  s.account(attacker.getUUID()).enemy = true;
                  SectEvents.hurt(new LivingDamageEvent(victim, victim.damageSources().playerAttack(attacker), 1.0F));
                  h.assertTrue(npc.getTarget() == attacker, "Permanent enemy assault summons defense");
                  attacker.setPos(s.anchor.getCenter().add(65.0, 0.0, 0.0));
                  npc.customServerAiStep();
                  h.assertTrue(npc.getTarget() == null, "Pursuit stops when target leaves 64-block range");
               } finally {
                  monster.discard();
                  disciple.discard();
               }

               h.succeed();
            } finally {
               npc.discard();
            }
         }
      );
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void keyNpcReplacementUsesLoadedDayAndNoDuplicate(GameTestHelper h) {
      SectData.Sect s = sect(h, 31);

      for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-9, -1, -9), CENTER.offset(9, -1, 9))) {
         h.setBlock(pos, Blocks.STONE);
      }

      h.assertTrue(SectLifecycle.spawn(h.getLevel(), s, 1), "Initial deacon spawn");
      UUID first = s.npcs.get(1);
      h.assertTrue(!SectLifecycle.spawn(h.getLevel(), s, 1), "Existing UUID prevents duplicate even if temporarily unavailable");
      SectCultivator npc = (SectCultivator)h.getLevel().getEntity(first);
      npc.hurt(npc.damageSources().genericKill(), Float.MAX_VALUE);
      h.assertTrue(!s.npcs.containsKey(1) && s.replacements.get(1) == s.loadedTicks + 24000L, "Confirmed death schedules loaded-day replacement");
      s.loadedTicks += 23999L;
      h.assertTrue(!SectLifecycle.spawn(h.getLevel(), s, 1), "No early replacement");
      s.loadedTicks++;
      h.assertTrue(SectLifecycle.spawn(h.getLevel(), s, 1) && !s.npcs.get(1).equals(first), "New NPC after loaded day");
      h.assertTrue(!SectLifecycle.spawn(h.getLevel(), s, 1), "No repeated replacement");
      h.getLevel().getEntity(s.npcs.get(1)).discard();
      Consumer<EntityJoinLevelEvent> canceled = e -> {
         if (e.getEntity() instanceof SectCultivator member && s.context.id().equals(member.sectId()) && member.slot() == 2) {
            e.setCanceled(true);
         }
      };
      MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, canceled);

      try {
         h.assertTrue(!SectLifecycle.spawn(h.getLevel(), s, 2) && !s.npcs.containsKey(2), "Canceled spawn does not reserve a phantom roster UUID");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(canceled);
      }

      s.loadedTicks = s.replacements.get(2);
      h.assertTrue(SectLifecycle.spawn(h.getLevel(), s, 2), "Retry succeeds after canceled spawn");
      h.getLevel().getEntity(s.npcs.get(2)).discard();
      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void cropProcessorProbabilityAndStageRanges(GameTestHelper h) {
      int changed = 0;

      for (int i = 0; i < 10000; i++) {
         if (SectVillageProcessor.plot(44L, new BlockPos(i, 64, i * 17))) {
            changed++;
         }
      }

      h.assertTrue(changed > 3200 && changed < 3800, "35 percent coordinate sampling");
      BlockPos origin = h.absolutePos(CENTER);
      StructurePlaceSettings settings = new StructurePlaceSettings();

      for (int ix = 0; ix < 40; ix++) {
         BlockPos pos = origin.offset(ix % 8, 0, ix / 8);
         StructureBlockInfo block = new StructureBlockInfo(pos, Blocks.WHEAT.defaultBlockState(), null);
         StructureBlockInfo out = SectVillageProcessor.INSTANCE.processBlock(h.getLevel(), origin, origin, block, block, settings);
         if (out.state().getBlock() instanceof QiHerb) {
            h.assertTrue(out.state().getValue(QiHerb.AGE) >= 1 && out.state().getValue(QiHerb.AGE) <= 2, "Legal herb age");
         }

         if (out.state().getBlock() instanceof FoodPlantBlock) {
            h.assertTrue(out.state().getValue(FoodPlantBlock.AGE) >= 1 && out.state().getValue(FoodPlantBlock.AGE) <= 3, "Legal food plant age");
         }
      }

      h.succeed();
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void sectJobsDoNotChangeLegacyVillagers(GameTestHelper h) {
      SectData.Sect s = sect(h, 37);
      h.setBlock(CENTER.east(), Xiuxian.FURNACE.get());
      SectData.get(h.getLevel()).register(s, h.absolutePos(CENTER.east()), SectData.PropertyKind.WORKSTATION);
      Holder<PoiType> poi = PoiTypes.forState(Xiuxian.FURNACE.get().defaultBlockState()).orElseThrow();
      h.assertTrue(!VillagerProfession.ALL_ACQUIRABLE_JOBS.test(poi), "Legacy villagers cannot acquire sect-only job sites");
      SectDisciple disciple = SectContent.DISCIPLE.get().create(h.getLevel());
      disciple.initialize(s.context);
      disciple.setPos(h.absolutePos(CENTER).getCenter());
      disciple.setNoAi(true);
      h.getLevel().addFreshEntity(disciple);
      h.runAfterDelay(2L, () -> {
         try {
            h.assertTrue(disciple.acquireSectJob() && disciple.role() == SectRole.ALCHEMY, "Sect disciple can acquire its own registered workstation");
            disciple.releasePoi(MemoryModuleType.JOB_SITE);
            disciple.getBrain().eraseMemory(MemoryModuleType.JOB_SITE);
            h.assertTrue(disciple.acquireSectJob(), "Assigned custom profession can reacquire a missing site");
            h.succeed();
         } finally {
            disciple.releasePoi(MemoryModuleType.JOB_SITE);
            disciple.discard();
            SectData.get(h.getLevel()).destroyed(h.getLevel(), h.absolutePos(CENTER.east()));
         }
      });
   }

   @GameTest(
      batch = "sects",
      template = "formation_arena"
   )
   public static void offlinePetOwnerStillReceivesPermanentHostility(GameTestHelper h) {
      SectData.Sect s = sect(h, 41);
      ServerPlayer owner = player(h, 1);
      Wolf pet = EntityType.WOLF.create(h.getLevel());
      pet.setTame(true);
      pet.setOwnerUUID(owner.getUUID());
      DamageSource source = pet.damageSources().mobAttack(pet);
      h.assertTrue(owner.getUUID().equals(SectRelations.responsibleId(source)), "Offline pet owner UUID is attributable");
      SectCultivator npc = SectContent.CULTIVATOR.get().create(h.getLevel());
      npc.initialize(s.context, 1);
      npc.hurt(source, 10000.0F);
      h.assertTrue(s.account(owner.getUUID()).enemy, "Pet kill marks owner even without loaded player entity");
      SectData copy = SectData.load(SectData.get(h.getLevel()).save(new CompoundTag()));
      h.assertTrue(copy.find(s.context.id()).account(owner.getUUID()).enemy, "Offline crime persists");
      ServerPlayer caster = player(h, 1);
      SectCultivator burning = SectContent.CULTIVATOR.get().create(h.getLevel());
      burning.initialize(s.context, 1);
      burning.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
      burning.setHealth(10.0F);
      TalismanProjectile fire = new TalismanProjectile(Talismans.PROJECTILE.get(), h.getLevel());
      fire.setOwner(caster);
      fire.setItem(TalismanKind.FIRE.output(false));
      fire.damageTarget(burning);
      h.assertTrue(!s.account(caster.getUUID()).enemy && burning.getHealth() > 0.0F, "Initial firebolt is only a nonfatal incident");
      burning.invulnerableTime = 0;
      burning.hurt(burning.damageSources().onFire(), 4.0F);
      h.assertTrue(s.account(caster.getUUID()).enemy, "Attributed burn death counts as player killing NPC");
      h.succeed();
   }
}
