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
package com.djrapitops.plan.delivery.export;

import com.djrapitops.plan.delivery.rendering.json.datapoint.DatapointType;
import com.djrapitops.plan.delivery.web.resolver.Response;
import com.djrapitops.plan.delivery.web.resolver.exception.NotFoundException;
import com.djrapitops.plan.delivery.web.resolver.request.Request;
import com.djrapitops.plan.delivery.webserver.resolver.json.RootJSONResolver;
import com.djrapitops.plan.exceptions.WebUserAuthException;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionGroupDataIdentifier;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionGroupNamesQuery;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionInformationQueries;
import com.djrapitops.plan.extension.implementation.storage.queries.graph.ExtensionGraphQueries;
import com.djrapitops.plan.identification.Server;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.settings.config.PlanConfig;
import com.djrapitops.plan.storage.database.DBSystem;
import com.djrapitops.plan.storage.database.Database;
import com.djrapitops.plan.storage.database.sql.tables.extension.TableType;
import com.djrapitops.plan.storage.file.PlanFiles;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Handles exporting of /network page html, data and resources.
 *
 * @author AuroraLS3
 */
@Singleton
public class NetworkPageExporter extends FileExporter {

    private final PlanFiles files;
    private final PlanConfig config;
    private final DBSystem dbSystem;
    private final RootJSONResolver jsonHandler;

    @Inject
    public NetworkPageExporter(
            PlanFiles files,
            PlanConfig config,
            DBSystem dbSystem,
            RootJSONResolver jsonHandler
    ) {
        this.files = files;
        this.config = config;
        this.dbSystem = dbSystem;
        this.jsonHandler = jsonHandler;
    }

    public static String[] getRedirections() {
        return new String[]{
                "network",
                "network/overview",
                "network/serversOverview",
                "network/sessions",
                "network/playerbase",
                "network/join-addresses",
                "network/retention",
                "network/players",
                "network/geolocations",
                "network/plugins-overview",
                "network/statistics",
        };
    }

    /**
     * Perform export for a network page.
     *
     * @param toDirectory Path to Export directory
     * @param server      Server to export as Network page, {@link Server#isProxy()} assumed true.
     * @throws IOException       If a template can not be read from jar/disk or the result written
     * @throws NotFoundException If a file or resource that is being exported can not be found
     */
    public void export(Path toDirectory, Server server) throws IOException {
        Database.State dbState = dbSystem.getDatabase().getState();
        if (dbState == Database.State.CLOSED || dbState == Database.State.CLOSING) return;

        exportJSON(toDirectory, server.getUuid());
        exportReactRedirects(toDirectory);
    }

    private void exportReactRedirects(Path toDirectory) throws IOException {
        exportReactRedirects(toDirectory, files, config, getRedirections());
    }

