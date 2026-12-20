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
package com.djrapitops.plan.extension.implementation.storage.transactions.providers;

import com.djrapitops.plan.exceptions.database.DBOpException;
import com.djrapitops.plan.extension.implementation.providers.ProviderIdentifier;
import com.djrapitops.plan.storage.database.DBType;
import com.djrapitops.plan.storage.database.queries.schema.MySQLSchemaQueries;
import com.djrapitops.plan.storage.database.queries.schema.SQLiteSchemaQueries;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionProviderTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.graph.ExtensionGraphMetadataTable;
import com.djrapitops.plan.storage.database.transactions.ExecStatement;
import com.djrapitops.plan.storage.database.transactions.Transaction;
import org.jetbrains.annotations.NotNull;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * @author AuroraLS3
 */
public class ExpandGraphColumnCountTransaction extends Transaction {

    private final ProviderIdentifier identifier;
    private final int colCount;

    public ExpandGraphColumnCountTransaction(ProviderIdentifier identifier, int colCount) {
        this.identifier = identifier;
        this.colCount = colCount;
    }

    @Override
    protected void performOperations() {
        int existingColCount = query(db -> db.queryOptional(ExtensionGraphMetadataTable.STATEMENT_SELECT_COLUMN_COUNT,
                row -> row.getInt(ExtensionGraphMetadataTable.COLUMN_COUNT),
                identifier.getProviderName(), identifier.getPluginName(), identifier.getServerUUID()))
                .orElseThrow(() -> new DBOpException("Graph table metadata does not exist"));
        if (existingColCount < colCount) {
            String tableName = ExtensionGraphMetadataTable.getTableName(identifier.getPluginName(), identifier.getProviderName());
            var statements = ExtensionGraphMetadataTable.addColumnsStatements(identifier.getPluginName(), identifier.getProviderName(), existingColCount, colCount);
            for (int i = 0; i < statements.size(); i++) {
                String columnName = "value_" + (existingColCount + i + 1);
                if (!doesColumnExist(tableName, columnName)) {
                    execute(statements.get(i));
                }
            }
            execute(updateColumnCount());
        }
    }

    private boolean doesColumnExist(String tableName, String columnName) {
        return switch (dbType) {
            case MYSQL -> query(MySQLSchemaQueries.doesColumnExist(tableName, columnName));
            case SQLITE -> query(SQLiteSchemaQueries.doesColumnExist(tableName, columnName));
        };
    }

    private @NotNull ExecStatement updateColumnCount() {
        return new ExecStatement(ExtensionGraphMetadataTable.UPDATE_COLUMN_COUNT_STATEMENT) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setInt(1, colCount);
                ExtensionProviderTable.set3PluginValuesToStatement(statement, 2, identifier.getProviderName(), identifier.getPluginName(), identifier.getServerUUID());
            }
        };
    }
}
