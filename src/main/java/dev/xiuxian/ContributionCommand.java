package dev.xiuxian;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "xiuxian"
)
public final class ContributionCommand {
   @SubscribeEvent
   public static void register(RegisterCommandsEvent event) {
      event.getDispatcher()
         .register(
            (LiteralArgumentBuilder)Commands.literal("xiuxian")
               .then(
                  ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("contribution")
                              .executes(context -> querySelf((CommandSourceStack)context.getSource())))
                           .then(
                              ((LiteralArgumentBuilder)Commands.literal("add").requires(source -> source.hasPermission(2)))
                                 .then(
                                    Commands.argument("targets", EntityArgument.players())
                                       .then(
                                          Commands.argument("amount", IntegerArgumentType.integer(0, 1000000000))
                                             .executes(
                                                context -> add(
                                                      (CommandSourceStack)context.getSource(),
                                                      EntityArgument.getPlayers(context, "targets"),
                                                      IntegerArgumentType.getInteger(context, "amount")
                                                   )
                                             )
                                       )
                                 )
                           ))
                        .then(
                           ((LiteralArgumentBuilder)Commands.literal("set").requires(source -> source.hasPermission(2)))
                              .then(
                                 Commands.argument("targets", EntityArgument.players())
                                    .then(
                                       Commands.argument("amount", IntegerArgumentType.integer(0, 1000000000))
                                          .executes(
                                             context -> set(
                                                   (CommandSourceStack)context.getSource(),
                                                   EntityArgument.getPlayers(context, "targets"),
                                                   IntegerArgumentType.getInteger(context, "amount")
                                                )
                                          )
                                    )
                              )
                        ))
                     .then(
                        ((RequiredArgumentBuilder)((RequiredArgumentBuilder)Commands.argument("targets", EntityArgument.players())
                                 .requires(source -> source.hasPermission(2)))
                              .executes(context -> queryTargets((CommandSourceStack)context.getSource(), EntityArgument.getPlayers(context, "targets"))))
                           .then(
                              Commands.argument("amount", IntegerArgumentType.integer(0, 1000000000))
                                 .executes(
                                    context -> add(
                                          (CommandSourceStack)context.getSource(),
                                          EntityArgument.getPlayers(context, "targets"),
                                          IntegerArgumentType.getInteger(context, "amount")
                                       )
                                 )
                           )
                     )
               )
         );
   }

   private static int querySelf(CommandSourceStack source) {
      if (source.getEntity() instanceof ServerPlayer player) {
         return query(source, player);
      } else {
         source.sendFailure(Component.translatable("command.xiuxian.contribution.players_only"));
         return 0;
      }
   }

   private static int queryTargets(CommandSourceStack source, Collection<ServerPlayer> targets) {
      int found = 0;

      for (ServerPlayer target : targets) {
         found += query(source, target);
      }

      return found;
   }

   private static int query(CommandSourceStack source, ServerPlayer target) {
      SectMembership.ContributionView view = SectMembership.contribution(source.getServer(), target);
      if (view == null) {
         source.sendFailure(Component.translatable("command.xiuxian.contribution.no_sect", target.getDisplayName()));
         return 0;
      } else {
         Component message = target == source.getEntity()
            ? Component.translatable("command.xiuxian.contribution.self", view.sect().name, view.contribution())
            : Component.translatable("command.xiuxian.contribution.other", target.getDisplayName(), view.sect().name, view.contribution());
         source.sendSuccess(() -> message, false);
         return 1;
      }
   }

   static int add(CommandSourceStack source, Collection<ServerPlayer> targets, int amount) {
      int changed = 0;

      for (ServerPlayer target : targets) {
         SectMembership.ContributionView view = SectMembership.contribution(source.getServer(), target);
         if (view == null) {
            source.sendFailure(Component.translatable("command.xiuxian.contribution.target_missing", target.getDisplayName()));
         } else {
            int now = (int)Math.min(2147483647L, (long)view.contribution() + (long)amount);
            view.account().contribution = now;
            SectData.get(source.getServer()).setDirty();
            Component message = Component.translatable("command.xiuxian.contribution.added", target.getDisplayName(), view.sect().name, amount, now);
            source.sendSuccess(() -> message, true);
            target.sendSystemMessage(message);
            changed++;
         }
      }

      return changed;
   }

   static int set(CommandSourceStack source, Collection<ServerPlayer> targets, int amount) {
      int changed = 0;

      for (ServerPlayer target : targets) {
         SectMembership.ContributionView view = SectMembership.contribution(source.getServer(), target);
         if (view == null) {
            source.sendFailure(Component.translatable("command.xiuxian.contribution.target_missing", target.getDisplayName()));
         } else {
            view.account().contribution = amount;
            SectData.get(source.getServer()).setDirty();
            Component message = Component.translatable("command.xiuxian.contribution.set", target.getDisplayName(), view.sect().name, amount);
            source.sendSuccess(() -> message, true);
            target.sendSystemMessage(message);
            changed++;
         }
      }

      return changed;
   }

   private ContributionCommand() {
   }
}
