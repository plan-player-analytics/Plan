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

import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.storage.database.queries.QueryStatement;
import com.djrapitops.plan.storage.database.sql.tables.UsersTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionGroupsTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionPluginTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionProviderTable;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;

public class ExtensionGroupPlayerCountQuery extends QueryStatement<Integer> {

    private static final String PLAYER_COUNT = "player_count";

    private final List<ServerUUID> serverUUIDs;
    private final List<String> groups;
    private final String pluginName;
    private final String providerName;

    public ExtensionGroupPlayerCountQuery(List<ServerUUID> serverUUIDs, List<String> groups) {
        this(serverUUIDs, groups, null);
    }

    public ExtensionGroupPlayerCountQuery(List<ServerUUID> serverUUIDs, List<String> groups, String pluginName) {
        this(serverUUIDs, groups, pluginName, null);
    }

    public ExtensionGroupPlayerCountQuery(List<ServerUUID> serverUUIDs, List<String> groups, String pluginName, String providerName) {
        super(buildSQL(serverUUIDs, groups, pluginName, providerName), 100);
        this.serverUUIDs = serverUUIDs;
        this.groups = groups;
        this.pluginName = pluginName;
        this.providerName = providerName;
    }

    private static String buildSQL(Collection<ServerUUID> serverUUIDs, Collection<String> groups, String pluginName, String providerName) {
        return SELECT + "COUNT(DISTINCT u." + UsersTable.ID + ") as " + PLAYER_COUNT +
                FROM + ExtensionGroupsTable.TABLE_NAME + " g" +
                INNER_JOIN + UsersTable.TABLE_NAME + " u on u." + UsersTable.USER_UUID + "=g." + ExtensionGroupsTable.USER_UUID +
                INNER_JOIN + ExtensionProviderTable.TABLE_NAME + " p on p." + ExtensionProviderTable.ID + "=g." + ExtensionGroupsTable.PROVIDER_ID +
                INNER_JOIN + ExtensionPluginTable.TABLE_NAME + " pl on pl." + ExtensionPluginTable.ID + "=p." + ExtensionProviderTable.PLUGIN_ID +
                WHERE + (serverUUIDs.isEmpty() ? "1=0" : "pl." + ExtensionPluginTable.SERVER_UUID + " IN (" + nParameters(serverUUIDs.size()) + ")") +
                AND + (groups.isEmpty() ? "1=0" : "g." + ExtensionGroupsTable.GROUP_NAME + " IN (" + nParameters(groups.size()) + ")") +
                (pluginName == null ? "" : AND + "pl." + ExtensionPluginTable.PLUGIN_NAME + "=?") +
                (providerName == null ? "" : AND + "p." + ExtensionProviderTable.PROVIDER_NAME + "=?");
    }

    @Override
    public void prepare(PreparedStatement statement) throws SQLException {
        int index = 1;
        for (ServerUUID serverUUID : serverUUIDs) {
            statement.setString(index++, serverUUID.toString());
        }
        for (String group : groups) {
            statement.setString(index++, group);
        }
        if (pluginName != null) statement.setString(index++, pluginName);
        if (providerName != null) statement.setString(index, providerName);
    }

    @Override
    public Integer processResults(ResultSet set) throws SQLException {
        return set.next() ? set.getInt(PLAYER_COUNT) : 0;
    }
}