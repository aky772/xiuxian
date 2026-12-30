package dev.xiuxian;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;

public final class QinglanEncounters {
   public static final Map<QinglanMob.Kind, RegistryObject<EntityType<QinglanMob>>> TYPES = new EnumMap<>(QinglanMob.Kind.class);
   public static final RegistryObject<EntityType<QinglanProjectile>> PROJECTILE = Beasts.ENTITIES
      .register(
         "qinglan_projectile",
         () -> Builder.of(QinglanProjectile::new, MobCategory.MISC)
               .sized(0.3F, 0.3F)
               .clientTrackingRange(8)
               .updateInterval(1)
               .build("xiuxian:qinglan_projectile")
      );
   public static final RegistryObject<Block> SEAL = Xiuxian.BLOCKS.register("qinglan_patrol_seal", QinglanEncounters.SealBlock::new);
   public static final RegistryObject<Item> SEAL_ITEM = Xiuxian.ITEMS.register("qinglan_patrol_seal", () -> new BlockItem(SEAL.get(), new Properties()));
   public static final RegistryObject<BlockEntityType<QinglanEncounters.SealEntity>> ENTITY = Xiuxian.ENTITIES
      .register(
         "qinglan_patrol_seal",
         () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(QinglanEncounters.SealEntity::new, SEAL.get()).build(null)
      );
   public static final ForgeConfigSpec SPEC;
   public static final DoubleValue HEALTH;
   public static final DoubleValue DAMAGE;
   public static final IntValue RESPAWN_SECONDS;

