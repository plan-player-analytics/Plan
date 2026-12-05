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
import com.djrapitops.plan.extension.statistic.Statistics;
import com.djrapitops.plan.storage.database.sql.tables.ServerTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionStatisticGroupValueTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionStatisticTable;
import com.djrapitops.plan.storage.database.transactions.ExecBatchStatement;
import com.djrapitops.plan.storage.database.transactions.ExecStatement;
import com.djrapitops.plan.storage.database.transactions.Transaction;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;

public class StoreGroupStatisticsResultTransaction extends Transaction {

    private final ProviderInformation information;
    private final Parameters parameters;
    private final String groupName;
    private final Statistics value;

    public StoreGroupStatisticsResultTransaction(ProviderInformation information, Parameters parameters, String groupName, Statistics value) {
        this.information = information;
        this.parameters = parameters;
        this.groupName = groupName;
        this.value = value;
    }

    @Override
    protected void performOperations() {
        int providerId = query(ExtensionInformationQueries.findProviderId(
                information.getPluginName(), information.getName(), parameters.getServerUUID(), lockForUpdate()))
                .orElseThrow(() -> new DBOpException("Provider not stored."));

        Map<String, Integer> statisticNameToId = storeMissingStatistics(providerId, value.getValueByKey().keySet());
        query(ExtensionInformationQueries.findProviderId(
                information.getPluginName(), information.getName(), parameters.getServerUUID(), lockForUpdate()))
                .orElseThrow(() -> new DBOpException("Provider not stored."));
        String deleteSql = DELETE_FROM + ExtensionStatisticGroupValueTable.TABLE_NAME +
                WHERE + ExtensionStatisticGroupValueTable.SERVER_ID + "=" + ServerTable.SELECT_SERVER_ID +
                AND + ExtensionStatisticGroupValueTable.GROUP_NAME + "=?" +
                AND + ExtensionStatisticGroupValueTable.STATISTIC_ID + " IN (" +
                SELECT + ExtensionStatisticTable.ID + FROM + ExtensionStatisticTable.TABLE_NAME +
                WHERE + ExtensionStatisticTable.PROVIDER_ID + "=?)";
        execute(new ExecStatement(deleteSql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, parameters.getServerUUID().toString());
                statement.setString(2, groupName);
                statement.setInt(3, providerId);
            }
        });

        execute(new ExecBatchStatement(ExtensionStatisticGroupValueTable.INSERT_STATEMENT) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                for (Map.Entry<String, Long> entry : value.getValueByKey().entrySet()) {
                    Long statistic = entry.getValue();
                    if (statistic == null) continue;
                    statement.setInt(1, statisticNameToId.get(entry.getKey()));
                    statement.setString(2, parameters.getServerUUID().toString());
                    statement.setString(3, groupName);
                    statement.setLong(4, statistic);
                    statement.addBatch();
                }
            }
        });
    }

    private Map<String, Integer> storeMissingStatistics(Integer providerId, Set<String> statisticNames) {
        String selectStatistics = ExtensionStatisticTable.SELECT_STATISTICS +
                WHERE + ExtensionStatisticTable.PROVIDER_ID + "=?";
        Map<String, Integer> statisticNameToId = query(db -> db.queryMap(
                selectStatistics,
                (row, map) -> map.put(row.getString(ExtensionStatisticTable.STATISTIC_NAME), row.getInt(ExtensionStatisticTable.ID)),
                providerId
        ));

        Set<String> missingKeys = new HashSet<>(statisticNames);
        missingKeys.removeAll(statisticNameToId.keySet());
        if (!missingKeys.isEmpty()) {
            execute(new ExecBatchStatement(ExtensionStatisticTable.Row.INSERT_STATEMENT) {
                @Override
                public void prepare(PreparedStatement statement) throws SQLException {
                    statement.setInt(1, providerId);
                    for (String key : missingKeys) {
                        statement.setString(2, key);
                        statement.addBatch();
                    }
                }
            });
            commitMidTransaction();
            statisticNameToId = query(db -> db.queryMap(
                    selectStatistics,
                    (row, map) -> map.put(row.getString(ExtensionStatisticTable.STATISTIC_NAME), row.getInt(ExtensionStatisticTable.ID)),
                    providerId
            ));
        }
        return statisticNameToId;
    }
}
