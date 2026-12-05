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

import com.djrapitops.plan.extension.icon.Color;
import com.djrapitops.plan.extension.icon.Family;
import com.djrapitops.plan.extension.icon.Icon;
import com.djrapitops.plan.extension.implementation.providers.gathering.ExtensionMetadataKey;
import com.djrapitops.plan.extension.implementation.results.ExtensionInformation;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.storage.database.queries.Query;
import com.djrapitops.plan.storage.database.queries.QueryAllStatement;
import com.djrapitops.plan.storage.database.queries.QueryStatement;
import com.djrapitops.plan.storage.database.sql.building.Sql;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionGroupsTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionIconTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionPluginTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionProviderTable;
import com.djrapitops.plan.utilities.java.Lists;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;

/**
 * Queries for information about DataExtensions stored in the database.
 *
 * @author AuroraLS3
 */
public class ExtensionInformationQueries {

    private ExtensionInformationQueries() {
        /* Static method class */
    }

    public static Query<List<ExtensionGroupDataIdentifier>> extensionGroupDataIdentifiers(ServerUUID serverUUID) {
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

        return db -> db.queryList(sql, row -> new ExtensionGroupDataIdentifier(
                row.getString("group_name"),
                row.getString("plugin_name"),
                row.getString("provider_name")
        ), serverUUID);
    }

    public static Query<List<ExtensionInformation>> extensionsOfServer(ServerUUID serverUUID) {
        String sql = SELECT +
                ExtensionPluginTable.TABLE_NAME + '.' + ExtensionPluginTable.ID + " as id," +
                ExtensionPluginTable.TABLE_NAME + '.' + ExtensionPluginTable.PLUGIN_NAME + " as plugin_name," +
                ExtensionIconTable.TABLE_NAME + '.' + ExtensionIconTable.ICON_NAME + " as icon_name," +
                ExtensionIconTable.COLOR + ',' +
                ExtensionIconTable.FAMILY +
                FROM + ExtensionPluginTable.TABLE_NAME +
                INNER_JOIN + ExtensionIconTable.TABLE_NAME + " on " +
                ExtensionPluginTable.ICON_ID + "=" + ExtensionIconTable.TABLE_NAME + '.' + ExtensionIconTable.ID +
                WHERE + ExtensionPluginTable.SERVER_UUID + "=?";

        return new QueryStatement<>(sql, 100) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, serverUUID.toString());
            }

            @Override
            public List<ExtensionInformation> processResults(ResultSet set) throws SQLException {
                List<ExtensionInformation> information = new ArrayList<>();
                while (set.next()) {
                    information.add(extractExtensionInformationFromQuery(set));
                }
                return information;
            }
        };
    }

    private static ExtensionInformation extractExtensionInformationFromQuery(ResultSet set) throws SQLException {
        int id = set.getInt("id");
        String pluginName = set.getString("plugin_name");

        String iconName = set.getString("icon_name");
        Family iconFamily = Family.getByName(set.getString(ExtensionIconTable.FAMILY)).orElse(Family.SOLID);
        Color color = Color.getByName(set.getString(ExtensionIconTable.COLOR)).orElse(Color.NONE);
        Icon icon = new Icon(iconFamily, iconName, color);

        return new ExtensionInformation(id, pluginName, icon);
    }

    public static Query<Map<ServerUUID, List<ExtensionInformation>>> allExtensions() {
        String sql = SELECT +
                ExtensionPluginTable.TABLE_NAME + '.' + ExtensionPluginTable.ID + " as id," +
                ExtensionPluginTable.TABLE_NAME + '.' + ExtensionPluginTable.PLUGIN_NAME + " as plugin_name," +
                ExtensionPluginTable.SERVER_UUID + ',' +
                ExtensionIconTable.TABLE_NAME + '.' + ExtensionIconTable.ICON_NAME + " as icon_name," +
                ExtensionIconTable.COLOR + ',' +
                ExtensionIconTable.FAMILY +
                FROM + ExtensionPluginTable.TABLE_NAME +
                INNER_JOIN + ExtensionIconTable.TABLE_NAME + " on " +
                ExtensionPluginTable.ICON_ID + "=" + ExtensionIconTable.TABLE_NAME + '.' + ExtensionIconTable.ID;

        return new QueryAllStatement<>(sql, 100) {
            @Override
            public Map<ServerUUID, List<ExtensionInformation>> processResults(ResultSet set) throws SQLException {
                Map<ServerUUID, List<ExtensionInformation>> byServerUUID = new HashMap<>();
                while (set.next()) {
                    ServerUUID serverUUID = ServerUUID.fromString(set.getString(ExtensionPluginTable.SERVER_UUID));
                    List<ExtensionInformation> information = byServerUUID.computeIfAbsent(serverUUID, Lists::create);
                    information.add(extractExtensionInformationFromQuery(set));
                }
                return byServerUUID;
            }
        };
    }

    public static Query<List<ExtensionMetadataKey>> extensionKeysById(Collection<Integer> providerIds, boolean tableProvider) {
        if (providerIds.isEmpty()) return db -> new ArrayList<>();
        String sql = SELECT +
                ExtensionPluginTable.SERVER_UUID + ',' +
                "p." + ExtensionPluginTable.PLUGIN_NAME + " as plugin_name," +
                "pr." + ExtensionProviderTable.PROVIDER_NAME + " as provider_name" +
                FROM + ExtensionProviderTable.TABLE_NAME + " pr" +
                INNER_JOIN + ExtensionPluginTable.TABLE_NAME + " p ON p." + ExtensionPluginTable.ID + "=pr." + ExtensionProviderTable.PLUGIN_ID +
                WHERE + "pr." + ExtensionProviderTable.ID + " IN (" + Sql.nParameters(providerIds.size()) + ")";
        return db -> db.queryList(sql, row -> new ExtensionMetadataKey(
                        tableProvider,
                        ServerUUID.fromString(row.getString(ExtensionPluginTable.SERVER_UUID)),
                        row.getString("plugin_name"),
                        row.getString("provider_name")),
                providerIds);
    }

    public static Query<Optional<Integer>> findProviderId(String pluginName, String providerName, ServerUUID serverUUID) {
        return findProviderId(pluginName, providerName, serverUUID, "");
    }

    public static Query<Optional<Integer>> findProviderId(String pluginName, String providerName, ServerUUID serverUUID, String lockClause) {
        String selectProviderId = SELECT + ExtensionProviderTable.ID +
                FROM + ExtensionProviderTable.TABLE_NAME +
                WHERE + ExtensionProviderTable.PROVIDER_NAME + "=?" +
                AND + ExtensionProviderTable.PLUGIN_ID + "=" + ExtensionPluginTable.STATEMENT_SELECT_PLUGIN_ID + lockClause;

        return db -> db.queryOptional(selectProviderId,
                row -> row.getInt(ExtensionProviderTable.ID),
                providerName, pluginName, serverUUID);
    }
}