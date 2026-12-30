package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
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
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;

public final class SwordImmortalEncounter {
   public static final RegistryObject<EntityType<SwordImmortalBoss>> BOSS = Beasts.ENTITIES
      .register(
         "qinglan_sword_immortal",
         () -> Builder.of(SwordImmortalBoss::new, MobCategory.MONSTER).sized(0.85F, 1.8F).clientTrackingRange(10).build("xiuxian:qinglan_sword_immortal")
      );
   public static final RegistryObject<EntityType<ImmortalSwordProjectile>> SWORD = Beasts.ENTITIES
      .register(
         "immortal_sword_projectile",
         () -> Builder.of(ImmortalSwordProjectile::new, MobCategory.MISC)
               .sized(0.3F, 0.3F)
               .clientTrackingRange(8)
               .updateInterval(1)
               .build("xiuxian:immortal_sword_projectile")
      );
   public static final RegistryObject<Block> SEAL = Xiuxian.BLOCKS.register("sword_immortal_seal", SwordImmortalEncounter.SealBlock::new);
   public static final RegistryObject<Item> SEAL_ITEM = Xiuxian.ITEMS.register("sword_immortal_seal", () -> new BlockItem(SEAL.get(), new Properties()));
   public static final RegistryObject<Item> EGG = Xiuxian.ITEMS
      .register("qinglan_sword_immortal_spawn_egg", () -> new ForgeSpawnEggItem(BOSS, 15066843, 9401402, new Properties()));
   public static final RegistryObject<BlockEntityType<SwordImmortalEncounter.SealEntity>> ENTITY = Xiuxian.ENTITIES
      .register(
         "sword_immortal_seal",
         () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(SwordImmortalEncounter.SealEntity::new, SEAL.get()).build(null)
      );

   public static void register(IEventBus bus) {
      bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> e.put(BOSS.get(), SwordImmortalBoss.attributes().build()));
   }

   static SwordImmortalBoss spawn(SwordImmortalEncounter.SealEntity seal) {
      if (seal.natural && seal.getLevel() instanceof ServerLevel l && !RuinBosses.ledger(l).entries.containsKey(RuinBosses.key(l, seal.getBlockPos()))) {
         BlockPos home = seal.getBlockPos().offset(0, 0, -8);
         if (!l.hasChunkAt(home)) {
            return null;
         } else {
            SwordImmortalBoss boss = BOSS.get().create(l);
            if (boss == null) {
               return null;
            } else {
               boss.initialize(home, seal.getBlockPos(), 8);
               boss.setPos((double)home.getX() + 0.5, (double)home.getY(), (double)home.getZ() + 0.5);
               if (l.noCollision(boss) && l.addFreshEntity(boss)) {
                  RuinBosses.Ledger ledger = RuinBosses.ledger(l);
                  ledger.entries.put(RuinBosses.key(l, seal.getBlockPos()), new RuinBosses.Entry(boss.getUUID(), false));
                  ledger.setDirty();
                  return boss;
               } else {
                  return null;
               }
            }
         }
      } else {
         return null;
      }
   }

   private SwordImmortalEncounter() {
   }

   public static final class SealBlock extends BaseEntityBlock {
      SealBlock() {
         super(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.LODESTONE).lightLevel(s -> 7));
      }

      @Override
      public RenderShape getRenderShape(BlockState s) {
         return RenderShape.MODEL;
      }

      @Override
      public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
         return new SwordImmortalEncounter.SealEntity(p, s);
      }

      @Override
      public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
         return l.isClientSide ? null : createTickerHelper(t, SwordImmortalEncounter.ENTITY.get(), SwordImmortalEncounter.SealEntity::tick);
      }
   }

   public static final class SealEntity extends BlockEntity {
      boolean natural;

      public SealEntity(BlockPos p, BlockState s) {
         super(SwordImmortalEncounter.ENTITY.get(), p, s);
      }

      static void tick(Level world, BlockPos p, BlockState state, SwordImmortalEncounter.SealEntity seal) {
         if (seal.natural
            && world instanceof ServerLevel l
            && world.getGameTime() % 20L == 0L
            && world.getDifficulty() != Difficulty.PEACEFUL
            && l.players()
               .stream()
               .anyMatch(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && player.distanceToSqr(p.getCenter()) < 256.0)) {
            SwordImmortalEncounter.spawn(seal);
         }
      }

      @Override
      protected void saveAdditional(CompoundTag t) {
         super.saveAdditional(t);
         t.putBoolean("Natural", this.natural);
      }

      @Override
      public void load(CompoundTag t) {
         super.load(t);
         this.natural = t.getBoolean("Natural");
      }
   }
}
