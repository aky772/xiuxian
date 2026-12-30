package dev.xiuxian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class SectQuests {
   public static final int DAILY_LIMIT = 3;
   public static final List<SectQuests.Definition> ALL = List.of(
      new SectQuests.Definition("hunt_azure_fang", SectQuests.Type.KILL, "xiuxian:azure_fang_wolf", 3, 12, 2, false, 0),
      new SectQuests.Definition("hunt_frost_spider", SectQuests.Type.KILL, "xiuxian:frostback_spider", 3, 16, 2, false, 0),
      new SectQuests.Definition("deliver_qi_herb", SectQuests.Type.DELIVER, "xiuxian:qi_herb", 8, 8, 1, false, 0),
      new SectQuests.Definition("deliver_qi_pill", SectQuests.Type.DELIVER, "xiuxian:qi_gathering_pill", 2, 16, 2, false, 0),
      new SectQuests.Definition("deliver_spirit_copper", SectQuests.Type.DELIVER, "xiuxian:spirit_copper_ingot", 4, 15, 2, false, 0),
      new SectQuests.Definition("hunt_ash_hound", SectQuests.Type.KILL, "xiuxian:ash_hound", 4, 14, 2, false, 0),
      new SectQuests.Definition("hunt_demonic_cultivator", SectQuests.Type.KILL, "xiuxian:demonic_cultivator", 3, 22, 3, false, 0),
      new SectQuests.Definition("hunt_demonic_elder", SectQuests.Type.KILL, "xiuxian:demonic_elder", 1, 40, 5, true, 2),
      new SectQuests.Definition("foundation_marrow", SectQuests.Type.DELIVER, "xiuxian:earth_vein_marrow", 2, 30, 5, true, 1),
      new SectQuests.Definition("foundation_guardian", SectQuests.Type.KILL, "xiuxian:xuanyue_talisman", 3, 36, 6, true, 1)
   );

   static SectQuests.Definition find(String id) {
      for (SectQuests.Definition def : ALL) {
         if (def.id().equals(id)) {
            return def;
         }
      }

      return null;
   }

   static void open(ServerPlayer player, LivingEntity npc, SectData.Sect sect) {
      if (!SectMembership.member(player, sect.context.id())) {
         player.displayClientMessage(Component.translatable("sect.xiuxian.quest.members_only"), true);
      } else {
         ensureDay(player, sect);
         SectData.Account account = sect.account(player.getUUID());
         CompoundTag data = new CompoundTag();
         data.putInt("Npc", npc.getId());
         data.putString("Name", sect.name);
         data.putLong("Day", sect.day());
         data.putInt("Claimed", account.questClaimed.size());
         data.putInt("Limit", 3);
         data.putInt("Relation", account.relation);
         ListTag rows = new ListTag();

         for (String id : new ArrayList<>(account.questOffers)) {
            SectQuests.Definition def = find(id);
            if (def != null && eligible(player, def)) {
               CompoundTag row = new CompoundTag();
               row.putString("Id", id);
               row.putString("Title", Serializer.toJson(Component.translatable("sect.xiuxian.quest." + id + ".title")));
               row.putString("Desc", Serializer.toJson(Component.translatable("sect.xiuxian.quest." + id + ".desc")));
               row.putString("Type", def.type().name().toLowerCase(Locale.ROOT));
               row.putString("Target", targetName(def));
               row.putInt("Required", def.required());
               row.putInt("Contribution", def.contribution());
               row.putInt("Relation", def.relation());
               boolean claimed = account.questClaimed.contains(id);
               boolean accepted = account.questProgress.containsKey(id);
               int progress = accepted ? account.questProgress.get(id) : 0;
               int have = def.type() == SectQuests.Type.DELIVER ? player.getInventory().countItem(item(def)) : progress;
               String state = claimed ? "claimed" : (accepted ? (have >= def.required() ? "ready" : "accepted") : "available");
               row.putString("State", state);
               row.putInt("Progress", Math.min(def.required(), progress));
               row.putInt("Have", have);
               row.putBoolean("Foundation", def.foundationOnly());
               rows.add(row);
            }
         }

         data.put("Rows", rows);
         Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SectNetwork.QuestView(data));
      }
   }

   static void act(ServerPlayer player, LivingEntity npc, SectData.Sect sect, String action) {
      if (action.equals("back")) {
         SectNetwork.open(player, npc, false);
      } else if (!SectMembership.member(player, sect.context.id())) {
         player.displayClientMessage(Component.translatable("sect.xiuxian.quest.members_only"), true);
      } else {
         ensureDay(player, sect);
         String[] parts = action.split(":", 2);
         if (parts.length == 2) {
            String verb = parts[0];
            String id = parts[1];
            SectQuests.Definition def = find(id);
            SectData.Account account = sect.account(player.getUUID());
            if (def != null && account.questOffers.contains(id) && eligible(player, def)) {
               if (verb.equals("accept")) {
                  if (account.questClaimed.contains(id)) {
                     player.displayClientMessage(Component.translatable("sect.xiuxian.quest.claimed_msg"), true);
                  } else if (!account.questProgress.containsKey(id)) {
                     account.questProgress.put(id, 0);
                     SectData.get(player.getServer()).setDirty();
                     player.displayClientMessage(Component.translatable("sect.xiuxian.quest.accepted", title(def)), true);
                  }
               } else if (verb.equals("claim")) {
                  claim(player, npc, sect, def, account);
                  return;
               }

               open(player, npc, sect);
            } else {
               player.displayClientMessage(Component.translatable("sect.xiuxian.quest.unavailable"), true);
               open(player, npc, sect);
            }
         }
      }
   }

   private static void claim(ServerPlayer player, LivingEntity npc, SectData.Sect sect, SectQuests.Definition def, SectData.Account account) {
      if (!account.questProgress.containsKey(def.id()) || account.questClaimed.contains(def.id())) {
         player.displayClientMessage(Component.translatable("sect.xiuxian.quest.not_completed"), true);
         open(player, npc, sect);
      } else if (account.questClaimed.size() >= 3) {
         player.displayClientMessage(Component.translatable("sect.xiuxian.quest.daily_limit", 3), true);
         open(player, npc, sect);
      } else {
         if (def.type() == SectQuests.Type.DELIVER) {
            if (player.getInventory().countItem(item(def)) < def.required() || !SectMembership.take(player, item(def), def.required())) {
               player.displayClientMessage(Component.translatable("sect.xiuxian.quest.items_missing", def.required(), targetName(def)), true);
               open(player, npc, sect);
               return;
            }
         } else if (account.questProgress.getOrDefault(def.id(), 0) < def.required()) {
            player.displayClientMessage(Component.translatable("sect.xiuxian.quest.not_completed"), true);
            open(player, npc, sect);
            return;
         }

         account.questClaimed.add(def.id());
         account.relation = Math.max(-100, Math.min(100, account.relation + def.relation()));
         account.contribution = account.contribution + def.contribution();
         SectData.get(player.getServer()).setDirty();
         SectNetwork.sync(player);
         QiTraining.quest(player);
         if(player.getRandom().nextFloat()<.15f) player.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(FoundationItems.MANUALS.get("piercing_sword").get()));
         player.displayClientMessage(Component.translatable("sect.xiuxian.quest.reward_msg", title(def), def.contribution()), true);
         open(player, npc, sect);
      }
   }

   static void ensureDay(ServerPlayer player, SectData.Sect sect) {
      SectData.Account account = sect.account(player.getUUID());
      long day = sect.day();
      boolean dirty = false;
      if (account.questDay != day) {
         account.questDay = day;
         account.questOffers.clear();
         account.questProgress.clear();
         account.questClaimed.clear();
         account.questOffers.addAll(generateOffers(player, sect, day));
         dirty = true;
      } else if (account.questOffers.isEmpty()) {
         account.questOffers.addAll(generateOffers(player, sect, day));
         dirty = true;
      }

      if (dirty) {
         SectData.get(player.getServer()).setDirty();
      }
   }

   static List<String> generateOffers(ServerPlayer player, SectData.Sect sect, long day) {
      List<SectQuests.Definition> pool = ALL.stream().filter(defx -> eligible(player, defx)).collect(Collectors.toCollection(ArrayList::new));
      long seed = sect.context.id().getMostSignificantBits()
         ^ Long.rotateLeft(sect.context.id().getLeastSignificantBits(), 17)
         ^ Long.rotateLeft(player.getUUID().getMostSignificantBits(), 31)
         ^ Long.rotateLeft(player.getUUID().getLeastSignificantBits(), 47)
         ^ day * -7046029254386353131L;
      Collections.shuffle(pool, new Random(seed));
      List<String> ids = new ArrayList<>();

      for (SectQuests.Definition def : pool) {
         if (ids.size() >= 3) {
            break;
         }

         ids.add(def.id());
      }

      return ids;
   }

   private static boolean eligible(ServerPlayer player, SectQuests.Definition def) {
      return !def.foundationOnly() || player.isCreative() || FoundationBreakthrough.founded(player) && RealmProgression.layer(player) >= def.minLayer();
   }

   private static Component title(SectQuests.Definition def) {
      return Component.translatable("sect.xiuxian.quest." + def.id() + ".title");
   }

   private static String targetName(SectQuests.Definition def) {
      if (def.type() == SectQuests.Type.DELIVER) {
         return Serializer.toJson(new ItemStack(item(def)).getHoverName());
      } else {
         EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse(def.target()));
         return Serializer.toJson((Component)(type == null ? Component.literal(def.target()) : type.getDescription()));
      }
   }

   private static Item item(SectQuests.Definition def) {
      return BuiltInRegistries.ITEM.get(new ResourceLocation(def.target()));
   }

   @SubscribeEvent
   public static void killed(LivingDeathEvent event) {
      if (!event.getEntity().level().isClientSide()) {
         UUID killer = SectRelations.responsibleId(event.getSource());
         if (killer != null) {
            ServerPlayer player = event.getEntity().getServer().getPlayerList().getPlayer(killer);
            if (player != null) {
               UUID current = SectMembership.current(player);
               SectData.Sect sect = SectData.get(player.getServer()).find(current);
               if (sect != null && SectMembership.member(player, current)) {
                  ensureDay(player, sect);
                  EntityType<?> type = event.getEntity().getType();
                  String typeId = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(type));
                  SectData.Account account = sect.account(player.getUUID());
                  boolean changed = false;

                  for (SectQuests.Definition def : ALL) {
                     if (def.type() == SectQuests.Type.KILL
                        && def.target().equals(typeId)
                        && account.questProgress.containsKey(def.id())
                        && !account.questClaimed.contains(def.id())) {
                        int before = account.questProgress.getOrDefault(def.id(), 0);
                        if (before < def.required()) {
                           int after = before + 1;
                           account.questProgress.put(def.id(), after);
                           changed = true;
                           if (after >= def.required()) {
                              player.displayClientMessage(Component.translatable("sect.xiuxian.quest.ready", title(def)), true);
                           }
                        }
                     }
                  }

                  if (changed) {
                     SectData.get(player.getServer()).setDirty();
                  }
               }
            }
         }
      }
   }

   private SectQuests() {
   }

   public static record Definition(
      String id, SectQuests.Type type, String target, int required, int contribution, int relation, boolean foundationOnly, int minLayer
   ) {
   }

   public static enum Type {
      KILL,
      DELIVER;
   }
}
