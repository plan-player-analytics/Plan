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
package com.djrapitops.plan.storage.database.transactions.init;

import com.djrapitops.plan.extension.implementation.providers.gathering.ExtensionMetadataKey;
import com.djrapitops.plan.extension.implementation.providers.gathering.ExtensionMetadataStorage;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionInformationQueries;
import com.djrapitops.plan.extension.implementation.storage.queries.graph.ExtensionGraphQueries;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.settings.config.ExtensionSettings;
import com.djrapitops.plan.storage.database.queries.Query;
import com.djrapitops.plan.storage.database.queries.QueryParameterSetter;
import com.djrapitops.plan.storage.database.queries.QueryStatement;
import com.djrapitops.plan.storage.database.sql.building.Sql;
import com.djrapitops.plan.storage.database.sql.tables.extension.*;
import com.djrapitops.plan.storage.database.sql.tables.extension.graph.*;
import com.djrapitops.plan.storage.database.transactions.ExecStatement;
import com.djrapitops.plan.storage.database.transactions.ThrowawayTransaction;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;

/**
 * Transaction that removes outdated plugin's data after configurable threshold.
 *
 * @author AuroraLS3
 */
public class RemoveOldExtensionsTransaction extends ThrowawayTransaction {

    private final ExtensionMetadataStorage extensionMetadataStorage;
    private final ExtensionSettings extensionSettings;
    private final long deleteOlder;
    private final ServerUUID serverUUID;

    public RemoveOldExtensionsTransaction(ExtensionMetadataStorage extensionMetadataStorage, ExtensionSettings extensionSettings, long deleteAfterMs, ServerUUID serverUUID) {
        this.extensionMetadataStorage = extensionMetadataStorage;
        this.extensionSettings = extensionSettings;
        deleteOlder = System.currentTimeMillis() - deleteAfterMs;
        this.serverUUID = serverUUID;
    }

    @Override
    protected void performOperations() {
        Collection<Integer> providerIds = query(inactiveProviderIDsQuery());
        List<String> tablesToDrop = query(ExtensionGraphQueries.findGraphTableNames(providerIds));
        tablesToDrop.forEach(tableName -> execute("DROP TABLE IF EXISTS " + tableName));

        for (Integer providerId : providerIds) {
            removeStatistics(providerId);
            removeFlags(providerId);
            removeValues(providerId);
        }
        Collection<Integer> tableProviderIds = query(inactiveTableProviderIDsQuery());
        for (Integer providerID : tableProviderIds) {
            removeTableValues(providerID);
        }
        commitMidTransaction();
        extensionMetadataStorage.invalidate(getInvalidatedProviders(providerIds, tableProviderIds));
        removeProviders(providerIds, tableProviderIds);
    }

    private void removeStatistics(Integer providerId) {
        execute(DELETE_FROM + ExtensionStatisticPlayerValueTable.TABLE_NAME + WHERE + ExtensionStatisticPlayerValueTable.STATISTIC_ID + " IN ("
                + SELECT + ExtensionStatisticTable.ID + FROM + ExtensionStatisticTable.TABLE_NAME + WHERE + ExtensionStatisticTable.PROVIDER_ID + "=" + providerId +
                ")");
        execute(DELETE_FROM + ExtensionStatisticServerValueTable.TABLE_NAME + WHERE + ExtensionStatisticServerValueTable.STATISTIC_ID + " IN ("
                + SELECT + ExtensionStatisticTable.ID + FROM + ExtensionStatisticTable.TABLE_NAME + WHERE + ExtensionStatisticTable.PROVIDER_ID + "=" + providerId +
                ")");
        execute(DELETE_FROM + ExtensionStatisticGroupValueTable.TABLE_NAME + WHERE + ExtensionStatisticGroupValueTable.STATISTIC_ID + " IN ("
                + SELECT + ExtensionStatisticTable.ID + FROM + ExtensionStatisticTable.TABLE_NAME + WHERE + ExtensionStatisticTable.PROVIDER_ID + "=" + providerId +
                ")");
    }

    private void removeFlags(Integer providerId) {
        execute(DELETE_FROM + ExtensionFlagPlayerValueTable.TABLE_NAME + WHERE + ExtensionFlagPlayerValueTable.FLAG_ID + " IN ("
                + SELECT + ExtensionFlagTable.ID + FROM + ExtensionFlagTable.TABLE_NAME + WHERE + ExtensionFlagTable.PROVIDER_ID + "=" + providerId + ")");
        execute(DELETE_FROM + ExtensionFlagServerValueTable.TABLE_NAME + WHERE + ExtensionFlagServerValueTable.FLAG_ID + " IN ("
                + SELECT + ExtensionFlagTable.ID + FROM + ExtensionFlagTable.TABLE_NAME + WHERE + ExtensionFlagTable.PROVIDER_ID + "=" + providerId + ")");
        execute(DELETE_FROM + ExtensionFlagGroupValueTable.TABLE_NAME + WHERE + ExtensionFlagGroupValueTable.FLAG_ID + " IN ("
                + SELECT + ExtensionFlagTable.ID + FROM + ExtensionFlagTable.TABLE_NAME + WHERE + ExtensionFlagTable.PROVIDER_ID + "=" + providerId + ")");
        execute(DELETE_FROM + ExtensionFlagTable.TABLE_NAME + WHERE + ExtensionFlagTable.PROVIDER_ID + "=" + providerId);
    }

