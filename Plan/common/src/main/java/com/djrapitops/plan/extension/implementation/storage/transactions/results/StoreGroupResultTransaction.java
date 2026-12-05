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
import com.djrapitops.plan.extension.implementation.builder.ComponentDataValue;
import com.djrapitops.plan.extension.implementation.builder.StringDataValue;
import com.djrapitops.plan.extension.implementation.providers.Parameters;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionInformationQueries;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.storage.database.sql.tables.ServerTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionProviderTable;
import com.djrapitops.plan.storage.database.transactions.ExecStatement;
import com.djrapitops.plan.storage.database.transactions.Executable;
import com.djrapitops.plan.storage.database.transactions.ThrowawayTransaction;
import org.apache.commons.lang3.StringUtils;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;
import static com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionGroupValueTable.*;

public class StoreGroupResultTransaction extends ThrowawayTransaction {

    private final String pluginName;
    private final String providerName;
    private final ServerUUID serverUUID;
    private final String groupName;
    private final Type type;
    private final Object value;

    public StoreGroupResultTransaction(ProviderInformation information, Parameters parameters, String groupName, Type type, Object value) {
        pluginName = information.getPluginName();
        providerName = information.getName();
        serverUUID = parameters.getServerUUID();
        this.groupName = groupName;
        this.type = type;
        this.value = truncate(type, value);
    }

    private Object truncate(Type type, Object value) {
        if (type == Type.STRING) {
            return StringUtils.truncate((String) value, StringDataValue.MAX_LENGTH);
        }
        if (type == Type.COMPONENT) {
            return StringUtils.truncate((String) value, ComponentDataValue.MAX_LENGTH);
        }
        return value;
    }

    @Override
    protected void performOperations() {
        query(ExtensionInformationQueries.findProviderId(pluginName, providerName, serverUUID, lockForUpdate()))
                .orElseThrow(() -> new DBOpException("Provider not stored."));
        execute(connection -> {
            if (!updateValue().execute(connection)) {
                return insertValue().execute(connection);
            }
            return false;
        });
    }

    private Executable updateValue() {
        String sql = UPDATE + TABLE_NAME + SET +
                BOOLEAN_VALUE + "=?," +
                DOUBLE_VALUE + "=?," +
                PERCENTAGE_VALUE + "=?," +
                LONG_VALUE + "=?," +
                STRING_VALUE + "=?," +
                COMPONENT_VALUE + "=?" +
                WHERE + SERVER_ID + "=" + ServerTable.SELECT_SERVER_ID +
                AND + GROUP_NAME + "=?" +
                AND + PROVIDER_ID + "=" + ExtensionProviderTable.STATEMENT_SELECT_PROVIDER_ID;
        return new ExecStatement(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                setTypedValues(statement);
                statement.setString(7, serverUUID.toString());
                statement.setString(8, groupName);
                ExtensionProviderTable.set3PluginValuesToStatement(statement, 9, providerName, pluginName, serverUUID);
            }
        };
    }

    private Executable insertValue() {
        String sql = INSERT_INTO + TABLE_NAME + "(" + SERVER_ID + "," + GROUP_NAME + "," + BOOLEAN_VALUE + "," + DOUBLE_VALUE + "," +
                PERCENTAGE_VALUE + "," + LONG_VALUE + "," + STRING_VALUE + "," + COMPONENT_VALUE + "," + PROVIDER_ID +
                ") VALUES (" + ServerTable.SELECT_SERVER_ID + ",?,?,?,?,?,?,?," + ExtensionProviderTable.STATEMENT_SELECT_PROVIDER_ID + ")";
        return new ExecStatement(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, serverUUID.toString());
                statement.setString(2, groupName);
                setTypedValues(statement, 3);
                ExtensionProviderTable.set3PluginValuesToStatement(statement, 9, providerName, pluginName, serverUUID);
            }
        };
    }

    private void setTypedValues(PreparedStatement statement) throws SQLException {
        setTypedValues(statement, 1);
    }

    private void setTypedValues(PreparedStatement statement, int offset) throws SQLException {
        statement.setNull(offset, Types.BOOLEAN);
        statement.setNull(offset + 1, Types.DOUBLE);
        statement.setNull(offset + 2, Types.DOUBLE);
        statement.setNull(offset + 3, Types.BIGINT);
        statement.setNull(offset + 4, Types.VARCHAR);
        statement.setNull(offset + 5, Types.VARCHAR);

        switch (type) {
            case BOOLEAN -> statement.setBoolean(offset, (Boolean) value);
            case DOUBLE -> statement.setDouble(offset + 1, (Double) value);
            case PERCENTAGE -> statement.setDouble(offset + 2, (Double) value);
            case NUMBER -> statement.setLong(offset + 3, (Long) value);
            case STRING -> statement.setString(offset + 4, (String) value);
            case COMPONENT -> statement.setString(offset + 5, (String) value);
        }
    }

    public enum Type {
        BOOLEAN, DOUBLE, PERCENTAGE, NUMBER, STRING, COMPONENT
    }
}
