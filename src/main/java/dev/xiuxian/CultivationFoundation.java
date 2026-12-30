package dev.xiuxian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

public final class CultivationFoundation {
   private static final String KEY = "xiuxian_foundation";

   static CompoundTag data(Player player) {
      return player.getPersistentData().getCompound("PlayerPersisted").getCompound("xiuxian_foundation");
   }

   static void save(Player player, CompoundTag tag) {
      CompoundTag persisted = player.getPersistentData().getCompound("PlayerPersisted");
      persisted.put("xiuxian_foundation", tag);
      player.getPersistentData().put("PlayerPersisted", persisted);
   }

   public static void ensure(ServerPlayer player) {
      if (!data(player).contains("Roots")) {
         CompoundTag tag = new CompoundTag();
         List<String> elements = new ArrayList<>(ManualDefinition.ELEMENTS);
         Collections.shuffle(elements, new Random(player.getUUID().getMostSignificantBits() ^ player.getUUID().getLeastSignificantBits()));
         int count = 1 + player.getRandom().nextInt(5);
         ListTag roots = new ListTag();

         for (String element : elements.subList(0, count)) {
            roots.add(StringTag.valueOf(element));
         }

         tag.put("Roots", roots);
         tag.putInt("Grade", player.getRandom().nextInt(3));
         tag.putDouble("Mana", 0.0);
         save(player, tag);
      }
   }

   public static List<String> roots(Player player) {
      return data(player).getList("Roots", 8).stream().map(Tag::getAsString).toList();
   }

   public static List<String> known(Player player) {
      return data(player).getList("Known", 8).stream().map(Tag::getAsString).filter(id -> ManualDefinition.find(id) != null).toList();
   }

   public static ManualDefinition active(Player player) {
      return ManualDefinition.find(data(player).getString("Active"));
   }

   public static double aptitude(Player player) {
      int count = roots(player).size();
      if (count == 0) {
         return 1.0;
      } else {
         double number = switch (count) {
            case 1 -> 1.0;
            case 2 -> 1.2;
            case 3 -> 0.85;
            case 4 -> 0.7;
            default -> 0.55;
         };
         return number * Cultivation.ROOT_GRADE_SPEEDS.get(Math.max(0, Math.min(2, data(player).getInt("Grade")))).get();
      }
   }

   public static int coverage(Player player) {
      ManualDefinition manual = active(player);
      return manual != null ? manual.coverage() : (Cultivation.technique(player) > 0 ? 9 : 1);
   }

   public static boolean blocked(Player player) {
      CultivationProgress progress = Cultivation.currentProgress(player);
      if (QiTraining.gate(player)) return true;
      if (GoldenCore.active(player) && coverage(player) < 9) return true;
      return progress.full(Cultivation.currentProgressBase(player)) && (progress.level() == 9 || progress.level() >= coverage(player));
   }

   public static boolean select(ServerPlayer player, String id) {
      ManualDefinition manual = ManualDefinition.find(id);
      if (SwordTrials.running(player)) {
         return false;
      } else if (manual == null || !known(player).contains(id) || !Cultivation.initiated(player)) {
         return false;
      } else if (manual.foundation() && !FoundationBreakthrough.founded(player)) {
         return false;
      } else {
         CompoundTag tag = data(player);
         boolean familyChanged = active(player) == null || !manual.family().equals(active(player).family());
         if (familyChanged) {
            ManualPractice.reset(tag);
            tag.putInt("SelectedSpell", 0);
         }

         tag.putString("Active", id);
         if (manual.sword()) {
            String selected = tag.getString("SwordArt");
            boolean usable = SwordCombat.known(player).contains(selected) || selected.equals("recall");

            for (int page = 0; page < 2; page++) {
               usable |= CombatSkills.pageAvailable(player, manual, page) && selected.equals(SwordPages.art(manual, page));
            }

            if (familyChanged || !usable) {
               tag.putString(
                  "SwordArt",
                  CombatSkills.pageAvailable(player, manual, 0)
                     ? SwordPages.art(manual, 0)
                     : (CombatSkills.pageAvailable(player, manual, 1) ? SwordPages.art(manual, 1) : "recall")
               );
            }
         } else if (!CombatSkills.pageAvailable(player, manual, tag.getInt("SelectedSpell") & 1)) {
            tag.putInt("SelectedSpell", 0);
         }

         save(player, tag);
         Cultivation.reconcileManual(player);
         Cultivation.sync(player);
         return true;
      }
   }

   public static boolean learn(ServerPlayer player, String id) {
      ensure(player);
      ManualDefinition manual = ManualDefinition.find(id);
      if (manual == null || !Cultivation.initiated(player)) {
         return false;
      } else if (manual.foundation() && !FoundationBreakthrough.founded(player)) {
         player.displayClientMessage(Component.translatable("foundation_manual.xiuxian.need_foundation"), true);
         return false;
      } else if (!manual.sword() && !roots(player).containsAll(manual.elements())) {
         return false;
      } else {
         CompoundTag tag = data(player);
         ListTag learned = tag.getList("Known", 8);
         if (!known(player).contains(id)) {
            learned.add(StringTag.valueOf(id));
         }

         tag.put("Known", learned);
         save(player, tag);
         return select(player, id);
      }
   }

