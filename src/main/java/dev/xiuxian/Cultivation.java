package dev.xiuxian;

import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

@EventBusSubscriber(
   modid = "xiuxian"
)
public class Cultivation {
   private static final String INITIATED = "xiuxian_initiated";
   private static final String LEVEL = "xiuxian_level";
   private static final String POINTS = "xiuxian_progress";
   private static final UUID HEALTH_MODIFIER = UUID.fromString("4626619e-0b74-4bec-87f7-6020b97d5d12");
   private static final UUID DAMAGE_MODIFIER = UUID.fromString("30daf777-d52c-4a86-aa07-a17409999d91");
   private static final String TECHNIQUE = "xiuxian_technique";
   private static final String FRACTION = "xiuxian_fraction";
   public static final IntValue DIFFICULTY;
   public static final IntValue STONE_POINTS;
   public static final IntValue STONE_2_POINTS;
   public static final IntValue PILL_POINTS;
   public static final IntValue FOOD_SECONDS;
   public static final DoubleValue MANUAL_1_MULTIPLIER;
   public static final DoubleValue MANUAL_2_MULTIPLIER;
   public static final DoubleValue MANUAL_3_MULTIPLIER;
   public static final DoubleValue FOOD_MULTIPLIER;
   public static final List<IntValue> VEIN_RADII;
   public static final List<DoubleValue> VEIN_MULTIPLIERS;
   public static final IntValue VEIN_REGEN_SECONDS;
   public static final DoubleValue ALCHEMY_BASE;
   public static final DoubleValue ALCHEMY_REALM;
   public static final DoubleValue ALCHEMY_FURNACE;
   public static final DoubleValue ALCHEMY_CAP;
   public static final IntValue MANUAL_PRACTICE_BASE;
   public static final DoubleValue MANUAL_POWER_PER_RANK;
   public static final List<DoubleValue> ROOT_GRADE_SPEEDS;
   public static final List<DoubleValue> MANUAL_QUALITY_SPEEDS;
   public static final DoubleValue SWORD_WEAPON_SCALE;
   public static final DoubleValue SPELL_PRIMARY_DAMAGE;
   public static final DoubleValue SPELL_SECONDARY_DAMAGE;
   public static final ForgeConfigSpec CONFIG;
   public static final DoubleValue HERB_CHANCE;
   public static final DoubleValue LIQUID_CHANCE;
   public static final DoubleValue HEALTH_PER_LEVEL;
   public static final DoubleValue DAMAGE_PER_LEVEL;
   public static final IntValue PROGRESS_PER_SECOND;
   public static final IntValue BASE_PROGRESS;
   public static final BooleanValue GIVE_GUIDE_ON_FIRST_JOIN;
   public static final BooleanValue AUTO_CULTIVATION;
   public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
      new ResourceLocation("xiuxian", "state"), () -> "38", "38"::equals, "38"::equals
   );

   private static CompoundTag data(Player player) {
      return player.getPersistentData().getCompound("PlayerPersisted");
   }

   public static CultivationProgress progress(Player player) {
      CompoundTag tag = data(player);
      int level = tag.contains("xiuxian_level") ? tag.getInt("xiuxian_level") : (tag.getBoolean("xiuxian_initiated") ? 1 : 0);
      int points = Math.max(0, tag.getInt("xiuxian_progress"));
      level = Math.max(0, Math.min(9, level));
      int oldBase = tag.getInt("xiuxian_schema") >= 2 && tag.contains("xiuxian_progress_base") ? tag.getInt("xiuxian_progress_base") : legacyProgressBase();
      if (level == 9 && tag.getInt("xiuxian_schema") == 0) {
         points = Math.multiplyExact(oldBase, 9);
      }

      return new CultivationProgress(level, RealmProgression.rescale(points, oldBase, progressBase(), level));
   }

   static void save(Player player, CultivationProgress state) {
      CompoundTag tag = data(player);
      tag.putInt("xiuxian_schema", 2);
      tag.putInt("xiuxian_progress_base", progressBase());
      tag.putBoolean("xiuxian_initiated", state.level() > 0);
      tag.putInt("xiuxian_level", state.level());
      tag.putInt("xiuxian_progress", state.points());
      player.getPersistentData().put("PlayerPersisted", tag);
   }

   public static int legacyProgressBase() {
      return Math.multiplyExact(BASE_PROGRESS.get(), DIFFICULTY.get());
   }

   public static int progressBase() {
      return RealmProgression.base(FoundationBreakthrough.QI_HOURS.get() * 267.0 / 160.0);
   }

   public static CultivationProgress currentProgress(Player player) {
      return GoldenCore.active(player) ? GoldenCore.progress(player) : FoundationBreakthrough.founded(player) ? RealmProgression.progress(player) : progress(player);
   }

   public static int currentProgressBase(Player player) {
      return GoldenCore.active(player) ? GoldenCore.base() : FoundationBreakthrough.founded(player) ? RealmProgression.foundationBase() : progressBase();
   }

   public static int technique(Player player) {
      return Math.max(0, Math.min(3, data(player).getInt("xiuxian_technique")));
   }

   public static double cultivationRate(Player player) {
      return GoldenCore.active(player) || CultivationFoundation.blocked(player) ? 0.0 : breathingPotential(player);
   }

   public static double breathingPotential(Player player) {
      if (AUTO_CULTIVATION.get() && player.isAlive() && !player.isSpectator() && initiated(player)) {
         double multiplier = switch (technique(player)) {
            case 1 -> MANUAL_1_MULTIPLIER.get();
            case 2 -> MANUAL_2_MULTIPLIER.get();
            case 3 -> MANUAL_3_MULTIPLIER.get();
            default -> 1.0;
         };
         ManualDefinition manual = CultivationFoundation.active(player);
         if (manual != null && FoundationBreakthrough.founded(player)) {
            multiplier = manual.cultivationMultiplier();
         }

         multiplier *= CultivationFoundation.aptitude(player);
         if (player.hasEffect(CultivationResources.NOURISHMENT.get())) {
            multiplier *= FOOD_MULTIPLIER.get();
         }

         if (player.level() instanceof ServerLevel server) {
            multiplier *= SpiritVeins.get(server).multiplier(player) * Formations.gathering(player);
         }

         multiplier *= player.hasEffect(Alchemy.QI.get()) ? 1.35 : (player.hasEffect(Alchemy.WARM.get()) ? 1.15 : 1.0);
         return PROGRESS_PER_SECOND.get() * multiplier * (QiTraining.active(player) ? 267.0/640.0 : 0.375);
      } else {
         return 0.0;
      }
   }

   public static boolean learnTechnique(ServerPlayer player, int tier) {
      if (initiated(player) && tier >= 1 && tier <= 3 && tier > technique(player)) {
         CompoundTag tag = data(player);
         tag.putInt("xiuxian_technique", tier);
         player.getPersistentData().put("PlayerPersisted", tag);
         player.displayClientMessage(Component.translatable("message.xiuxian.manual_learned", tier), false);
         sync(player);
         return true;
      } else {
         return false;
      }
   }

   private static void advance(ServerPlayer player, int points) {
      if (GoldenCore.active(player)) {
         GoldenCore.advance(player, points);
      } else if (FoundationBreakthrough.founded(player)) {
         RealmProgression.advance(player, points);
      } else {
         CultivationProgress before = progress(player);
         CultivationProgress after = before.advance(points, progressBase(), Math.min(QiTraining.ceiling(player,before.level()), CultivationFoundation.coverage(player)));
         if (!after.equals(before)) {
            save(player, after);
         }

         if (CultivationFoundation.blocked(player)) {
            CompoundTag capped = data(player);
            capped.putDouble("xiuxian_fraction", 0.0);
            player.getPersistentData().put("PlayerPersisted", capped);
         }

         float oldMaximum = player.getMaxHealth();
         applyAttributes(player);
         if (after.level() > before.level()) {
            ManualPractice.promote(player, after.level() - before.level());
            healNewCapacity(player, oldMaximum);
            player.displayClientMessage(Component.translatable("message.xiuxian.level_up", after.level()), false);
         }
      }
   }

   public static void reconcileManual(ServerPlayer player) {
      advance(player, 0);
   }

   public static boolean addProgress(ServerPlayer player, int amount) {
      if (initiated(player) && !CultivationFoundation.blocked(player) && amount > 0) {
         advance(player, amount);
         sync(player);
         return true;
      } else {
         return false;
      }
   }

   public static boolean initiated(Player player) {
      return progress(player).level() > 0;
   }

   public static void initiate(ServerPlayer player) {
      if (!initiated(player)) {
         SpiritRoots.ensure(player);
         save(player, new CultivationProgress(1, 0));
         float oldMaximum = player.getMaxHealth();
         applyAttributes(player);
         healNewCapacity(player, oldMaximum);
         sync(player);
      }
   }

   private static void modifier(AttributeInstance attribute, UUID id, String name, double amount) {
      AttributeModifier old = attribute.getModifier(id);
      if (old == null || Double.compare(old.getAmount(), amount) != 0) {
         if (old != null) {
            attribute.removeModifier(id);
         }

         if (amount != 0.0) {
            attribute.addPermanentModifier(new AttributeModifier(id, name, amount, Operation.ADDITION));
         }
      }
   }

   static void applyAttributes(ServerPlayer player) {
      CultivationProgress state = progress(player);
      modifier(
         player.getAttribute(Attributes.MAX_HEALTH),
         HEALTH_MODIFIER,
         "xiuxian.realm_health",
         state.bonus(HEALTH_PER_LEVEL.get()) + InnerArts.BODY[InnerArts.active(player,1)]
            + (
               FoundationBreakthrough.founded(player)
                  ? FoundationBreakthrough.HEALTH.get()
                     + RealmProgression.extra(player, FoundationBreakthrough.HEALTH_PER_LAYER.get())
                     + FoundationExpedition.healthBonus(player)
                  : 0.0
            )
      );
      modifier(
         player.getAttribute(Attributes.ATTACK_DAMAGE),
         DAMAGE_MODIFIER,
         "xiuxian.realm_attack",
         state.bonus(DAMAGE_PER_LEVEL.get())
            + (
               FoundationBreakthrough.founded(player)
                  ? FoundationBreakthrough.ATTACK.get()
                     + RealmProgression.extra(player, FoundationBreakthrough.ATTACK_PER_LAYER.get())
                     + FoundationExpedition.attackBonus(player)
                  : 0.0
            )
      );
      if (player.getHealth() > player.getMaxHealth()) {
         player.setHealth(player.getMaxHealth());
      }

      FoundationBreakthrough.applyWeakness(player);
   }

   private static void healNewCapacity(ServerPlayer player, float oldMaximum) {
      float gained = player.getMaxHealth() - oldMaximum;
      if (gained > 0.0F) {
         player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + gained));
      }
   }

   public static void registerNetwork() {
      TrainingBar.network();
      CultivationFoundation.registerNetwork();
      SectNetwork.register();
      FoundationBreakthrough.network();
      GoldenCore.network();
      SwordTrials.network();
      SwordCombat.network();
      SwordBookNetwork.register();
      SpellManuals.network();
      CHANNEL.messageBuilder(Cultivation.State.class, 0, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((msg, buf) -> {
            buf.writeVarInt(msg.level());
            buf.writeVarInt(msg.points());
            buf.writeVarInt(msg.required());
            buf.writeDouble(msg.attackDamage());
            buf.writeVarInt(msg.technique());
            buf.writeDouble(msg.rate());
            buf.writeDouble(msg.formation());
         })
         .decoder(
            buf -> new Cultivation.State(
                  buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readVarInt(), buf.readDouble(), buf.readDouble()
               )
         )
         .consumerMainThread((msg, ctx) -> {
            ClientState.level = msg.level();
            ClientState.points = msg.points();
            ClientState.required = msg.required();
            ClientState.attackDamage = msg.attackDamage();
            ClientState.technique = msg.technique();
            ClientState.rate = msg.rate();
            ClientState.formation = msg.formation();
            ctx.get().setPacketHandled(true);
         })
         .add();
   }

   public static void sync(ServerPlayer player) {
      CultivationFoundation.sync(player);
      TrainingBar.sync(player);
      SectNetwork.sync(player);
      FoundationBreakthrough.sync(player);
      GoldenCore.sync(player);
      SpellManuals.sync(player);
      CultivationProgress state = currentProgress(player);
      CHANNEL.send(
         PacketDistributor.PLAYER.with(() -> player),
         new Cultivation.State(
            progress(player).level(),
            state.points(),
            state.required(currentProgressBase(player)),
            player.getAttributeValue(Attributes.ATTACK_DAMAGE),
            technique(player),
            cultivationRate(player),
            Formations.gathering(player)
         )
      );
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent event) {
      if (event.phase == Phase.END && event.player instanceof ServerPlayer player && player.tickCount % 20 == 0 && player.isAlive()) {
         CultivationFoundation.ensure(player);
         InnerArts.tick(player);
         CultivationFoundation.regenerate(player);
         if (player.tickCount % 100 == 0) QiTraining.discover(player);
         ManualPractice.train(player, breathingPotential(player));
         CompoundTag tag = data(player);
         double fraction = tag.getDouble("xiuxian_fraction");
         if (!Double.isFinite(fraction) || fraction < 0.0 || fraction >= 1.0) {
            fraction = 0.0;
         }

         CultivationGain gain = CultivationGain.accumulate(fraction, cultivationRate(player));
         tag.putDouble("xiuxian_fraction", gain.remainder());
         player.getPersistentData().put("PlayerPersisted", tag);
         advance(player, gain.points());
         sync(player);
      }
   }

   @SubscribeEvent
   public static void login(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         CultivationFoundation.ensure(player);
         save(player, progress(player));
         TrainingBar.update(player,false);
         applyAttributes(player);
         sync(player);
      }
   }

   @SubscribeEvent
   public static void respawn(PlayerRespawnEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         applyAttributes(player);
         if (!event.isEndConquered()) {
            player.setHealth(player.getMaxHealth());
         }

         sync(player);
      }
   }

   @SubscribeEvent
   public static void dimension(PlayerChangedDimensionEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         applyAttributes(player);
         sync(player);
      }
   }

   @SubscribeEvent
   public static void clone(Clone event) {
      save(event.getEntity(), progress(event.getOriginal()));
      CultivationFoundation.clone(event.getOriginal(), event.getEntity());
      CompoundTag tag = data(event.getEntity());
      tag.putInt("xiuxian_technique", technique(event.getOriginal()));
      tag.putDouble("xiuxian_fraction", data(event.getOriginal()).getDouble("xiuxian_fraction"));
      event.getEntity().getPersistentData().put("PlayerPersisted", tag);
      if (event.getEntity() instanceof ServerPlayer player) {
         applyAttributes(player);
      }
   }

   static {
      Builder builder = new Builder();
      HERB_CHANCE = builder.defineInRange("leafChance", 0.25, 0.0, 1.0);
      LIQUID_CHANCE = builder.defineInRange("liquidChance", 0.75, 0.0, 1.0);
      GIVE_GUIDE_ON_FIRST_JOIN = builder.define("giveGuideOnFirstJoin", true);
      AUTO_CULTIVATION = builder.define("automaticCultivation", true);
      PROGRESS_PER_SECOND = builder.defineInRange("cultivationPerSecond", 1, 1, 1000000);
      BASE_PROGRESS = builder.defineInRange("baseProgressPerLevel", 300, 1, 1000000);
      HEALTH_PER_LEVEL = builder.defineInRange("healthPerLevel", 2.0, 0.0, 100.0);
      DAMAGE_PER_LEVEL = builder.defineInRange("qiAttackDamagePerLevel", 0.5, 0.0, 100.0);
      DIFFICULTY = builder.defineInRange("cultivationDifficultyMultiplier", 10, 1, 100);
      MANUAL_1_MULTIPLIER = builder.defineInRange("manualTier1Multiplier", 1.25, 1.0, 10.0);
      MANUAL_2_MULTIPLIER = builder.defineInRange("manualTier2Multiplier", 1.5, 1.0, 10.0);
      MANUAL_3_MULTIPLIER = builder.defineInRange("manualTier3Multiplier", 2.0, 1.0, 10.0);
      FOOD_MULTIPLIER = builder.defineInRange("spiritFoodMultiplier", 1.5, 1.0, 10.0);
      FOOD_SECONDS = builder.defineInRange("spiritFoodDurationSeconds", 300, 1, 3600);
      STONE_POINTS = builder.defineInRange("spiritStoneProgress", 20, 1, 1000000);
      STONE_2_POINTS = builder.defineInRange("tier2SpiritStoneProgress", 180, 1, 1000000);
      PILL_POINTS = builder.defineInRange("qiGatheringPillProgress", 100, 1, 1000000);
      VEIN_RADII = List.of(
         builder.defineInRange("smallVeinRadius", 16, 1, 128),
         builder.defineInRange("mediumVeinRadius", 32, 1, 128),
         builder.defineInRange("largeVeinRadius", 48, 1, 128)
      );
      VEIN_MULTIPLIERS = List.of(
         builder.defineInRange("smallVeinMultiplier", 1.25, 1.0, 10.0),
         builder.defineInRange("mediumVeinMultiplier", 1.5, 1.0, 10.0),
         builder.defineInRange("largeVeinMultiplier", 2.0, 1.0, 10.0)
      );
      VEIN_REGEN_SECONDS = builder.defineInRange("veinRegenerationSeconds", 1800, 1, 86400);
      ALCHEMY_BASE = builder.defineInRange("alchemyBaseChance", 0.6, 0.0, 1.0);
      ALCHEMY_REALM = builder.defineInRange("alchemyRealmBonus", 0.15, 0.0, 1.0);
      ALCHEMY_FURNACE = builder.defineInRange("alchemyFurnaceBonus", 0.15, 0.0, 1.0);
      ALCHEMY_CAP = builder.defineInRange("alchemyChanceCap", 0.95, 0.0, 1.0);
      MANUAL_PRACTICE_BASE = builder.defineInRange("manualPracticeBase", 300, 1, 1000000);
      MANUAL_POWER_PER_RANK = builder.defineInRange("manualPowerPerRank", 0.08, 0.0, 1.0);
      ROOT_GRADE_SPEEDS = List.of(
         builder.defineInRange("lowRootSpeed", 0.6, 0.1, 10.0),
         builder.defineInRange("middleRootSpeed", 1.0, 0.1, 10.0),
         builder.defineInRange("highRootSpeed", 1.8, 0.1, 10.0)
      );
      MANUAL_QUALITY_SPEEDS = List.of(
         builder.defineInRange("yellowLowManualSpeed", 1.25, 1.0, 20.0),
         builder.defineInRange("yellowMiddleManualSpeed", 1.75, 1.0, 20.0),
         builder.defineInRange("yellowHighManualSpeed", 2.5, 1.0, 20.0),
         builder.defineInRange("mysticLowManualSpeed", 3.5, 1.0, 20.0)
      );
      SWORD_WEAPON_SCALE = builder.defineInRange("flyingSwordWeaponScale", 0.4, 0.0, 1.0);
      SPELL_PRIMARY_DAMAGE = builder.defineInRange("primarySpellDamage", 8.0, 0.0, 100.0);
      SPELL_SECONDARY_DAMAGE = builder.defineInRange("secondarySpellDamage", 12.0, 0.0, 100.0);
      CONFIG = builder.build();
   }

   public static record State(int level, int points, int required, double attackDamage, int technique, double rate, double formation) {
   }
}


