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
import com.djrapitops.plan.extension.table.Table;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.storage.database.sql.tables.ServerTable;
import com.djrapitops.plan.storage.database.queries.Query;
import com.djrapitops.plan.storage.database.queries.QueryStatement;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionGroupTableValueTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionPluginTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionTableProviderTable;
import com.djrapitops.plan.storage.database.transactions.ExecBatchStatement;
import com.djrapitops.plan.storage.database.transactions.ExecStatement;
import com.djrapitops.plan.storage.database.transactions.Executable;
import com.djrapitops.plan.storage.database.transactions.ThrowawayTransaction;
import org.apache.commons.lang3.StringUtils;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;
import static com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionGroupTableValueTable.*;

public class StoreGroupTableResultTransaction extends ThrowawayTransaction {

    private final String pluginName;
    private final String providerName;
    private final ServerUUID serverUUID;
    private final String groupName;
    private final Table table;

    public StoreGroupTableResultTransaction(ProviderInformation information, Parameters parameters, String groupName, Table table) {
        pluginName = information.getPluginName();
        providerName = information.getName();
        serverUUID = parameters.getServerUUID();
        this.groupName = groupName;
        this.table = table;
    }

    @Override
    protected void performOperations() {
        execute(connection -> {
            int tableID = query(tableID());
            execute(deleteRows(tableID));
            if (table.getMaxColumnSize() == 0) return false;
            insertRows(tableID, table.getRows());
            return false;
        });
    }

    private Executable deleteRows(int tableID) {
        String sql = DELETE_FROM + TABLE_NAME +
                WHERE + ExtensionGroupTableValueTable.TABLE_ID + "=?" +
                AND + SERVER_ID + "=" + ServerTable.SELECT_SERVER_ID +
                AND + GROUP_NAME + "=?";
        return new ExecStatement(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setInt(1, tableID);
                statement.setString(2, serverUUID.toString());
                statement.setString(3, groupName);
            }
        };
    }

    private void insertRows(int tableID, List<Object[]> rows) {
        String sql = INSERT_INTO + TABLE_NAME + "(" + ExtensionGroupTableValueTable.TABLE_ID + "," + SERVER_ID + "," + GROUP_NAME + "," +
                TABLE_ROW + "," + VALUE_1 + "," + VALUE_2 + "," + VALUE_3 + "," + VALUE_4 + "," + VALUE_5 + ") VALUES (?," + ServerTable.SELECT_SERVER_ID + ",?,?,?,?,?,?,?)";
        execute(new ExecBatchStatement(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                int columnCount = Math.min(table.getMaxColumnSize(), 5);
                for (int rowNumber = 0; rowNumber < rows.size(); rowNumber++) {
                    Object[] row = rows.get(rowNumber);
                    statement.setInt(1, tableID);
                    statement.setString(2, serverUUID.toString());
                    statement.setString(3, groupName);
                    statement.setInt(4, rowNumber);
                    for (int column = 0; column < columnCount; column++) {
                        Object value = row[column];
                        setStringOrNull(statement, 5 + column, value == null ? null : StringUtils.truncate(value.toString(), 250));
                    }
                    for (int column = columnCount; column < 5; column++) {
                        statement.setNull(5 + column, Types.VARCHAR);
                    }
                    statement.addBatch();
                }
            }
        });
    }

    private void setStringOrNull(PreparedStatement statement, int index, String value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    private Query<Integer> tableID() {
        String sql = SELECT + ExtensionTableProviderTable.ID +
                FROM + ExtensionTableProviderTable.TABLE_NAME +
                WHERE + ExtensionTableProviderTable.PROVIDER_NAME + "=?" +
                AND + ExtensionTableProviderTable.PLUGIN_ID + "=" + ExtensionPluginTable.STATEMENT_SELECT_PLUGIN_ID +
                LIMIT_1 + lockForUpdate();
        return new QueryStatement<>(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                ExtensionTableProviderTable.set3PluginValuesToStatement(statement, 1, providerName, pluginName, serverUUID);
            }

            @Override
            public Integer processResults(ResultSet set) throws SQLException {
                if (set.next()) {
                    int id = set.getInt(ExtensionTableProviderTable.ID);
                    if (!set.wasNull()) return id;
                }
                throw new DBOpException("Table Provider was not saved before storing results. Extension method: " + pluginName + "#" + providerName);
            }
        };
    }
}
