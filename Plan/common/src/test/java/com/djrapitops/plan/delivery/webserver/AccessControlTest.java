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
package com.djrapitops.plan.delivery.webserver;

import com.djrapitops.plan.PlanSystem;
import com.djrapitops.plan.delivery.domain.auth.User;
import com.djrapitops.plan.delivery.domain.auth.WebPermission;
import com.djrapitops.plan.delivery.webserver.http.JettyWebserver;
import com.djrapitops.plan.extension.Caller;
import com.djrapitops.plan.gathering.domain.TPS;
import com.djrapitops.plan.identification.Server;
import com.djrapitops.plan.settings.config.PlanConfig;
import com.djrapitops.plan.settings.config.changes.ConfigUpdater;
import com.djrapitops.plan.settings.config.paths.WebserverSettings;
import com.djrapitops.plan.storage.database.Database;
import com.djrapitops.plan.storage.database.queries.DataStoreQueries;
import com.djrapitops.plan.storage.database.sql.tables.extension.ExtensionPluginTable;
import com.djrapitops.plan.storage.database.transactions.StoreServerInformationTransaction;
import com.djrapitops.plan.storage.database.transactions.commands.StoreWebUserTransaction;
import com.djrapitops.plan.storage.database.transactions.events.PlayerRegisterTransaction;
import com.djrapitops.plan.storage.database.transactions.webuser.StoreWebGroupTransaction;
import com.djrapitops.plan.utilities.PassEncryptUtil;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import utilities.*;
import utilities.mocks.PluginMockComponent;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static com.djrapitops.plan.storage.database.sql.building.Sql.SET;
import static com.djrapitops.plan.storage.database.sql.building.Sql.UPDATE;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for limiting user access control based on permissions.
 */
@Execution(ExecutionMode.CONCURRENT)
class AccessControlTest {

    private static final int TEST_PORT_NUMBER = RandomData.randomInt(9005, 9500);
    private static final String QUERY_VIEW_SIMPLE = "%7B%22afterDate%22%3A%2201%2F01%2F1970%22%2C%22afterTime%22%3A%2200%3A00%22%2C%22beforeDate%22%3A%2201%2F01%2F2024%22%2C%22beforeTime%22%3A%2200%3A00%22%2C%22servers%22%3A%5B%5D%7D";

    private static final HTTPConnector CONNECTOR = new HTTPConnector();

    private static PlanSystem system;
    private static String address;
    private static String cookieNoAccess;


