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

import com.djrapitops.plan.commands.use.CommandWithSubcommands;
import com.djrapitops.plan.commands.use.Subcommand;
import com.djrapitops.plan.exceptions.EnableException;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;

class BrigadierBasedCommands implements FabricCommandBuilder {
    @Override
    public boolean requiresPlanCommandContext() {
        return true;
    }

    @Override
    public void register(CommandDispatcher<CommandSourceStack> dispatcher, FabricCommandManager manager) {
        var command = manager.getCommand();
        if (command == null) throw new EnableException("Failed to register /plan command");

        LiteralArgumentBuilder<CommandSourceStack> rootBuilder = manager.buildCommand(command, command.getPrimaryAlias());
        if (command instanceof CommandWithSubcommands withSubcommands) {
            for (Subcommand cmd : withSubcommands.getSubcommands()) {
                registerChild(cmd, rootBuilder, manager);
            }
        }
        dispatcher.register(rootBuilder);
    }


    void registerChild(Subcommand subcommand, ArgumentBuilder<CommandSourceStack, ?> parent, FabricCommandManager manager) {
        for (String alias : subcommand.getAliases()) {
            LiteralArgumentBuilder<CommandSourceStack> argumentBuilder = manager.buildCommand(subcommand, alias);
            if (subcommand instanceof CommandWithSubcommands withSubcommands) {
                for (Subcommand cmd : withSubcommands.getSubcommands()) {
                    registerChild(cmd, argumentBuilder, manager);
                }
            }
            parent.then(argumentBuilder);
        }
    }
}
