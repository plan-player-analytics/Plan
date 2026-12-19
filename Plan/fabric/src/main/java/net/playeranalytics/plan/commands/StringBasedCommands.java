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

import com.djrapitops.plan.commands.use.CMDSender;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import static net.fabricmc.fabric.api.permission.v1.PermissionContext.COMMAND_SOURCE_STACK;
import static net.fabricmc.fabric.api.permission.v1.PermissionPredicates.custom;
import static net.minecraft.commands.arguments.StringArgument.greedyString;
import static net.minecraft.commands.suggestions.SuggestionProviders.serverOnly;

class StringBasedCommands implements FabricCommandBuilder {
    @Override
    public boolean requiresPlanCommandContext() {
        return false;
    }

    @Override
    public void register(CommandDispatcher<CommandSourceStack> dispatcher, FabricCommandManager manager) {
        var plan = Commands.literal("plan");
        plan.requires(custom(context -> {
            CommandSourceStack source = context.get(COMMAND_SOURCE_STACK);
            return source != null && manager.canUse((CMDSender) source);
        }, false));
        var arguments = Commands.argument("arguments", greedyString())
                .suggests(serverOnly((server, context, builder) -> {
                    if (context.getSource().entity() instanceof ServerPlayer player) {
                        return manager.suggest((CMDSender) player.createCommandSourceStack(), builder);
                    }
                    return builder.buildFuture();
                }));
        dispatcher.register(plan
                .executes(context -> manager.execute(context.getSource(), ""))
                .then(arguments.executes(context -> manager.execute(context.getSource(), context.getArgument("arguments", String.class)))));
    }
}
