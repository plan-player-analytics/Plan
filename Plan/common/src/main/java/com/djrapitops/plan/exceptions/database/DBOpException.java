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
package com.djrapitops.plan.exceptions.database;

import com.djrapitops.plan.exceptions.ExceptionWithContext;
import com.djrapitops.plan.storage.database.SQLDB;
import com.djrapitops.plan.utilities.java.ThrowableUtils;
import com.djrapitops.plan.utilities.logging.ErrorContext;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Runtime exception for wrapping database errors.
 *
 * @author AuroraLS3
 */
public class DBOpException extends IllegalStateException implements ExceptionWithContext {

    public static final String CONSTRAINT_VIOLATION = "Constraint Violation";
    public static final String DUPLICATE_KEY = "Duplicate key";
    public static final String MODIFIED_SINCE_LAST_READ = "Modified since last read";
    private final ErrorContext context;

    public DBOpException(String message) {
        super(message);
        this.context = null;
    }

    public DBOpException(String message, Throwable cause) {
        this(message, cause, null);
    }

    public DBOpException(String message, Throwable cause, ErrorContext context) {
        super(message, cause);
        this.context = context;
        List<StackTraceElement> origin = SQLDB.getTransactionOrigin().get();
        if (origin != null) {
            ThrowableUtils.appendEntryPointAsSuppressed(this, origin.toArray(new StackTraceElement[0]));
        }
    }

    // Checkstyle.OFF: CyclomaticComplexity

    public static DBOpException forCause(String sql, SQLException e) {
        ErrorContext.Builder context = ErrorContext.builder();
        int errorCode = e.getErrorCode();
        context.related("Error code: " + errorCode)
                .related(sql);
        switch (errorCode) {
            // SQLite Corrupt
            case 10, 523:
                context.related("SQL Corrupted")
                        .whatToDo("Your SQLite has corrupted. This can happen if .db-wal or .db-shm files get replaced mid operation. Restore database.db from backup.");
                break;
            // Syntax error codes
            case 1054, 1064: // MySQL
                context.related("SQL Grammar error")
                        .whatToDo("Report this, there is an SQL grammar error.");
                break;
            case 1146: // MySQL table doesn't exist
                context.related("Table does not exist")
                        .whatToDo("Use /plan reload command, if that does not solve the issue report this.");
                break;
            // Type mismatch
            case 20: // SQLite
                context.related("SQL Type mismatch")
                        .whatToDo("Report this, there is an SQL Type mismatch.");
                break;
            // Duplicate key
            case 1062, 1022, 23001, 23505:
                context.related(DUPLICATE_KEY)
                        .whatToDo("Report this, duplicate key exists in SQL.");
                break;
            // Constraint violation
            case 19, 275, 531, 787, 1043, 1555, 2579, 1811, 2067, 2323, // SQLite
                 630, 839, 840, 893, 1169, 1215, 1216, 1217, 1364, 1451, 1557: // MySQL
                context.related(CONSTRAINT_VIOLATION)
                        .whatToDo("Report this, there is an SQL Constraint Violation.");
                break;
            // Custom rules based on reported errors
            case 11, 14:
                context.related("SQLite file is corrupt.")
                        .whatToDo("SQLite database is corrupt, restore database.db, .db-shm & .db-wal files from a backup, or repair the database: See https://wordpress.semnaitik.com/repair-sqlite-database/.");
                break;
            case 13,  // SQLite
                 1021: // MariaDB
                context.related("Disk or temporary directory is full.")
                        .whatToDo("Disk or temporary directory is full, attempt to clear space in the temporary directory. See https://sqlite.org/rescode.html#full. If you use the Pterodactyl panel, increase the \"tmpfs_size\" config setting. See https://pterodactyl.io/wings/1.0/configuration.html#other-values");
                break;
            case 1104:
                context.whatToDo("MySQL has too small query limits for the query. SET SQL_BIG_SELECTS=1 or SET MAX_JOIN_SIZE=# (higher number)");
                break;
            case 1142:
                context.related("Missing privilege")
                        .whatToDo("Grant the required privileges to your MySQL user (often 'REFERENCES' privilege is missing).");
                break;
            case 1213:
                context.related("Deadlock");
                break;
            case 1205:
                context.related("Lock wait timeout exceeded.");
                break;
            case 1267, 1366, 1115:
                context.related("Incorrect character encoding in MySQL")
                        .whatToDo("Convert your MySQL database and tables to use utf8mb4: https://www.a2hosting.com/kb/developer-corner/mysql/convert-mysql-database-utf-8");
                break;
            case 1299, // SQLite
                 1048, 1452, 1121, 1171, 1830, 1263: // MySQL or MariaDB
                context.related(CONSTRAINT_VIOLATION)
                        .related("NOT NULL constraint violation")
                        .whatToDo("Report this error. NOT NULL constraint violation occurred.");
                break;
            case 1071:
                context.related("column byte length exceeded")
                        .whatToDo("Update your MySQL, column key size was exceeded (max key length is 767 bytes in 5.6) - MySQL 5.7 increases the limit.");
                break;
            case 1020: // MySQL error 'Record has changed since last read in table'
                context.related(MODIFIED_SINCE_LAST_READ);
                break;
            default:
                context.related("Unknown SQL Error code");
        }
        return new DBOpException("SQL Failure: " + e.getMessage(), e, context.build());
    }

    // Checkstyle.ON: CyclomaticComplexity

    @Override
    public Optional<ErrorContext> getContext() {
        return Optional.ofNullable(context);
    }

    public boolean isUserIdConstraintViolation() {
        return context != null
                && context.getRelated().contains(DBOpException.CONSTRAINT_VIOLATION)
                && getCause() != null
                && getCause().getMessage().contains("user_id");
    }

    public boolean isDuplicateKeyViolation() {
        return context != null
                && context.getRelated().contains(DBOpException.DUPLICATE_KEY);
    }

    public boolean isModifiedSinceLastReadViolation() {
        return context != null
                && context.getRelated().contains(DBOpException.MODIFIED_SINCE_LAST_READ);
    }
}