    static Stream<Arguments> testCases() {
        return Stream.of(
                Arguments.of("/", WebPermission.ACCESS, 302, 403),
                Arguments.of("/pageExtensionApi.js", WebPermission.ACCESS, 200, 200),
                Arguments.of("/server", WebPermission.ACCESS_SERVER, 302, 403),
                Arguments.of("/server/" + TestConstants.SERVER_UUID_STRING, WebPermission.ACCESS_SERVER, 200, 403),
                Arguments.of("/v1/serverOverview?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_OVERVIEW_NUMBERS, 200, 403),
                Arguments.of("/v1/onlineOverview?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_ONLINE_ACTIVITY_OVERVIEW, 200, 403),
                Arguments.of("/v1/onlineInsights?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_ONLINE_ACTIVITY_OVERVIEW, 200, 403),
                Arguments.of("/v1/sessionsOverview?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_SESSIONS, 200, 403),
                Arguments.of("/v1/playerVersus?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PLAYER_VERSUS, 200, 403),
                Arguments.of("/v1/playerbaseOverview?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PLAYERBASE_OVERVIEW, 200, 403),
                Arguments.of("/v1/performanceOverview?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PERFORMANCE_OVERVIEW, 200, 403),
                Arguments.of("/v1/graph?type=optimizedPerformance&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PERFORMANCE_GRAPHS, 200, 403),
                Arguments.of("/v1/graph?type=aggregatedPing&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PERFORMANCE_GRAPHS, 200, 403),
                Arguments.of("/v1/graph?type=worldPie&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_SESSIONS_WORLD_PIE, 200, 403),
                Arguments.of("/v1/graph?type=activity&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PLAYERBASE_GRAPHS, 200, 403),
                Arguments.of("/v1/graph?type=geolocation&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_GEOLOCATIONS_MAP, 200, 403),
                Arguments.of("/v1/graph?type=uniqueAndNew&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_ONLINE_ACTIVITY_GRAPHS_DAY_BY_DAY, 200, 403),
                Arguments.of("/v1/graph?type=hourlyUniqueAndNew&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_ONLINE_ACTIVITY_GRAPHS_HOUR_BY_HOUR, 200, 403),
                Arguments.of("/v1/graph?type=serverCalendar&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_ONLINE_ACTIVITY_GRAPHS_CALENDAR, 200, 403),
                Arguments.of("/v1/graph?type=punchCard&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_ONLINE_ACTIVITY_GRAPHS_PUNCHCARD, 200, 403),
                Arguments.of("/v1/graph?type=joinAddressByDay&server=" + TestConstants.SERVER_UUID_STRING + "&after=0&before=" + 123456L, WebPermission.PAGE_SERVER_JOIN_ADDRESSES_GRAPHS_TIME, 200, 403),
                Arguments.of("/v1/extensionData?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PLUGINS, 200, 403),
                Arguments.of("/v1/extensionData?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_NETWORK_PLUGINS, 200, 403),
                Arguments.of("/v1/extensionGroupData?server=" + TestConstants.SERVER_UUID_STRING + "&group=alpha&providerName=groupVal&pluginName=Example", WebPermission.PAGE_SERVER_PLUGINS, 200, 403),
                Arguments.of("/v1/extensionGroupData?server=" + TestConstants.SERVER_UUID_STRING + "&group=alpha&providerName=groupVal&pluginName=Example", WebPermission.PAGE_NETWORK_PLUGINS, 200, 403),
                Arguments.of("/v1/extensionGraph?graph=plan_extension_graph_graphextension_test&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_NETWORK_PLUGINS, 200, 403),
                Arguments.of("/v1/extensionGraph?graph=plan_extension_graph_graphextension_test&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PLUGINS, 200, 403),
                Arguments.of("/v1/extensionGraph?graph=plan_extension_graph_graphextension_testplayer&server=" + TestConstants.SERVER_UUID_STRING + "&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.PAGE_PLAYER_PLUGINS, 200, 403),
                Arguments.of("/v1/players?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PLAYERS, 200, 403),
                Arguments.of("/v1/kills?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PLAYER_VERSUS_KILL_LIST, 200, 403),
                Arguments.of("/v1/pingTable?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_GEOLOCATIONS_PING_PER_COUNTRY, 200, 403),
                Arguments.of("/v1/sessions?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_SESSIONS_LIST, 200, 403),
                Arguments.of("/v1/sessions?player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.PAGE_PLAYER_SESSIONS, 200, 403),
                Arguments.of("/v1/retention?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_RETENTION, 200, 403),
                Arguments.of("/v1/joinAddresses", WebPermission.PAGE_NETWORK_RETENTION, 200, 403),
                Arguments.of("/v1/joinAddresses?listOnly=true", WebPermission.PAGE_NETWORK_JOIN_ADDRESSES_GRAPHS_TIME, 200, 403),
                Arguments.of("/v1/joinAddresses?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_RETENTION, 200, 403),
                Arguments.of("/v1/joinAddresses?server=" + TestConstants.SERVER_UUID_STRING + "&listOnly=true", WebPermission.PAGE_SERVER_JOIN_ADDRESSES_GRAPHS_TIME, 200, 403),
                Arguments.of("/network", WebPermission.ACCESS_NETWORK, 302, 403),
                Arguments.of("/v1/network/overview", WebPermission.PAGE_NETWORK_OVERVIEW_NUMBERS, 200, 403),
                Arguments.of("/v1/network/servers", WebPermission.PAGE_NETWORK_SERVER_LIST, 200, 403),
                Arguments.of("/v1/network/sessionsOverview", WebPermission.PAGE_NETWORK_SESSIONS_OVERVIEW, 200, 403),
                Arguments.of("/v1/network/playerbaseOverview", WebPermission.PAGE_NETWORK_PLAYERBASE_OVERVIEW, 200, 403),
                Arguments.of("/v1/sessions", WebPermission.PAGE_NETWORK_SESSIONS_LIST, 200, 403),
                Arguments.of("/v1/graph?type=playersOnline&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_OVERVIEW_PLAYERS_ONLINE_GRAPH, 200, 403),
                Arguments.of("/v1/graph?type=uniqueAndNew", WebPermission.PAGE_NETWORK_OVERVIEW_GRAPHS_DAY_BY_DAY, 200, 403),
                Arguments.of("/v1/graph?type=hourlyUniqueAndNew", WebPermission.PAGE_NETWORK_OVERVIEW_GRAPHS_HOUR_BY_HOUR, 200, 403),
                Arguments.of("/v1/graph?type=serverCalendar", WebPermission.PAGE_NETWORK_OVERVIEW_GRAPHS_CALENDAR, 200, 403),
                Arguments.of("/v1/graph?type=serverPie", WebPermission.PAGE_NETWORK_SESSIONS_SERVER_PIE, 200, 403),
                Arguments.of("/v1/graph?type=activity", WebPermission.PAGE_NETWORK_PLAYERBASE_GRAPHS, 200, 403),
                Arguments.of("/v1/graph?type=geolocation", WebPermission.PAGE_NETWORK_GEOLOCATIONS_MAP, 200, 403),
                Arguments.of("/v1/network/pingTable", WebPermission.PAGE_NETWORK_GEOLOCATIONS_PING_PER_COUNTRY, 200, 403),
                Arguments.of("/player/" + TestConstants.PLAYER_ONE_NAME, WebPermission.ACCESS_PLAYER, 200, 403),
                Arguments.of("/player/" + TestConstants.PLAYER_TWO_NAME, WebPermission.ACCESS_PLAYER, 200, 403),
                Arguments.of("/player/" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.ACCESS_PLAYER, 200, 403),
                Arguments.of("/player/" + TestConstants.PLAYER_TWO_UUID_STRING, WebPermission.ACCESS_PLAYER, 200, 403),
                Arguments.of("/v1/player?player=" + TestConstants.PLAYER_ONE_NAME, WebPermission.ACCESS_PLAYER, 200, 403),
                Arguments.of("/v1/player?player=" + TestConstants.PLAYER_TWO_NAME, WebPermission.ACCESS_PLAYER, 200, 403),
                Arguments.of("/players", WebPermission.ACCESS_PLAYERS, 200, 403),
                Arguments.of("/v1/players", WebPermission.ACCESS_PLAYERS, 200, 403),
                Arguments.of("/query", WebPermission.ACCESS_QUERY, 200, 403),
                Arguments.of("/v1/filters", WebPermission.ACCESS_QUERY, 200, 403),
                Arguments.of("/v1/query", WebPermission.ACCESS_QUERY, 400, 403),
                Arguments.of("/v1/query?q=%5B%5D&view=%7B%22afterDate%22%3A%2224%2F10%2F2022%22%2C%22afterTime%22%3A%2218%3A21%22%2C%22beforeDate%22%3A%2223%2F11%2F2022%22%2C%22beforeTime%22%3A%2217%3A21%22%2C%22servers%22%3A%5B%0A%7B%22serverUUID%22%3A%22" + TestConstants.SERVER_UUID_STRING + "%22%2C%22serverName%22%3A%22" + TestConstants.SERVER_NAME + "%22%2C%22proxy%22%3Afalse%7D%5D%7D", WebPermission.ACCESS_QUERY, 200, 403),
                Arguments.of("/v1/query?q=%5B%7B%22kind%22%3A%22playedBetween%22%2C%22parameters%22%3A%7B%22afterDate%22%3A%2201%2F01%2F1970%22%2C%22afterTime%22%3A%2200%3A00%22%2C%22beforeDate%22%3A%2201%2F01%2F2024%22%2C%22beforeTime%22%3A%2200%3A00%22%7D%7D%5D&view=" + QUERY_VIEW_SIMPLE, WebPermission.PAGE_NETWORK_OVERVIEW_GRAPHS_CALENDAR, 200, 403),
                Arguments.of("/v1/query?q=%5B%7B%22kind%22%3A%22playedBetween%22%2C%22parameters%22%3A%7B%22afterDate%22%3A%2201%2F01%2F1970%22%2C%22afterTime%22%3A%2200%3A00%22%2C%22beforeDate%22%3A%2201%2F01%2F2024%22%2C%22beforeTime%22%3A%2200%3A00%22%7D%7D%5D&view=" + QUERY_VIEW_SIMPLE, WebPermission.PAGE_SERVER_ONLINE_ACTIVITY_GRAPHS_CALENDAR, 200, 403),
                Arguments.of("/v1/query?q=%5B%7B%22kind%22%3A%22geolocations%22%2C%22parameters%22%3A%7B%22selected%22%3A%22%5B%5C%22FIN%5C%22%5D%22%7D%7D%5D&view=" + QUERY_VIEW_SIMPLE, WebPermission.PAGE_NETWORK_GEOLOCATIONS_MAP, 200, 403),
                Arguments.of("/v1/query?q=%5B%7B%22kind%22%3A%22geolocations%22%2C%22parameters%22%3A%7B%22selected%22%3A%22%5B%5C%22FIN%5C%22%5D%22%7D%7D%5D&view=" + QUERY_VIEW_SIMPLE, WebPermission.PAGE_SERVER_GEOLOCATIONS_MAP, 200, 403),
                Arguments.of("/v1/errors", WebPermission.ACCESS_ERRORS, 200, 403),
                Arguments.of("/errors", WebPermission.ACCESS_ERRORS, 200, 403),
                Arguments.of("/v1/network/listServers", WebPermission.PAGE_NETWORK_PERFORMANCE, 200, 403),
                Arguments.of("/v1/network/serverOptions", WebPermission.PAGE_NETWORK_PERFORMANCE, 200, 403),
                Arguments.of("/v1/network/performanceOverview?servers=[" + TestConstants.SERVER_UUID_STRING + "]", WebPermission.PAGE_NETWORK_PERFORMANCE, 200, 403),
                Arguments.of("/v1/version", WebPermission.ACCESS, 200, 200),
                Arguments.of("/v1/whoami", WebPermission.ACCESS, 200, 200),
                Arguments.of("/v1/metadata", WebPermission.ACCESS, 200, 200),
                Arguments.of("/v1/networkMetadata", WebPermission.ACCESS, 200, 200),
                Arguments.of("/v1/serverIdentity?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.ACCESS_SERVER, 200, 403),
                Arguments.of("/v1/locale", WebPermission.ACCESS, 200, 200),
                Arguments.of("/v1/locale/EN", WebPermission.ACCESS, 200, 200),
                Arguments.of("/v1/locale/NonexistingLanguage", WebPermission.ACCESS, 404, 404),
                Arguments.of("/docs/swagger.json", WebPermission.ACCESS_DOCS, 200, 403),
                Arguments.of("/docs", WebPermission.ACCESS_DOCS, 200, 403),
                Arguments.of("/pageExtensionApi.js", WebPermission.ACCESS, 200, 200),
                Arguments.of("/manage", WebPermission.MANAGE_GROUPS, 200, 403),
                Arguments.of("/v1/groupPermissions?group=admin", WebPermission.MANAGE_GROUPS, 200, 403),
                Arguments.of("/v1/webGroups", WebPermission.MANAGE_GROUPS, 200, 403),
                Arguments.of("/v1/deleteGroup?group=admin&moveTo=no_access", WebPermission.MANAGE_GROUPS, 405, 403),
                Arguments.of("/v1/saveGroupPermissions?group=admin", WebPermission.MANAGE_GROUPS, 405, 403),
                Arguments.of("/v1/preferences", WebPermission.ACCESS, 200, 200),
                Arguments.of("/v1/storePreferences", WebPermission.ACCESS, 405, 405),
                Arguments.of("/v1/pluginHistory?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_NETWORK_PLUGIN_HISTORY, 200, 403),
                Arguments.of("/v1/pluginHistory?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_PLUGIN_HISTORY, 200, 403),
                Arguments.of("/v1/gameAllowlistBounces?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_ALLOWLIST_BOUNCE, 200, 403),
                Arguments.of("/v1/theme?theme=default", WebPermission.ACCESS, 200, 200),
                Arguments.of("/v1/saveTheme?theme=default", WebPermission.MANAGE_THEMES, 405, 403),
                Arguments.of("/v1/deleteTheme?theme=default", WebPermission.MANAGE_THEMES, 405, 403),
                Arguments.of("/theme-editor", WebPermission.ACCESS_THEME_EDITOR, 200, 403),
                Arguments.of("/theme-editor/new", WebPermission.ACCESS_THEME_EDITOR, 200, 403),
                Arguments.of("/theme-editor/delete", WebPermission.ACCESS_THEME_EDITOR, 200, 403),
                Arguments.of("/theme-editor/default", WebPermission.ACCESS_THEME_EDITOR, 200, 403),
                Arguments.of("/v1/playersOnline", WebPermission.PAGE_NETWORK_OVERVIEW_GRAPHS_ONLINE, 200, 403),
                Arguments.of("/v1/playersOnline?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_OVERVIEW_PLAYERS_ONLINE_GRAPH, 200, 403),
                Arguments.of("/v1/statistics", WebPermission.PAGE_NETWORK_STATISTICS_BY_SERVER, 200, 403),
                Arguments.of("/v1/statistics?aggregate=true", WebPermission.PAGE_NETWORK_STATISTICS_AGGREGATE, 200, 403),
                Arguments.of("/v1/statistics?server=" + TestConstants.SERVER_UUID_STRING, WebPermission.PAGE_SERVER_STATISTICS, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME", WebPermission.DATA_NETWORK_PLAYTIME, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_PLAYTIME, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_PLAYTIME, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_DAY_AVERAGE", WebPermission.DATA_NETWORK_PLAYTIME_PER_DAY_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_DAY_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_PLAYTIME_PER_DAY_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_DAY_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_PLAYTIME_PER_DAY_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME", WebPermission.DATA_NETWORK_AFK_TIME, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_AFK_TIME, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_AFK_TIME, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_PERCENTAGE", WebPermission.DATA_NETWORK_AFK_TIME, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_PERCENTAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_AFK_TIME, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_PERCENTAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_AFK_TIME, 400, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_REGULAR_PLAYER_AVERAGE", WebPermission.DATA_NETWORK_AFK_TIME_REGULAR_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_REGULAR_PLAYER_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_AFK_TIME_REGULAR_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_REGULAR_PLAYER_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_PERCENTAGE_REGULAR_PLAYER_AVERAGE", WebPermission.DATA_NETWORK_AFK_TIME_PERCENTAGE_REGULAR_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_PERCENTAGE_REGULAR_PLAYER_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_AFK_TIME_PERCENTAGE_REGULAR_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=AFK_TIME_PERCENTAGE_REGULAR_PLAYER_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MOST_ACTIVE_GAME_MODE", WebPermission.DATA_NETWORK_MOST_ACTIVE_GAME_MODE, 200, 403),
                Arguments.of("/v1/datapoint?type=MOST_ACTIVE_GAME_MODE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MOST_ACTIVE_GAME_MODE, 200, 403),
                Arguments.of("/v1/datapoint?type=MOST_ACTIVE_GAME_MODE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_MOST_ACTIVE_GAME_MODE, 200, 403),
                Arguments.of("/v1/datapoint?type=MOST_ACTIVE_WORLD", WebPermission.DATA_NETWORK_MOST_ACTIVE_WORLD, 200, 403),
                Arguments.of("/v1/datapoint?type=MOST_ACTIVE_WORLD&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MOST_ACTIVE_WORLD, 200, 403),
                Arguments.of("/v1/datapoint?type=MOST_ACTIVE_WORLD&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_MOST_ACTIVE_WORLD, 200, 403),
                Arguments.of("/v1/datapoint?type=SERVER_OCCUPIED", WebPermission.DATA_NETWORK_SERVER_OCCUPIED, 200, 403),
                Arguments.of("/v1/datapoint?type=SERVER_OCCUPIED&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_SERVER_OCCUPIED, 200, 403),
                Arguments.of("/v1/datapoint?type=SERVER_OCCUPIED&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=WORLD_PIE", WebPermission.DATA_NETWORK_WORLD_PIE, 200, 403),
                Arguments.of("/v1/datapoint?type=WORLD_PIE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_WORLD_PIE, 200, 403),
                Arguments.of("/v1/datapoint?type=WORLD_PIE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_WORLD_PIE, 200, 403),
                Arguments.of("/v1/datapoint?type=SERVER_PIE", WebPermission.DATA_NETWORK_SERVER_PIE, 200, 403),
                Arguments.of("/v1/datapoint?type=SERVER_PIE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_SERVER_PIE, 200, 403),
                Arguments.of("/v1/datapoint?type=SERVER_PIE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_SERVER_PIE, 200, 403),
                Arguments.of("/v1/datapoint?type=UNIQUE_PLAYERS_COUNT", WebPermission.DATA_NETWORK_UNIQUE_PLAYERS_COUNT, 200, 403),
                Arguments.of("/v1/datapoint?type=UNIQUE_PLAYERS_COUNT&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_UNIQUE_PLAYERS_COUNT, 200, 403),
                Arguments.of("/v1/datapoint?type=UNIQUE_PLAYERS_COUNT&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=UNIQUE_PLAYERS_AVERAGE", WebPermission.DATA_NETWORK_UNIQUE_PLAYERS_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=UNIQUE_PLAYERS_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_UNIQUE_PLAYERS_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=UNIQUE_PLAYERS_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYERS", WebPermission.DATA_NETWORK_NEW_PLAYERS, 200, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYERS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_NEW_PLAYERS, 200, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYERS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=TOTAL_PLAYERS", WebPermission.DATA_NETWORK_TOTAL_PLAYERS, 200, 403),
                Arguments.of("/v1/datapoint?type=TOTAL_PLAYERS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_TOTAL_PLAYERS, 200, 403),
                Arguments.of("/v1/datapoint?type=TOTAL_PLAYERS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYERS_AVERAGE", WebPermission.DATA_NETWORK_NEW_PLAYERS_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYERS_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_NEW_PLAYERS_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYERS_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYER_RETENTION", WebPermission.DATA_NETWORK_NEW_PLAYER_RETENTION, 200, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYER_RETENTION&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_NEW_PLAYER_RETENTION, 200, 403),
                Arguments.of("/v1/datapoint?type=NEW_PLAYER_RETENTION&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=SESSION_COUNT", WebPermission.DATA_NETWORK_SESSION_COUNT, 200, 403),
                Arguments.of("/v1/datapoint?type=SESSION_COUNT&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_SESSION_COUNT, 200, 403),
                Arguments.of("/v1/datapoint?type=SESSION_COUNT&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_SESSION_COUNT, 200, 403),
                Arguments.of("/v1/datapoint?type=SESSION_LENGTH_AVERAGE", WebPermission.DATA_NETWORK_SESSION_LENGTH_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=SESSION_LENGTH_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_SESSION_LENGTH_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=SESSION_LENGTH_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_SESSION_LENGTH_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=SESSION_LENGTH_REGULAR_PLAYER_AVERAGE", WebPermission.DATA_NETWORK_SESSION_LENGTH_REGULAR_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=SESSION_LENGTH_REGULAR_PLAYER_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_SESSION_LENGTH_REGULAR_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=SESSION_LENGTH_REGULAR_PLAYER_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_PLAYER_AVERAGE", WebPermission.DATA_NETWORK_PLAYTIME_PER_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_PLAYER_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_PLAYTIME_PER_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_PLAYER_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_REGULAR_PLAYER_AVERAGE", WebPermission.DATA_NETWORK_PLAYTIME_PER_REGULAR_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_REGULAR_PLAYER_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_PLAYTIME_PER_REGULAR_PLAYER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYTIME_PER_REGULAR_PLAYER_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE_PEAK", WebPermission.DATA_NETWORK_PLAYERS_ONLINE_PEAK, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE_PEAK&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_PLAYERS_ONLINE_PEAK, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE_PEAK&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE", WebPermission.DATA_NETWORK_PLAYERS_ONLINE_CURRENT, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_PLAYERS_ONLINE_CURRENT, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=UPTIME_CURRENT", WebPermission.DATA_NETWORK_UPTIME_CURRENT, 200, 403),
                Arguments.of("/v1/datapoint?type=UPTIME_CURRENT&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_UPTIME_CURRENT, 200, 403),
                Arguments.of("/v1/datapoint?type=UPTIME_CURRENT&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=UPTIME", WebPermission.DATA_NETWORK_UPTIME, 200, 403),
                Arguments.of("/v1/datapoint?type=UPTIME&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_UPTIME, 200, 403),
                Arguments.of("/v1/datapoint?type=UPTIME&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=DOWNTIME", WebPermission.DATA_NETWORK_DOWNTIME, 200, 403),
                Arguments.of("/v1/datapoint?type=DOWNTIME&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_DOWNTIME, 200, 403),
                Arguments.of("/v1/datapoint?type=DOWNTIME&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=REGULAR_PLAYERS", WebPermission.DATA_NETWORK_REGULAR_PLAYERS, 200, 403),
                Arguments.of("/v1/datapoint?type=REGULAR_PLAYERS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_REGULAR_PLAYERS, 200, 403),
                Arguments.of("/v1/datapoint?type=REGULAR_PLAYERS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=NEW_TO_REGULAR", WebPermission.DATA_NETWORK_NEW_TO_REGULAR, 200, 403),
                Arguments.of("/v1/datapoint?type=NEW_TO_REGULAR&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_NEW_TO_REGULAR, 200, 403),
                Arguments.of("/v1/datapoint?type=NEW_TO_REGULAR&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=REGULAR_TO_INACTIVE", WebPermission.DATA_NETWORK_REGULAR_TO_INACTIVE, 200, 403),
                Arguments.of("/v1/datapoint?type=REGULAR_TO_INACTIVE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_REGULAR_TO_INACTIVE, 200, 403),
                Arguments.of("/v1/datapoint?type=REGULAR_TO_INACTIVE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=DEATHS", WebPermission.DATA_NETWORK_DEATHS, 200, 403),
                Arguments.of("/v1/datapoint?type=DEATHS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_DEATHS, 200, 403),
                Arguments.of("/v1/datapoint?type=DEATHS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_DEATHS, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYER_KILLS", WebPermission.DATA_NETWORK_PLAYER_KILLS, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYER_KILLS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_PLAYER_KILLS, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYER_KILLS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_PLAYER_KILLS, 200, 403),
                Arguments.of("/v1/datapoint?type=KDR_AVERAGE", WebPermission.DATA_NETWORK_KDR_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=KDR_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_KDR_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=KDR_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_KDR_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_KDR_AVERAGE", WebPermission.DATA_NETWORK_MOB_KDR_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_KDR_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MOB_KDR_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_KDR_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_MOB_KDR_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_KILLS", WebPermission.DATA_NETWORK_MOB_KILLS, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_KILLS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MOB_KILLS, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_KILLS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_MOB_KILLS, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_DEATHS", WebPermission.DATA_NETWORK_MOB_DEATHS, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_DEATHS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MOB_DEATHS, 200, 403),
                Arguments.of("/v1/datapoint?type=MOB_DEATHS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_MOB_DEATHS, 200, 403),
                Arguments.of("/v1/datapoint?type=TPS_AVERAGE", WebPermission.DATA_NETWORK, 400, 403),
                Arguments.of("/v1/datapoint?type=TPS_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_TPS_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=TPS_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=TPS_LOW_SPIKES", WebPermission.DATA_NETWORK_TPS_LOW_SPIKES, 200, 403),
                Arguments.of("/v1/datapoint?type=TPS_LOW_SPIKES&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_TPS_LOW_SPIKES, 200, 403),
                Arguments.of("/v1/datapoint?type=TPS_LOW_SPIKES&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=CPU_AVERAGE", WebPermission.DATA_NETWORK, 200, 403),
                Arguments.of("/v1/datapoint?type=CPU_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_CPU_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=CPU_IMPACT_PER_PLAYER", WebPermission.DATA_NETWORK_CPU_IMPACT_PER_PLAYER, 200, 403),
                Arguments.of("/v1/datapoint?type=CPU_IMPACT_PER_PLAYER&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_CPU_IMPACT_PER_PLAYER, 200, 403),
                Arguments.of("/v1/datapoint?type=CPU_IMPACT_PER_PLAYER&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=CPU_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=RAM_AVERAGE", WebPermission.DATA_NETWORK, 400, 403),
                Arguments.of("/v1/datapoint?type=RAM_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_RAM_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=RAM_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MSPT_AVERAGE", WebPermission.DATA_NETWORK_MSPT_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MSPT_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MSPT_JITTER_AVERAGE", WebPermission.DATA_NETWORK_MSPT_JITTER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_JITTER_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MSPT_JITTER_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_JITTER_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MSPT_JITTER_MAX", WebPermission.DATA_NETWORK_MSPT_JITTER_MAX, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_JITTER_MAX&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MSPT_JITTER_MAX, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_JITTER_MAX&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MSPT_AVERAGE_LOW_TPS", WebPermission.DATA_NETWORK_MSPT_AVERAGE_LOW_TPS, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_AVERAGE_LOW_TPS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MSPT_AVERAGE_LOW_TPS, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_AVERAGE_LOW_TPS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MSPT_MAX_95TH_LOW_TPS", WebPermission.DATA_NETWORK_MSPT_MAX_95TH_LOW_TPS, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_MAX_95TH_LOW_TPS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MSPT_MAX_95TH_LOW_TPS, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_MAX_95TH_LOW_TPS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MSPT_MAX_95TH", WebPermission.DATA_NETWORK_MSPT_MAX_95TH, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_MAX_95TH&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MSPT_MAX_95TH, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_MAX_95TH&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MSPT_IMPACT_PER_PLAYER", WebPermission.DATA_NETWORK_MSPT_IMPACT_PER_PLAYER, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_IMPACT_PER_PLAYER&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MSPT_IMPACT_PER_PLAYER, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_IMPACT_PER_PLAYER&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=MSPT_IMPACT_PER_CHUNK", WebPermission.DATA_NETWORK_MSPT_IMPACT_PER_CHUNK, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_IMPACT_PER_CHUNK&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_MSPT_IMPACT_PER_CHUNK, 200, 403),
                Arguments.of("/v1/datapoint?type=MSPT_IMPACT_PER_CHUNK&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE_AVERAGE", WebPermission.DATA_NETWORK, 400, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_PLAYERS_ONLINE_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=PLAYERS_ONLINE_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=ENTITIES_AVERAGE", WebPermission.DATA_NETWORK_ENTITIES_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=ENTITIES_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_ENTITIES_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=ENTITIES_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=ENTITIES_PER_CHUNK", WebPermission.DATA_NETWORK_ENTITIES_PER_CHUNK, 200, 403),
                Arguments.of("/v1/datapoint?type=ENTITIES_PER_CHUNK&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_ENTITIES_PER_CHUNK, 200, 403),
                Arguments.of("/v1/datapoint?type=ENTITIES_PER_CHUNK&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=CHUNKS_AVERAGE", WebPermission.DATA_NETWORK_CHUNKS_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=CHUNKS_AVERAGE&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_CHUNKS_AVERAGE, 200, 403),
                Arguments.of("/v1/datapoint?type=CHUNKS_AVERAGE&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=CHUNKS_PER_PLAYER", WebPermission.DATA_NETWORK_CHUNKS_PER_PLAYER, 200, 403),
                Arguments.of("/v1/datapoint?type=CHUNKS_PER_PLAYER&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_CHUNKS_PER_PLAYER, 200, 403),
                Arguments.of("/v1/datapoint?type=CHUNKS_PER_PLAYER&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=DISK_MAX", WebPermission.DATA_NETWORK, 400, 403),
                Arguments.of("/v1/datapoint?type=DISK_MAX&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_DISK_MAX, 200, 403),
                Arguments.of("/v1/datapoint?type=DISK_MAX&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=DISK_MIN", WebPermission.DATA_NETWORK, 400, 403),
                Arguments.of("/v1/datapoint?type=DISK_MIN&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_DISK_MIN, 200, 403),
                Arguments.of("/v1/datapoint?type=DISK_MIN&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER, 400, 403),
                Arguments.of("/v1/datapoint?type=TOP_WEAPONS", WebPermission.DATA_NETWORK_TOP_WEAPONS, 200, 403),
                Arguments.of("/v1/datapoint?type=TOP_WEAPONS&server=" + TestConstants.SERVER_UUID_STRING, WebPermission.DATA_SERVER_TOP_WEAPONS, 200, 403),
                Arguments.of("/v1/datapoint?type=TOP_WEAPONS&player=" + TestConstants.PLAYER_ONE_UUID_STRING, WebPermission.DATA_PLAYER_TOP_WEAPONS, 200, 403)
        );
    }

    @BeforeAll
    static void setUpClass(@TempDir Path tempDir) throws Exception {
        File file = tempDir.resolve("TestCert.p12").toFile();
        File testCert = TestResources.getTestResourceFile("TestCert.p12", ConfigUpdater.class);
        Files.copy(testCert.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);

        String absolutePath = file.getAbsolutePath();

        PluginMockComponent component = new PluginMockComponent(tempDir);
        system = component.getPlanSystem();
        TestErrorLogger.throwErrors(true);

        PlanConfig config = system.getConfigSystem().getConfig();

        config.set(WebserverSettings.CERTIFICATE_PATH, absolutePath);
        config.set(WebserverSettings.CERTIFICATE_KEYPASS, "test");
        config.set(WebserverSettings.CERTIFICATE_STOREPASS, "test");
        config.set(WebserverSettings.CERTIFICATE_ALIAS, "test");

        config.set(WebserverSettings.PORT, TEST_PORT_NUMBER);
        JettyWebserver.setEnableRateLimiting(false);

        system.enable();

        User userNoAccess = new User("test0", "console", null, PassEncryptUtil.createHash("testPass"), "no_access", Collections.emptyList());

        storeData(userNoAccess);

        assertTrue(system.getWebServerSystem().getWebServer().isUsingHTTPS());
        assertTrue(system.getWebServerSystem().getWebServer().isAuthRequired());

        address = "https://localhost:" + TEST_PORT_NUMBER;
        cookieNoAccess = login(address, userNoAccess.getUsername());
    }

    private static void storeData(User userNoAccess) {
        Database database = system.getDatabaseSystem().getDatabase();
        database.executeTransaction(new StoreWebUserTransaction(userNoAccess));

        database.executeTransaction(new PlayerRegisterTransaction(TestConstants.PLAYER_ONE_UUID, () -> 0L, TestConstants.PLAYER_ONE_NAME));
        database.executeTransaction(new PlayerRegisterTransaction(TestConstants.PLAYER_TWO_UUID, () -> 0L, TestConstants.PLAYER_TWO_NAME));
        database.executeTransaction(new StoreServerInformationTransaction(new Server(
                TestConstants.SERVER_UUID,
                TestConstants.SERVER_NAME,
                address,
                TestConstants.VERSION)));
        for (TPS tps : RandomData.randomDateOrderedTPS(1)) {
            database.executeInTransaction(DataStoreQueries.storeTPS(TestConstants.SERVER_UUID, tps)).join();
        }
        database.executeInTransaction(DataStoreQueries.storeTPS(TestConstants.SERVER_UUID, RandomData.randomTPSAtDate(System.currentTimeMillis() - TimeUnit.SECONDS.toMillis(5))));

        Caller caller = system.getApiServices().getExtensionService().register(new TestExtensions.PlayerExtension())
                .orElseThrow(AssertionError::new);
        system.getApiServices().getExtensionService().register(new TestExtensions.GraphExtension());
        caller.updatePlayerData(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME);

        // System server uuid differs from test data uuid
        database.executeInTransaction(UPDATE + ExtensionPluginTable.TABLE_NAME + SET +
                ExtensionPluginTable.SERVER_UUID + "='" + TestConstants.SERVER_UUID_STRING + "'");
    }

    @AfterAll
    static void tearDownClass() {
        if (system != null) {
            system.disable();
        }
    }

    public static String login(String address, String username) throws IOException, KeyManagementException, NoSuchAlgorithmException {
        HttpURLConnection loginConnection = null;
        String cookie;
        try {
            loginConnection = CONNECTOR.getConnection("POST", address + "/auth/login");
            loginConnection.setDoOutput(true);
            loginConnection.getOutputStream().write(("user=" + username + "&password=testPass").getBytes());
            try (InputStream in = loginConnection.getInputStream()) {
                String responseBody = new String(IOUtils.toByteArray(in));
                assertTrue(responseBody.contains("\"success\":true"), () -> "Not successful: " + responseBody);
                cookie = loginConnection.getHeaderField("Set-Cookie").split(";")[0];
                System.out.println("Got cookie: " + cookie);
            }
        } finally {
            if (loginConnection != null) loginConnection.disconnect();
        }
        return cookie;
    }

    static Stream<Arguments> selfScopingBypassCases() {
        return Stream.of(
                Arguments.of(
                        "/v1/player?player=" + TestConstants.PLAYER_TWO_UUID_STRING,
                        new WebPermission[]{WebPermission.ACCESS_PLAYER_SELF},
                        "access.player_self should not bypass self-scoping for /v1/player?player={uuid}"
                ),
                Arguments.of(
                        "/player/" + TestConstants.PLAYER_TWO_UUID_STRING + "/raw",
                        new WebPermission[]{WebPermission.ACCESS_PLAYER_SELF, WebPermission.ACCESS_RAW_PLAYER_DATA},
                        "access.player_self + access.raw.player_data should not bypass self-scoping for /player/{uuid}/raw"
                ),
                Arguments.of(
                        "/v1/sessions?player=" + TestConstants.PLAYER_TWO_UUID_STRING,
                        new WebPermission[]{WebPermission.PAGE_PLAYER_SESSIONS},
                        "page.player_sessions should enforce self-scoping for /v1/sessions?player=X"
                ),
                Arguments.of(
                        "/v1/extensionGraph?graph=plan_extension_graph_graphextension_testplayer&server=" + TestConstants.SERVER_UUID_STRING + "&player=" + TestConstants.PLAYER_TWO_UUID_STRING,
                        new WebPermission[]{WebPermission.PAGE_PLAYER_PLUGINS},
                        "page.player_plugins should enforce self-scoping for /v1/extensionGraph?player=X"
                )
        );
    }

    @DisplayName("Access control test")
    @ParameterizedTest(name = "{0}: Permission {1}, expecting {2} with & {3} without permission")
    @MethodSource("testCases")
    void accessControlTest(String resource, WebPermission permission, int expectedWithPermission, int expectedWithout) throws Exception {
        String cookie = login(address, createUserWithPermissions(resource, permission, WebPermission.ACCESS_PLAYER_SELF).getUsername());
        int responseCodeWithPermission = access(resource, cookie);
        int responseCodeWithout = access(resource, cookieNoAccess);

        assertAll(
                () -> assertEquals(expectedWithPermission, responseCodeWithPermission,
                        () -> "Permission '" + permission.getPermission() + "', Wrong response code for " + resource + ", expected " + expectedWithPermission + " but was " + responseCodeWithPermission),
                () -> assertEquals(expectedWithout, responseCodeWithout,
                        () -> "No Permissions, Wrong response code for " + resource + ", expected " + expectedWithout + " but was " + responseCodeWithout)
        );
    }

    @DisplayName("Self-scoping should prevent accessing other player's data")
    @ParameterizedTest(name = "{2}")
    @MethodSource("selfScopingBypassCases")
    void selfScopingBypassTest(String resource, WebPermission[] permissions, String description) throws Exception {
        // Create a user linked to PLAYER_ONE with restricted permissions
        User user = createUserWithPlayerUUID(
                TestConstants.PLAYER_ONE_UUID,
                TestConstants.PLAYER_ONE_NAME,
                permissions
        );
        String cookie = login(address, user.getUsername());

        // The user is PLAYER_ONE trying to access PLAYER_TWO's data
        // Expected: 403 (Forbidden) - access control should block the request
        // Actual (vulnerable): 404 (Not Found) or 200 - access control is bypassed
        int responseCode = access(resource, cookie);

        assertEquals(403, responseCode,
                () -> description + " - Expected 403 but got " + responseCode + " for " + resource
                        + " (access control bypassed: user linked to PLAYER_ONE accessed PLAYER_TWO's data)"
        );
    }

    @DisplayName("Access test player/uuid/raw")
    @Test
    void playerRawAccess() throws Exception {
        String resource = "/player/" + TestConstants.PLAYER_ONE_UUID + "/raw";
        int expectedWithPermission = 200;
        int expectedWithout = 403;
        String cookie = login(address, createUserWithPermissions(resource, WebPermission.ACCESS_PLAYER, WebPermission.ACCESS_RAW_PLAYER_DATA).getUsername());
        String cookieJustPage = login(address, createUserWithPermissions(resource, WebPermission.ACCESS_PLAYER).getUsername());
        int responseCodeWithPermission = access(resource, cookie);
        int responseCodeJustPage = access(resource, cookieJustPage);
        int responseCodeWithout = access(resource, cookieNoAccess);

        assertAll(
                () -> assertEquals(expectedWithPermission, responseCodeWithPermission,
                        () -> "Permission 'access.player', 'access.raw.player.data', Wrong response code for " + resource + ", expected " + expectedWithPermission + " but was " + responseCodeWithPermission),
                () -> assertEquals(expectedWithout, responseCodeJustPage,
                        () -> "Just page visibility permissions, Wrong response code for " + resource + ", expected " + expectedWithout + " but was " + responseCodeJustPage),
                () -> assertEquals(expectedWithout, responseCodeWithout,
                        () -> "No Permissions, Wrong response code for " + resource + ", expected " + expectedWithout + " but was " + responseCodeWithout)
        );
    }

    private User createUserWithPermissions(String resource, WebPermission... permissions) {
        Database db = system.getDatabaseSystem().getDatabase();

        String groupName = StringUtils.truncate(resource, 75);
        db.executeTransaction(
                new StoreWebGroupTransaction(groupName, Arrays.stream(permissions).map(WebPermission::getPermission).toList())
        ).join();

        User user = new User(RandomData.randomString(45), "console", TestConstants.PLAYER_ONE_UUID, PassEncryptUtil.createHash("testPass"), groupName, Collections.emptyList());
        db.executeTransaction(new StoreWebUserTransaction(user)).join();

        return user;
    }

    private User createUserWithPlayerUUID(UUID playerUUID, String playerName, WebPermission... permissions) {
        Database db = system.getDatabaseSystem().getDatabase();

        String groupName = RandomData.randomString(40);
        db.executeTransaction(
                new StoreWebGroupTransaction(groupName, Arrays.stream(permissions).map(WebPermission::getPermission).toList())
        ).join();

        User user = new User(RandomData.randomString(45), playerName, playerUUID, PassEncryptUtil.createHash("testPass"), groupName, Collections.emptyList());
        db.executeTransaction(new StoreWebUserTransaction(user)).join();

        return user;
    }

    private int access(String resource, String cookie) throws IOException, KeyManagementException, NoSuchAlgorithmException {
        HttpURLConnection connection = null;
        try {
            connection = CONNECTOR.getConnection("GET", address + resource);
            connection.setRequestProperty("Cookie", cookie);

            return connection.getResponseCode();
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

}
