package dev.xiuxian;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

public final class SectData extends SavedData {
   final Map<UUID, SectData.Sect> sects = new LinkedHashMap<>();
   private final Map<String, Map<Long, Set<UUID>>> anchorIndex = new HashMap<>();
   private final Map<String, Map<BlockPos, SectData.Property>> propertyIndex = new HashMap<>();

   public void anchor(SectData.Sect sect, BlockPos pos) {
      sect.anchor = pos.immutable();
      this.anchorIndex
         .computeIfAbsent(sect.context.dimension(), k -> new HashMap<>())
         .computeIfAbsent(ChunkPos.asLong(pos), k -> new HashSet<>())
         .add(sect.context.id());
      this.setDirty();
   }

   Set<UUID> anchors(ServerLevel level, ChunkPos chunk) {
      Map<Long, Set<UUID>> map = this.anchorIndex.get(level.dimension().location().toString());
      return map == null ? Set.of() : map.getOrDefault(chunk.toLong(), Set.of());
   }

   public static SectData get(MinecraftServer server) {
      return server.overworld().getDataStorage().computeIfAbsent(SectData::load, SectData::new, "xiuxian_sects");
   }

   public static SectData get(ServerLevel level) {
      return get(level.getServer());
   }

   public SectData.Sect find(UUID id) {
      return id == null ? null : this.sects.get(id);
   }

   static List<ManualDefinition> fullManuals() {
      return ManualDefinition.ALL.stream().filter(m -> TrainingBar.BOOKS.contains(m.id()) || m.id().equals("lone_sword")).toList();
   }

   public SectData.Sect touch(SectContext context) {
      return touch(context, null, null);
   }

   SectData.Sect touch(SectContext context, String title, String technique) {
      SectData.Sect existing = this.sects.get(context.id());
      if (existing != null) {
         return existing;
      } else {
         Random random = new Random(context.seed());
         String[] first = new String[]{"青云", "玄天", "太虚", "紫霄", "丹阳", "万剑", "北冥", "沧澜", "玉清", "天衡", "长风", "归元", "明霄", "碧落", "霜华", "赤霞", "云岚", "灵溪"};
         String[] last = new String[]{"宗", "门", "阁", "派", "谷", "宫"};
         String name = first[random.nextInt(first.length)] + last[random.nextInt(last.length)];
         List<ManualDefinition> manuals = fullManuals();
         String manual = manuals.get(random.nextInt(manuals.size())).id();
         SectData.Sect sect = new SectData.Sect(context, title==null?name:title, technique==null?manual:technique);
         this.sects.put(context.id(), sect);
         this.setDirty();
         return sect;
      }
   }

   public void register(SectData.Sect sect, BlockPos pos, SectData.PropertyKind kind) {
      if (!sect.destroyed.contains(pos)) {
         sect.properties.put(pos.immutable(), kind);
         this.propertyIndex
            .computeIfAbsent(sect.context.dimension(), k -> new HashMap<>())
            .put(pos.immutable(), new SectData.Property(sect.context.id(), kind));
         this.setDirty();
      }
   }

   public SectData.Property property(ServerLevel level, BlockPos pos) {
      Map<BlockPos, SectData.Property> map = this.propertyIndex.get(level.dimension().location().toString());
      return map == null ? null : map.get(pos);
   }

   public void destroyed(ServerLevel level, BlockPos pos) {
      SectData.Property prop = this.property(level, pos);
      if (prop != null) {
         SectData.Sect sect = this.find(prop.sect());
         sect.properties.remove(pos);
         if (prop.kind() != SectData.PropertyKind.FARM) {
            sect.destroyed.add(pos.immutable());
         }

         this.propertyIndex.get(sect.context.dimension()).remove(pos);
         this.setDirty();
      }
   }

