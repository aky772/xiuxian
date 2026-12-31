package dev.xiuxian;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.level.BlockEvent.BreakEvent;
import net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent;
import net.minecraftforge.event.level.ExplosionEvent.Detonate;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.Event.Result;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.RegistryObject;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class SwordTrials {
   public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("xiuxian", "sword_realm"));
   public static final RegistryObject<Block> LINTEL = Xiuxian.BLOCKS
      .register("sword_trial_lintel", () -> new Block(Properties.copy(Blocks.CHISELED_STONE_BRICKS)));
   public static final RegistryObject<Item> LINTEL_ITEM = Xiuxian.ITEMS
      .register("sword_trial_lintel", () -> new BlockItem(LINTEL.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<Block> GATE = Xiuxian.BLOCKS.register("sword_trial_gate", SwordTrials.Gate::new);
   public static final RegistryObject<Item> GATE_ITEM = Xiuxian.ITEMS
      .register("sword_trial_gate", () -> new BlockItem(GATE.get(), new net.minecraft.world.item.Item.Properties()));
   public static final RegistryObject<EntityType<TrialOpponent>> OPPONENT = Beasts.ENTITIES
      .register(
         "sword_trial_projection",
         () -> Builder.of(TrialOpponent::new, MobCategory.MONSTER).sized(0.6F, 1.8F).clientTrackingRange(10).build("xiuxian:sword_trial_projection")
      );
   static final Map<UUID, SwordTrials.Session> SESSIONS = new HashMap<>();
   private static final Map<UUID, SwordTrials.Reception> RECEPTIONS = new HashMap<>();

   public static void register(IEventBus bus) {
      bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> e.put(OPPONENT.get(), TrialOpponent.attributes().build()));
   }

   static boolean compatible(SectData.Sect sect) {
      ManualDefinition m = ManualDefinition.find(sect.manual);
      return m != null && m.family().equals("lone_sword");
   }

   public static boolean running(Player p) {
      return SESSIONS.containsKey(p.getUUID());
   }

   static boolean allowed(ServerPlayer p, SectData.Sect sect) {
      ManualDefinition m = CultivationFoundation.active(p);
      return sect != null
         && compatible(sect)
         && SectMembership.member(p, sect.context.id())
         && !sect.account(p.getUUID()).enemy
         && FoundationBreakthrough.founded(p)
         && p.isAlive()
         && !p.isSpectator()
         && m != null
         && m.sword();
   }

   private static SectData.Sect deaconSect(ServerPlayer player, SectCultivator deacon) {
      SectData.Sect sect = deacon.sect();
      return deacon.slot() == 1
            && deacon.isAlive()
            && deacon.level() == player.level()
            && deacon.distanceToSqr(player) <= 64.0
            && sect != null
            && sect.initialized
            && compatible(sect)
            && !sect.account(player.getUUID()).enemy
            && SectNetwork.atHome(deacon, sect)
         ? sect
         : null;
   }

   static void openFromDeacon(ServerPlayer player, SectCultivator deacon) {
      SectData.Sect sect = deaconSect(player, deacon);
      if (sect != null) {
         RECEPTIONS.put(player.getUUID(), new SwordTrials.Reception(deacon.getUUID(), sect.context.id(), player.level().dimension()));
         open(player, sect);
      }
   }

   private static SectData.Sect receptionSect(ServerPlayer player) {
      SwordTrials.Reception source = RECEPTIONS.get(player.getUUID());
      if (source != null && source.dimension.equals(player.level().dimension())) {
         if (!(player.serverLevel().getEntity(source.deacon) instanceof SectCultivator deacon)) {
            return null;
         } else {
            SectData.Sect sect = deaconSect(player, deacon);
            return sect != null && source.sect.equals(sect.context.id()) ? sect : null;
         }
      } else {
         return null;
      }
   }

   static boolean enterFromDeacon(ServerPlayer player) {
      SectData.Sect sect = receptionSect(player);
      if (sect != null && enter(player, sect)) {
         RECEPTIONS.remove(player.getUUID());
         return true;
      } else {
         return false;
      }
   }

   public static void open(ServerPlayer p, SectData.Sect sect) {
      CompoundTag t = new CompoundTag();
      SwordTrials.Session s = SESSIONS.get(p.getUUID());
      t.putBoolean("Running", s != null);
      if (s != null) {
         t.putInt("Passed", s.passed);
         t.putBoolean("Fighting", s.enemy != null);
         t.putInt("Limit", FoundationBreakthrough.LAYERS.get());
      } else if (sect != null) {
         t.putString("Sect", sect.name);
         SectData.Sect reception = receptionSect(p);
         t.putBoolean("Allowed", allowed(p, sect) && reception != null && reception.context.id().equals(sect.context.id()));
      }

      ManualDefinition manual = CultivationFoundation.active(p);
      t.putString("Manual", manual == null ? "" : manual.name());
      t.putInt("Practice", FoundationBreakthrough.PRACTICE.get());
      Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new SwordTrials.View(t));
   }

   static boolean enter(ServerPlayer p, SectData.Sect sect) {
      if (!running(p) && allowed(p, sect) && !p.isPassenger() && !p.isVehicle()) {
         ServerLevel realm = p.getServer().getLevel(DIMENSION);
         if (realm == null) {
            return false;
         } else {
            SwordTrials.TrialSlots slots = p.getServer()
               .overworld()
               .getDataStorage()
               .computeIfAbsent(SwordTrials.TrialSlots::load, SwordTrials.TrialSlots::new, "xiuxian_trial_slots");
            int slot = slots.allocate(p.getUUID());
            BlockPos center = new BlockPos(slot % 512 * 128, 80, slot / 512 * 128);
            Vec3 back = p.position();
            ServerLevel origin = p.serverLevel();

            for (int x = -13; x <= 13; x++) {
               for (int z = -13; z <= 13; z++) {
                  BlockPos floor = center.offset(x, -1, z);
                  realm.setBlockAndUpdate(
                     floor, (Math.abs(x) != 13 && Math.abs(z) != 13 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.CHISELED_STONE_BRICKS).defaultBlockState()
                  );

                  for (int y = 0; y < 5; y++) {
                     realm.setBlock(center.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                  }
               }
            }

            realm.setBlockAndUpdate(center.offset(0, 0, -11), GATE.get().defaultBlockState());
            clearEnemies(realm, p.getUUID(), center);
            SwordTrials.Session s = new SwordTrials.Session(sect.context.id(), CultivationFoundation.active(p).id(), center, origin, back);
            SESSIONS.put(p.getUUID(), s);
            CompoundTag t = CultivationFoundation.data(p);
            CompoundTag ret = new CompoundTag();
            ret.putString("Dimension", origin.dimension().location().toString());
            ret.putDouble("X", back.x);
            ret.putDouble("Y", back.y);
            ret.putDouble("Z", back.z);
            t.put("TrialReturn", ret);
            CultivationFoundation.save(p, t);
            p.teleportTo(realm, (double)center.getX() + 0.5, 80.0, (double)center.getZ() - 8.5, 0.0F, 0.0F);
            open(p, sect);
            return true;
         }
      } else {
         return false;
      }
   }

   static double health(int layer) {
      return (double)(45 + layer * 14 + Math.max(0, layer - 10) * Math.max(0, layer - 10) * 12);
   }

   static double attack(int layer) {
      return 5.0 + (double)layer * 1.2 + (double)(Math.max(0, layer - 12) * 2);
   }

   static boolean next(ServerPlayer p) {
      SwordTrials.Session s = SESSIONS.get(p.getUUID());
      if (s != null && s.enemy == null && s.passed < FoundationBreakthrough.LAYERS.get() && p.level().dimension().equals(DIMENSION)) {
         SectData.Sect sect = SectData.get(p.getServer()).find(s.sect);
         if (!allowed(p, sect)) {
            finish(p, false);
            return false;
         } else {
            int layer = s.passed + 1;
            Mob mob;
            if (layer % 3 == 1) {
               mob = EntityType.RAVAGER.create(p.serverLevel());
            } else {
               mob = OPPONENT.get().create(p.serverLevel());
            }

            if (mob == null) {
               return false;
            } else {
               mob.moveTo((double)s.center.getX() + 0.5, 80.0, (double)s.center.getZ() + 7.5, 180.0F, 0.0F);
               mob.setPersistenceRequired();
               mob.getPersistentData().putUUID("TrialOwner", p.getUUID());
               mob.getPersistentData().putInt("TrialLayer", layer);
               mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health(layer));
               mob.setHealth(mob.getMaxHealth());
               AttributeInstance damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
               if (damage != null) {
                  damage.setBaseValue(attack(layer));
               }

               AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
               if (armor != null) {
                  armor.setBaseValue(Math.min(16.0, (double)layer * 0.65));
               }

               for (EquipmentSlot slot : EquipmentSlot.values()) {
                  mob.setDropChance(slot, 0.0F);
               }

               if (mob instanceof TrialOpponent) {
                  ItemStack sword = new ItemStack(Items.IRON_SWORD);
                  mob.setItemSlot(EquipmentSlot.MAINHAND, sword);
                  double equipment = sword.getAttributeModifiers(EquipmentSlot.MAINHAND)
                     .get(Attributes.ATTACK_DAMAGE)
                     .stream()
                     .filter(m -> m.getOperation() == Operation.ADDITION)
                     .mapToDouble(AttributeModifier::getAmount)
                     .sum();
                  damage.setBaseValue(Math.max(0.0, attack(layer) - equipment));
               }

               mob.setCustomName(Component.translatable(mob instanceof TrialOpponent ? "trial.xiuxian.opponent" : "trial.xiuxian.beast", layer));
               mob.setCustomNameVisible(true);
               mob.setTarget(p);
               if (!p.serverLevel().addFreshEntity(mob)) {
                  return false;
               } else {
                  s.enemy = mob.getUUID();
                  open(p, sect);
                  return true;
               }
            }
         }
      } else {
         return false;
      }
   }

   static void complete(ServerPlayer p, LivingEntity enemy) {
      SwordTrials.Session s = SESSIONS.get(p.getUUID());
      if (s != null && s.enemy != null && s.enemy.equals(enemy.getUUID())) {
         s.enemy = null;
         s.passed++;
         ManualDefinition active = CultivationFoundation.active(p);
         if (active != null && active.id().equals(s.manual)) {
            ManualPractice.train(p, (double)FoundationBreakthrough.PRACTICE.get().intValue());
         }

         Cultivation.sync(p);
         p.sendSystemMessage(Component.translatable("trial.xiuxian.passed", s.passed, FoundationBreakthrough.PRACTICE.get()));
         if (s.passed >= FoundationBreakthrough.LAYERS.get()) {
            RealmRewards.clear(p,"sword_trial",1200);
            finish(p, false);
         } else {
            open(p, SectData.get(p.getServer()).find(s.sect));
         }
      }
   }

   static void clearEnemies(ServerLevel level, UUID owner, BlockPos center) {
      for (Entity e : level.getEntitiesOfClass(
         Entity.class,
         new AABB(center).inflate(45.0),
         ex -> ex.getPersistentData().hasUUID("TrialOwner") && ex.getPersistentData().getUUID("TrialOwner").equals(owner)
      )) {
         e.discard();
      }
   }

   static void finish(ServerPlayer p, boolean defeated) {
      RECEPTIONS.remove(p.getUUID());
      SwordTrials.Session s = SESSIONS.remove(p.getUUID());
      if (s != null) {
         ServerLevel realm = p.getServer().getLevel(DIMENSION);
         if (realm != null) {
            clearEnemies(realm, p.getUUID(), s.center);
         }
      }

      CompoundTag t = CultivationFoundation.data(p);
      CompoundTag ret = t.getCompound("TrialReturn");
      if (!ret.isEmpty()) {
         ServerLevel target = p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(ret.getString("Dimension"))));
         if (target == null) {
            target = p.getServer().overworld();
         }

         BlockPos desired = BlockPos.containing(ret.getDouble("X"), ret.getDouble("Y"), ret.getDouble("Z"));
         BlockPos safe = null;

         for (int y = 0; y <= 8; y++) {
            BlockPos q = desired.above(y);
            if (target.getBlockState(q).isAir() && target.getBlockState(q.above()).isAir() && target.getBlockState(q.below()).isSolid()) {
               safe = q;
               break;
            }
         }

         if (safe == null) {
            safe = target.getSharedSpawnPos();
         }

         p.fallDistance = 0.0F;
         p.setDeltaMovement(Vec3.ZERO);
         p.clearFire();
         if (defeated) {
            p.setHealth(Math.max(1.0F, Math.min(p.getHealth(), p.getMaxHealth())));
         }

         p.teleportTo(target, (double)safe.getX() + 0.5, (double)safe.getY(), (double)safe.getZ() + 0.5, p.getYRot(), 0.0F);
         t = CultivationFoundation.data(p);
         t.remove("TrialReturn");
         CultivationFoundation.save(p, t);
      }

      p.sendSystemMessage(Component.translatable("trial.xiuxian.finished", s == null ? 0 : s.passed));
      Cultivation.sync(p);
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void death(LivingDeathEvent e) {
      if (e.getEntity() instanceof ServerPlayer p && running(p)) {
         e.setCanceled(true);
         p.setHealth(1.0F);
         finish(p, true);
         return;
      }

      if (e.getEntity().getPersistentData().hasUUID("TrialOwner") && e.getEntity().level() instanceof ServerLevel l) {
         ServerPlayer p = l.getServer().getPlayerList().getPlayer(e.getEntity().getPersistentData().getUUID("TrialOwner"));
         if (p != null) {
            complete(p, e.getEntity());
         }
      }
   }

   @SubscribeEvent
   public static void drops(LivingDropsEvent e) {
      if (e.getEntity().getPersistentData().hasUUID("TrialOwner")) {
         e.getDrops().clear();
      }
   }

   @SubscribeEvent
   public static void xp(LivingExperienceDropEvent e) {
      if (e.getEntity().getPersistentData().hasUUID("TrialOwner")) {
         e.setDroppedExperience(0);
      }
   }

   @SubscribeEvent
   public static void hurt(LivingHurtEvent e) {
      LivingEntity target = e.getEntity();
      Entity attacker = e.getSource().getEntity();
      if (target.getPersistentData().hasUUID("TrialOwner")) {
         UUID owner = target.getPersistentData().getUUID("TrialOwner");
         if (attacker instanceof Player p && !owner.equals(p.getUUID())) {
            e.setCanceled(true);
         }
      }

      if (target instanceof ServerPlayer p && running(p) && attacker instanceof Player other && other != p) {
         e.setCanceled(true);
      }

      if (target instanceof ServerPlayer p
         && running(p)
         && attacker != null
         && attacker.getPersistentData().hasUUID("TrialOwner")
         && !attacker.getPersistentData().getUUID("TrialOwner").equals(p.getUUID())) {
         e.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent e) {
      if (e.phase == Phase.END && e.player instanceof ServerPlayer p && running(p)) {
         SwordTrials.Session s = SESSIONS.get(p.getUUID());
         if (!p.level().dimension().equals(DIMENSION) || p.getY() < 65.0 || p.position().distanceToSqr(s.center.getCenter()) > 2025.0) {
            finish(p, true);
         } else if (p.tickCount % 20 == 0 && !allowed(p, SectData.get(p.getServer()).find(s.sect))) {
            finish(p, false);
         } else if (s.enemy != null && p.tickCount % 40 == 0 && p.serverLevel().getEntity(s.enemy) == null) {
            finish(p, false);
         }
      }
   }

   @SubscribeEvent
   public static void login(PlayerLoggedInEvent e) {
      if (e.getEntity() instanceof ServerPlayer p) {
         if (CultivationFoundation.data(p).contains("TrialReturn")) {
            finish(p, false);
         } else if (p.level().dimension().equals(DIMENSION)) {
            ServerLevel l = p.getServer().overworld();
            BlockPos q = l.getSharedSpawnPos();
            p.teleportTo(l, (double)q.getX() + 0.5, (double)q.getY(), (double)q.getZ() + 0.5, 0.0F, 0.0F);
         }
      }
   }

   @SubscribeEvent
   public static void logout(PlayerLoggedOutEvent e) {
      if (e.getEntity() instanceof ServerPlayer p) {
         RECEPTIONS.remove(p.getUUID());
         SwordTrials.Session s = SESSIONS.remove(p.getUUID());
         if (s != null) {
            ServerLevel realm = p.getServer().getLevel(DIMENSION);
            if (realm != null) {
               clearEnemies(realm, p.getUUID(), s.center);
            }
         }
      }
   }

   @SubscribeEvent
   public static void stopping(ServerStoppedEvent e) {
      SESSIONS.clear();
      RECEPTIONS.clear();
   }

   @SubscribeEvent
   public static void breakBlock(BreakEvent e) {
      if (e.getLevel() instanceof ServerLevel l && l.dimension().equals(DIMENSION) && !e.getPlayer().isCreative()) {
         e.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void place(EntityPlaceEvent e) {
      if (e.getLevel() instanceof ServerLevel l && l.dimension().equals(DIMENSION)) {
         e.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void explode(Detonate e) {
      if (e.getLevel().dimension().equals(DIMENSION)) {
         e.getAffectedBlocks().clear();
      }
   }

   @SubscribeEvent
   public static void grief(EntityMobGriefingEvent e) {
      if (e.getEntity().level().dimension().equals(DIMENSION)) {
         e.setResult(Result.DENY);
      }
   }

   public static void network() {
      Cultivation.CHANNEL
         .messageBuilder(SwordTrials.View.class, 16, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> b.writeNbt(m.data))
         .decoder(b -> new SwordTrials.View(b.readNbt()))
         .consumerMainThread((m, c) -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TrialScreen.open(m.data));
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL
         .messageBuilder(SwordTrials.Action.class, 17, NetworkDirection.PLAY_TO_SERVER)
         .encoder((m, b) -> b.writeUtf(m.action, 16))
         .decoder(b -> new SwordTrials.Action(b.readUtf(16)))
         .consumerMainThread((m, c) -> {
            ServerPlayer p = c.get().getSender();
            if (p != null) {
               String var3 = m.action;
               switch (var3) {
                  case "enter":
                     if (!enterFromDeacon(p)) {
                        open(p, receptionSect(p));
                     }
                     break;
                  case "next":
                     next(p);
                     break;
                  case "exit":
                     if (running(p)) {
                        finish(p, false);
                     }
                     break;
                  case "view":
                     SwordTrials.Session session = SESSIONS.get(p.getUUID());
                     if (session != null) {
                        open(p, SectData.get(p.getServer()).find(session.sect));
                     }
               }
            }

            c.get().setPacketHandled(true);
         })
         .add();
   }

   private SwordTrials() {
   }

   public static record Action(String action) {
   }

   public static class Gate extends Block {
      Gate() {
         super(Properties.copy(Blocks.END_PORTAL_FRAME).strength(4.0F).noCollission().lightLevel(s -> 10));
      }

      @Override
      public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand h, BlockHitResult hit) {
         if (p instanceof ServerPlayer player) {
            if (l.dimension().equals(SwordTrials.DIMENSION)) {
               SwordTrials.Session session = SwordTrials.SESSIONS.get(player.getUUID());
               if (session != null) {
                  SwordTrials.open(player, SectData.get(player.getServer()).find(session.sect));
               }
            } else {
               player.displayClientMessage(Component.translatable("trial.xiuxian.deacon_hint"), true);
            }
         }

         return InteractionResult.sidedSuccess(l.isClientSide);
      }

      @Override
      public void onRemove(BlockState old, Level level, BlockPos pos, BlockState next, boolean moving) {
         if (!old.is(next.getBlock())) {
            SectEvents.removed(level, pos, old.getBlock());
         }

         super.onRemove(old, level, pos, next, moving);
      }

      @Override
      public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
         l.addParticle(ParticleTypes.END_ROD, (double)p.getX() + r.nextDouble(), (double)p.getY() + r.nextDouble(), (double)p.getZ() + 0.5, 0.0, 0.02, 0.0);
      }
   }

   private static record Reception(UUID deacon, UUID sect, ResourceKey<Level> dimension) {
   }

   static class Session {
      final UUID sect;
      final String manual;
      final BlockPos center;
      final ServerLevel origin;
      final Vec3 back;
      int passed;
      UUID enemy;
      boolean defeated;

      Session(UUID sect, String manual, BlockPos center, ServerLevel origin, Vec3 back) {
         this.sect = sect;
         this.manual = manual;
         this.center = center;
         this.origin = origin;
         this.back = back;
      }
   }

   public static class TrialSlots extends SavedData {
      int next;
      final Map<UUID, Integer> assigned = new HashMap<>();

      int allocate(UUID player) {
         return this.assigned.computeIfAbsent(player, k -> {
            this.setDirty();
            return this.next++;
         });
      }

      @Override
      public CompoundTag save(CompoundTag t) {
         t.putInt("Next", this.next);
         CompoundTag map = new CompoundTag();
         this.assigned.forEach((id, slot) -> map.putInt(id.toString(), slot));
         t.put("Slots", map);
         return t;
      }

      static SwordTrials.TrialSlots load(CompoundTag t) {
         SwordTrials.TrialSlots s = new SwordTrials.TrialSlots();
         s.next = t.getInt("Next");
         CompoundTag map = t.getCompound("Slots");

         for (String id : map.getAllKeys()) {
            s.assigned.put(UUID.fromString(id), map.getInt(id));
         }

         return s;
      }
   }

   public static record View(CompoundTag data) {
   }
}
