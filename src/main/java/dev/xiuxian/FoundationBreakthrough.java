package dev.xiuxian;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class FoundationBreakthrough {
   public static final ForgeConfigSpec SPEC;
   public static final DoubleValue CHANCE;
   public static final DoubleValue HEALTH;
   public static final DoubleValue ATTACK;
   public static final DoubleValue POWER;
   public static final DoubleValue MANA;
   public static final DoubleValue RECOVERY;
   public static final IntValue PRACTICE;
   public static final IntValue LAYERS;
   public static final DoubleValue QI_HOURS;
   public static final DoubleValue CORE_HOURS;
   public static final DoubleValue FOUNDATION_HOURS;
   public static final DoubleValue HEALTH_PER_LAYER;
   public static final DoubleValue ATTACK_PER_LAYER;
   public static final DoubleValue MANA_PER_LAYER;
   public static final DoubleValue POWER_PER_LAYER;
   public static final DoubleValue RECOVERY_PER_LAYER;
   private static final UUID WEAK_ATTACK = UUID.fromString("d8c28949-307c-40d6-99bb-1239a655abc1");
   private static final UUID WEAK_SPEED = UUID.fromString("d8c28949-307c-40d6-99bb-1239a655abc2");
   public static FoundationBreakthrough.State client = new FoundationBreakthrough.State(false, false, false, 0, 0.0, 0);

   public static boolean founded(Player p) {
      return CultivationFoundation.data(p).getBoolean("FoundationEstablished");
   }

   public static int weakness(Player p) {
      return Math.max(0, CultivationFoundation.data(p).getInt("BreakthroughWeakness"));
   }

   public static boolean full(Player p) {
      CultivationProgress s = Cultivation.progress(p);
      return !founded(p) && s.level() == 9 && s.full(Cultivation.progressBase());
   }

   public static boolean medicine(Player p) {
      return CultivationFoundation.data(p).getBoolean("FoundationMedicine");
   }

   public static double chance(Player p) {
      return medicine(p) ? 1.0 : 0.0;
   }

   public static double power(Player p) {
      return founded(p) ? POWER.get() * (1.0 + RealmProgression.extra(p, POWER_PER_LAYER.get())) : 1.0;
   }

   public static boolean eligible(Player p) {
      return p.isAlive() && !p.isSpectator() && full(p) && weakness(p) == 0;
   }

   public static boolean takeMedicine(ServerPlayer p) {
      if (eligible(p) && !medicine(p)) {
         CompoundTag t = CultivationFoundation.data(p);
         t.putBoolean("FoundationMedicine", true);
         CultivationFoundation.save(p, t);
         Cultivation.sync(p);
         return true;
      } else {
         return false;
      }
   }

   public static boolean attempt(ServerPlayer p, double roll) {
      if (eligible(p) && medicine(p) && Double.isFinite(roll) && !(roll < 0.0) && !(roll >= 1.0)) {
         CompoundTag t = CultivationFoundation.data(p);
         boolean success = roll < chance(p);
         t.remove("FoundationMedicine");
         if (success) {
            t.putBoolean("FoundationEstablished", true);
         } else {
            t.putInt("BreakthroughWeakness", 36000);
         }

         CultivationFoundation.save(p, t);
         Cultivation.applyAttributes(p);
         applyWeakness(p);
         p.sendSystemMessage(Component.translatable(success ? "foundation.xiuxian.success" : "foundation.xiuxian.failed"));
         Cultivation.sync(p);
         return true;
      } else {
         return false;
      }
   }

   private static void modifier(ServerPlayer p, Attribute a, UUID id, double amount) {
      AttributeInstance attr = p.getAttribute(a);
      if (attr != null) {
         AttributeModifier old = attr.getModifier(id);
         if (old == null || old.getAmount() != amount) {
            if (old != null) {
               attr.removeModifier(id);
            }

            if (amount != 0.0) {
               attr.addTransientModifier(new AttributeModifier(id, "xiuxian.breakthrough_weakness", amount, Operation.MULTIPLY_TOTAL));
            }
         }
      }
   }

   static void applyWeakness(ServerPlayer p) {
      modifier(p, Attributes.ATTACK_DAMAGE, WEAK_ATTACK, weakness(p) > 0 ? -0.3 : 0.0);
      modifier(p, Attributes.MOVEMENT_SPEED, WEAK_SPEED, weakness(p) > 0 ? -0.15 : 0.0);
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent e) {
      if (e.phase == Phase.END && e.player instanceof ServerPlayer p) {
         int left = weakness(p);
         if (left > 0) {
            CompoundTag t = CultivationFoundation.data(p);
            t.putInt("BreakthroughWeakness", left - 1);
            CultivationFoundation.save(p, t);
         }

         if (left > 0 || p.tickCount % 20 == 0) {
            applyWeakness(p);
         }
      }
   }

   public static void sync(ServerPlayer p) {
      Cultivation.CHANNEL
         .send(
            PacketDistributor.PLAYER.with(() -> p),
            new FoundationBreakthrough.State(founded(p), full(p), medicine(p), weakness(p), chance(p), RealmProgression.layer(p))
         );
   }

   public static void network() {
      Cultivation.CHANNEL
         .messageBuilder(FoundationBreakthrough.State.class, 14, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> {
            b.writeBoolean(m.founded);
            b.writeBoolean(m.full);
            b.writeBoolean(m.medicine);
            b.writeVarInt(m.weakness);
            b.writeDouble(m.chance);
            b.writeVarInt(m.layer);
         })
         .decoder(b -> new FoundationBreakthrough.State(b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readDouble(), b.readVarInt()))
         .consumerMainThread((m, c) -> {
            client = m;
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL.messageBuilder(FoundationBreakthrough.Attempt.class, 15, NetworkDirection.PLAY_TO_SERVER).encoder((m, b) -> {
      }).decoder(b -> new FoundationBreakthrough.Attempt()).consumerMainThread((m, c) -> {
         ServerPlayer p = c.get().getSender();
         if (p != null) {
            attempt(p, p.getRandom().nextDouble());
         }

         c.get().setPacketHandled(true);
      }).add();
   }

   private FoundationBreakthrough() {
   }

   static {
      Builder b = new Builder();
      CHANCE = b.defineInRange("breakthroughChance", 0.3, 0.0, 1.0);
      HEALTH = b.defineInRange("foundationExtraHealth", 12.0, 0.0, 1000.0);
      ATTACK = b.defineInRange("foundationExtraAttack", 4.0, 0.0, 100.0);
      POWER = b.defineInRange("foundationCombatMultiplier", 1.5, 1.0, 10.0);
      MANA = b.defineInRange("foundationExtraMana", 140.0, 0.0, 10000.0);
      RECOVERY = b.defineInRange("foundationRecoveryMultiplier", 1.5, 1.0, 10.0);
      PRACTICE = b.defineInRange("trialPracticePerLayer", 100, 1, 100000);
      LAYERS = b.defineInRange("trialLayers", 20, 1, 100);
      QI_HOURS = b.comment("Target active hours, all multipliers 1, Qi I through full IX; existing base/difficulty config remains a proportional override.")
         .defineInRange("qiTrainingHours", 2.0, 0.1, 1000.0);
      FOUNDATION_HOURS = b.comment(
            "Base breathing hours, all multipliers 1, Foundation I through full IX."
         )
         .defineInRange("foundationBaseHoursToCompletion", 35.0, 0.1, 1000.0);
      CORE_HOURS = b.defineInRange("coreBaseHoursToCompletion", 60.0, 0.1, 1000.0);
      HEALTH_PER_LAYER = b.defineInRange("foundationHealthPerLayer", 4.0, 0.0, 100.0);
      ATTACK_PER_LAYER = b.defineInRange("foundationAttackPerLayer", 1.5, 0.0, 100.0);
      MANA_PER_LAYER = b.defineInRange("foundationManaPerLayer", 30.0, 0.0, 1000.0);
      POWER_PER_LAYER = b.defineInRange("foundationPowerPerLayer", 0.08, 0.0, 1.0);
      RECOVERY_PER_LAYER = b.defineInRange("foundationRecoveryPerLayer", 0.05, 0.0, 1.0);
      SPEC = b.build();
   }

   public static record Attempt() {
   }

   public static record State(boolean founded, boolean full, boolean medicine, int weakness, double chance, int layer) {
   }
}
