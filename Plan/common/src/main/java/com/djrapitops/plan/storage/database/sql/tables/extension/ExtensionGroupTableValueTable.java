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

public class ExtensionGroupTableValueTable {

    public static final String TABLE_NAME = "plan_extension_group_table_values";

    public static final String ID = "id";
    public static final String TABLE_ID = "table_id";
    public static final String SERVER_ID = "server_id";
    public static final String GROUP_NAME = "group_name";
    public static final String TABLE_ROW = "table_row";
    public static final String VALUE_1 = "value_1";
    public static final String VALUE_2 = "value_2";
    public static final String VALUE_3 = "value_3";
    public static final String VALUE_4 = "value_4";
    public static final String VALUE_5 = "value_5";

    private ExtensionGroupTableValueTable() {
        /* Static information class */
    }

    public static String createTableSQL(DBType dbType) {
        return CreateTableBuilder.create(TABLE_NAME, dbType)
                .column(ID, Sql.INT).primaryKey()
                .column(TABLE_ID, Sql.INT).notNull()
                .column(SERVER_ID, Sql.INT).notNull()
                .column(GROUP_NAME, Sql.varchar(50)).notNull()
                .column(TABLE_ROW, Sql.INT).notNull()
                .column(VALUE_1, Sql.varchar(250))
                .column(VALUE_2, Sql.varchar(250))
                .column(VALUE_3, Sql.varchar(250))
                .column(VALUE_4, Sql.varchar(250))
                .column(VALUE_5, Sql.varchar(250))
                .foreignKey(SERVER_ID, ServerTable.TABLE_NAME, ServerTable.ID)
                .foreignKey(TABLE_ID, ExtensionTableProviderTable.TABLE_NAME, ExtensionTableProviderTable.ID)
                .build();
    }
}