   @Override
   public CompoundTag save(CompoundTag root) {
      ListTag list = new ListTag();

      for (SectData.Sect s : this.sects.values()) {
         CompoundTag t = new CompoundTag();
         t.put("Context", s.context.save());
         t.putString("Name", s.name);
         t.putString("Manual", s.manual);
         if (s.anchor != null) {
            t.putLong("Anchor", s.anchor.asLong());
         }

         t.putBoolean("Initialized", s.initialized);
         t.putBoolean("TrialGateAssigned", s.trialGateAssigned);
         t.putLong("LoadedTicks", s.loadedTicks);
         ListTag properties = new ListTag();
         s.properties.forEach((pos, kind) -> {
            CompoundTag p = new CompoundTag();
            p.putLong("Pos", pos.asLong());
            p.putString("Kind", kind.name());
            properties.add(p);
         });
         t.put("Properties", properties);
         t.putLongArray("Destroyed", s.destroyed.stream().mapToLong(BlockPos::asLong).toArray());
         ListTag accounts = new ListTag();
         s.accounts.forEach((id, a) -> {
            CompoundTag p = a.save();
            p.putUUID("Player", id);
            accounts.add(p);
         });
         t.put("Accounts", accounts);
         ListTag npcs = new ListTag();
         s.npcs.forEach((role, id) -> {
            CompoundTag p = new CompoundTag();
            p.putInt("Role", role);
            p.putUUID("Entity", id);
            npcs.add(p);
         });
         t.put("Npcs", npcs);
         CompoundTag replacements = new CompoundTag();
         s.replacements.forEach((role, tick) -> replacements.putLong(role.toString(), tick));
         t.put("Replacements", replacements);
         list.add(t);
      }

      root.put("Sects", list);
      return root;
   }

   static SectData load(CompoundTag root) {
      SectData data = new SectData();

      for (Tag raw : root.getList("Sects", 10)) {
         CompoundTag t = (CompoundTag)raw;
         SectContext context = SectContext.load(t.getCompound("Context"));
         if (context != null) {
            SectData.Sect s = new SectData.Sect(context, t.getString("Name"), t.getString("Manual"));
            s.anchor = t.contains("Anchor") ? BlockPos.of(t.getLong("Anchor")) : null;
            s.initialized = t.getBoolean("Initialized");
            s.trialGateAssigned = t.getBoolean("TrialGateAssigned");
            s.loadedTicks = t.getLong("LoadedTicks");
            data.sects.put(context.id(), s);
            if (s.anchor != null) {
               data.anchor(s, s.anchor);
            }

            for (Tag rawP : t.getList("Properties", 10)) {
               CompoundTag p = (CompoundTag)rawP;
               data.register(s, BlockPos.of(p.getLong("Pos")), SectData.PropertyKind.valueOf(p.getString("Kind")));
            }

            for (long pos : t.getLongArray("Destroyed")) {
               s.destroyed.add(BlockPos.of(pos));
            }

            for (Tag rawA : t.getList("Accounts", 10)) {
               CompoundTag a = (CompoundTag)rawA;
               if (a.hasUUID("Player")) {
                  s.accounts.put(a.getUUID("Player"), SectData.Account.load(a));
               }
            }

            for (Tag rawN : t.getList("Npcs", 10)) {
               CompoundTag n = (CompoundTag)rawN;
               if (n.hasUUID("Entity")) {
                  s.npcs.put(n.getInt("Role"), n.getUUID("Entity"));
               }
            }

            CompoundTag replacements = t.getCompound("Replacements");

            for (String key : replacements.getAllKeys()) {
               s.replacements.put(Integer.parseInt(key), replacements.getLong(key));
            }
         }
      }

      return data;
   }

   public static final class Account {
      boolean welcomed;
      boolean enemy;
      int contribution;
      int claimedLevel = 1;
      int relation;
      int tradeReputation;
      long tradeDay = -1L;
      long questDay = -1L;
      final List<String> questOffers = new ArrayList<>();
      final Map<String, Integer> questProgress = new HashMap<>();
      final Set<String> questClaimed = new HashSet<>();
      long lastIncident = Long.MIN_VALUE;
      long temporaryUntil;
      String lastSource = "";
      final List<Long> attacks = new ArrayList<>();
      final Map<String, Integer> trades = new HashMap<>();

      void refreshDay(long day) {
         if (this.tradeDay != day) {
            this.tradeDay = day;
            this.trades.clear();
            this.tradeReputation = 0;
         }
      }

