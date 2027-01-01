package dev.xiuxian;

import java.util.Locale;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

public final class SectNetwork {
   public static void register() {
      Cultivation.CHANNEL
         .messageBuilder(SectNetwork.State.class, 11, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> b.writeUtf(m.name, 128))
         .decoder(b -> new SectNetwork.State(b.readUtf(128)))
         .consumerMainThread((m, c) -> {
            ClientState.sectName = m.name;
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL
         .messageBuilder(SectNetwork.View.class, 12, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> b.writeNbt(m.data))
         .decoder(b -> new SectNetwork.View(b.readNbt()))
         .consumerMainThread((m, c) -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SectScreen.show(m.data));
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL
         .messageBuilder(SectNetwork.QuestView.class, 21, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> b.writeNbt(m.data))
         .decoder(b -> new SectNetwork.QuestView(b.readNbt()))
         .consumerMainThread((m, c) -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SectQuestScreen.show(m.data));
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL
         .messageBuilder(SectNetwork.RecycleView.class, 22, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> b.writeNbt(m.data))
         .decoder(b -> new SectNetwork.RecycleView(b.readNbt()))
         .consumerMainThread((m, c) -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SectRecycleScreen.show(m.data));
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL
         .messageBuilder(SectNetwork.MerchantView.class, 23, NetworkDirection.PLAY_TO_CLIENT)
         .encoder((m, b) -> b.writeNbt(m.data))
         .decoder(b -> new SectNetwork.MerchantView(b.readNbt()))
         .consumerMainThread((m, c) -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SpiritMerchantScreen.show(m.data));
            c.get().setPacketHandled(true);
         })
         .add();
      Cultivation.CHANNEL.messageBuilder(SectNetwork.Action.class, 13, NetworkDirection.PLAY_TO_SERVER).encoder((m, b) -> {
         b.writeVarInt(m.entity);
         b.writeUtf(m.action, 128);
      }).decoder(b -> new SectNetwork.Action(b.readVarInt(), b.readUtf(128))).consumerMainThread((m, c) -> {
         ServerPlayer p = c.get().getSender();
         if (p != null) {
            act(p, m);
         }

         c.get().setPacketHandled(true);
      }).add();
   }

