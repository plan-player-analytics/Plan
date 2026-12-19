/*
 *  This file is part of Player Analytics (Plan).
 *
 *  Plan is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License v3 as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  Plan is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License
 *  along with Plan. If not, see <https://www.gnu.org/licenses/>.
 */
package net.playeranalytics.plan.commands;

import com.djrapitops.plan.commands.use.Arguments;
import com.djrapitops.plan.commands.use.CMDSender;
import com.djrapitops.plan.commands.use.Subcommand;
import com.djrapitops.plan.utilities.logging.ErrorContext;
import com.djrapitops.plan.utilities.logging.ErrorLogger;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.Permissions;
import net.playeranalytics.plugin.scheduling.RunnableFactory;

import java.util.concurrent.CompletableFuture;

public class FabricCommandManager {

    private final FabricCommandBuilder commandBuilder;
    private CommandDispatcher<CommandSourceStack> dispatcher;
    private PlanCommandContext commandContext;

    private FabricCommandManager(FabricCommandBuilder commandBuilder) {
        this.commandBuilder = commandBuilder;
    }

    public static FabricCommandManager legacy() {
        return new FabricCommandManager(new BrigadierBasedCommands());
    }

    public static FabricCommandManager modern() {
        return new FabricCommandManager(new StringBasedCommands());
    }

    public static boolean checkPermission(CommandSourceStack src, String permission) {
        if (isPermissionsApiAvailable()) {
            return me.lucko.fabric.api.permissions.v0.Permissions.check(src, permission, PermissionLevel.GAMEMASTERS);
        } else if (src.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return true;
        } else {
            return switch (permission) {
                case "plan.player.self", "plan.ingame.self", "plan.register.self", "plan.unregister.self",
                     "plan.json.self" -> true;
                default -> false;
            };
        }
    }

    public static boolean isPermissionsApiAvailable() {
        try {
            Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            return true;
        } catch (ClassNotFoundException _) {
            return false; // not available
        }
    }

    public synchronized void registerDispatcher(CommandDispatcher<CommandSourceStack> dispatcher) {
        this.dispatcher = dispatcher;
        registerCommandsWhenReady();
    }

    public synchronized void registerPlanCommand(Subcommand subcommand, RunnableFactory runnableFactory, ErrorLogger errorLogger) {
        commandContext = new PlanCommandContext(subcommand, runnableFactory, errorLogger);
        if (commandBuilder.requiresPlanCommandContext()) {
            registerCommandsWhenReady();
        }
    }

    private void registerCommandsWhenReady() {
        if (dispatcher == null) return;
        if (commandBuilder.requiresPlanCommandContext() && commandContext == null) return;
        commandBuilder.register(dispatcher, this);
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildCommand(Subcommand subcommand, String alias) {
        RequiredArgumentBuilder<CommandSourceStack, String> arguments = Commands.argument("arguments", StringArgumentType.greedyString());
        arguments = arguments.suggests((context, builder) -> suggest(subcommand, (CMDSender) context.getSource(), builder))
                .executes(ctx -> execute(ctx.getSource(), subcommand, getCommandArguments(ctx)));
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal(alias);
        return builder
                .executes(ctx -> execute(ctx.getSource(), subcommand, getCommandArguments(ctx)))
                .requires(src -> {
                    for (String permission : subcommand.getRequiredPermissions()) {
                        if (!checkPermission(src, permission)) return false;
                    }
                    return true;
                }).then(arguments.executes(ctx -> execute(ctx.getSource(), subcommand, getCommandArguments(ctx))));
    }

    private String getCommandArguments(CommandContext<CommandSourceStack> ctx) {
        try {
            return StringArgumentType.getString(ctx, "arguments");
        } catch (IllegalArgumentException _) {
            return "";
        }
    }

    private int execute(CommandSourceStack source, Subcommand subcommand, String input) {
        if (commandContext == null) return 0;
        commandContext.runnableFactory().create(() -> {
            try {
                subcommand.getExecutor().accept((CMDSender) source, new Arguments(input));
            } catch (IllegalArgumentException e) {
                source.sendFailure(Component.literal(e.getMessage()));
            } catch (Exception e) {
                source.sendFailure(Component.literal("An internal error occurred, see the console for details."));
                commandContext.errorLogger().error(e, ErrorContext.builder()
                        .related(source.getClass())
                        .related(subcommand.getPrimaryAlias() + " " + input)
                        .build());
            }
        }).runTaskAsynchronously();
        return 1;
    }

    int execute(CommandSourceStack source, String input) {
        if (commandContext == null) return 0;
        return execute(source, commandContext.command(), input);
    }

    boolean canUse(CMDSender sender) {
        return commandContext != null && sender.hasAllPermissionsFor(commandContext.command());
    }

    CompletableFuture<Suggestions> suggest(CMDSender sender, SuggestionsBuilder builder) {
        if (commandContext == null || sender.isMissingPermissionsFor(commandContext.command())) {
            return builder.buildFuture();
        }
        String input = builder.getRemaining();
        Arguments arguments = new Arguments(input.split(" ", -1));
        var options = commandContext.command().getArgumentResolver().apply(sender, arguments);
        var token = builder.createOffset(builder.getStart() + input.lastIndexOf(' ') + 1);
        return suggest(options, token);
    }

    private CompletableFuture<Suggestions> suggest(Subcommand subcommand, CMDSender sender, SuggestionsBuilder builder) {
        if (sender.isMissingPermissionsFor(subcommand)) return builder.buildFuture();
        return suggest(subcommand.getArgumentResolver().apply(sender, new Arguments(new String[0])), builder);
    }

    private CompletableFuture<Suggestions> suggest(Iterable<String> options, SuggestionsBuilder builder) {
        String prefix = builder.getRemaining();
        for (String option : options) {
            if (option.regionMatches(true, 0, prefix, 0, prefix.length())) {
                builder.suggest(option);
            }
        }
        return builder.buildFuture();
    }

    public Subcommand getCommand() {
        return commandContext.command();
    }

}
