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
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.Permissions;
import net.playeranalytics.plugin.scheduling.RunnableFactory;

import java.util.concurrent.CompletableFuture;

public class FabricCommandManager {

    private static final boolean HAS_MINECRAFT_STRING_ARGUMENT = hasMinecraftStringArgument();

    private volatile Root root;

    private record Root(Subcommand command, RunnableFactory runnableFactory, ErrorLogger errorLogger) {
    }

    public void registerRoot(Subcommand command, RunnableFactory runnableFactory, ErrorLogger errorLogger) {
        root = new Root(command, runnableFactory, errorLogger);
    }

    // Minecraft 26.4 snapshots the command tree before SERVER_STARTING creates Plan's commands.
    // Register on every dispatcher rebuild and resolve the current Plan command when invoked.
    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> plan = Commands.literal("plan");
        var arguments = HAS_MINECRAFT_STRING_ARGUMENT
                ? ModernCommands.configure(plan, this)
                : LegacyCommands.configure(plan, this);
        dispatcher.register(plan.executes(ctx -> execute(ctx.getSource(), ""))
                .then(arguments.executes(ctx -> execute(ctx.getSource(), ctx.getArgument("arguments", String.class)))));
    }

    // Keep references to types introduced in 26.4 out of classes loaded on older servers.
    private static boolean hasMinecraftStringArgument() {
        try {
            Class.forName("net.minecraft.commands.arguments.StringArgument", false, FabricCommandManager.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    private static final class LegacyCommands {
        static RequiredArgumentBuilder<CommandSourceStack, String> configure(
                LiteralArgumentBuilder<CommandSourceStack> plan, FabricCommandManager manager) {
            plan.requires(source -> manager.canUse((CMDSender) source));
            return Commands.argument("arguments", StringArgumentType.greedyString())
                    .suggests((ctx, builder) -> manager.suggest((CMDSender) ctx.getSource(), builder));
        }
    }

    private static final class ModernCommands {
        static RequiredArgumentBuilder<CommandSourceStack, String> configure(
                LiteralArgumentBuilder<CommandSourceStack> plan, FabricCommandManager manager) {
            plan.requires(PermissionPredicates.custom(context -> {
                CommandSourceStack source = context.get(PermissionContext.COMMAND_SOURCE_STACK);
                return source != null && manager.canUse((CMDSender) source);
            }, false));
            return Commands.argument("arguments", StringArgument.greedyString())
                    .suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> {
                        if (ctx.getSource().entity() instanceof ServerPlayer player) {
                            return manager.suggest((CMDSender) player.createCommandSourceStack(), builder);
                        }
                        return builder.buildFuture();
                    }));
        }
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
        } catch (ClassNotFoundException e) {
            return false; // not available
        }
    }

    boolean canUse(CMDSender sender) {
        Root current = root;
        return current != null && sender.hasAllPermissionsFor(current.command());
    }

    CompletableFuture<Suggestions> suggest(CMDSender sender, SuggestionsBuilder builder) {
        Root current = root;
        if (current == null || sender.isMissingPermissionsFor(current.command())) {
            return builder.buildFuture();
        }
        String input = builder.getRemaining();
        // Preserve the empty argument after a space so Plan filters subcommands by permission.
        Arguments arguments = new Arguments(input.split(" ", -1));
        var options = current.command().getArgumentResolver().apply(sender, arguments);
        var token = builder.createOffset(builder.getStart() + input.lastIndexOf(' ') + 1);
        String prefix = token.getRemaining();
        for (String option : options) {
            if (option.regionMatches(true, 0, prefix, 0, prefix.length())) {
                token.suggest(option);
            }
        }
        return token.buildFuture();
    }

    private int execute(CommandSourceStack source, String input) {
        Root current = root;
        if (current == null) return 0;
        current.runnableFactory().create(() -> {
            try {
                current.command().getExecutor().accept((CMDSender) source, new Arguments(input));
            } catch (IllegalArgumentException e) {
                source.sendFailure(Component.literal(e.getMessage()));
            } catch (Exception e) {
                source.sendFailure(Component.literal("An internal error occurred, see the console for details."));
                current.errorLogger().error(e, ErrorContext.builder()
                        .related(source.getClass())
                        .related(current.command().getPrimaryAlias() + " " + input)
                        .build());
            }
        }).runTaskAsynchronously();
        return 1;
    }
}
