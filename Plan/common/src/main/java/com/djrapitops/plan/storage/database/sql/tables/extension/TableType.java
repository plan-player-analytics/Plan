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

import com.djrapitops.plan.extension.extractor.ExtensionMethod.ParameterType;
import com.djrapitops.plan.extension.implementation.MethodType;

import static com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionTableProviderTable.*;

/**
 * @author AuroraLS3
 */
public enum TableType {
    SERVER(0, VALUES_FOR_SERVER),
    PLAYER(1, VALUES_FOR_PLAYER),
    GROUP(2, VALUES_FOR_GROUP);

    private final int type;
    private final int tableType;

    TableType(int type, int tableType) {
        this.type = type;
        this.tableType = tableType;
    }

    public static TableType fromType(int type) {
        for (TableType tableType : values()) {
            if (tableType.getType() == type) {
                return tableType;
            }
        }
        throw new IllegalArgumentException("Unknown table type: " + type);
    }

    public static TableType forParameterType(ParameterType parameterType) {
        return switch (parameterType) {
            case SERVER_NONE -> SERVER;
            case PLAYER_STRING, PLAYER_UUID -> PLAYER;
            case GROUP -> GROUP;
        };
    }

    public static TableType forMethodType(MethodType methodType) {
        return switch (methodType) {
            case PLAYER -> PLAYER;
            case GROUP -> GROUP;
            case SERVER -> SERVER;
        };
    }

    public int getType() {
        return type;
    }

    public int getTableType() {
        return tableType;
    }
}
