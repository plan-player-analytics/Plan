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
package com.djrapitops.plan.extension.implementation;

import com.djrapitops.plan.extension.DataExtension;
import com.djrapitops.plan.extension.Group;
import com.djrapitops.plan.extension.annotation.*;
import com.djrapitops.plan.extension.graph.*;
import com.djrapitops.plan.extension.icon.Color;
import com.djrapitops.plan.extension.icon.Icon;
import com.djrapitops.plan.extension.statistic.Flags;
import com.djrapitops.plan.extension.statistic.Statistics;
import com.djrapitops.plan.extension.table.Table;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * @author AuroraLS3
 */
@PluginInfo(name = "ExamplePlugin", color = Color.AMBER)
public class ExampleExtension implements DataExtension {

    @FlagsProvider(text = "Player Flags", tableColor = Color.AMBER)
    public Flags playerFlags(UUID playerUUID) {
        return Flags.create()
                .put("Works", true)
                .put("Failing", false)
                .put("All good", null);
    }

    @FlagsProvider(text = "Server Flags", tableColor = Color.AMBER)
    public Flags serverFlags() {
        return Flags.create()
                .put("Works", true)
                .put("Failing", false)
                .put("All good", null);
    }

    @GroupProvider(text = "groups")
    public String[] groups(UUID playerUUID) {
        return new String[]{"Miner", "Woodcutter"};
    }

    @StringProvider(text = "group name")
    public String groupName(Group group) {
        return group.getGroupName();
    }

    @NumberProvider(text = "group name length")
    public long groupNameLength(Group group) {
        return group.getGroupName().length();
    }

    @TableProvider
    public Table groupTable(Group group) {
        return Table.builder()
                .columnOne("Group", Icon.called("users").build())
                .columnTwo("Length", Icon.called("ruler").build())
                .addRow(group.getGroupName(), group.getGroupName().length())
                .build();
    }

    @StatisticsProvider
    public Statistics groupStatistics(Group group) {
        return Statistics.create().put("group_length", (long) group.getGroupName().length());
    }

    @FlagsProvider(text = "Group flags")
    public Flags groupFlags(Group group) {
        return Flags.create().put("is_miner", "Miner".equals(group.getGroupName()));
    }

    @GraphProvider(displayName = "Group graph", strategy = HistoryStrategy.ONLY_APPEND_MISSING)
    public GroupGraphDataSource groupGraph() {
        return new GroupGraphDataSource() {
            @Override
            public Optional<DataPoint> getPoint(long currentTimestamp, String groupName) {
                return Optional.of(new DataPoint(currentTimestamp, groupName.length()));
            }

            @Override
            public List<SeriesMetadata> getSeriesMetadata() {
                return List.of(new SeriesMetadata("group length", "", GraphFormatType.NONE, "#222"));
            }
        };
    }
}