    private List<ExtensionMetadataKey> getInvalidatedProviders(Collection<Integer> providerIds, Collection<Integer> tableProviderIds) {
        List<ExtensionMetadataKey> invalidatedProviders = new ArrayList<>();
        invalidatedProviders.addAll(query(ExtensionInformationQueries.extensionKeysById(providerIds, false)));
        invalidatedProviders.addAll(query(ExtensionInformationQueries.extensionKeysById(tableProviderIds, true)));
        return invalidatedProviders;
    }

    private void removeValues(int providerID) {
        for (String table : new String[]{
                ExtensionPlayerValueTable.TABLE_NAME,
                ExtensionServerValueTable.TABLE_NAME,
                ExtensionGroupsTable.TABLE_NAME,
                ExtensionGroupValueTable.TABLE_NAME,
                ExtensionGraphLabelTable.ToProviderTable.TABLE_NAME,
                ExtensionGraphUnitTable.ToProviderTable.TABLE_NAME,
                ExtensionGraphFormatTable.ToProviderTable.TABLE_NAME,
                ExtensionGraphColorTable.ToProviderTable.TABLE_NAME,
                ExtensionGraphAggregateTypeTable.ToProviderTable.TABLE_NAME,
                ExtensionGraphMetadataTable.TABLE_NAME,
                ExtensionStatisticTable.TABLE_NAME
        }) {
            execute(DELETE_FROM + table + WHERE + "provider_id=" + providerID);
        }
    }

    private void removeTableValues(Integer providerID) {
        for (String table : new String[]{
                ExtensionPlayerTableValueTable.TABLE_NAME,
                ExtensionServerTableValueTable.TABLE_NAME,
                ExtensionGroupTableValueTable.TABLE_NAME
        }) {
            execute(DELETE_FROM + table + WHERE + "table_id=" + providerID);
        }
    }

    private void removeProviders(Collection<Integer> providerIds, Collection<Integer> tableProviderIds) {
        if (!providerIds.isEmpty()) {
            execute(new ExecStatement(
                    DELETE_FROM + ExtensionProviderTable.TABLE_NAME +
                            WHERE + ExtensionProviderTable.ID +
                            " IN (" + Sql.nParameters(providerIds.size()) + ")"
            ) {
                @Override
                public void prepare(PreparedStatement statement) throws SQLException {
                    QueryParameterSetter.setParameters(statement, providerIds);
                }
            });
        }
        if (!tableProviderIds.isEmpty()) {
            execute(new ExecStatement(
                    DELETE_FROM + ExtensionTableProviderTable.TABLE_NAME +
                            WHERE + ExtensionTableProviderTable.ID +
                            " IN (" + Sql.nParameters(tableProviderIds.size()) + ")"
            ) {
                @Override
                public void prepare(PreparedStatement statement) throws SQLException {
                    QueryParameterSetter.setParameters(statement, tableProviderIds);
                }
            });
        }
    }

    private Query<Collection<Integer>> inactiveProviderIDsQuery() {
        String sql = SELECT + "pr." + ExtensionProviderTable.ID + ',' +
                "pl." + ExtensionPluginTable.LAST_UPDATED + ',' +
                "pl." + ExtensionPluginTable.PLUGIN_NAME +
                FROM + ExtensionProviderTable.TABLE_NAME + " pr" +
                INNER_JOIN + ExtensionPluginTable.TABLE_NAME + " pl on pl." + ExtensionPluginTable.ID + "=pr." + ExtensionProviderTable.PLUGIN_ID +
                WHERE + ExtensionPluginTable.SERVER_UUID + "=?" + lockForUpdate();
        return new QueryStatement<>(sql, 100) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, serverUUID.toString());
            }

            @Override
            public Collection<Integer> processResults(ResultSet set) throws SQLException {
                Collection<Integer> providerIds = new HashSet<>();
                while (set.next()) {
                    boolean manuallyDisabled = !extensionSettings.isEnabled(set.getString(ExtensionPluginTable.PLUGIN_NAME));
                    boolean dataIsOld = set.getLong(ExtensionPluginTable.LAST_UPDATED) < deleteOlder;
                    if (manuallyDisabled || dataIsOld) {
                        providerIds.add(set.getInt(ExtensionProviderTable.ID));
                    }
                }
                return providerIds;
            }
        };
    }

    private Query<Collection<Integer>> inactiveTableProviderIDsQuery() {
        String sql = SELECT + "pr." + ExtensionTableProviderTable.ID + ',' +
                "pl." + ExtensionPluginTable.LAST_UPDATED + ',' +
                "pl." + ExtensionPluginTable.PLUGIN_NAME +
                FROM + ExtensionTableProviderTable.TABLE_NAME + " pr" +
                INNER_JOIN + ExtensionPluginTable.TABLE_NAME + " pl on pl." + ExtensionPluginTable.ID + "=pr." + ExtensionTableProviderTable.PLUGIN_ID +
                WHERE + ExtensionPluginTable.SERVER_UUID + "=?" + lockForUpdate();
        return new QueryStatement<>(sql, 100) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, serverUUID.toString());
            }

            @Override
            public Collection<Integer> processResults(ResultSet set) throws SQLException {
                Collection<Integer> providerIds = new HashSet<>();
                while (set.next()) {
                    boolean manuallyDisabled = !extensionSettings.isEnabled(set.getString(ExtensionPluginTable.PLUGIN_NAME));
                    boolean dataIsOld = set.getLong(ExtensionPluginTable.LAST_UPDATED) < deleteOlder;
                    if (manuallyDisabled || dataIsOld) {
                        providerIds.add(set.getInt(ExtensionTableProviderTable.ID));
                    }
                }
                return providerIds;
            }
        };
    }
}