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
package com.djrapitops.plan.storage.database.queries.objects;

import com.djrapitops.plan.delivery.domain.ServerIdentifier;
import com.djrapitops.plan.gathering.domain.DeathCause;
import com.djrapitops.plan.gathering.domain.PlayerKill;
import com.djrapitops.plan.identification.Server;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.storage.database.queries.Query;
import com.djrapitops.plan.storage.database.queries.QueryStatement;
import com.djrapitops.plan.storage.database.queries.RowExtractors;
import com.djrapitops.plan.storage.database.sql.building.Select;
import com.djrapitops.plan.storage.database.sql.tables.KillsTable;
import com.djrapitops.plan.storage.database.sql.tables.ServerTable;
import com.djrapitops.plan.storage.database.sql.tables.SessionsTable;
import com.djrapitops.plan.storage.database.sql.tables.UsersTable;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.djrapitops.plan.storage.database.sql.building.Sql.*;

/**
 * Queries for {@link PlayerKill} objects.
 *
 * @author AuroraLS3
 */
public class KillQueries {

    private KillQueries() {
        // Static method class
    }

    public static Query<List<PlayerKill>> fetchPlayerKillsOnServer(ServerUUID serverUUID, int limit) {
        String sql = SELECT +
                KillsTable.KILLER_UUID + ", " +
                KillsTable.VICTIM_UUID + ", " +
                KillsTable.SERVER_UUID + ", " +
                "v." + UsersTable.USER_NAME + " as victim_name, " +
                "v." + UsersTable.REGISTERED + " as victim_" + UsersTable.REGISTERED + ", " +
                "k." + UsersTable.USER_NAME + " as killer_name," +
                KillsTable.DATE + ", " +
                KillsTable.WEAPON + ", " +
                KillsTable.DEATH_CAUSE + ", " +
                "server." + ServerTable.NAME + " as server_name," +
                "server." + ServerTable.ID + " as server_id" +
                FROM + KillsTable.TABLE_NAME + " ki" +
                INNER_JOIN + UsersTable.TABLE_NAME + " v on v." + UsersTable.USER_UUID + "=ki." + KillsTable.VICTIM_UUID +
                INNER_JOIN + UsersTable.TABLE_NAME + " k on k." + UsersTable.USER_UUID + "=ki." + KillsTable.KILLER_UUID +
                INNER_JOIN + ServerTable.TABLE_NAME + " server on server." + ServerTable.SERVER_UUID + "=ki." + KillsTable.SERVER_UUID +
                WHERE + "ki." + KillsTable.SERVER_UUID + "=?" +
                ORDER_BY + KillsTable.DATE + " DESC LIMIT ?";

        return new QueryStatement<>(sql, limit) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, serverUUID.toString());
                statement.setInt(2, limit);
            }

            @Override
            public List<PlayerKill> processResults(ResultSet set) throws SQLException {
                List<PlayerKill> kills = new ArrayList<>();
                while (set.next()) {
                    extractKillFromResults(set).ifPresent(kills::add);
                }
                return kills;
            }
        };
    }

    public static Query<List<PlayerKill>> fetchPlayerKillsOfPlayer(UUID playerUUID) {
        String sql = SELECT +
                KillsTable.KILLER_UUID + ", " +
                KillsTable.VICTIM_UUID + ", " +
                KillsTable.SERVER_UUID + ", " +
                "v." + UsersTable.USER_NAME + " as victim_name, " +
                "v." + UsersTable.REGISTERED + " as victim_" + UsersTable.REGISTERED + ", " +
                "k." + UsersTable.USER_NAME + " as killer_name," +
                KillsTable.DATE + ", " +
                KillsTable.WEAPON + ", " +
                KillsTable.DEATH_CAUSE + ", " +
                "server." + ServerTable.NAME + " as server_name," +
                "server." + ServerTable.ID + " as server_id" +
                FROM + KillsTable.TABLE_NAME + " ki" +
                INNER_JOIN + UsersTable.TABLE_NAME + " v on v." + UsersTable.USER_UUID + "=ki." + KillsTable.VICTIM_UUID +
                INNER_JOIN + UsersTable.TABLE_NAME + " k on k." + UsersTable.USER_UUID + "=ki." + KillsTable.KILLER_UUID +
                INNER_JOIN + ServerTable.TABLE_NAME + " server on server." + ServerTable.SERVER_UUID + "=ki." + KillsTable.SERVER_UUID +
                WHERE + "ki." + KillsTable.KILLER_UUID + "=?" +
                ORDER_BY + KillsTable.DATE + " DESC";

        return new QueryStatement<>(sql, 100) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, playerUUID.toString());
            }

            @Override
            public List<PlayerKill> processResults(ResultSet set) throws SQLException {
                List<PlayerKill> kills = new ArrayList<>();
                while (set.next()) {
                    extractKillFromResults(set).ifPresent(kills::add);
                }
                return kills;
            }
        };
    }

    public static Query<List<PlayerKill>> fetchPlayerDeathsOfPlayer(UUID playerUUID) {
        String sql = SELECT +
                KillsTable.KILLER_UUID + ", " +
                KillsTable.VICTIM_UUID + ", " +
                KillsTable.SERVER_UUID + ", " +
                "v." + UsersTable.USER_NAME + " as victim_name, " +
                "v." + UsersTable.REGISTERED + " as victim_" + UsersTable.REGISTERED + ", " +
                "k." + UsersTable.USER_NAME + " as killer_name," +
                KillsTable.DATE + ", " +
                KillsTable.WEAPON + ", " +
                KillsTable.DEATH_CAUSE + ", " +
                "server." + ServerTable.NAME + " as server_name," +
                "server." + ServerTable.ID + " as server_id" +
                FROM + KillsTable.TABLE_NAME + " ki" +
                INNER_JOIN + UsersTable.TABLE_NAME + " v on v." + UsersTable.USER_UUID + "=ki." + KillsTable.VICTIM_UUID +
                INNER_JOIN + UsersTable.TABLE_NAME + " k on k." + UsersTable.USER_UUID + "=ki." + KillsTable.KILLER_UUID +
                INNER_JOIN + ServerTable.TABLE_NAME + " server on server." + ServerTable.SERVER_UUID + "=ki." + KillsTable.SERVER_UUID +
                WHERE + "ki." + KillsTable.VICTIM_UUID + "=?" +
                ORDER_BY + KillsTable.DATE + " DESC";

        return new QueryStatement<>(sql, 100) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setString(1, playerUUID.toString());
            }

            @Override
            public List<PlayerKill> processResults(ResultSet set) throws SQLException {
                List<PlayerKill> kills = new ArrayList<>();
                while (set.next()) {
                    extractKillFromResults(set).ifPresent(kills::add);
                }
                return kills;
            }
        };
    }

    private static Optional<PlayerKill> extractKillFromResults(ResultSet set) throws SQLException {
        String victimName = set.getString("victim_name");
        String killerName = set.getString("killer_name");
        if (victimName != null && killerName != null) {
            UUID killer = UUID.fromString(set.getString(KillsTable.KILLER_UUID));
            UUID victim = UUID.fromString(set.getString(KillsTable.VICTIM_UUID));
            long date = set.getLong(KillsTable.DATE);
            String weapon = set.getString(KillsTable.WEAPON);
            DeathCause deathCause = DeathCause.fromString(set.getString(KillsTable.DEATH_CAUSE));
            return Optional.of(new PlayerKill(
                    new PlayerKill.Killer(killer, killerName),
                    new PlayerKill.Victim(victim, victimName, set.getLong("victim_" + UsersTable.REGISTERED)),
                    new ServerIdentifier(ServerUUID.fromString(set.getString(KillsTable.SERVER_UUID)),
                            Server.getIdentifiableName(set.getString("server_name"), set.getInt("server_id"), false)
                    ), weapon, deathCause, date
            ));
        }
        return Optional.empty();
    }

    public static Query<Long> playerKillCount(long after, long before, ServerUUID serverUUID) {
        return playerKillCount(after, before, List.of(serverUUID));
    }

    public static Query<Long> playerKillCount(long after, long before) {
        return playerKillCount(after, before, List.of());
    }

    public static Query<Long> playerKillCount(long after, long before, List<ServerUUID> serverUUIDs) {
        String sql = SELECT + "COUNT(1) as count" +
                FROM + KillsTable.TABLE_NAME +
                WHERE + (serverUUIDs.isEmpty() ? "" : KillsTable.SERVER_UUID + " IN (" + ServerTable.uuids(serverUUIDs) + ")" + AND)
                + KillsTable.DATE + ">=?" +
                AND + KillsTable.DATE + "<=?";
        return db -> db.queryOptional(sql, RowExtractors.getLong("count"), after, before)
                .orElse(0L);
    }

    public static Query<Long> playerKillCount(long after, long before, UUID playerUUID, List<ServerUUID> serverUUIDs) {
        String sql = SELECT + "COUNT(1) as count" +
                FROM + KillsTable.TABLE_NAME +
                WHERE + (serverUUIDs.isEmpty() ? "" : KillsTable.SERVER_UUID + " IN (" + ServerTable.uuids(serverUUIDs) + ")" + AND)
                + KillsTable.DATE + ">=?" +
                AND + KillsTable.DATE + "<=?" +
                AND + KillsTable.KILLER_UUID + "=?";
        return new QueryStatement<>(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setLong(1, after);
                statement.setLong(2, before);
                statement.setString(3, playerUUID.toString());
            }

            @Override
            public Long processResults(ResultSet set) throws SQLException {
                return set.next() ? set.getLong("count") : 0L;
            }
        };
    }

    public static Query<Long> playerDeathCount(long after, long before, UUID playerUUID, List<ServerUUID> serverUUIDs) {
        String sql = SELECT + "COUNT(1) as count" +
                FROM + KillsTable.TABLE_NAME +
                WHERE + (serverUUIDs.isEmpty() ? "" : KillsTable.SERVER_UUID + " IN (" + ServerTable.uuids(serverUUIDs) + ")" + AND)
                + KillsTable.DATE + ">=?" +
                AND + KillsTable.DATE + "<=?" +
                AND + KillsTable.VICTIM_UUID + "=?";
        return db -> db.queryOptional(sql, RowExtractors.getLong("count"), after, before, playerUUID)
                .orElse(0L);
    }

    public static Query<Double> averageKDR(long after, long before, ServerUUID serverUUID) {
        return averageKDR(after, before, List.of(serverUUID));
    }

    public static Query<Double> averageKDR(long after, long before) {
        return averageKDR(after, before, List.of());
    }

    public static Query<Double> averageKDR(long after, long before, List<ServerUUID> serverUUIDs) {
        String serverFilter = serverUUIDs.isEmpty() ? "" : KillsTable.SERVER_UUID + " IN (" + ServerTable.uuids(serverUUIDs) + ")" + AND;
        String selectKillCounts = SELECT + "COUNT(1) as kills," + KillsTable.KILLER_UUID +
                FROM + KillsTable.TABLE_NAME +
                WHERE + serverFilter
                + KillsTable.DATE + ">=?" +
                AND + KillsTable.DATE + "<=?" +
                GROUP_BY + KillsTable.KILLER_UUID;
        String selectPlayerDeathCounts = SELECT + "COUNT(1) as deaths," + KillsTable.VICTIM_UUID +
                FROM + KillsTable.TABLE_NAME +
                WHERE + serverFilter
                + KillsTable.DATE + ">=?" +
                AND + KillsTable.DATE + "<=?" +
                GROUP_BY + KillsTable.VICTIM_UUID;
        String sql = SELECT + "kills, deaths" +
                FROM + UsersTable.TABLE_NAME + " u" +
                LEFT_JOIN + '(' + selectKillCounts + ") q1 on q1." + KillsTable.KILLER_UUID + "=u." + UsersTable.USER_UUID +
                LEFT_JOIN + '(' + selectPlayerDeathCounts + ") q2 on q2." + KillsTable.VICTIM_UUID + "=u." + UsersTable.USER_UUID +
                WHERE + "kills" + IS_NOT_NULL;

        return new QueryStatement<>(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setLong(1, after);
                statement.setLong(2, before);
                statement.setLong(3, after);
                statement.setLong(4, before);
            }

            @Override
            public Double processResults(ResultSet set) throws SQLException {
                double totalKDR = 0.0;
                int playerCount = 0;
                while (set.next()) {
                    int kills = set.getInt("kills");
                    int deaths = set.getInt("deaths");
                    totalKDR += (double) kills / (deaths > 0 ? deaths : 1);
                    playerCount++;
                }
                return totalKDR / (playerCount > 0 ? playerCount : 1);
            }
        };
    }

    public static Query<Long> mobKillCount(long after, long before, ServerUUID serverUUID) {
        return mobKillCount(after, before, List.of(serverUUID));
    }

    public static Query<Long> mobKillCount(long after, long before) {
        return mobKillCount(after, before, List.of());
    }

    public static Query<Long> mobKillCount(long after, long before, List<ServerUUID> serverUUIDs) {
        // Mob kill count filtered by optional set of servers
        return db -> {
            String sql = SELECT + "COALESCE(SUM(" + SessionsTable.MOB_KILLS + "),0) as count" +
                    FROM + SessionsTable.TABLE_NAME +
                    WHERE + (!serverUUIDs.isEmpty() ? SessionsTable.SERVER_ID + " IN " + ServerTable.selectServerIds(serverUUIDs) + AND : "") +
                    SessionsTable.SESSION_END + ">=?" +
                    AND + SessionsTable.SESSION_START + "<=?";
            return db.query(new QueryStatement<Long>(sql) {
                @Override
                public void prepare(PreparedStatement statement) throws SQLException {
                    statement.setLong(1, after);
                    statement.setLong(2, before);
                }

                @Override
                public Long processResults(ResultSet set) throws SQLException {
                    return set.next() ? set.getLong("count") : 0L;
                }
            });
        };
    }

    public static Query<Long> mobKillCount(long after, long before, UUID playerUUID, List<ServerUUID> serverUUIDs) {
        // Player-specific mob kill count filtered by optional set of servers
        return db -> {
            String sql = SELECT + "COALESCE(SUM(" + SessionsTable.MOB_KILLS + "),0) as count" +
                    FROM + SessionsTable.TABLE_NAME +
                    WHERE + (!serverUUIDs.isEmpty() ? SessionsTable.SERVER_ID + " IN " + ServerTable.selectServerIds(serverUUIDs) + AND : "") +
                    SessionsTable.SESSION_END + ">=?" +
                    AND + SessionsTable.SESSION_START + "<=?" +
                    AND + SessionsTable.USER_ID + "=" + UsersTable.SELECT_USER_ID;
            return db.query(new QueryStatement<Long>(sql) {
                @Override
                public void prepare(PreparedStatement statement) throws SQLException {
                    statement.setLong(1, after);
                    statement.setLong(2, before);
                    statement.setString(3, playerUUID.toString());
                }

                @Override
                public Long processResults(ResultSet set) throws SQLException {
                    return set.next() ? set.getLong("count") : 0L;
                }
            });
        };
    }

    public static Query<Double> averageMobKDR(long after, long before, ServerUUID serverUUID) {
        return averageMobKDR(after, before, List.of(serverUUID));
    }

    public static Query<Double> averageMobKDR(long after, long before) {
        return averageMobKDR(after, before, List.of());
    }

    public static Query<Double> averageMobKDR(long after, long before, List<ServerUUID> serverUUIDs) {
        return db -> {
            String serverFilter = serverUUIDs.isEmpty() ? "" : SessionsTable.SERVER_ID + " IN " + ServerTable.selectServerIds(serverUUIDs) + AND;
            String serverUUIDFilter = serverUUIDs.isEmpty() ? "" : KillsTable.SERVER_UUID + " IN (" + ServerTable.uuids(serverUUIDs) + ")" + AND;

            String selectMobKills = SELECT + "COALESCE(SUM(" + SessionsTable.MOB_KILLS + "),0) as mobKills," + SessionsTable.USER_ID +
                    FROM + SessionsTable.TABLE_NAME +
                    WHERE + serverFilter
                    + SessionsTable.SESSION_END + ">=?" +
                    AND + SessionsTable.SESSION_START + "<=?" +
                    GROUP_BY + SessionsTable.USER_ID;
            String selectDeaths = SELECT + "COALESCE(SUM(" + SessionsTable.DEATHS + "),0) as deaths," + SessionsTable.USER_ID +
                    FROM + SessionsTable.TABLE_NAME +
                    WHERE + serverFilter
                    + SessionsTable.SESSION_END + ">=?" +
                    AND + SessionsTable.SESSION_START + "<=?" +
                    GROUP_BY + SessionsTable.USER_ID;
            String selectPlayerDeathCounts = SELECT + "COUNT(1) as player_deaths," + KillsTable.VICTIM_UUID +
                    FROM + KillsTable.TABLE_NAME +
                    WHERE + serverUUIDFilter
                    + KillsTable.DATE + ">=?" +
                    AND + KillsTable.DATE + "<=?" +
                    GROUP_BY + KillsTable.VICTIM_UUID;
            String sql = SELECT + "mobKills, deaths, player_deaths" +
                    FROM + UsersTable.TABLE_NAME + " u" +
                    LEFT_JOIN + '(' + selectMobKills + ") q1 on q1." + SessionsTable.USER_ID + "=u." + UsersTable.ID +
                    LEFT_JOIN + '(' + selectDeaths + ") q2 on q2." + SessionsTable.USER_ID + "=u." + UsersTable.ID +
                    LEFT_JOIN + '(' + selectPlayerDeathCounts + ") q3 on q3." + KillsTable.VICTIM_UUID + "=u." + UsersTable.USER_UUID;

            return db.query(new QueryStatement<Double>(sql) {
                @Override
                public void prepare(PreparedStatement statement) throws SQLException {
                    statement.setLong(1, after);
                    statement.setLong(2, before);
                    statement.setLong(3, after);
                    statement.setLong(4, before);
                    statement.setLong(5, after);
                    statement.setLong(6, before);
                }

                @Override
                public Double processResults(ResultSet set) throws SQLException {
                    double totalKDR = 0.0;
                    int playerCount = 0;
                    while (set.next()) {
                        int mobKills = set.getInt("mobKills");
                        int deaths = set.getInt("deaths");
                        int playerDeaths = set.getInt("player_deaths");
                        int mobDeaths = deaths - playerDeaths;
                        totalKDR += (double) mobKills / (mobDeaths > 0 ? mobDeaths : 1);
                        playerCount++;
                    }
                    return totalKDR / (playerCount > 0 ? playerCount : 1);
                }
            });
        };
    }

    public static Query<Long> deathCount(long after, long before, ServerUUID serverUUID) {
        return deathCount(after, before, List.of(serverUUID));
    }

    public static Query<Long> deathCount(long after, long before) {
        return deathCount(after, before, List.of());
    }

    public static Query<Long> deathCount(long after, long before, List<ServerUUID> serverUUIDs) {
        String sql = SELECT + "SUM(" + SessionsTable.DEATHS + ") as count" +
                FROM + SessionsTable.TABLE_NAME +
                WHERE + SessionsTable.SESSION_END + ">=?" +
                AND + SessionsTable.SESSION_START + "<=?" +
                (!serverUUIDs.isEmpty() ? AND + SessionsTable.SERVER_ID + " IN " + ServerTable.selectServerIds(serverUUIDs) : "");
        return db -> db.queryOptional(sql, RowExtractors.getLong("count"), after, before)
                .orElse(0L);
    }

    public static Query<Long> deathCount(long after, long before, UUID playerUUID, List<ServerUUID> serverUUIDs) {
        String sql = SELECT + "SUM(" + SessionsTable.DEATHS + ") as count" +
                FROM + SessionsTable.TABLE_NAME +
                WHERE + SessionsTable.SESSION_END + ">=?" +
                AND + SessionsTable.SESSION_START + "<=?" +
                AND + SessionsTable.USER_ID + "=" + UsersTable.SELECT_USER_ID +
                (!serverUUIDs.isEmpty() ? AND + SessionsTable.SERVER_ID + " IN " + ServerTable.selectServerIds(serverUUIDs) : "");
        return new QueryStatement<>(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setLong(1, after);
                statement.setLong(2, before);
                statement.setString(3, playerUUID.toString());
            }

            @Override
            public Long processResults(ResultSet set) throws SQLException {
                return set.next() ? set.getLong("count") : 0L;
            }
        };
    }

    public static Query<Long> mobDeathCount(long after, long before, ServerUUID serverUUID) {
        return mobDeathCount(after, before, List.of(serverUUID));
    }

    public static Query<Long> mobDeathCount(long after, long before) {
        return mobDeathCount(after, before, List.of());
    }

    public static Query<Long> mobDeathCount(long after, long before, List<ServerUUID> serverUUIDs) {
        String serverFilter = serverUUIDs.isEmpty() ? "" : SessionsTable.SERVER_ID + " IN " + ServerTable.selectServerIds(serverUUIDs) + AND;
        String serverUUIDFilter = serverUUIDs.isEmpty() ? "" : KillsTable.SERVER_UUID + " IN (" + ServerTable.uuids(serverUUIDs) + ")" + AND;

        String selectDeaths = SELECT + "COALESCE(SUM(" + SessionsTable.DEATHS + "),0) as deaths," + SessionsTable.USER_ID +
                FROM + SessionsTable.TABLE_NAME +
                WHERE + serverFilter
                + SessionsTable.SESSION_END + ">=?" +
                AND + SessionsTable.SESSION_START + "<=?" +
                GROUP_BY + SessionsTable.USER_ID;
        String selectPlayerDeathCounts = SELECT + "COUNT(1) as player_deaths," + KillsTable.VICTIM_UUID +
                FROM + KillsTable.TABLE_NAME +
                WHERE + serverUUIDFilter
                + KillsTable.DATE + ">=?" +
                AND + KillsTable.DATE + "<=?" +
                GROUP_BY + KillsTable.VICTIM_UUID;
        String sql = SELECT + "COALESCE(deaths,0) - COALESCE(player_deaths,0) as mob_deaths" +
                FROM + UsersTable.TABLE_NAME + " u" +
                LEFT_JOIN + '(' + selectDeaths + ") q1 on q1." + SessionsTable.USER_ID + "=u." + UsersTable.ID +
                LEFT_JOIN + '(' + selectPlayerDeathCounts + ") q2 on q2." + KillsTable.VICTIM_UUID + "=u." + UsersTable.USER_UUID;

        return new QueryStatement<>(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setLong(1, after);
                statement.setLong(2, before);
                statement.setLong(3, after);
                statement.setLong(4, before);
            }

            @Override
            public Long processResults(ResultSet set) throws SQLException {
                long total = 0L;
                while (set.next()) {
                    total += set.getLong("mob_deaths");
                }
                return total;
            }
        };
    }

    public static Query<List<String>> topWeaponsOfServer(long after, long before, ServerUUID serverUUID, int limit) {
        return topWeaponsOfServers(after, before, List.of(serverUUID), limit);
    }

    public static Query<List<String>> topWeaponsOfServers(long after, long before, List<ServerUUID> serverUUIDs, int limit) {
        String serverFilter = serverUUIDs.isEmpty() ? "" : KillsTable.SERVER_UUID + " IN (" + ServerTable.uuids(serverUUIDs) + ")" + AND;
        String innerSQL = SELECT + KillsTable.WEAPON + ", COUNT(1) as kills" +
                FROM + KillsTable.TABLE_NAME +
                WHERE + serverFilter
                + KillsTable.DATE + ">=?" +
                AND + KillsTable.DATE + "<=?" +
                GROUP_BY + KillsTable.WEAPON;
        String sql = SELECT + KillsTable.WEAPON +
                FROM + '(' + innerSQL + ") q1" +
                ORDER_BY + "kills DESC LIMIT ?";

        return new QueryStatement<>(sql) {
            @Override
            public void prepare(PreparedStatement statement) throws SQLException {
                statement.setLong(1, after);
                statement.setLong(2, before);
                statement.setInt(3, limit);
            }

            @Override
            public List<String> processResults(ResultSet set) throws SQLException {
                List<String> weapons = new ArrayList<>();
                while (set.next()) {
                    weapons.add(set.getString(KillsTable.WEAPON));
                }
                return weapons;
            }
        };
    }

    public static Query<List<String>> topWeaponsOfPlayer(long after, long before, UUID playerUUID, int limit) {
        String innerSQL = SELECT + KillsTable.WEAPON + ", COUNT(1) as kills" +
                FROM + KillsTable.TABLE_NAME +
                WHERE + KillsTable.KILLER_UUID + "=?" +
                AND + KillsTable.DATE + ">=?" +
                AND + KillsTable.DATE + "<=?" +
                GROUP_BY + KillsTable.WEAPON;
        String sql = SELECT + KillsTable.WEAPON +
                FROM + '(' + innerSQL + ") q1" +
                ORDER_BY + "kills DESC LIMIT ?";

        return db -> db.queryList(sql, RowExtractors.getString(KillsTable.WEAPON), playerUUID, after, before, limit);
    }

    public static Query<List<KillsTable.Row>> fetchRows(int currentId, int rowLimit) {
        String sql = Select.all(KillsTable.TABLE_NAME)
                .where(KillsTable.ID + '>' + currentId)
                .orderBy(KillsTable.ID)
                .limit(rowLimit)
                .toString();
        return db -> db.queryList(sql, KillsTable.Row::extract);
    }
}