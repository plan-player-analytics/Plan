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
import com.djrapitops.plan.storage.database.SQLDB;
import com.djrapitops.plan.storage.database.queries.Query;
import com.djrapitops.plan.storage.database.queries.QueryStatement;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionGroupsTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionPluginTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionProviderTable;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;

public class ExtensionGroupNamesQuery implements Query<Set<String>> {

    private final ServerUUID serverUUID;
    private final String pluginName;
    private final String providerName;

    public static ExtensionGroupNamesQuery allGroups() {
        return new ExtensionGroupNamesQuery(null, null, null);
    }

    public static ExtensionGroupNamesQuery forServer(ServerUUID serverUUID) {
        return new ExtensionGroupNamesQuery(Objects.requireNonNull(serverUUID), null, null);
    }

    public static ExtensionGroupNamesQuery forPlugin(ServerUUID serverUUID, String pluginName) {
        return new ExtensionGroupNamesQuery(Objects.requireNonNull(serverUUID), Objects.requireNonNull(pluginName), null);
    }

    public static ExtensionGroupNamesQuery forProvider(ServerUUID serverUUID, String pluginName, String providerName) {
        return new ExtensionGroupNamesQuery(Objects.requireNonNull(serverUUID), Objects.requireNonNull(pluginName), Objects.requireNonNull(providerName));
    }

    private ExtensionGroupNamesQuery(ServerUUID serverUUID, String pluginName, String providerName) {
        this.serverUUID = serverUUID;
        this.pluginName = pluginName;
        this.providerName = providerName;
    }

    @Override
    public Set<String> executeQuery(SQLDB db) {
        String sql = SELECT + DISTINCT + "g." + ExtensionGroupsTable.GROUP_NAME +
                FROM + ExtensionGroupsTable.TABLE_NAME + " g" +
                INNER_JOIN + ExtensionProviderTable.TABLE_NAME + " p on p." + ExtensionProviderTable.ID + "=g." + ExtensionGroupsTable.PROVIDER_ID +
                INNER_JOIN + ExtensionPluginTable.TABLE_NAME + " pl on pl." + ExtensionPluginTable.ID + "=p." + ExtensionProviderTable.PLUGIN_ID +
                WHERE + "g." + ExtensionGroupsTable.GROUP_NAME + " IS NOT NULL" +
                (serverUUID == null ? "" : AND + "pl." + ExtensionPluginTable.SERVER_UUID + "=?") +
                (pluginName == null ? "" : AND + "pl." + ExtensionPluginTable.PLUGIN_NAME + "=?") +
                (providerName == null ? "" : AND + "p." + ExtensionProviderTable.PROVIDER_NAME + "=?") +
                ORDER_BY + "g." + ExtensionGroupsTable.GROUP_NAME;

        return db.query(new QueryStatement<>(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                int index = 1;
                if (serverUUID != null) statement.setString(index++, serverUUID.toString());
                if (pluginName != null) statement.setString(index++, pluginName);
                if (providerName != null) statement.setString(index, providerName);
            }

            @Override
            public Set<String> processResults(ResultSet set) throws SQLException {
                Set<String> groups = new LinkedHashSet<>();
                while (set.next()) {
                    groups.add(set.getString(ExtensionGroupsTable.GROUP_NAME));
                }
                return groups;
            }
        });
    }
}
