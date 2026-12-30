package dev.xiuxian;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.minecraftforge.event.level.BlockEvent.BreakEvent;
import net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent;
import net.minecraftforge.event.level.ExplosionEvent.Detonate;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.Event.Result;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.PacketDistributor;
import org.slf4j.Logger;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class XuanYueDungeon {
   private static final String ROOM = "XuanYueRoom";
   private static final String RETURN = "XuanYueReturn";
   private static final Map<UUID, XuanYueDungeon.Reception> RECEPTIONS = new HashMap<>();
   private static final Map<UUID, Integer> PENDING = new LinkedHashMap<>();
   private static final Logger LOG = LogUtils.getLogger();

   static String party(Player p) {
      return p.getTeam() == null ? "player:" + p.getUUID() : "team:" + p.getTeam().getName();
   }

   static boolean eligible(ServerPlayer p) {
      return p.isAlive()
         && !p.isSpectator()
         && !p.isPassenger()
         && !p.isVehicle()
         && !SwordTrials.running(p)
         && (p.isCreative() || FoundationBreakthrough.founded(p));
   }

   static XuanYueData.Room room(ServerPlayer p) {
      CompoundTag tag = CultivationFoundation.data(p);
      return !tag.contains("XuanYueRoom") ? null : XuanYueData.get(p.serverLevel()).rooms.get(tag.getInt("XuanYueRoom"));
   }

   private static boolean validReception(ServerPlayer p) {
      XuanYueDungeon.Reception r = RECEPTIONS.get(p.getUUID());
      return r != null
         && p.level().dimension().equals(r.dimension)
         && !DungeonKind.isDungeon(r.dimension)
         && p.distanceToSqr(r.gate.getCenter()) <= 64.0
         && p.level().getBlockState(r.gate).is(r.kind.portal());
   }

   static void interact(ServerPlayer p, BlockPos pos, XuanYueContent.Role role, int branch) {
      interact(p, pos, role, branch, DungeonKind.XUANYUE);
   }

   static void interact(ServerPlayer p, BlockPos pos, XuanYueContent.Role role, int branch, DungeonKind kind) {
      if (!(p.distanceToSqr(pos.getCenter()) > 64.0)) {
         if (role == XuanYueContent.Role.PORTAL) {
            if (!DungeonKind.isDungeon(p.level().dimension())) {
               PENDING.remove(p.getUUID());
               RECEPTIONS.put(p.getUUID(), new XuanYueDungeon.Reception(p.level().dimension(), pos.immutable(), kind));
               view(p);
            }
         } else if (DungeonKind.isDungeon(p.level().dimension())) {
            XuanYueData.Room room = room(p);
            XuanYueData data = XuanYueData.get(p.serverLevel());
            if (room != null
               && room.kind.dimension().equals(p.level().dimension())
               && room.members.contains(p.getUUID())
               && room.contains(pos, data.layout(p.serverLevel()))) {
               switch (role) {
                  case EXIT:
                     leave(p);
                     break;
                  case RUNE:
                     activate(p, room, branch);
                     break;
                  case HUB:
                     p.displayClientMessage(Component.translatable(room.kind.key("progress"), Integer.bitCount(room.seals)), true);
                     break;
                  case VAULT:
                     if ((room.seals & data.layout(p.serverLevel()).vaultRequires) != data.layout(p.serverLevel()).vaultRequires) {
                        p.displayClientMessage(Component.translatable(room.kind.key("vault_locked")), true);
                        return;
                     }

                     room.vault = true;
                     data.setDirty();
                     open(p.serverLevel(), room, data.layout(p.serverLevel()).vaultGate);
               }
            }
         }
      }
   }

   private static void view(ServerPlayer p) {
      XuanYueDungeon.Reception reception = RECEPTIONS.get(p.getUUID());
      DungeonKind kind = reception == null ? DungeonKind.XUANYUE : reception.kind;
      XuanYueData data = XuanYueData.get(p.serverLevel());
      Integer id = PENDING.get(p.getUUID());
      if (id == null) {
         id = data.parties.get(XuanYueData.partyKey(party(p), kind));
      }

      XuanYueData.Room room = id == null ? null : data.rooms.get(id);
      CompoundTag tag = new CompoundTag();
      tag.putString("Dungeon", kind.id);
      tag.putBoolean("Eligible", eligible(p));
      tag.putBoolean("Preparing", PENDING.containsKey(p.getUUID()));
      tag.putString("Party", p.getTeam() == null ? p.getGameProfile().getName() : p.getTeam().getName());
      tag.putInt(
         "Progress",
         room == null
            ? 0
            : (
               room.ready
                  ? Integer.bitCount(room.seals)
                  : (PENDING.containsKey(p.getUUID()) ? room.cursor * 100 / chunkCount(data.layout(p.serverLevel(), kind)) : 0)
            )
      );
      CompoundTag expedition = FoundationExpedition.view(p);

      for (String key : expedition.getAllKeys()) {
         tag.put(key, expedition.get(key));
      }

      Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new XuanYueContent.View(tag));
   }

   static void action(ServerPlayer p, int action) {
      if (action == 1) {
         Integer canceled = PENDING.remove(p.getUUID());
         RECEPTIONS.remove(p.getUUID());
         if (canceled != null && !PENDING.containsValue(canceled)) {
            XuanYueData data = XuanYueData.get(p.serverLevel());
            XuanYueData.Room room = data.rooms.get(canceled);
            if (room != null && room.expedition && room.members.isEmpty()) {
               data.rooms.remove(canceled);
               data.forgetExpedition(room);
               data.setDirty();
            }
         }
      } else if (action == 0) {
         request(p);
      } else if (action == 2) {
         requestExpedition(p);
      }
   }

   static Integer pending(ServerPlayer player) {
      return PENDING.get(player.getUUID());
   }

   static boolean request(ServerPlayer p) {
      if (validReception(p) && eligible(p)) {
         ServerLevel realm = p.getServer().getLevel(RECEPTIONS.get(p.getUUID()).kind.dimension());
         if (realm == null) {
            p.sendSystemMessage(Component.translatable("xuanyue.xiuxian.unavailable"));
            return false;
         } else {
            try {
               XuanYueData data = XuanYueData.get(realm);
               XuanYueData.Room room = data.allocate(party(p), RECEPTIONS.get(p.getUUID()).kind);
               if (room.ready) {
                  return enterReady(p, room);
               } else {
                  PENDING.put(p.getUUID(), room.id);
                  view(p);
                  return true;
               }
            } catch (RuntimeException var4) {
               LOG.error("Cannot open Xuanyue for {}", p.getUUID(), var4);
               p.sendSystemMessage(Component.translatable("xuanyue.xiuxian.unavailable"));
               return false;
            }
         }
      } else {
         return false;
      }
   }

   static boolean requestExpedition(ServerPlayer p) {
      if (validReception(p) && eligible(p)) {
         XuanYueDungeon.Reception reception = RECEPTIONS.get(p.getUUID());
         ServerLevel realm = p.getServer().getLevel(reception.kind.dimension());
         if (realm == null) {
            p.sendSystemMessage(Component.translatable("xuanyue.xiuxian.unavailable"));
            return false;
         } else {
            try {
               XuanYueData data = XuanYueData.get(realm);
               XuanYueData.Room room = data.allocateExpedition(party(p), reception.kind);
               PENDING.put(p.getUUID(), room.id);
               view(p);
               return true;
            } catch (RuntimeException var5) {
               LOG.error("Cannot open expedition for {}", p.getUUID(), var5);
               p.sendSystemMessage(Component.translatable("xuanyue.xiuxian.unavailable"));
               return false;
            }
         }
      } else {
         return false;
      }
   }

   static int chunkCount(XuanYueLayout layout) {
      return (layout.width + 15) / 16 * ((layout.depth + 15) / 16);
   }

   static void buildStep(ServerLevel realm, XuanYueData.Room room) {
      XuanYueData data = XuanYueData.get(realm);
      XuanYueLayout layout = data.layout(realm);
      int cols = (layout.width + 15) / 16;
      int total = chunkCount(layout);
      if (!room.ready) {
         if (room.cursor < total) {
            int x = room.cursor % cols;
            int z = room.cursor / cols;
            ResourceLocation id = new ResourceLocation("xiuxian", room.kind.id + "/chunks/" + x + "_" + z);
            StructureTemplate template = realm.getStructureManager().get(id).orElseThrow(() -> new IllegalStateException("Missing dungeon chunk: " + id));
            BlockPos origin = room.origin().offset(x * 16, 0, z * 16);
            realm.getChunk(origin.getX() >> 4, origin.getZ() >> 4);
            if (!template.placeInWorld(
               realm, origin, origin, new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true), RandomSource.create((long)room.id), 2
            )) {
               throw new IllegalStateException("Cannot place dungeon chunk: " + id);
            }

            room.cursor++;
         }

         if (room.cursor >= total) {
            room.ready = true;
         }

         data.setDirty();
      }
   }

   static boolean enterReady(ServerPlayer p, XuanYueData.Room room) {
      if (room.ready && eligible(p) && validReception(p) && room.party.equals(party(p)) && RECEPTIONS.get(p.getUUID()).kind == room.kind) {
         ServerLevel realm = p.getServer().getLevel(room.kind.dimension());
         if (realm == null) {
            return false;
         } else {
            XuanYueData data = XuanYueData.get(realm);
            XuanYueLayout layout = data.layout(realm);
            BlockPos entry = room.origin()
               .offset(
                  (Vec3i)(room.seals != 0 && layout.checkpoints.size() == 3
                     ? layout.checkpoints.get(31 - Integer.numberOfLeadingZeros(room.seals))
                     : layout.entry)
               );
            realm.getChunkAt(entry);
            CompoundTag tag = CultivationFoundation.data(p);
            CompoundTag back = new CompoundTag();
            back.putString("Dimension", p.level().dimension().location().toString());
            back.putDouble("X", p.getX());
            back.putDouble("Y", p.getY());
            back.putDouble("Z", p.getZ());
            back.putFloat("Yaw", p.getYRot());
            back.putFloat("Pitch", p.getXRot());
            tag.put("XuanYueReturn", back);
            tag.putInt("XuanYueRoom", room.id);
            CultivationFoundation.save(p, tag);
            room.members.add(p.getUUID());
            data.setDirty();

            for (int branch = 0; branch < 3; branch++) {
               if ((room.seals & 1 << branch) != 0) {
                  applyAction(realm, room, branch);
               }
            }

            if (room.seals == 7) {
               open(realm, room, layout.mainGate);
            }

            if (room.vault) {
               open(realm, room, layout.vaultGate);
            }

            refreshBossGate(realm, room);
            p.teleportTo(realm, (double)entry.getX() + 0.5, (double)entry.getY(), (double)entry.getZ() + 0.5, 180.0F, 0.0F);
            p.fallDistance = 0.0F;
            if (p.serverLevel() != realm) {
               tag = CultivationFoundation.data(p);
               tag.remove("XuanYueRoom");
               tag.remove("XuanYueReturn");
               CultivationFoundation.save(p, tag);
               PENDING.remove(p.getUUID());
               p.sendSystemMessage(Component.translatable("xuanyue.xiuxian.unavailable"));
               return false;
            } else {
               PENDING.remove(p.getUUID());
               RECEPTIONS.remove(p.getUUID());
               CompoundTag close = new CompoundTag();
               close.putBoolean("Entered", true);
               Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new XuanYueContent.View(close));
               return true;
            }
         }
      } else {
         return false;
      }
   }

   private static void open(ServerLevel realm, XuanYueData.Room room, List<BlockPos> positions) {
      for (BlockPos p : positions) {
         BlockPos world = room.origin().offset(p);
         if (realm.getBlockState(world).is(XuanYueContent.GATE.get())) {
            realm.setBlock(world, Blocks.AIR.defaultBlockState(), 3);
         }
      }
   }

   static boolean activate(ServerPlayer p, XuanYueData.Room room, int branch) {
      if (branch >= 0 && branch <= 2) {
         XuanYueData data = XuanYueData.get(p.serverLevel());
         XuanYueLayout layout = data.layout(p.serverLevel());
         if ((room.seals & 1 << branch) != 0) {
            BlockPos hub = room.origin().offset(layout.hub);
            p.teleportTo(p.serverLevel(), (double)hub.getX() + 0.5, (double)hub.getY(), (double)hub.getZ() + 0.5, 180.0F, 0.0F);
            return true;
         } else if ((room.seals & layout.requires[branch]) != layout.requires[branch]) {
            p.displayClientMessage(Component.translatable(room.kind.key("prerequisite")), true);
            return false;
         } else if (layout.groups.stream().filter(g -> g.branch() == branch).anyMatch(g -> !room.group(g.id()).cleared(g))) {
            p.displayClientMessage(Component.translatable(room.kind.key("clear_guards")), true);
            return false;
         } else {
            room.seals |= 1 << branch;
            data.setDirty();
            applyAction(p.serverLevel(), room, branch);
            refreshStages(p.serverLevel(), room);
            if (room.seals == 7) {
               open(p.serverLevel(), room, layout.mainGate);
            }

            p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.0F);
            p.sendSystemMessage(Component.translatable(room.kind.key("activated"), Integer.bitCount(room.seals)));
            return true;
         }
      } else {
         return false;
      }
   }

   static int spawnGroup(ServerLevel realm, XuanYueData.Room room, XuanYueLayout.Group group) {
      if (room.ready && realm.getDifficulty() != Difficulty.PEACEFUL) {
         XuanYueData.GroupState state = room.group(group.id());
         int added = 0;

         for (BlockPos center = room.origin().offset(group.pos()); state.spawned < group.count(); added++) {
            XuanYueMob mob = room.kind == DungeonKind.XUANYUE
               ? XuanYueContent.MOBS.get(group.kind()).get().create(realm)
               : DungeonExtensions.MOBS.get(room.kind).get(group.kind()).get().create(realm);
            if (mob == null) {
               break;
            }

            boolean safe = false;
            int[][] offsets = new int[][]{{-2, 0}, {2, 0}, {0, 2}, {0, -2}, {-2, 2}, {2, -2}};

            for (int candidate = 0; candidate < offsets.length; candidate++) {
               int[] offset = offsets[(state.spawned + candidate) % offsets.length];
               BlockPos p = center.offset(offset[0], 0, offset[1]);
               mob.setPos((double)p.getX() + 0.5, (double)p.getY(), (double)p.getZ() + 0.5);
               if (realm.noCollision(mob) && realm.getBlockState(p.below()).isFaceSturdy(realm, p.below(), Direction.UP)) {
                  safe = true;
                  break;
               }
            }

            if (!safe) {
               break;
            }

            mob.initialize(room.id, group.id(), center);
            if (!realm.addFreshEntity(mob)) {
               break;
            }

            state.alive.add(mob.getUUID());
            state.spawned++;
         }

         if (added > 0) {
            XuanYueData.get(realm).setDirty();
         }

         return added;
      } else {
         return 0;
      }
   }

   static void killed(ServerLevel realm, int roomId, String groupId, UUID entity) {
      XuanYueData data = XuanYueData.get(realm);
      XuanYueData.Room room = data.rooms.get(roomId);
      if (room != null) {
         XuanYueData.GroupState group = room.groups.get(groupId);
         if (group != null && group.alive.remove(entity)) {
            data.setDirty();
            refreshStages(realm, room);
            refreshBossGate(realm, room);
         }
      }
   }

   private static void refreshBossGate(ServerLevel realm, XuanYueData.Room room) {
      refreshStages(realm, room);
      if (room.seals == 7) {
         XuanYueData data = XuanYueData.get(realm);
         XuanYueLayout.Group group = data.layout(realm).groups.stream().filter(g -> g.id().equals("inner_elites")).findFirst().orElseThrow();
         if (room.group(group.id()).cleared(group)) {
            open(realm, room, data.layout(realm).bossGate);
         }
      }
   }

   static void leave(ServerPlayer p) {
      DungeonBosses.departing(p);
      CompoundTag tag = CultivationFoundation.data(p);
      CompoundTag back = tag.getCompound("XuanYueReturn");
      ServerLevel target = p.getServer().overworld();
      if (!back.isEmpty()) {
         ResourceLocation key = ResourceLocation.tryParse(back.getString("Dimension"));
         if (key != null) {
            ServerLevel found = p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, key));
            if (found != null && !DungeonKind.isDungeon(found.dimension())) {
               target = found;
            }
         }
      }

      BlockPos desired = back.isEmpty() ? target.getSharedSpawnPos() : BlockPos.containing(back.getDouble("X"), back.getDouble("Y"), back.getDouble("Z"));
      BlockPos safe = null;

      for (int dy = 0; dy <= 8; dy++) {
         BlockPos q = desired.above(dy);
         if (target.getBlockState(q).getCollisionShape(target, q).isEmpty()
            && target.getBlockState(q.above()).getCollisionShape(target, q.above()).isEmpty()
            && target.getBlockState(q.below()).isFaceSturdy(target, q.below(), Direction.UP)) {
            safe = q;
            break;
         }
      }

      if (safe == null) {
         BlockPos spawn = target.getSharedSpawnPos();
         safe = new BlockPos(spawn.getX(), target.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()), spawn.getZ());
      }

      p.teleportTo(target, (double)safe.getX() + 0.5, (double)safe.getY(), (double)safe.getZ() + 0.5, back.getFloat("Yaw"), back.getFloat("Pitch"));
      p.fallDistance = 0.0F;
      p.setDeltaMovement(Vec3.ZERO);
      if (p.serverLevel() == target) {
         FoundationExpedition.detachOnLeave(p);
         tag = CultivationFoundation.data(p);
         tag.remove("XuanYueRoom");
         tag.remove("XuanYueReturn");
         CultivationFoundation.save(p, tag);
      }

      PENDING.remove(p.getUUID());
      RECEPTIONS.remove(p.getUUID());
   }

   @SubscribeEvent
   public static void serverTick(ServerTickEvent e) {
      if (e.phase == Phase.END) {
         MinecraftServer server = e.getServer();
         XuanYueData data = XuanYueData.get(server.overworld());
         LinkedHashSet<Integer> build = new LinkedHashSet<>();

         for (UUID id : List.copyOf(PENDING.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            XuanYueData.Room room = data.rooms.get(PENDING.get(id));
            if (p != null && room != null && validReception(p) && eligible(p) && room.party.equals(party(p))) {
               build.add(Integer.valueOf(room.id));
            } else {
               PENDING.remove(id);
            }
         }

         if (!build.isEmpty()) {
            XuanYueData.Room room = data.rooms.get(build.iterator().next());
            ServerLevel realm = server.getLevel(room.kind.dimension());

            try {
               if (realm == null) {
                  throw new IllegalStateException("Dungeon dimension unavailable");
               }

               buildStep(realm, room);
            } catch (RuntimeException var15) {
               LOG.error("Dungeon construction failed for room {}", room.id, var15);

               for (UUID idx : List.copyOf(PENDING.keySet())) {
                  if (PENDING.get(idx) == room.id) {
                     PENDING.remove(idx);
                     ServerPlayer p = server.getPlayerList().getPlayer(idx);
                     if (p != null) {
                        p.sendSystemMessage(Component.translatable("xuanyue.xiuxian.unavailable"));
                     }
                  }
               }
            }
         }

         for (UUID idxx : List.copyOf(PENDING.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(idxx);
            XuanYueData.Room room = data.rooms.get(PENDING.get(idxx));
            if (p != null) {
               if (room.ready) {
                  enterReady(p, room);
               } else if (server.getTickCount() % 20 == 0) {
                  view(p);
               }
            }
         }

         for (DungeonKind kind : DungeonKind.values()) {
            ServerLevel realm = server.getLevel(kind.dimension());
            if (realm != null) {
               for (ServerPlayer p : List.copyOf(realm.players())) {
                  XuanYueData.Room room = room(p);
                  if (room != null && room.kind == kind && room.members.contains(p.getUUID())) {
                     XuanYueLayout layout = data.layout(realm);
                     DungeonMechanics.tick(realm, p, room, layout);
                     if (server.getTickCount() % 20 == 0) {
                        DungeonBosses.approach(p, room, layout);
                     }

                     if (server.getTickCount() % 20 == 0) {
                        if (!room.contains(p.blockPosition(), layout)) {
                           BlockPos entry = room.origin().offset(layout.entry);
                           p.teleportTo(realm, (double)entry.getX() + 0.5, (double)entry.getY(), (double)entry.getZ() + 0.5, 180.0F, 0.0F);
                           p.fallDistance = 0.0F;
                        } else {
                           for (XuanYueLayout.Group group : layout.groups) {
                              if (p.distanceToSqr(room.origin().offset(group.pos()).getCenter()) <= 144.0) {
                                 spawnGroup(realm, room, group);
                              }
                           }
                        }
                     }
                  } else {
                     leave(p);
                  }
               }
            }
         }
      }
   }

   static void applyAction(ServerLevel realm, XuanYueData.Room room, int branch) {
      DungeonMechanics.apply(realm, room, XuanYueData.get(realm).layout(realm).actions.get(branch));
   }

   static void refreshStages(ServerLevel realm, XuanYueData.Room room) {
      XuanYueLayout layout = XuanYueData.get(realm).layout(realm);

      for (XuanYueLayout.Stage stage : layout.stages) {
         if ((room.seals & stage.seals()) == stage.seals() && stage.groups().stream().allMatch(id -> {
            XuanYueLayout.Group g = layout.groups.stream().filter(group -> group.id().equals(id)).findFirst().orElseThrow();
            return room.group(id).cleared(g);
         })) {
            open(realm, room, stage.blocks());
         }
      }
   }

   @SubscribeEvent
   public static void login(PlayerLoggedInEvent e) {
      if (e.getEntity() instanceof ServerPlayer p && DungeonKind.isDungeon(p.level().dimension())) {
         XuanYueData.Room room = room(p);
         if (room == null || !room.ready || !room.members.contains(p.getUUID())) {
            leave(p);
         }
      }
   }

   @SubscribeEvent
   public static void respawn(PlayerRespawnEvent e) {
      if (e.getEntity() instanceof ServerPlayer p && CultivationFoundation.data(p).contains("XuanYueReturn")) {
         leave(p);
      }
   }

   @SubscribeEvent
   public static void dimensionChanged(PlayerChangedDimensionEvent e) {
      if (DungeonKind.isDungeon(e.getFrom()) && !DungeonKind.isDungeon(e.getTo()) && e.getEntity() instanceof ServerPlayer p) {
         DungeonBosses.departing(p);
         CompoundTag tag = CultivationFoundation.data(p);
         tag.remove("XuanYueRoom");
         tag.remove("XuanYueReturn");
         CultivationFoundation.save(p, tag);
      }
   }

   @SubscribeEvent
   public static void logout(PlayerLoggedOutEvent e) {
      if (e.getEntity() instanceof ServerPlayer p) {
         DungeonBosses.departing(p);
         FoundationExpedition.detach(p);
      }

      PENDING.remove(e.getEntity().getUUID());
      RECEPTIONS.remove(e.getEntity().getUUID());
   }

   @SubscribeEvent
   public static void stopped(ServerStoppedEvent e) {
      PENDING.clear();
      RECEPTIONS.clear();
   }

   @SubscribeEvent
   public static void breakBlock(BreakEvent e) {
      if (e.getLevel() instanceof ServerLevel l
         && DungeonKind.isDungeon(l.dimension())
         && !e.getPlayer().isCreative()
         && !e.getState().is(CultivationResources.ORE.get())
         && !e.getState().is(CultivationResources.DEEP_ORE.get())
         && !e.getState().is(Talismans.ORE.get())) {
         e.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void placeBlock(EntityPlaceEvent e) {
      if (e.getLevel() instanceof ServerLevel l && DungeonKind.isDungeon(l.dimension()) && (!(e.getEntity() instanceof Player p) || !p.isCreative())) {
         e.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void explosion(Detonate e) {
      if (DungeonKind.isDungeon(e.getLevel().dimension())) {
         e.getAffectedBlocks().clear();
      }
   }

   @SubscribeEvent
   public static void grief(EntityMobGriefingEvent e) {
      if (DungeonKind.isDungeon(e.getEntity().level().dimension())) {
         e.setResult(Result.DENY);
      }
   }

   @SubscribeEvent
   public static void hurt(LivingHurtEvent e) {
      if (e.getEntity() instanceof Player && DungeonKind.isDungeon(e.getEntity().level().dimension()) && e.getSource().getEntity() instanceof Player) {
         e.setCanceled(true);
      }
   }

   private XuanYueDungeon() {
   }

   private static record Reception(ResourceKey<Level> dimension, BlockPos gate, DungeonKind kind) {
   }
}
