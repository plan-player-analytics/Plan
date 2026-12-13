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
package net.playeranalytics.extension.superiorskyblock;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.djrapitops.plan.extension.DataExtension;
import com.djrapitops.plan.extension.NotReadyException;

import java.util.Optional;

/**
 * Factory for the SuperiorSkyblock2 DataExtension.
 * <p>
 * SuperiorSkyblock2 is only available on Bukkit based servers, so availability is
 * checked by looking for its API class and its plugin instance without loading
 * the extension class itself.
 */
public class SuperiorSkyblock2ExtensionFactory {

    public boolean isAvailable() {
        try {
            Class.forName("com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI");
            return SuperiorSkyblockAPI.getSuperiorSkyblock() != null;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    public Optional<DataExtension> createExtension() {
        if (!isAvailable()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new SuperiorSkyblock2Extension());
        } catch (NotReadyException e) {
            // SuperiorSkyblock2 is not (fully) available yet.
            return Optional.empty();
        }
    }
}