   public static double maxMana(Player player) {
      return Cultivation.initiated(player)
         ? (double)(80 + Cultivation.progress(player).level() * 20)
            + ForgingEffects.maxManaBonus(player)
            + (
               FoundationBreakthrough.founded(player)
                  ? FoundationBreakthrough.MANA.get()
                     + RealmProgression.extra(player, FoundationBreakthrough.MANA_PER_LAYER.get())
                     + FoundationExpedition.manaBonus(player)
                  : 0.0
            )
         : 0.0;
   }

   public static double mana(Player player) {
      return Math.min(maxMana(player), Math.max(0.0, data(player).getDouble("Mana")));
   }

   public static void restoreMana(ServerPlayer player, double amount) {
      if (Cultivation.initiated(player) && Double.isFinite(amount) && !(amount <= 0.0)) {
         CompoundTag tag = data(player);
         tag.putDouble("Mana", Math.min(maxMana(player), mana(player) + amount));
         save(player, tag);
         Cultivation.sync(player);
      }
   }

   public static boolean spendMana(ServerPlayer player, double amount) {
      if (Double.isFinite(amount) && !(amount <= 0.0) && !(mana(player) < amount)) {
         CompoundTag tag = data(player);
         tag.putDouble("Mana", mana(player) - amount);
         save(player, tag);
         Cultivation.sync(player);
         return true;
      } else {
         return false;
      }
   }

   public static void regenerate(ServerPlayer player) {
      if (Cultivation.initiated(player) && !player.isSpectator() && player.isAlive()) {
         boolean combat = player.tickCount - Math.max(player.getLastHurtByMobTimestamp(), player.getLastHurtMobTimestamp()) < 200;
         ManualDefinition manual = active(player);
         double recovery = (combat ? 0.5 : 2.0) * (manual == null ? 1.0 : manual.cultivationMultiplier()) * RealmProgression.recovery(player);
         CompoundTag tag = data(player);
         tag.putDouble("Mana", Math.min(maxMana(player), mana(player) + recovery));
         save(player, tag);
      }
   }

   public static void clone(Player original, Player replacement) {
      CompoundTag tag = data(original).copy();
      tag.remove("SwordProjection");
      tag.remove("SwordPreparingUntil");
      tag.remove("SwordChargedUntil");
      save(replacement, tag);
   }

   public static void registerNetwork() {
      Cultivation.CHANNEL.messageBuilder(CultivationFoundation.Refresh.class, 6, NetworkDirection.PLAY_TO_SERVER).encoder((m, b) -> {
      }).decoder(b -> new CultivationFoundation.Refresh()).consumerMainThread((m, c) -> {
         ServerPlayer p = c.get().getSender();
         if (p != null) {
            ensure(p);
            Cultivation.sync(p);
         }

         c.get().setPacketHandled(true);
      }).add();
      Cultivation.CHANNEL
         .messageBuilder(CultivationFoundation.State.class, 1, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> {
            b.writeUtf(m.roots);
            b.writeVarInt(m.grade);
            b.writeUtf(m.active);
            b.writeUtf(m.known);
            b.writeDouble(m.mana);
            b.writeDouble(m.maximum);
            b.writeBoolean(m.blocked);
            b.writeUtf(m.swordArts);
         })
         .decoder(
            b -> new CultivationFoundation.State(
                  b.readUtf(), b.readVarInt(), b.readUtf(), b.readUtf(), b.readDouble(), b.readDouble(), b.readBoolean(), b.readUtf()
               )
         )
         .consumerMainThread((m, c) -> {
            ClientState.foundation = m;
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL
         .messageBuilder(CultivationFoundation.Select.class, 2, NetworkDirection.PLAY_TO_SERVER)
         .encoder((m, b) -> b.writeUtf(m.id, 64))
         .decoder(b -> new CultivationFoundation.Select(b.readUtf(64)))
         .consumerMainThread((m, c) -> {
            ServerPlayer player = c.get().getSender();
            if (player != null) {
               select(player, m.id);
            }

            c.get().setPacketHandled(true);
         })
         .add();
   }

   public static void sync(ServerPlayer player) {
      ManualDefinition manual = active(player);
      Cultivation.CHANNEL
         .send(
            PacketDistributor.PLAYER.with(() -> player),
            new CultivationFoundation.State(
               String.join("、", roots(player)),
               data(player).getInt("Grade"),
               manual == null ? "" : manual.id(),
               String.join(",", known(player)),
               mana(player),
               maxMana(player),
               blocked(player),
               String.join(",", SwordCombat.known(player))
            )
         );
   }

   public static record Refresh() {
   }

   public static record Select(String id) {
   }

   public static record State(String roots, int grade, String active, String known, double mana, double maximum, boolean blocked, String swordArts) {
   }
}
