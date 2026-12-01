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
package com.djrapitops.plan.extension.implementation.storage.queries;

import com.djrapitops.plan.extension.FormatType;
import com.djrapitops.plan.extension.implementation.TabInformation;
import com.djrapitops.plan.extension.implementation.results.ExtensionData;
import com.djrapitops.plan.extension.implementation.results.ExtensionDescription;
import com.djrapitops.plan.extension.implementation.results.ExtensionNumberData;
import com.djrapitops.plan.extension.icon.Color;
import com.djrapitops.plan.extension.icon.Family;
import com.djrapitops.plan.extension.icon.Icon;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.storage.database.SQLDB;

import java.util.Comparator;
import java.util.List;

/**
 * Query extension data for a single group on a server.
 */
public class ExtensionGroupDataQuery extends ExtensionDataQuery {

    private static final String PLAYER_COUNT_NAME = "planExtensionGroupPlayerCount";

    private final ServerUUID serverUUID;
    private final String groupName;
    private final String pluginName;
    private final String providerName;

    public ExtensionGroupDataQuery(ServerUUID serverUUID, String groupName) {
        this(serverUUID, groupName, null);
    }

    public ExtensionGroupDataQuery(ServerUUID serverUUID, String groupName, String pluginName) {
        this(serverUUID, groupName, pluginName, null);
    }

    public ExtensionGroupDataQuery(ServerUUID serverUUID, String groupName, String pluginName, String providerName) {
        super(serverUUID, java.util.Objects.requireNonNull(groupName));
        this.serverUUID = serverUUID;
        this.groupName = groupName;
        this.pluginName = pluginName;
        this.providerName = providerName;
    }

    @Override
    public List<ExtensionData> executeQuery(SQLDB db) {
        List<ExtensionData> extensionData = super.executeQuery(db);
        if (pluginName != null) {
            extensionData = extensionData.stream()
                    .filter(data -> pluginName.equals(data.getExtensionInformation().getPluginName()))
                    .toList();
        }
        if (extensionData.isEmpty()) return extensionData;

        long playerCount = db.query(new ExtensionGroupPlayerCountQuery(List.of(serverUUID), List.of(groupName), pluginName, providerName));
        extensionData.stream()
                .min(Comparator.naturalOrder())
                .flatMap(data -> data.getTabs().stream().findFirst())
                .ifPresent(tab -> tab.addNumberData(new ExtensionNumberData(
                        new ExtensionDescription(
                                PLAYER_COUNT_NAME,
                                "Players",
                                null,
                                new Icon(Family.SOLID, "users", Color.NONE),
                                Integer.MAX_VALUE
                        ),
                        FormatType.NONE,
                        playerCount
                )));
        return extensionData;
    }
}