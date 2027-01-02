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
package com.djrapitops.plan.commands.use;

import cn.nukkit.command.PluginCommand;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.command.data.CommandParameter;

/**
 * Nukkit counterpart of tab completion: the client completes from the parameters the server declares.
 */
public class NukkitCommandParameters {

    private NukkitCommandParameters() {
        /* Static method class */
    }

    public static void apply(PluginCommand<?> command, Subcommand root) {
        if (!(root instanceof CommandWithSubcommands withSubcommands)) return;

        command.getCommandParameters().clear();
        for (Subcommand subcommand : withSubcommands.getSubcommands()) {
            String alias = subcommand.getPrimaryAlias();
            CommandParameter literal = CommandParameter.newEnum("plan-" + alias, new String[]{alias});
            command.getCommandParameters().put(alias, subcommand.getArguments().isEmpty()
                    ? new CommandParameter[]{literal}
                    : new CommandParameter[]{literal, argument(alias)});
        }
        // Keeps any other input (other aliases, extra arguments) valid
        command.getCommandParameters().put("default",
                new CommandParameter[]{CommandParameter.newType("args", true, CommandParamType.RAWTEXT)});
    }

    private static CommandParameter argument(String subcommand) {
        return "player".equals(subcommand)
                ? CommandParameter.newType("player", true, CommandParamType.TARGET)
                : CommandParameter.newType("argument", true, CommandParamType.RAWTEXT);
    }
}