    /**
     * Perform export for a network page json payload.
     *
     * @param toDirectory Path to Export directory
     * @param serverUUID  Server to export as Network page, {@link Server#isProxy()} assumed true.
     * @throws IOException       If a template can not be read from jar/disk or the result written
     * @throws NotFoundException If a file or resource that is being exported can not be found
     */
    public void exportJSON(Path toDirectory, ServerUUID serverUUID) throws IOException {
        long month = TimeUnit.DAYS.toMillis(30);
        long monthAgo = System.currentTimeMillis() - month;
        String datapointType = "datapoint?type=";
        String after = "&after=" + monthAgo;
        String afterMillis = "&afterMillisAgo=";
        String beforeMillis = "&beforeMillisAgo=";
        exportExtensionGroupDataJSON(toDirectory, serverUUID);
        exportJSON(toDirectory,
                "graph?type=playersOnline&server=" + serverUUID,
                "graph?type=playersOnlineProxies",
                "graph?type=uniqueAndNew",
                "graph?type=hourlyUniqueAndNew",
                "graph?type=serverPie",
                "graph?type=joinAddressByDay",
                "graph?type=activity",
                "graph?type=geolocation",
                "graph?type=uniqueAndNew",
                "graph?type=serverCalendar",
                "network/pingTable",
                "sessions",
                "statistics",
                "statistics?aggregate=true",
                "extensionData?server=" + serverUUID,
                "retention",
                "joinAddresses",
                "playersTable",
                datapointType + DatapointType.PLAYTIME,
                datapointType + DatapointType.PLAYTIME + after,
                datapointType + DatapointType.PLAYTIME + afterMillis + month,
                datapointType + DatapointType.AFK_TIME + after,
                datapointType + DatapointType.AFK_TIME + afterMillis + month,
                datapointType + DatapointType.AFK_TIME_PERCENTAGE + after,
                datapointType + DatapointType.AFK_TIME_PERCENTAGE + afterMillis + month,
                datapointType + DatapointType.SERVER_OCCUPIED + afterMillis + month,
                datapointType + DatapointType.MOST_ACTIVE_GAME_MODE + afterMillis + month,
                datapointType + DatapointType.WORLD_PIE + after,
                datapointType + DatapointType.SERVER_PIE + afterMillis + month,
                datapointType + DatapointType.UNIQUE_PLAYERS_COUNT + afterMillis + month,
                datapointType + DatapointType.UNIQUE_PLAYERS_COUNT + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.UNIQUE_PLAYERS_COUNT + afterMillis + TimeUnit.DAYS.toMillis(1),
                datapointType + DatapointType.TOTAL_PLAYERS,
                datapointType + DatapointType.NEW_PLAYERS + afterMillis + month,
                datapointType + DatapointType.NEW_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.NEW_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(1),
                datapointType + DatapointType.REGULAR_PLAYERS,
                datapointType + DatapointType.PLAYERS_ONLINE,
                datapointType + DatapointType.PLAYERS_ONLINE_PEAK + afterMillis + TimeUnit.DAYS.toMillis(2),
                datapointType + DatapointType.PLAYERS_ONLINE_PEAK,
                datapointType + DatapointType.SESSION_COUNT,
                datapointType + DatapointType.SESSION_COUNT + after,
                datapointType + DatapointType.PLAYTIME_PER_PLAYER_AVERAGE,
                datapointType + DatapointType.PLAYTIME_PER_REGULAR_PLAYER_AVERAGE,
                datapointType + DatapointType.SESSION_LENGTH_AVERAGE,
                datapointType + DatapointType.SESSION_LENGTH_REGULAR_PLAYER_AVERAGE,
                datapointType + DatapointType.AFK_TIME_PERCENTAGE_REGULAR_PLAYER_AVERAGE,
                datapointType + DatapointType.PLAYER_KILLS,
                datapointType + DatapointType.KDR_AVERAGE,
                datapointType + DatapointType.MOB_KILLS,
                datapointType + DatapointType.DEATHS,
                datapointType + DatapointType.UPTIME_CURRENT,
                // Week comparison
                datapointType + DatapointType.UNIQUE_PLAYERS_COUNT + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.NEW_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.REGULAR_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.PLAYTIME_PER_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.SESSION_LENGTH_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.SESSION_COUNT + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.PLAYER_KILLS + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.KDR_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.MOB_KILLS + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.DEATHS + afterMillis + TimeUnit.DAYS.toMillis(14) + beforeMillis + TimeUnit.DAYS.toMillis(7L),
                datapointType + DatapointType.REGULAR_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.PLAYTIME_PER_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.SESSION_LENGTH_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.SESSION_COUNT + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.PLAYER_KILLS + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.KDR_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.MOB_KILLS + afterMillis + TimeUnit.DAYS.toMillis(7),
                datapointType + DatapointType.DEATHS + afterMillis + TimeUnit.DAYS.toMillis(7),
                // Playerbase Trends (last60Days preset: 60-30 days vs 30-0 days)
                datapointType + DatapointType.TOTAL_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.TOTAL_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.REGULAR_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.REGULAR_PLAYERS + afterMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.NEW_TO_REGULAR + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.NEW_TO_REGULAR + afterMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.REGULAR_TO_INACTIVE + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.REGULAR_TO_INACTIVE + afterMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.PLAYTIME_PER_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.PLAYTIME_PER_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.AFK_TIME_PERCENTAGE + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.AFK_TIME_PERCENTAGE + afterMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.PLAYTIME_PER_REGULAR_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.PLAYTIME_PER_REGULAR_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.SESSION_LENGTH_REGULAR_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.SESSION_LENGTH_REGULAR_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.AFK_TIME_PERCENTAGE_REGULAR_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(60) + beforeMillis + TimeUnit.DAYS.toMillis(30),
                datapointType + DatapointType.AFK_TIME_PERCENTAGE_REGULAR_PLAYER_AVERAGE + afterMillis + TimeUnit.DAYS.toMillis(30)
        );

        var groupGraphTableNames = dbSystem.getDatabase().query(ExtensionGraphQueries.findGraphTableNames(serverUUID, TableType.GROUP));
        var groupNames = dbSystem.getDatabase().query(ExtensionGroupNamesQuery.forServer(serverUUID));
        for (String graphTableName : groupGraphTableNames) {
            for (String groupName : groupNames) {
                exportJSON(toDirectory, "extensionGraph?graph=" + graphTableName + "&server=" + serverUUID + "&group=" + groupName);
            }
        }
    }

    private void exportExtensionGroupDataJSON(Path toDirectory, ServerUUID serverUUID) throws IOException {
        for (ExtensionGroupDataIdentifier identifier : dbSystem.getDatabase().query(ExtensionInformationQueries.extensionGroupDataIdentifiers(serverUUID))) {
            String pluginName = identifier.pluginName();
            String providerName = identifier.providerName();
            String groupName = identifier.groupName();
            String resource = "extensionGroupData?server=" + serverUUID + "&pluginName=" + pluginName + "&providerName=" + providerName + "&group=" + groupName;
            exportJSON(toDirectory, resource);
        }
    }

    private void exportJSON(Path toDirectory, String... resources) throws IOException {
        for (String resource : resources) {
            exportJSON(toDirectory, resource);
        }
    }

    private void exportJSON(Path toDirectory, String resource) throws IOException {
        Optional<Response> response = getJSONResponse(resource);

        String jsonResourceName = toFileName(toJSONResourceName(resource), "json");

        String relativePlayerLink = toRelativePathFromRoot("player");
        if (response.isPresent()) {
            export(toDirectory.resolve("data").resolve(jsonResourceName),
                    // Replace ../player in urls to fix player page links
                    StringUtils.replaceEach(response.get().getAsString(),
                            new String[]{StringEscapeUtils.escapeJson("../player"), StringEscapeUtils.escapeJson("./player")},
                            new String[]{StringEscapeUtils.escapeJson(relativePlayerLink), StringEscapeUtils.escapeJson(relativePlayerLink)}
                    )
            );
        } else {
            Files.deleteIfExists(toDirectory.resolve("data").resolve(jsonResourceName));
        }
    }

    private Optional<Response> getJSONResponse(String resource) {
        try {
            return jsonHandler.getResolver().resolve(new Request("GET", "/v1/" + resource, null, Collections.emptyMap(), null));
        } catch (WebUserAuthException e) {
            // The rest of the exceptions should not be thrown
            throw new IllegalStateException("Unexpected exception thrown: " + e, e);
        }
    }

    private String toRelativePathFromRoot(String resourceName) {
        // Network html is exported at /network//index.html or /server/index.html
        return "../" + toNonRelativePath(resourceName);
    }
}