package dev.xiuxian;

import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

public final class SectDisciple extends Villager implements SectMember {
   private static final EntityDataAccessor<Integer> REALM = SynchedEntityData.defineId(SectDisciple.class, EntityDataSerializers.INT);
   private SectContext context;

   public SectDisciple(EntityType<? extends Villager> type, Level level) {
      super(type, level);
      this.setPersistenceRequired();
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(REALM, 0);
   }

   public void initialize(SectContext context) {
      this.context = context;
      if (!this.isBaby() && this.realm() == 0) {
         this.assignRealm();
      }

      this.updateName();
   }

   static int initialRealm(int roll) {
      return roll < 50 ? 1 : (roll < 75 ? 2 : (roll < 90 ? 3 : (roll < 96 ? 4 : (roll < 99 ? 5 : 6))));
   }

   private void assignRealm() {
      this.entityData.set(REALM, initialRealm(new Random(this.getUUID().getMostSignificantBits()).nextInt(100)));
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue((double)(20 + 4 * this.realm()));
      this.setHealth(this.getMaxHealth());
   }

   @Override
   public int realm() {
      return this.entityData.get(REALM);
   }

   @Override
   public UUID sectId() {
      return this.context == null ? null : this.context.id();
   }

   @Override
   public SectData.Sect sect() {
      if (this.level() instanceof ServerLevel server && this.context != null) {
         return SectData.get(server).touch(this.context);
      }

      return null;
   }

   public SectRole role() {
      return SectRole.profession(this.getVillagerData().getProfession());
   }

   private void updateName() {
      SectData.Sect sect = this.sect();
      if (sect != null) {
         this.setCustomName(
            Component.literal(sect.name + " · ")
               .append(Component.translatable(this.role().key()))
               .append(" · ")
               .append(Component.translatable(this.realm() == 0 ? "screen.xiuxian.mortal" : "realm.xiuxian.qi_" + this.realm()))
         );
         this.setCustomNameVisible(true);
      }
   }

   @Override
   protected void customServerAiStep() {
      super.customServerAiStep();
      if (this.context != null) {
         if (!this.isBaby() && this.realm() == 0) {
            this.assignRealm();
         }

         if (this.tickCount % 40 == 0) {
            VillagerProfession mapped = SectContent.mappedProfession(this.getVillagerData().getProfession());
            if (mapped != this.getVillagerData().getProfession()) {
               this.setVillagerData(this.getVillagerData().setProfession(mapped));
               this.refreshBrain((ServerLevel)this.level());
            }

            this.updateName();
            if (!this.isBaby()) {
               this.acquireSectJob();
            }
         }
      }
   }

   boolean acquireSectJob() {
      if (this.level() instanceof ServerLevel server && this.sectId() != null && !this.isBaby() && !this.getBrain().hasMemoryValue(MemoryModuleType.JOB_SITE)) {
         VillagerProfession current = this.getVillagerData().getProfession();
         boolean assigned = current != VillagerProfession.NONE;
         if (assigned && !ForgeRegistries.VILLAGER_PROFESSIONS.getKey(current).getNamespace().equals("xiuxian")) {
            return false;
         }

         PoiManager manager = server.getPoiManager();
         Optional<BlockPos> found = manager.take(
            h -> ForgeRegistries.POI_TYPES.getKey(h.value()).getNamespace().equals("xiuxian") && (!assigned || current.acquirableJobSite().test(h)),
            (h, p) -> {
               SectData.Property prop = SectData.get(server).property(server, p);
               return server.hasChunkAt(p) && prop != null && prop.kind() == SectData.PropertyKind.WORKSTATION && prop.sect().equals(this.sectId());
            },
            this.blockPosition(),
            48
         );
         if (found.isEmpty()) {
            return false;
         }

         BlockPos pos = found.get();
         Holder<PoiType> type = manager.getType(pos).orElseThrow();
         String id = ForgeRegistries.POI_TYPES.getKey(type.value()).getPath();
         if (id.equals("sect_scribe") && this.getRandom().nextBoolean()) {
            id = "sect_librarian";
         }

         String profession = id;
         VillagerProfession job = SectContent.PROFESSIONS
            .getEntries()
            .stream()
            .filter(v -> v.getId().getPath().equals(profession))
            .findFirst()
            .orElseThrow()
            .get();
         this.releasePoi(MemoryModuleType.JOB_SITE);
         this.getBrain().eraseMemory(MemoryModuleType.POTENTIAL_JOB_SITE);
         this.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(server.dimension(), pos));
         this.setVillagerData(this.getVillagerData().setProfession(job));
         this.refreshBrain(server);
         return true;
      }

      return false;
   }

   @Override
   public boolean wantsToSpawnGolem(long time) {
      return false;
   }

   @Override
   public void spawnGolemIfNeeded(ServerLevel level, long time, int count) {
   }

   @Override
   public Villager getBreedOffspring(ServerLevel level, AgeableMob partner) {
      SectDisciple child = SectContent.DISCIPLE.get().create(level);
      if (child != null) {
         child.setAge(-24000);
         child.context = this.context;
         child.setVillagerData(child.getVillagerData().setType(this.getVillagerData().getType()));
      }

      return child;
   }

   @Override
   public InteractionResult mobInteract(Player player, InteractionHand hand) {
      if (player instanceof ServerPlayer server
         && !this.isBaby()
         && this.getVillagerData().getProfession() != VillagerProfession.NONE
         && this.getVillagerData().getProfession() != VillagerProfession.NITWIT) {
         SectNetwork.open(server, this, true);
      }

      return InteractionResult.sidedSuccess(this.level().isClientSide);
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      if (this.context != null) {
         tag.put("SectContext", this.context.save());
      }

      tag.putInt("SectRealm", this.realm());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      this.context = SectContext.load(tag.getCompound("SectContext"));
      this.entityData.set(REALM, Math.max(0, Math.min(6, tag.getInt("SectRealm"))));
      if (this.realm() > 0) {
         this.getAttribute(Attributes.MAX_HEALTH).setBaseValue((double)(20 + 4 * this.realm()));
      }
   }
}
