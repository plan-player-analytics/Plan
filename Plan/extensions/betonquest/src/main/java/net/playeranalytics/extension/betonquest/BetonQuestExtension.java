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

import com.djrapitops.plan.extension.CallEvents;
import com.djrapitops.plan.extension.DataExtension;
import com.djrapitops.plan.extension.annotation.PluginInfo;
import com.djrapitops.plan.extension.annotation.Tab;
import com.djrapitops.plan.extension.annotation.TabInfo;
import com.djrapitops.plan.extension.annotation.TableProvider;
import com.djrapitops.plan.extension.icon.Color;
import com.djrapitops.plan.extension.icon.Icon;
import com.djrapitops.plan.extension.table.Table;
import org.betonquest.betonquest.api.BetonQuestApi;
import org.betonquest.betonquest.api.data.PersistentDataHolder;
import org.betonquest.betonquest.api.profile.Profile;
import org.bukkit.Bukkit;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;

@PluginInfo(name = "BetonQuest", iconName = "book", color = Color.LIGHT_GREEN)
@TabInfo(tab = "Points", iconName = "star", elementOrder = {})
@TabInfo(tab = "Tags", iconName = "tag", elementOrder = {})
public class BetonQuestExtension implements DataExtension {

    private final BetonQuestApi api;
    private final Function<UUID, Profile> profileLookup;

    BetonQuestExtension(BetonQuestApi api) {
        this(api, playerUUID -> api.profiles().getProfile(Bukkit.getOfflinePlayer(playerUUID)));
    }

    BetonQuestExtension(BetonQuestApi api, Function<UUID, Profile> profileLookup) {
        this.api = api;
        this.profileLookup = profileLookup;
    }

    @Override
    public CallEvents[] callExtensionMethodsOn() {
        return new CallEvents[]{
                CallEvents.PLAYER_JOIN,
                CallEvents.PLAYER_LEAVE,
                CallEvents.PLAYER_PERIODICAL,
                CallEvents.SERVER_EXTENSION_REGISTER,
                CallEvents.SERVER_PERIODICAL
        };
    }

    @TableProvider(tableColor = Color.LIGHT_GREEN)
    @Tab("Points")
    public Table playerPoints(UUID playerUUID) {
        return pointsTable(api.persistence().of(profileLookup.apply(playerUUID)));
    }

    @TableProvider(tableColor = Color.LIGHT_GREEN)
    @Tab("Tags")
    public Table playerTags(UUID playerUUID) {
        return tagsTable(api.persistence().of(profileLookup.apply(playerUUID)));
    }

    @TableProvider(tableColor = Color.LIGHT_GREEN)
    @Tab("Points")
    public Table globalPoints() {
        return pointsTable(api.persistence().global());
    }

    @TableProvider(tableColor = Color.LIGHT_GREEN)
    @Tab("Tags")
    public Table globalTags() {
        return tagsTable(api.persistence().global());
    }

    private Table pointsTable(PersistentDataHolder data) {
        Table.Factory table = Table.builder()
                .columnOne("Category", Icon.called("star").build())
                .columnTwo("Points", Icon.called("hashtag").build());

        Map<String, Integer> points = new TreeMap<>(data.points().get());
        points.forEach((category, value) -> table.addRow(category, value));
        return table.build();
    }

    private Table tagsTable(PersistentDataHolder data) {
        Table.Factory table = Table.builder()
                .columnOne("Tag", Icon.called("tag").build());

        Set<String> tags = new TreeSet<>(data.tags().get());
        tags.forEach(tag -> table.addRow(tag));
        return table.build();
    }
}
