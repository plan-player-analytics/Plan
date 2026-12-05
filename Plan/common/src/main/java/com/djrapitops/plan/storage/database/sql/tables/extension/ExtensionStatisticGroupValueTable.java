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
package com.djrapitops.plan.storage.database.sql.tables.extension;

import com.djrapitops.plan.storage.database.DBType;
import com.djrapitops.plan.storage.database.sql.building.CreateTableBuilder;
import com.djrapitops.plan.storage.database.sql.building.Sql;
import com.djrapitops.plan.storage.database.sql.tables.ServerTable;

import static com.djrapitops.plan.storage.database.sql.building.Sql.INSERT_INTO;

public class ExtensionStatisticGroupValueTable {

    public static final String TABLE_NAME = "plan_extension_group_statistic_values";

    public static final String ID = "id";
    public static final String STATISTIC_ID = "statistic_id";
    public static final String SERVER_ID = "server_id";
    public static final String GROUP_NAME = "group_name";
    public static final String VALUE = "value";

    public static final String INSERT_STATEMENT = INSERT_INTO + TABLE_NAME + '(' + STATISTIC_ID + ',' + SERVER_ID + ',' + GROUP_NAME + ',' + VALUE +
            ") VALUES (?," + ServerTable.SELECT_SERVER_ID + ",?,?)";

    private ExtensionStatisticGroupValueTable() {
        /* Static information class */
    }

    public static String createTableSQL(DBType dbType) {
        return CreateTableBuilder.create(TABLE_NAME, dbType)
                .column(ID, Sql.INT).primaryKey()
                .column(STATISTIC_ID, Sql.INT).notNull()
                .column(SERVER_ID, Sql.INT).notNull()
                .column(GROUP_NAME, Sql.varchar(50)).notNull()
                .column(VALUE, Sql.LONG).notNull()
                .foreignKey(SERVER_ID, ServerTable.TABLE_NAME, ServerTable.ID)
                .foreignKey(STATISTIC_ID, ExtensionStatisticTable.TABLE_NAME, ExtensionStatisticTable.ID)
                .build();
    }
}