   public static void sync(ServerPlayer player) {
      SectData.Sect sect = SectData.get(player.getServer()).find(SectMembership.current(player));
      Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SectNetwork.State(sect == null ? "" : sect.name));
   }

   static SectRole role(LivingEntity npc) {
      return npc instanceof SectDisciple disciple ? disciple.role() : null;
   }

   static boolean trader(LivingEntity npc) {
      boolean var10000;
      if (npc instanceof SectCultivator cultivator) {
         var10000 = cultivator.slot() == 1;
      } else {
         if (npc instanceof SectDisciple disciple
            && !disciple.isBaby()
            && disciple.getVillagerData().getProfession() != VillagerProfession.NONE
            && disciple.getVillagerData().getProfession() != VillagerProfession.NITWIT) {
            return true;
         }

         var10000 = false;
      }

      return var10000;
   }

   static boolean atHome(LivingEntity npc, SectData.Sect sect) {
      return sect.anchor != null
         && sect.context.dimension().equals(npc.level().dimension().location().toString())
         && npc.position().distanceToSqr(sect.anchor.getCenter()) <= 36864.0;
   }

   static void open(ServerPlayer player, LivingEntity npc, boolean market) {
      if (npc instanceof SectMember member && member.sect() != null && npc.isAlive() && !(npc.distanceToSqr(player) > 64.0)) {
         SectData.Sect sect = member.sect();
         if (atHome(npc, sect)) {
            if (!sect.initialized) {
               player.displayClientMessage(Component.translatable("sect.xiuxian.loading"), true);
            } else {
               SectData.Account account = sect.account(player.getUUID());
               if (account.enemy) {
                  player.displayClientMessage(Component.translatable("sect.xiuxian.enemy"), true);
               } else {
                  boolean var10000;
                  label92: {
                     if (npc instanceof SectCultivator cultivator && cultivator.slot() == 1) {
                        var10000 = true;
                        break label92;
                     }

                     var10000 = false;
                  }

                  boolean deacon = var10000;
                  market = market && trader(npc);
                  CompoundTag data = new CompoundTag();
                  data.putInt("Npc", npc.getId());
                  data.putString("Name", sect.name);
                  data.putString("Manual", ManualDefinition.find(sect.manual).name());
                  data.putInt("Relation", account.relation);
                  SectData.Sect currentSect = SectData.get(player.getServer()).find(SectMembership.current(player));
                  data.putString("CurrentName", currentSect == null ? "" : currentSect.name);
                  data.putBoolean("Current", sect.context.id().equals(SectMembership.current(player)));
                  data.putBoolean("Deacon", deacon);
                  data.putBoolean("Quests", deacon && sect.context.id().equals(SectMembership.current(player)));
                  data.putBoolean("Recycler", deacon && sect.context.id().equals(SectMembership.current(player)));
                  data.putBoolean("Trial", deacon && SwordTrials.compatible(sect));
                  data.putBoolean("Market", market);
                  data.putBoolean("Trader", trader(npc));
                  data.putInt("Contribution", account.contribution);
                  data.putInt("X", sect.context.startX() * 16);
                  data.putInt("Z", sect.context.startZ() * 16);
                  ManualDefinition manual = ManualDefinition.find(sect.manual);
                  data.putBoolean("Compatible", !manual.foundation() || manual.sword() || CultivationFoundation.roots(player).containsAll(manual.elements()));
                  data.putString("Roots", String.join("、", manual.elements()));
                  if (SectMembership.current(player) != null) {
                     SectMembership.current(player);
                  } else {
                     SectMembership.last(player);
                  }

                  data.putInt("Fee", 0);
                  data.putInt("Unclaimed", Math.max(0, Cultivation.progress(player).level() - account.claimedLevel));
                  if (market) {
                     ListTag rows = new ListTag();

                     for (SectMarket.Offer offer : SectMarket.visible(sect, role(npc))) {
                        CompoundTag row = new CompoundTag();
                        row.putString("Id", offer.id());
                        row.put("Item", offer.stack().save(new CompoundTag()));
                        row.putBoolean("Sale", offer.sale());
                        row.putInt("Price", offer.price(player, sect));
                        row.putInt("Remaining", SectMarket.remaining(player, sect, offer));
                        rows.add(row);
                     }

                     data.put("Rows", rows);
                  }

                  Cultivation.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SectNetwork.View(data));
               }
            }
         }
      }
   }

   private static void act(ServerPlayer player, SectNetwork.Action action) {
      if (player.serverLevel().getEntity(action.entity) instanceof SpiritMerchant merchant) {
         if (merchant.isAlive() && merchant.distanceToSqr(player) <= 64.0) {
            SpiritMerchantTrade.act(player, merchant, action.action);
         }
      } else {
         if (player.serverLevel().getEntity(action.entity) instanceof LivingEntity npc
            && npc instanceof SectMember member
            && member.sect() != null
            && npc.isAlive()
            && !(npc.distanceToSqr(player) > 64.0)) {
            SectData.Sect sect = member.sect();
            if (atHome(npc, sect) && sect.initialized) {
               if (sect.account(player.getUUID()).enemy) {
                  player.displayClientMessage(Component.translatable("sect.xiuxian.enemy"), true);
               } else {
                  boolean var10000;
                  label121: {
                     if (npc instanceof SectCultivator cultivator && cultivator.slot() == 1) {
                        var10000 = true;
                        break label121;
                     }

                     var10000 = false;
                  }

                  boolean deacon = var10000;
                  if (deacon && action.action.equals("quests")) {
                     SectQuests.open(player, npc, sect);
                  } else if (deacon && action.action.startsWith("quest:")) {
                     SectQuests.act(player, npc, sect, action.action.substring(6));
                  } else if (deacon && action.action.equals("recycle")) {
                     SectRecycling.open(player, npc, sect);
                  } else if (deacon && action.action.equals("recycle_back")) {
                     open(player, npc, false);
                  } else if (deacon && action.action.startsWith("recycle:")) {
                     SectRecycling.act(player, npc, sect, action.action.substring(8));
                  } else if (action.action.equals("market")) {
                     if (trader(npc)) {
                        open(player, npc, true);
                     }
                  } else if (action.action.equals("back")) {
                     open(player, npc, npc instanceof SectDisciple);
                  } else if (action.action.startsWith("trade:")) {
                     if (trader(npc)) {
                        boolean success = SectMarket.trade(player, sect, role(npc), action.action.substring(6));
                        if (!success) {
                           player.displayClientMessage(Component.translatable("sect.xiuxian.trade_failed"), true);
                        }

                        open(player, npc, true);
                     }
                  } else if (deacon && action.action.equals("trial")) {
                     SwordTrials.openFromDeacon(player, (SectCultivator)npc);
                  } else if (deacon) {
                     String var7 = action.action;

                     boolean firstVisit=SectMembership.current(player)==null&&SectMembership.last(player)==null;
                     SectMembership.Result result = switch (var7) {
                        case "join" -> SectMembership.join(player, sect);
                        case "leave" -> SectMembership.member(player, sect.context.id()) ? SectMembership.leave(player) : SectMembership.Result.EMPTY;
                        case "claim" -> SectMembership.claim(player, sect);
                        default -> null;
                     };
                     if (result != null) {
                        player.sendSystemMessage(
                           Component.translatable(
                              "sect.xiuxian.result." + result.name().toLowerCase(Locale.ROOT), sect.name, ManualDefinition.find(sect.manual).name()
                           )
                        );
                        if (result == SectMembership.Result.JOINED) {
                           player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
                           player.serverLevel()
                              .sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 16, 0.5, 0.5, 0.5, 0.0);
                        }

                        if(result==SectMembership.Result.JOINED&&firstVisit)MeridianMenu.open(player,true);
                        else open(player, npc, false);
                     }
                  }
               }
            }
         }
      }
   }

   private SectNetwork() {
   }

   public static record Action(int entity, String action) {
   }

   public static record MerchantView(CompoundTag data) {
   }

   public static record QuestView(CompoundTag data) {
   }

   public static record RecycleView(CompoundTag data) {
   }

   public static record State(String name) {
   }

   public static record View(CompoundTag data) {
   }
}
