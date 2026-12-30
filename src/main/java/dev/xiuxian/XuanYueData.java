package dev.xiuxian;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class XuanYueData extends SavedData {
   static final int BASE_Y = 64;
   static final int SPACING = 512;
   int next;
   final Map<Integer, XuanYueData.Room> rooms = new LinkedHashMap<>();
   final Map<String, Integer> parties = new HashMap<>();
   final Map<String, Integer> expeditionIndex = new HashMap<>();
   private final Map<DungeonKind, XuanYueLayout> layouts = new EnumMap<>(DungeonKind.class);

   static XuanYueData get(ServerLevel l) {
      return l.getServer().overworld().getDataStorage().computeIfAbsent(XuanYueData::load, XuanYueData::new, "xiuxian_xuanyue_instances");
   }

   XuanYueLayout layout(ServerLevel l) {
      DungeonKind kind = DungeonKind.dimension(l.dimension());
      return this.layout(l, kind == null ? DungeonKind.XUANYUE : kind);
   }

   XuanYueLayout layout(ServerLevel l, DungeonKind kind) {
      return this.layouts.computeIfAbsent(kind, k -> XuanYueLayout.load(l.getServer().getResourceManager(), k));
   }

   static String partyKey(String party, DungeonKind kind) {
      return kind == DungeonKind.XUANYUE ? party : kind.id + "|" + party;
   }

   XuanYueData.Room allocate(String party) {
      return this.allocate(party, DungeonKind.XUANYUE);
   }

   XuanYueData.Room allocate(String party, DungeonKind kind) {
      String key = partyKey(party, kind);
      Integer existing = this.parties.get(key);
      if (existing != null) {
         return this.rooms.get(existing);
      } else if (this.next >= 1048576) {
         throw new IllegalStateException("Xuanyue instance space is full");
      } else {
         XuanYueData.Room room = new XuanYueData.Room(this.next++, party, kind);
         this.rooms.put(room.id, room);
         this.parties.put(key, room.id);
         this.setDirty();
         return room;
      }
   }

   XuanYueData.Room allocateExpedition(String party, DungeonKind kind) {
      String key = "expedition|" + partyKey(party, kind);
      Integer existing = this.expeditionIndex.get(key);
      XuanYueData.Room current = existing == null ? null : this.rooms.get(existing);
      if (current != null && current.expedition && !current.expeditionRewarded) {
         return current;
      } else {
         this.expeditionIndex.remove(key);
         if (this.next >= 1048576) {
            throw new IllegalStateException("Xuanyue instance space is full");
         } else {
            XuanYueData.Room room = new XuanYueData.Room(this.next++, party, kind);
            room.expedition = true;
            this.rooms.put(room.id, room);
            this.expeditionIndex.put(key, room.id);
            this.setDirty();
            return room;
         }
      }
   }

   void forgetExpedition(XuanYueData.Room room) {
      this.expeditionIndex.entrySet().removeIf(entry -> entry.getValue().equals(room.id));
   }

   @Override
   public CompoundTag save(CompoundTag t) {
      t.putInt("Next", this.next);
      ListTag list = new ListTag();

      for (XuanYueData.Room room : this.rooms.values()) {
         CompoundTag row = new CompoundTag();
         row.putInt("Id", room.id);
         row.putString("Party", room.party);
         row.putString("Kind", room.kind.id);
         row.putInt("Cursor", room.cursor);
         row.putInt("Seals", room.seals);
         row.putBoolean("Ready", room.ready);
         row.putBoolean("Vault", room.vault);
         row.putBoolean("BossDefeated", room.bossDefeated);
         row.putBoolean("ResetBoss", room.resetBoss);
         row.putBoolean("Expedition", room.expedition);
         row.putBoolean("ExpeditionRewarded", room.expeditionRewarded);
         if (room.boss != null) {
            row.putUUID("Boss", room.boss);
         }

         ListTag members = new ListTag();
         room.members.forEach(id -> members.add(NbtUtils.createUUID(id)));
         row.put("Members", members);
         ListTag groups = new ListTag();
         room.groups.forEach((id, g) -> {
            CompoundTag node = new CompoundTag();
            node.putString("Id", id);
            node.putInt("Spawned", g.spawned);
            ListTag alive = new ListTag();
            g.alive.forEach(uuid -> alive.add(NbtUtils.createUUID(uuid)));
            node.put("Alive", alive);
            groups.add(node);
         });
         row.put("Groups", groups);
         list.add(row);
      }

      t.put("Rooms", list);
      return t;
   }

   static XuanYueData load(CompoundTag t) {
      XuanYueData data = new XuanYueData();
      data.next = Math.max(0, t.getInt("Next"));

      for (Tag value : t.getList("Rooms", 10)) {
         CompoundTag row = (CompoundTag)value;
         int id = row.getInt("Id");
         if (id < 0 || id >= 1048576) {
            throw new IllegalArgumentException("Invalid Xuanyue room id");
         }

         XuanYueData.Room room = new XuanYueData.Room(id, row.getString("Party"), DungeonKind.byId(row.getString("Kind")));
         room.cursor = Math.max(0, row.getInt("Cursor"));
         room.seals = row.getInt("Seals") & 7;
         room.ready = row.getBoolean("Ready");
         room.vault = row.getBoolean("Vault");
         room.bossDefeated = row.getBoolean("BossDefeated");
         room.resetBoss = row.getBoolean("ResetBoss");
         room.expedition = row.getBoolean("Expedition");
         room.expeditionRewarded = row.getBoolean("ExpeditionRewarded");
         room.boss = row.hasUUID("Boss") ? row.getUUID("Boss") : null;

         for (Tag uuid : row.getList("Members", 11)) {
            room.members.add(NbtUtils.loadUUID(uuid));
         }

         for (Tag group : row.getList("Groups", 10)) {
            CompoundTag node = (CompoundTag)group;
            XuanYueData.GroupState state = room.group(node.getString("Id"));
            state.spawned = Math.max(0, node.getInt("Spawned"));

            for (Tag uuid : node.getList("Alive", 11)) {
               state.alive.add(NbtUtils.loadUUID(uuid));
            }
         }

         data.rooms.put(id, room);
         data.parties.put(partyKey(room.party, room.kind), id);
         data.next = Math.max(data.next, id + 1);
      }

      return data;
   }

   static final class GroupState {
      int spawned;
      final Set<UUID> alive = new HashSet<>();

      boolean cleared(XuanYueLayout.Group g) {
         return this.spawned == g.count() && this.alive.isEmpty();
      }
   }

   static final class Room {
      final int id;
      final String party;
      final DungeonKind kind;
      int cursor;
      int seals;
      boolean ready;
      boolean vault;
      boolean bossDefeated;
      boolean resetBoss;
      boolean expedition;
      boolean expeditionRewarded;
      UUID boss;
      final Set<UUID> members = new HashSet<>();
      final Map<String, XuanYueData.GroupState> groups = new HashMap<>();

      Room(int id, String party) {
         this(id, party, DungeonKind.XUANYUE);
      }

      Room(int id, String party, DungeonKind kind) {
         this.id = id;
         this.party = party;
         this.kind = kind;
      }

      BlockPos origin() {
         return new BlockPos(this.id % 1024 * 512, 64, this.id / 1024 * 512);
      }

      XuanYueData.GroupState group(String id) {
         return this.groups.computeIfAbsent(id, k -> new XuanYueData.GroupState());
      }

      boolean contains(BlockPos p, XuanYueLayout layout) {
         BlockPos o = this.origin();
         return p.getX() >= o.getX()
            && p.getX() < o.getX() + layout.width
            && p.getZ() >= o.getZ()
            && p.getZ() < o.getZ() + layout.depth
            && p.getY() >= o.getY() - 4
            && p.getY() < o.getY() + layout.height + 4;
      }
   }
}
