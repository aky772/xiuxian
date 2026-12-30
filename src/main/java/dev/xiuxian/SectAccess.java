package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class SectAccess {
   static boolean owned(Level level, BlockPos pos) {
      if (level instanceof ServerLevel server && SectData.get(server).property(server, pos) != null) {
         return true;
      }

      return false;
   }

   public static boolean canUse(Player player, Level level, BlockPos pos) {
      if (!(level instanceof ServerLevel server)) {
         return true;
      } else {
         SectData.Property property = SectData.get(server).property(server, pos);
         return property == null || player.hasPermissions(2) || SectMembership.member(player, property.sect());
      }
   }

   static boolean canHarvest(Player player, ServerLevel level, BlockPos crop) {
      SectData.Property p = SectData.get(level).property(level, crop.below());
      return p == null || p.kind() != SectData.PropertyKind.FARM || player.hasPermissions(2) || SectMembership.member(player, p.sect());
   }

   static SectData.Sect plate(FormationEntity plate) {
      if (!(plate.getLevel() instanceof ServerLevel level)) {
         return null;
      } else {
         SectData data = SectData.get(level);
         SectData.Property p = data.property(level, plate.getBlockPos());
         SectContext context = SectContext.load(plate.getPersistentData().getCompound("SectContext"));
         if (p != null && p.kind() == SectData.PropertyKind.PLATE && context != null && p.sect().equals(context.id())) {
            SectData.Sect sect = data.find(p.sect());
            return sect != null && sect.initialized ? sect : null;
         } else {
            return null;
         }
      }
   }

   static boolean beneficiary(FormationEntity plate, Player player) {
      SectData.Sect sect = plate(plate);
      return sect == null || SectMembership.member(player, sect.context.id());
   }

   static boolean hostile(SectData.Sect sect, LivingEntity target, long now) {
      if (target instanceof SectMember member && sect.context.id().equals(member.sectId())) {
         return false;
      }

      return target instanceof Player player ? sect.account(player.getUUID()).enemy : target instanceof Enemy && !(target instanceof TamableAnimal);
   }

   private SectAccess() {
   }
}
