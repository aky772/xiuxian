package dev.xiuxian;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.registries.RegistryObject;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class RuinBosses {
   public static final RegistryObject<EntityType<AncientSoul>> SOUL = Beasts.ENTITIES
      .register(
         "ancient_cultivator_soul",
         () -> Builder.of(AncientSoul::new, MobCategory.MONSTER).sized(0.8F, 2.2F).clientTrackingRange(10).build("xiuxian:ancient_cultivator_soul")
      );
   public static final RegistryObject<EntityType<SoulProjectile>> PROJECTILE = Beasts.ENTITIES
      .register(
         "ancient_soul_projectile",
         () -> Builder.of(SoulProjectile::new, MobCategory.MISC)
               .sized(0.35F, 0.35F)
               .clientTrackingRange(8)
               .updateInterval(1)
               .build("xiuxian:ancient_soul_projectile")
      );
   public static final RegistryObject<Item> EGG = Xiuxian.ITEMS
      .register("ancient_cultivator_soul_spawn_egg", () -> new ForgeSpawnEggItem(SOUL, 2240830, 8449516, new Properties()));
   public static final RegistryObject<Block> ALTAR = Xiuxian.BLOCKS.register("ancient_soul_altar", RuinBosses.AltarBlock::new);
   public static final RegistryObject<Item> ALTAR_ITEM = Xiuxian.ITEMS.register("ancient_soul_altar", () -> new BlockItem(ALTAR.get(), new Properties()));
   public static final RegistryObject<BlockEntityType<RuinBosses.AltarEntity>> ALTAR_ENTITY = Xiuxian.ENTITIES
      .register(
         "ancient_soul_altar", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(RuinBosses.AltarEntity::new, ALTAR.get()).build(null)
      );
   public static final ForgeConfigSpec SPEC;
   public static final DoubleValue HEALTH_SCALE;
   public static final DoubleValue DAMAGE_SCALE;

   public static void register(IEventBus bus) {
      bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> e.put(SOUL.get(), AncientSoul.attributes().build()));
   }

   static String key(ServerLevel level, BlockPos home) {
      return level.dimension().location() + "@" + home.asLong();
   }

   static RuinBosses.Ledger ledger(ServerLevel level) {
      return level.getServer().overworld().getDataStorage().computeIfAbsent(RuinBosses.Ledger::load, RuinBosses.Ledger::new, "xiuxian_ruin_bosses");
   }

   static void placeAltar(WorldGenLevel level, BoundingBox clip, BlockPos pos, int style) {
      if (clip.isInside(pos)) {
         if (!level.getBlockState(pos).is(ALTAR.get())) {
            level.setBlock(pos, ALTAR.get().defaultBlockState(), 2);
         }

         if (level.getBlockEntity(pos) instanceof RuinBosses.AltarEntity altar) {
            altar.natural = true;
            altar.style = style;
            altar.setChanged();
         }
      }
   }

   static AncientSoul spawn(RuinBosses.AltarEntity altar) {
      if (altar.getLevel() instanceof ServerLevel level && altar.natural && !ledger(level).entries.containsKey(key(level, altar.getBlockPos()))) {
         AncientSoul boss = SOUL.get().create(level);
         if (boss == null) {
            return null;
         }

         BlockPos p = altar.getBlockPos();
         int tier = 7 + (int)((level.getSeed() ^ p.asLong() ^ (long)altar.style) & 1L);
         boss.initialize(p, altar.style, tier);
         boolean safe = false;

         for (int dy = 1; dy <= 3 && !safe; dy++) {
            for (int dx : new int[]{0, -2, 2}) {
               boss.setPos((double)p.getX() + 0.5 + (double)dx, (double)(p.getY() + dy) + 0.1, (double)p.getZ() + 0.5);
               if (level.noCollision(boss)) {
                  safe = true;
                  break;
               }
            }
         }

         if (safe && level.addFreshEntity(boss)) {
            RuinBosses.Ledger data = ledger(level);
            data.entries.put(key(level, p), new RuinBosses.Entry(boss.getUUID(), false));
            data.setDirty();
            return boss;
         }

         return null;
      }

      return null;
   }

   static void defeated(AncientSoul soul) {
      if (soul.level() instanceof ServerLevel level && soul.natural()) {
         RuinBosses.Ledger data = ledger(level);
         String k = key(level, soul.home());
         RuinBosses.Entry entry = data.entries.get(k);
         if (entry == null || entry.boss.equals(soul.getUUID())) {
            data.entries.put(k, new RuinBosses.Entry(soul.getUUID(), true));
            data.setDirty();
         }
      }
   }

   @SubscribeEvent
   public static void restored(EntityJoinLevelEvent e) {
      if (e.loadedFromDisk() && e.getLevel() instanceof ServerLevel level && e.getEntity() instanceof AncientSoul soul && soul.natural()) {
         RuinBosses.Ledger data = ledger(level);
         String k = key(level, soul.home());
         RuinBosses.Entry entry = data.entries.get(k);
         if (entry == null || !entry.defeated && entry.boss.equals(soul.getUUID())) {
            if (entry == null) {
               data.entries.put(k, new RuinBosses.Entry(soul.getUUID(), false));
               data.setDirty();
            }
         } else {
            e.setCanceled(true);
         }
      }
   }

   private RuinBosses() {
   }

   static {
      net.minecraftforge.common.ForgeConfigSpec.Builder b = new net.minecraftforge.common.ForgeConfigSpec.Builder();
      HEALTH_SCALE = b.defineInRange("healthMultiplier", 1.0, 0.1, 10.0);
      DAMAGE_SCALE = b.defineInRange("damageMultiplier", 1.0, 0.1, 10.0);
      SPEC = b.build();
   }

   public static class AltarBlock extends BaseEntityBlock {
      AltarBlock() {
         super(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.CHISELED_STONE_BRICKS).lightLevel(s -> 6));
      }

      @Override
      public RenderShape getRenderShape(BlockState s) {
         return RenderShape.MODEL;
      }

      @Override
      public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
         return new RuinBosses.AltarEntity(p, s);
      }

      @Override
      public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> type) {
         return l.isClientSide ? null : createTickerHelper(type, RuinBosses.ALTAR_ENTITY.get(), RuinBosses.AltarEntity::tick);
      }

      @Override
      public InteractionResult use(BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
         if (l.getBlockEntity(p) instanceof RuinBosses.AltarEntity altar && !l.isClientSide) {
            RuinBosses.Entry e = RuinBosses.ledger((ServerLevel)l).entries.get(RuinBosses.key((ServerLevel)l, p));
            player.displayClientMessage(
               Component.translatable(!altar.natural ? "soul.xiuxian.decorative" : (e != null && e.defeated ? "soul.xiuxian.defeated" : "soul.xiuxian.warning")),
               true
            );
         }

         return InteractionResult.sidedSuccess(l.isClientSide);
      }
   }

   public static class AltarEntity extends BlockEntity {
      boolean natural;
      int style;

      public AltarEntity(BlockPos p, BlockState s) {
         super(RuinBosses.ALTAR_ENTITY.get(), p, s);
      }

      static void tick(Level world, BlockPos p, BlockState s, RuinBosses.AltarEntity altar) {
         if (altar.natural
            && world.getGameTime() % 20L == 0L
            && world instanceof ServerLevel level
            && level.getDifficulty() != Difficulty.PEACEFUL
            && !RuinBosses.ledger(level).entries.containsKey(RuinBosses.key(level, p))
            && level.players()
               .stream()
               .anyMatch(player -> !player.isSpectator() && !player.isCreative() && player.isAlive() && player.distanceToSqr(p.getCenter()) <= 576.0)) {
            RuinBosses.spawn(altar);
         }
      }

      @Override
      protected void saveAdditional(CompoundTag t) {
         super.saveAdditional(t);
         t.putBoolean("Natural", this.natural);
         t.putInt("Style", this.style);
      }

      @Override
      public void load(CompoundTag t) {
         super.load(t);
         this.natural = t.getBoolean("Natural");
         this.style = Math.max(0, Math.min(2, t.getInt("Style")));
      }
   }

   static final class Entry {
      final UUID boss;
      final boolean defeated;

      Entry(UUID boss, boolean defeated) {
         this.boss = boss;
         this.defeated = defeated;
      }
   }

   public static final class Ledger extends SavedData {
      final Map<String, RuinBosses.Entry> entries = new HashMap<>();

      @Override
      public CompoundTag save(CompoundTag t) {
         ListTag list = new ListTag();
         this.entries.forEach((key, value) -> {
            CompoundTag row = new CompoundTag();
            row.putString("Key", key);
            row.putUUID("Boss", value.boss);
            row.putBoolean("Defeated", value.defeated);
            list.add(row);
         });
         t.put("Encounters", list);
         return t;
      }

      static RuinBosses.Ledger load(CompoundTag t) {
         RuinBosses.Ledger data = new RuinBosses.Ledger();

         for (Tag tag : t.getList("Encounters", 10)) {
            CompoundTag row = (CompoundTag)tag;
            if (row.hasUUID("Boss")) {
               data.entries.put(row.getString("Key"), new RuinBosses.Entry(row.getUUID("Boss"), row.getBoolean("Defeated")));
            }
         }

         return data;
      }
   }
}
