package dev.xiuxian;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.registries.RegistryObject;

public final class XuanYueContent {
   public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("xiuxian", "xuanyue_realm"));
   static final IntegerProperty BRANCH = IntegerProperty.create("branch", 0, 2);
   public static final RegistryObject<Block> PORTAL = block("xuanyue_portal", XuanYueContent.Role.PORTAL);
   public static final RegistryObject<Block> EXIT = block("xuanyue_exit", XuanYueContent.Role.EXIT);
   public static final RegistryObject<Block> RUNE = block("xuanyue_rune", XuanYueContent.Role.RUNE);
   public static final RegistryObject<Block> HUB = block("xuanyue_hub_stone", XuanYueContent.Role.HUB);
   public static final RegistryObject<Block> VAULT = block("xuanyue_vault_switch", XuanYueContent.Role.VAULT);
   public static final RegistryObject<Block> GATE = Xiuxian.BLOCKS
      .register("xuanyue_sealed_gate", () -> new Block(Properties.copy(Blocks.REINFORCED_DEEPSLATE).strength(-1.0F, 3600000.0F)));
   public static final Map<QinglanMob.Kind, RegistryObject<EntityType<XuanYueMob>>> MOBS = new EnumMap<>(QinglanMob.Kind.class);

   private static RegistryObject<Block> block(String id, XuanYueContent.Role role) {
      RegistryObject<Block> block = Xiuxian.BLOCKS.register(id, () -> new XuanYueContent.GlyphBlock(role));
      Xiuxian.ITEMS.register(id, () -> new BlockItem(block.get(), new net.minecraft.world.item.Item.Properties().rarity(Rarity.RARE)));
      return block;
   }

   public static void register(IEventBus bus) {
      bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> {
         for (RegistryObject<EntityType<XuanYueMob>> type : MOBS.values()) {
            e.put(type.get(), QinglanMob.attributes().build());
         }
      });
      XuanYueWorldgen.register(bus);
   }

   static void network() {
      Cultivation.CHANNEL
         .messageBuilder(XuanYueContent.View.class, 18, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> b.writeNbt(m.tag))
         .decoder(b -> new XuanYueContent.View(b.readNbt()))
         .consumerMainThread((m, c) -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> XuanYueScreen.show(m.tag));
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL
         .messageBuilder(XuanYueContent.Action.class, 19, NetworkDirection.PLAY_TO_SERVER)
         .encoder((m, b) -> b.writeVarInt(m.action))
         .decoder(b -> new XuanYueContent.Action(b.readVarInt()))
         .consumerMainThread((m, c) -> {
            ServerPlayer p = c.get().getSender();
            if (p != null) {
               XuanYueDungeon.action(p, m.action);
            }

            c.get().setPacketHandled(true);
         })
         .add();
   }

   private XuanYueContent() {
   }

   static {
      for (QinglanMob.Kind kind : QinglanMob.Kind.values()) {
         String id = "xuanyue_" + kind.name().toLowerCase(Locale.ROOT);
         MOBS.put(
            kind,
            Beasts.ENTITIES
               .register(
                  id,
                  () -> net.minecraft.world.entity.EntityType.Builder.<XuanYueMob>of((type, l) -> new XuanYueMob(type, l, kind), MobCategory.MONSTER)
                        .sized(0.8F, 1.95F)
                        .clientTrackingRange(8)
                        .build("xiuxian:" + id)
               )
         );
      }
   }

   public static record Action(int action) {
   }

   static final class GlyphBlock extends Block {
      final XuanYueContent.Role role;
      final DungeonKind dungeon;

      GlyphBlock(XuanYueContent.Role role) {
         this(role, DungeonKind.XUANYUE);
      }

      GlyphBlock(XuanYueContent.Role role, DungeonKind dungeon) {
         super(Properties.copy(Blocks.CHISELED_STONE_BRICKS).strength(-1.0F, 3600000.0F).lightLevel(s -> 10));
         this.role = role;
         this.dungeon = dungeon;
         this.registerDefaultState(this.stateDefinition.any().setValue(XuanYueContent.BRANCH, Integer.valueOf(0)));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
         b.add(XuanYueContent.BRANCH);
      }

      @Override
      public InteractionResult use(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
         if (p instanceof ServerPlayer server && hand == InteractionHand.MAIN_HAND) {
            XuanYueDungeon.interact(server, pos, this.role, s.getValue(XuanYueContent.BRANCH), this.dungeon);
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      }

      @Override
      public void animateTick(BlockState s, Level l, BlockPos p, RandomSource random) {
         if (this.role == XuanYueContent.Role.PORTAL || this.role == XuanYueContent.Role.RUNE) {
            l.addParticle(
               ParticleTypes.END_ROD, (double)p.getX() + random.nextDouble(), (double)p.getY() + 1.2, (double)p.getZ() + random.nextDouble(), 0.0, 0.015, 0.0
            );
         }
      }
   }

   static enum Role {
      PORTAL,
      EXIT,
      RUNE,
      HUB,
      VAULT;
   }

   public static record View(CompoundTag tag) {
   }
}
