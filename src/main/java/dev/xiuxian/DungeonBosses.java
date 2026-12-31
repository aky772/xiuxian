package dev.xiuxian;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;

public final class DungeonBosses {
   public static final Map<DungeonKind, RegistryObject<EntityType<DungeonBoss>>> TYPES = new EnumMap<>(DungeonKind.class);
   public static final RegistryObject<EntityType<DungeonBossProjectile>> PROJECTILE = Beasts.ENTITIES
      .register(
         "dungeon_boss_projectile",
         () -> Builder.of(DungeonBossProjectile::new, MobCategory.MISC)
               .sized(0.35F, 0.35F)
               .clientTrackingRange(10)
               .updateInterval(1)
               .build("xiuxian:dungeon_boss_projectile")
      );

   static void register(IEventBus bus) {
      bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> {
         for (RegistryObject<EntityType<DungeonBoss>> type : TYPES.values()) {
            e.put(type.get(), DungeonBoss.attributes().build());
         }
      });
   }

   static BoundingBox arena(XuanYueData.Room room, XuanYueLayout layout) {
      BoundingBox b = layout.bossArena;
      BlockPos o = room.origin();
      return new BoundingBox(
         o.getX() + b.minX() - 1, o.getY() + b.minY() - 2, o.getZ() + b.minZ() - 1, o.getX() + b.maxX() + 1, o.getY() + b.maxY() + 2, o.getZ() + b.maxZ() + 1
      );
   }

   static boolean unlocked(XuanYueData.Room room, XuanYueLayout layout) {
      return room.ready
         && room.seals == 7
         && layout.bossEnabled
         && layout.groups.stream().filter(g -> g.id().equals("inner_elites")).allMatch(g -> room.group(g.id()).cleared(g));
   }

   static DungeonBoss spawn(ServerLevel level, XuanYueData.Room room) {
      XuanYueData data = XuanYueData.get(level);
      XuanYueLayout layout = data.layout(level);
      if (room.kind.dimension().equals(level.dimension())
         && room.boss == null
         && !room.bossDefeated
         && unlocked(room, layout)
         && level.getDifficulty() != Difficulty.PEACEFUL) {
         BlockPos home = room.origin().offset(layout.bossSpawn);
         level.getChunkAt(home);
         DungeonBoss boss = TYPES.get(room.kind).get().create(level);
         if (boss == null) {
            return null;
         } else {
            boss.initialize(room, layout);
            boss.setPos((double)home.getX() + 0.5, (double)home.getY(), (double)home.getZ() + 0.5);
            if (level.noCollision(boss) && level.addFreshEntity(boss)) {
               room.boss = boss.getUUID();
               room.resetBoss = false;
               data.setDirty();
               return boss;
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   static void approach(ServerPlayer p, XuanYueData.Room room, XuanYueLayout layout) {
      if (!p.isCreative() && !p.isSpectator() && p.isAlive() && arena(room, layout).isInside(p.blockPosition())) {
         spawn(p.serverLevel(), room);
      }
   }

   static void defeated(DungeonBoss boss) {
      if (boss.level() instanceof ServerLevel l && boss.roomId() >= 0) {
         XuanYueData data = XuanYueData.get(l);
         XuanYueData.Room room = data.rooms.get(boss.roomId());
         if (room != null && room.kind == boss.dungeon && boss.getUUID().equals(room.boss) && !room.bossDefeated) {
            room.bossDefeated = true;
            room.resetBoss = false;
            data.setDirty();
            FoundationExpedition.complete(l, room);

            for (UUID id : room.members) {
               ServerPlayer p = l.getServer().getPlayerList().getPlayer(id);
               if (p != null) {
                  if(!room.expedition && p.serverLevel()==l && p.isAlive() && !p.isSpectator())
                     RealmRewards.clear(p,room.kind.id,1200);
                  p.sendSystemMessage(Component.translatable("dungeon_boss.xiuxian.defeated", boss.getName()));
               }
            }
         }
      }
   }

   static void departing(ServerPlayer player) {
      XuanYueData.Room room = XuanYueDungeon.room(player);
      if (room != null && room.boss != null && !room.bossDefeated) {
         ServerLevel realm = player.getServer().getLevel(room.kind.dimension());
         if (realm != null) {
            XuanYueLayout layout = XuanYueData.get(realm).layout(realm);
            BoundingBox arena = arena(room, layout);
            boolean other = realm.players()
               .stream()
               .anyMatch(
                  p -> p != player
                        && room.members.contains(p.getUUID())
                        && p.isAlive()
                        && !p.isCreative()
                        && !p.isSpectator()
                        && arena.isInside(p.blockPosition())
               );
            if (!other) {
               room.resetBoss = true;
               XuanYueData.get(realm).setDirty();
               if (realm.getEntity(room.boss) instanceof DungeonBoss boss) {
                  boss.resetEncounter();
               }
            }
         }
      }
   }

   private DungeonBosses() {
   }

   static {
      for (DungeonKind kind : DungeonKind.values()) {
         String id = kind.id + "_boss";
         TYPES.put(
            kind,
            Beasts.ENTITIES
               .register(
                  id,
                  () -> {
                     Builder<DungeonBoss> builder = Builder.<DungeonBoss>of((type, l) -> new DungeonBoss(type, l, kind), MobCategory.MONSTER)
                        .sized(0.95F, 2.1F)
                        .clientTrackingRange(10);
                     if (kind == DungeonKind.CHI_XIAO) {
                        builder.fireImmune();
                     }

                     return builder.build("xiuxian:" + id);
                  }
               )
         );
         Xiuxian.ITEMS
            .register(
               id + "_spawn_egg",
               () -> new ForgeSpawnEggItem(TYPES.get(kind), new int[]{2506034, 5610917, 10302514, 11058121}[kind.ordinal()], 14929548, new Properties())
            );
      }
   }
}