   public static void register(IEventBus bus) {
      bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> {
         for (RegistryObject<EntityType<QinglanMob>> type : TYPES.values()) {
            e.put(type.get(), QinglanMob.attributes().build());
         }
      });
   }

   static String key(ServerLevel level, BlockPos pos) {
      return level.dimension().location() + "@" + pos.asLong();
   }

   static QinglanEncounters.Ledger data(ServerLevel level) {
      return level.getServer()
         .overworld()
         .getDataStorage()
         .computeIfAbsent(QinglanEncounters.Ledger::load, QinglanEncounters.Ledger::new, "xiuxian_qinglan_patrols");
   }

   static void killed(ServerLevel level, BlockPos home, UUID entity) {
      QinglanEncounters.Entry entry = data(level).entries.get(key(level, home));
      if (entry != null && entry.alive.remove(entity)) {
         if (entry.alive.isEmpty()) {
            entry.cooldown = RESPAWN_SECONDS.get();
         }

         data(level).setDirty();
      }
   }

   static int spawn(QinglanEncounters.SealEntity seal) {
      if (seal.getLevel() instanceof ServerLevel level && seal.natural) {
         QinglanEncounters.Ledger ledger = data(level);
         String k = key(level, seal.getBlockPos());
         QinglanEncounters.Entry entry = ledger.entries.computeIfAbsent(k, s -> new QinglanEncounters.Entry());
         if (entry.alive.isEmpty() && entry.cooldown <= 0) {
            QinglanMob.Kind kind = QinglanMob.Kind.values()[Math.max(0, Math.min(3, seal.kind))];
            int spawned = 0;
            int count = Math.max(1, Math.min(2, seal.count));

            for (int i = 0; i < count; i++) {
               QinglanMob mob = TYPES.get(kind).get().create(level);
               if (mob != null) {
                  mob.bind(seal.getBlockPos());
                  boolean clear = false;

                  for (int[] offset : new int[][]{{-2, 0}, {2, 0}, {0, 2}, {0, -2}}) {
                     BlockPos p = seal.getBlockPos().offset(offset[0], 0, offset[1]);
                     mob.setPos((double)p.getX() + 0.5, (double)p.getY(), (double)p.getZ() + 0.5);
                     if (level.noCollision(mob) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                        clear = true;
                        break;
                     }
                  }

                  if (clear && level.addFreshEntity(mob)) {
                     entry.alive.add(mob.getUUID());
                     spawned++;
                  }
               }
            }

            if (spawned > 0) {
               entry.started = true;
               ledger.setDirty();
            }

            return spawned;
         }

         return 0;
      }

      return 0;
   }

   private QinglanEncounters() {
   }

   static {
      for (QinglanMob.Kind kind : QinglanMob.Kind.values()) {
         RegistryObject<EntityType<QinglanMob>> type = Beasts.ENTITIES
            .register(
               kind.id,
               () -> Builder.<QinglanMob>of((t, l) -> new QinglanMob(t, l, kind), MobCategory.MONSTER)
                     .sized(0.8F, 1.95F)
                     .clientTrackingRange(8)
                     .build("xiuxian:" + kind.id)
            );
         TYPES.put(kind, type);
         Xiuxian.ITEMS.register(kind.id + "_spawn_egg", () -> new ForgeSpawnEggItem(type, 3362121 + kind.ordinal() * 1184277, 10865590, new Properties()));
      }

      net.minecraftforge.common.ForgeConfigSpec.Builder b = new net.minecraftforge.common.ForgeConfigSpec.Builder();
      HEALTH = b.defineInRange("healthMultiplier", 1.0, 0.1, 3.0);
      DAMAGE = b.defineInRange("damageMultiplier", 1.0, 0.1, 5.0);
      RESPAWN_SECONDS = b.defineInRange("respawnLoadedSeconds", 1200, 30, 86400);
      SPEC = b.build();
   }

   static final class Entry {
      boolean started;
      int cooldown;
      final Set<UUID> alive = new HashSet<>();
   }

   public static final class Ledger extends SavedData {
      final Map<String, QinglanEncounters.Entry> entries = new HashMap<>();

      @Override
      public CompoundTag save(CompoundTag tag) {
         ListTag rows = new ListTag();
         this.entries.forEach((k, e) -> {
            CompoundTag t = new CompoundTag();
            t.putString("Key", k);
            t.putBoolean("Started", e.started);
            t.putInt("Cooldown", e.cooldown);
            ListTag ids = new ListTag();
            e.alive.forEach(id -> ids.add(NbtUtils.createUUID(id)));
            t.put("Alive", ids);
            rows.add(t);
         });
         tag.put("Patrols", rows);
         return tag;
      }

      static QinglanEncounters.Ledger load(CompoundTag tag) {
         QinglanEncounters.Ledger d = new QinglanEncounters.Ledger();

         for (Tag row : tag.getList("Patrols", 10)) {
            CompoundTag t = (CompoundTag)row;
            QinglanEncounters.Entry e = new QinglanEncounters.Entry();
            e.started = t.getBoolean("Started");
            e.cooldown = Math.max(0, t.getInt("Cooldown"));

            for (Tag id : t.getList("Alive", 11)) {
               e.alive.add(NbtUtils.loadUUID(id));
            }

            d.entries.put(t.getString("Key"), e);
         }

         return d;
      }
   }

   public static class SealBlock extends BaseEntityBlock {
      SealBlock() {
         super(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.CHISELED_STONE_BRICKS).lightLevel(s -> 4));
      }

      @Override
      public RenderShape getRenderShape(BlockState s) {
         return RenderShape.MODEL;
      }

      @Override
      public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
         return new QinglanEncounters.SealEntity(p, s);
      }

      @Override
      public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> type) {
         return l.isClientSide ? null : createTickerHelper(type, QinglanEncounters.ENTITY.get(), QinglanEncounters.SealEntity::tick);
      }

      @Override
      public InteractionResult use(BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
         if (!l.isClientSide) {
            String var10001;
            label14: {
               if (l.getBlockEntity(p) instanceof QinglanEncounters.SealEntity seal && seal.natural) {
                  var10001 = "qinglan.xiuxian.patrol_hint";
                  break label14;
               }

               var10001 = "qinglan.xiuxian.decorative_seal";
            }

            player.displayClientMessage(Component.translatable(var10001), true);
         }

         return InteractionResult.sidedSuccess(l.isClientSide);
      }
   }

   public static class SealEntity extends BlockEntity {
      boolean natural;
      int kind;
      int count = 1;

      public SealEntity(BlockPos p, BlockState s) {
         super(QinglanEncounters.ENTITY.get(), p, s);
      }

      static void tick(Level world, BlockPos pos, BlockState state, QinglanEncounters.SealEntity seal) {
         if (world.getGameTime() % 20L == 0L) {
            loadedSecond(seal);
         }
      }

      static void loadedSecond(QinglanEncounters.SealEntity seal) {
         if (seal.getLevel() instanceof ServerLevel level && seal.natural) {
            BlockPos pos = seal.getBlockPos();
            QinglanEncounters.Entry entry = QinglanEncounters.data(level).entries.get(QinglanEncounters.key(level, pos));
            if (entry != null && entry.cooldown > 0) {
               entry.cooldown--;
               QinglanEncounters.data(level).setDirty();
            }

            if (level.getDifficulty() != Difficulty.PEACEFUL && (entry == null || entry.alive.isEmpty())) {
               boolean nearby = level.players()
                  .stream()
                  .anyMatch(p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && p.distanceToSqr(pos.getCenter()) <= 576.0);
               boolean crowd = entry != null && entry.started && level.players().stream().anyMatch(p -> p.distanceToSqr(pos.getCenter()) < 256.0);
               if (nearby && !crowd) {
                  QinglanEncounters.spawn(seal);
               }
            }
         }
      }

      @Override
      protected void saveAdditional(CompoundTag t) {
         super.saveAdditional(t);
         t.putBoolean("Natural", this.natural);
         t.putInt("Kind", this.kind);
         t.putInt("Count", this.count);
      }

      @Override
      public void load(CompoundTag t) {
         super.load(t);
         this.natural = t.getBoolean("Natural");
         this.kind = Math.max(0, Math.min(3, t.getInt("Kind")));
         this.count = Math.max(1, Math.min(2, t.getInt("Count")));
      }
   }
}
