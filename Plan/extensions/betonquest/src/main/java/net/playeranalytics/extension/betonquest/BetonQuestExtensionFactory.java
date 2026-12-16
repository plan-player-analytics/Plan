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
package net.playeranalytics.extension.betonquest;

import com.djrapitops.plan.extension.DataExtension;
import org.betonquest.betonquest.api.BetonQuestApiService;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

public class BetonQuestExtensionFactory {

    public Optional<DataExtension> createExtension() {
        if (!isAvailable("org.betonquest.betonquest.api.BetonQuestApiService")) {
            return Optional.empty();
        }

        Plugin betonQuest = Bukkit.getPluginManager().getPlugin("BetonQuest");
        if (betonQuest == null || !betonQuest.isEnabled()) {
            return Optional.empty();
        }

        return BetonQuestApiService.get()
                .map(service -> new BetonQuestExtension(service.api(betonQuest)));
    }

    private boolean isAvailable(String className) {
        try {
            Class.forName(className, false, getClass().getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
