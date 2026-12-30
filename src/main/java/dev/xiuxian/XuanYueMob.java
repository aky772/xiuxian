package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public class XuanYueMob extends QinglanMob {
   private int room = -1;
   private String group = "";

   public XuanYueMob(EntityType<? extends XuanYueMob> type, Level l, QinglanMob.Kind kind) {
      super(type, l, kind);
   }

   void initialize(int room, String group, BlockPos home) {
      this.room = room;
      this.group = group;
      this.bind(home);
      this.setCustomName(this.getName().copy().append(" · ").append(Component.translatable("realm.xiuxian.foundation_" + this.kind.realm)));
      this.setCustomNameVisible(true);
   }

   @Override
   void applyStats(boolean heal) {
      float hp = this.getHealth();
      super.applyStats(heal);
      if (this.kind == QinglanMob.Kind.SWORD) {
         this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(480.0 * QinglanEncounters.HEALTH.get());
         this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(18.0 * QinglanEncounters.DAMAGE.get());
         this.setHealth(heal ? this.getMaxHealth() : Math.min(hp, this.getMaxHealth()));
      }
   }

   @Override
   public void die(DamageSource source) {
      super.die(source);
      if (this.dead && this.level() instanceof ServerLevel l && this.room >= 0) {
         XuanYueDungeon.killed(l, this.room, this.group, this.getUUID());
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag t) {
      super.addAdditionalSaveData(t);
      t.putInt("DungeonRoom", this.room);
      t.putString("DungeonGroup", this.group);
   }

   @Override
   public void readAdditionalSaveData(CompoundTag t) {
      super.readAdditionalSaveData(t);
      this.room = t.contains("DungeonRoom") ? t.getInt("DungeonRoom") : -1;
      this.group = t.getString("DungeonGroup");
   }
}
