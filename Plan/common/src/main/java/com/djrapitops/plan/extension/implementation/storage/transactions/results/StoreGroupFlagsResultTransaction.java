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
package com.djrapitops.plan.extension.implementation.storage.transactions.results;

import com.djrapitops.plan.exceptions.database.DBOpException;
import com.djrapitops.plan.extension.implementation.ProviderInformation;
import com.djrapitops.plan.extension.implementation.providers.Parameters;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionInformationQueries;
import com.djrapitops.plan.extension.statistic.Flags;
import com.djrapitops.plan.storage.database.sql.tables.ServerTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionFlagGroupValueTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionFlagTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.TableType;
import com.djrapitops.plan.storage.database.transactions.ExecBatchStatement;
import com.djrapitops.plan.storage.database.transactions.ExecStatement;
import com.djrapitops.plan.storage.database.transactions.Transaction;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;

public class StoreGroupFlagsResultTransaction extends Transaction {

    private final ProviderInformation information;
    private final Parameters parameters;
    private final String groupName;
    private final Flags value;
    private final TableType tableType;

    public StoreGroupFlagsResultTransaction(ProviderInformation information, Parameters parameters, String groupName, Flags value, TableType tableType) {
        this.information = information;
        this.parameters = parameters;
        this.groupName = groupName;
        this.value = value;
        this.tableType = tableType;
    }

    @Override
    protected void performOperations() {
        int providerId = query(ExtensionInformationQueries.findProviderId(
                information.getPluginName(), information.getName(), parameters.getServerUUID(), lockForUpdate()))
                .orElseThrow(() -> new DBOpException("Provider not stored."));
        Map<String, Integer> flagNameToId = storeMissingFlags(providerId, value.getValueByKey().keySet());
        lockStoredGroupValues(providerId);

        String deleteSql = DELETE_FROM + ExtensionFlagGroupValueTable.TABLE_NAME +
                WHERE + ExtensionFlagGroupValueTable.SERVER_ID + "=" + ServerTable.SELECT_SERVER_ID +
                AND + ExtensionFlagGroupValueTable.GROUP_NAME + "=?" +
                AND + ExtensionFlagGroupValueTable.FLAG_ID + " IN (" +
                SELECT + ExtensionFlagTable.ID + FROM + ExtensionFlagTable.TABLE_NAME +
                WHERE + ExtensionFlagTable.PROVIDER_ID + "=?)";
        execute(new ExecStatement(deleteSql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, parameters.getServerUUID().toString());
                statement.setString(2, groupName);
                statement.setInt(3, providerId);
            }
        });

        execute(new ExecBatchStatement(ExtensionFlagGroupValueTable.INSERT_STATEMENT) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                for (Map.Entry<String, Boolean> entry : value.getValueByKey().entrySet()) {
                    Boolean flagValue = entry.getValue();
                    if (flagValue == null) continue;
                    statement.setInt(1, flagNameToId.get(entry.getKey()));
                    statement.setString(2, parameters.getServerUUID().toString());
                    statement.setString(3, groupName);
                    statement.setBoolean(4, flagValue);
                    statement.addBatch();
                }
            }
        });
    }

    private void lockStoredGroupValues(Integer providerId) {
        String selectExistingFlagsForUpdate = SELECT + ExtensionFlagGroupValueTable.FLAG_ID +
                FROM + ExtensionFlagGroupValueTable.TABLE_NAME +
                WHERE + ExtensionFlagGroupValueTable.SERVER_ID + "=" + ServerTable.SELECT_SERVER_ID +
                AND + ExtensionFlagGroupValueTable.GROUP_NAME + "=?" +
                lockForUpdate();
        query(db -> db.querySet(selectExistingFlagsForUpdate, row -> row.getInt(1),
                parameters.getServerUUID().toString(), groupName));
    }

    private Map<String, Integer> storeMissingFlags(Integer providerId, Set<String> flagNames) {
        String selectFlags = ExtensionFlagTable.SELECT_FLAGS + WHERE + ExtensionFlagTable.PROVIDER_ID + "=?" + lockForUpdate();
        Map<String, Integer> flagNameToId = query(db -> db.queryMap(
                selectFlags,
                (row, map) -> map.put(row.getString(ExtensionFlagTable.FLAG_NAME), row.getInt(ExtensionFlagTable.ID)),
                providerId
        ));

        Set<String> missingFlags = new HashSet<>(flagNames);
        missingFlags.removeAll(flagNameToId.keySet());
        if (!missingFlags.isEmpty()) {
            execute(new ExecBatchStatement(ExtensionFlagTable.Row.INSERT_STATEMENT) {
                @Override
                public void prepare(PreparedStatement statement) throws SQLException {
                    statement.setInt(1, providerId);
                    for (String flagName : missingFlags) {
                        statement.setString(2, flagName);
                        statement.setInt(3, tableType.getType());
                        statement.addBatch();
                    }
                }
            });
            commitMidTransaction();
            flagNameToId = query(db -> db.queryMap(
                    selectFlags,
                    (row, map) -> map.put(row.getString(ExtensionFlagTable.FLAG_NAME), row.getInt(ExtensionFlagTable.ID)),
                    providerId
            ));
        }
        return flagNameToId;
    }
}
