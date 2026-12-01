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
import java.util.ArrayList;
import java.util.List;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;

public class ExtensionGroupDataIdentifiersQuery implements Query<List<ExtensionGroupDataIdentifiersQuery.ExtensionGroupDataIdentifier>> {

    private final ServerUUID serverUUID;

    public ExtensionGroupDataIdentifiersQuery(ServerUUID serverUUID) {
        this.serverUUID = serverUUID;
    }

    @Override
    public List<ExtensionGroupDataIdentifier> executeQuery(SQLDB db) {
        String sql = SELECT + DISTINCT +
                "g." + ExtensionGroupsTable.GROUP_NAME + " AS group_name, " +
                "pl." + ExtensionPluginTable.PLUGIN_NAME + " AS plugin_name, " +
                "p." + ExtensionProviderTable.PROVIDER_NAME + " AS provider_name" +
                FROM + ExtensionGroupsTable.TABLE_NAME + " g" +
                INNER_JOIN + ExtensionProviderTable.TABLE_NAME + " p on p." + ExtensionProviderTable.ID + "=g." + ExtensionGroupsTable.PROVIDER_ID +
                INNER_JOIN + ExtensionPluginTable.TABLE_NAME + " pl on pl." + ExtensionPluginTable.ID + "=p." + ExtensionProviderTable.PLUGIN_ID +
                WHERE + "pl." + ExtensionPluginTable.SERVER_UUID + "=?" +
                AND + "g." + ExtensionGroupsTable.GROUP_NAME + " IS NOT NULL" +
                ORDER_BY + "plugin_name, provider_name, group_name";

        return db.query(new QueryStatement<>(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, serverUUID.toString());
            }

            @Override
            public List<ExtensionGroupDataIdentifier> processResults(ResultSet set) throws SQLException {
                List<ExtensionGroupDataIdentifier> identifiers = new ArrayList<>();
                while (set.next()) {
                    identifiers.add(new ExtensionGroupDataIdentifier(
                            set.getString("group_name"),
                            set.getString("plugin_name"),
                            set.getString("provider_name")
                    ));
                }
                return identifiers;
            }
        });
    }

    public record ExtensionGroupDataIdentifier(String groupName, String pluginName, String providerName) {
    }
}