      CompoundTag save() {
         CompoundTag t = new CompoundTag();
         t.putBoolean("Welcomed", this.welcomed);
         t.putBoolean("Enemy", this.enemy);
         t.putInt("Contribution", this.contribution);
         t.putInt("Claimed", this.claimedLevel);
         t.putInt("Relation", this.relation);
         t.putInt("TradeRep", this.tradeReputation);
         t.putLong("Day", this.tradeDay);
         t.putLong("Temporary", this.temporaryUntil);
         t.putLong("LastIncident", this.lastIncident);
         t.putString("LastSource", this.lastSource);
         t.putLong("QuestDay", this.questDay);
         ListTag offers = new ListTag();
         this.questOffers.forEach(id -> offers.add(StringTag.valueOf(id)));
         t.put("QuestOffers", offers);
         CompoundTag progress = new CompoundTag();
         this.questProgress.forEach(progress::putInt);
         t.put("QuestProgress", progress);
         ListTag claimed = new ListTag();
         this.questClaimed.forEach(id -> claimed.add(StringTag.valueOf(id)));
         t.put("QuestClaimed", claimed);
         t.putLongArray("Attacks", this.attacks.stream().mapToLong(Long::longValue).toArray());
         CompoundTag q = new CompoundTag();
         this.trades.forEach(q::putInt);
         t.put("Trades", q);
         return t;
      }

      static SectData.Account load(CompoundTag t) {
         SectData.Account a = new SectData.Account();
         a.welcomed = t.getBoolean("Welcomed");
         a.enemy = t.getBoolean("Enemy");
         a.contribution = Math.max(0, t.getInt("Contribution"));
         a.claimedLevel = Math.max(1, t.getInt("Claimed"));
         a.relation = Math.max(-100, Math.min(100, t.getInt("Relation")));
         a.tradeReputation = t.getInt("TradeRep");
         a.tradeDay = t.getLong("Day");
         a.temporaryUntil = t.getLong("Temporary");
         a.lastIncident = t.contains("LastIncident") ? t.getLong("LastIncident") : Long.MIN_VALUE;
         a.lastSource = t.getString("LastSource");
         a.questDay = t.contains("QuestDay") ? t.getLong("QuestDay") : -1L;

         for (Tag id : t.getList("QuestOffers", 8)) {
            if(!id.getAsString().startsWith("hunt_demonic_"))a.questOffers.add(id.getAsString());
         }

         CompoundTag progress = t.getCompound("QuestProgress");

         for (String key : progress.getAllKeys()) {
            if(!key.startsWith("hunt_demonic_"))a.questProgress.put(key, Math.max(0, progress.getInt(key)));
         }

         for (Tag id : t.getList("QuestClaimed", 8)) {
            if(!id.getAsString().startsWith("hunt_demonic_"))a.questClaimed.add(id.getAsString());
         }

         for (long tick : t.getLongArray("Attacks")) {
            a.attacks.add(tick);
         }

         CompoundTag q = t.getCompound("Trades");

         for (String k : q.getAllKeys()) {
            a.trades.put(k, q.getInt(k));
         }

         return a;
      }
   }

   public static record Property(UUID sect, SectData.PropertyKind kind) {
   }

   public static enum PropertyKind {
      PLATE,
      FLAG,
      CORE,
      WORKSTATION,
      FARM,
      GATE;
   }

   public static final class Sect {
      public final SectContext context;
      public final String name;
      public final String manual;
      public BlockPos anchor;
      public boolean initialized;
      public boolean trialGateAssigned;
      public long loadedTicks;
      long lastTick = Long.MIN_VALUE;
      public final Map<BlockPos, SectData.PropertyKind> properties = new HashMap<>();
      public final Set<BlockPos> destroyed = new HashSet<>();
      final Map<UUID, SectData.Account> accounts = new HashMap<>();
      final Map<Integer, UUID> npcs = new HashMap<>();
      final Map<Integer, Long> replacements = new HashMap<>();

      Sect(SectContext context, String name, String manual) {
         this.context = context;
         this.name = name;
         this.manual = ManualDefinition.find(manual)==null?(manual.startsWith("radiant_sword")?"radiant_sword":"metal_origin"):manual;
      }

      public SectData.Account account(UUID player) {
         return this.accounts.computeIfAbsent(player, k -> new SectData.Account());
      }

      public long day() {
         return this.loadedTicks / 24000L;
      }
   }
}
