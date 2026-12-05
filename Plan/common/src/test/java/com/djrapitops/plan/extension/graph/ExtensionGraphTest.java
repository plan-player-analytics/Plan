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
package com.djrapitops.plan.extension.graph;

import com.djrapitops.plan.PlanSystem;
import com.djrapitops.plan.delivery.webserver.cache.AsyncJSONResolverService;
import com.djrapitops.plan.extension.CallEvents;
import com.djrapitops.plan.extension.ExtensionSvc;
import com.djrapitops.plan.extension.NotReadyException;
import com.djrapitops.plan.extension.implementation.providers.gathering.ExtensionMetadataStorage;
import com.djrapitops.plan.extension.implementation.providers.gathering.GroupGraphSampler;
import com.djrapitops.plan.extension.implementation.providers.gathering.ServerGraphSampler;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionGroupDataQuery;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionPlayerDataQuery;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionServerDataQuery;
import com.djrapitops.plan.extension.implementation.storage.queries.graph.ExtensionGraphQueries;
import com.djrapitops.plan.identification.Server;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.settings.config.PlanConfig;
import com.djrapitops.plan.settings.config.paths.DataGatheringSettings;
import com.djrapitops.plan.settings.config.paths.DisplaySettings;
import com.djrapitops.plan.settings.config.paths.WebserverSettings;
import com.djrapitops.plan.storage.database.DBSystem;
import com.djrapitops.plan.storage.database.Database;
import com.djrapitops.plan.storage.database.queries.objects.ServerQueries;
import com.djrapitops.plan.storage.database.transactions.events.StoreServerPlayerTransaction;
import com.djrapitops.plan.storage.database.transactions.init.RemoveOldExtensionsTransaction;
import extension.FullSystemExtension;
import extension.SeleniumExtension;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.testcontainers.shaded.org.awaitility.Awaitility;
import utilities.RandomData;
import utilities.TestConstants;
import utilities.TestErrorLogger;
import utilities.TestExtensions;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static com.djrapitops.plan.delivery.export.ExportTestUtilities.assertNoLogs;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test for visibility of extension graphs.
 *
 * @author AuroraLS3
 */
@ExtendWith({SeleniumExtension.class, FullSystemExtension.class})
class ExtensionGraphTest {
    private static final int TEST_PORT_NUMBER = RandomData.randomInt(9005, 9500);

    @BeforeAll
    static void setUp(PlanSystem system, PlanConfig config, ChromeDriver driver) {
        config.set(WebserverSettings.PORT, TEST_PORT_NUMBER);
        // Avoid accidentally DDoS:ing head image service during tests.
        config.set(DisplaySettings.PLAYER_HEAD_IMG_URL, "data:image/png;base64,AA==");
        config.set(DataGatheringSettings.ACCEPT_GEOLITE2_EULA, true);
        config.set(DataGatheringSettings.GEOLOCATIONS, true);
        system.enable();

        driver.get("http://localhost:" + TEST_PORT_NUMBER + "/");
    }

    @AfterAll
    static void tearDown(PlanSystem system, ChromeDriver driver) {
        driver.manage().deleteAllCookies();
        system.disable();
    }

    private static void storePlayer(Database database, ServerUUID serverUUID) {
        storePlayer(database, serverUUID, TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME);
    }

    private static void storePlayer(Database database, ServerUUID serverUUID, UUID playerUUID, String playerName) {
        database.executeTransaction(new StoreServerPlayerTransaction(playerUUID, System.currentTimeMillis(), playerName, serverUUID, TestConstants.GET_PLAYER_HOSTNAME.get()))
                .join();
    }

    static Stream<Arguments> playerTestCases() {
        return Stream.of(
                Arguments.of("1. Green path: n values and n metadata", new TestExtensions.PlayerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0)))
                        .pointHistory(() -> List.of(
                                new DataPoint(System.currentTimeMillis() - 1000, 5.0, 15.0),
                                new DataPoint(System.currentTimeMillis(), 10.0, 20.0)
                        ))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series A", "ms", GraphFormatType.MILLISECONDS, "#ff0000"),
                                new SeriesMetadata("Series B", "MB", GraphFormatType.BYTES, "#00ff00")
                        ))
                ),
                Arguments.of("2. Empty defaults (omit builder methods)", new TestExtensions.PlayerGraphExtension()),
                Arguments.of("3. Nulls returned: point returns null", new TestExtensions.PlayerGraphExtension()
                        .point(() -> null)
                ),
                Arguments.of("4. Nulls returned: pointHistory returns null", new TestExtensions.PlayerGraphExtension()
                        .pointHistory(() -> null)
                ),
                Arguments.of("5. Nulls returned: seriesMetadata returns null", new TestExtensions.PlayerGraphExtension()
                        .seriesMetadata(() -> null)
                ),
                Arguments.of("6. Nulls returned: all return null", new TestExtensions.PlayerGraphExtension()
                        .point(() -> null)
                        .pointHistory(() -> null)
                        .seriesMetadata(() -> null)
                ),
                Arguments.of("7. Nulls returned: DataPoint contains null values and series metadata contains null fields", new TestExtensions.PlayerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), Arrays.asList(null, 42.0))))
                        .pointHistory(() -> Collections.singletonList(null))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata(null, null, null, null),
                                new SeriesMetadata("Series 2", null, GraphFormatType.NONE, null)
                        ))
                ),
                Arguments.of("8. Length mismatch: metadata > dataPoint values", new TestExtensions.PlayerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), 10.0)))
                        .pointHistory(() -> List.of(new DataPoint(System.currentTimeMillis(), 10.0)))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null),
                                new SeriesMetadata("Series 2", "ms", GraphFormatType.MILLISECONDS, null),
                                new SeriesMetadata("Series 3", "ms", GraphFormatType.MILLISECONDS, null)
                        ))
                ),
                Arguments.of("9. Length mismatch: metadata < dataPoint values", new TestExtensions.PlayerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0, 30.0)))
                        .pointHistory(() -> List.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0, 30.0)))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null)
                        ))
                ),
                Arguments.of("10. Length mismatch: empty metadata, non-empty data points", new TestExtensions.PlayerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0)))
                        .pointHistory(() -> List.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0)))
                        .seriesMetadata(List::of)
                ),
                Arguments.of("11. Length mismatch: non-empty metadata, empty data points", new TestExtensions.PlayerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis())))
                        .pointHistory(() -> List.of(new DataPoint(System.currentTimeMillis())))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null)
                        ))
                ),
                Arguments.of("12. Exceptions: point throws RuntimeException", new TestExtensions.PlayerGraphExtension()
                        .point(() -> {
                            throw new RuntimeException("Error in getPoint");
                        })
                ),
                Arguments.of("13. Exceptions: pointHistory throws RuntimeException", new TestExtensions.PlayerGraphExtension()
                        .pointHistory(() -> {
                            throw new RuntimeException("Error in getPointHistory");
                        })
                ),
                Arguments.of("15. point NotReadyException", new TestExtensions.PlayerGraphExtension()
                        .point(() -> {
                            throw new NotReadyException();
                        })
                ),
                Arguments.of("16. pointHistory NotReadyException", new TestExtensions.PlayerGraphExtension()
                        .pointHistory(() -> {
                            throw new NotReadyException();
                        })
                ),
                Arguments.of("17. seriesMetadata NotReadyException", new TestExtensions.PlayerGraphExtension()
                        .seriesMetadata(() -> {
                            throw new NotReadyException();
                        })
                )
        );
    }

    static Stream<Arguments> serverTestCases() {
        return Stream.of(
                Arguments.of("1. Green path: n values and n metadata", new TestExtensions.ServerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0)))
                        .pointHistory(() -> List.of(
                                new DataPoint(System.currentTimeMillis() - 1000, 5.0, 15.0),
                                new DataPoint(System.currentTimeMillis(), 10.0, 20.0)
                        ))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series A", "ms", GraphFormatType.MILLISECONDS, "#ff0000"),
                                new SeriesMetadata("Series B", "MB", GraphFormatType.BYTES, "#00ff00")
                        ))
                ),
                Arguments.of("2. Empty defaults (omit builder methods)", new TestExtensions.ServerGraphExtension()),
                Arguments.of("3. Nulls returned: point returns null", new TestExtensions.ServerGraphExtension()
                        .point(() -> null)
                ),
                Arguments.of("4. Nulls returned: pointHistory returns null", new TestExtensions.ServerGraphExtension()
                        .pointHistory(() -> null)
                ),
                Arguments.of("5. Nulls returned: seriesMetadata returns null", new TestExtensions.ServerGraphExtension()
                        .seriesMetadata(() -> null)
                ),
                Arguments.of("6. Nulls returned: all return null", new TestExtensions.ServerGraphExtension()
                        .point(() -> null)
                        .pointHistory(() -> null)
                        .seriesMetadata(() -> null)
                ),
                Arguments.of("7. Nulls returned: DataPoint contains null values and series metadata contains null fields", new TestExtensions.ServerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), Arrays.asList(null, 42.0))))
                        .pointHistory(() -> Collections.singletonList(null))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata(null, null, null, null),
                                new SeriesMetadata("Series 2", null, GraphFormatType.NONE, null)
                        ))
                ),
                Arguments.of("8. Length mismatch: metadata > dataPoint values", new TestExtensions.ServerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), 10.0)))
                        .pointHistory(() -> List.of(new DataPoint(System.currentTimeMillis(), 10.0)))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null),
                                new SeriesMetadata("Series 2", "ms", GraphFormatType.MILLISECONDS, null),
                                new SeriesMetadata("Series 3", "ms", GraphFormatType.MILLISECONDS, null)
                        ))
                ),
                Arguments.of("9. Length mismatch: metadata < dataPoint values", new TestExtensions.ServerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0, 30.0)))
                        .pointHistory(() -> List.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0, 30.0)))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null)
                        ))
                ),
                Arguments.of("10. Length mismatch: empty metadata, non-empty data points", new TestExtensions.ServerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0)))
                        .pointHistory(() -> List.of(new DataPoint(System.currentTimeMillis(), 10.0, 20.0)))
                        .seriesMetadata(List::of)
                ),
                Arguments.of("11. Length mismatch: non-empty metadata, empty data points", new TestExtensions.ServerGraphExtension()
                        .point(() -> Optional.of(new DataPoint(System.currentTimeMillis())))
                        .pointHistory(() -> List.of(new DataPoint(System.currentTimeMillis())))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null)
                        ))
                ),
                Arguments.of("12. Exceptions: point throws RuntimeException", new TestExtensions.ServerGraphExtension()
                        .point(() -> {
                            throw new RuntimeException("Error in getPoint");
                        })
                ),
                Arguments.of("13. Exceptions: pointHistory throws RuntimeException", new TestExtensions.ServerGraphExtension()
                        .pointHistory(() -> {
                            throw new RuntimeException("Error in getPointHistory");
                        })
                ),
                Arguments.of("15. point NotReadyException", new TestExtensions.ServerGraphExtension()
                        .point(() -> {
                            throw new NotReadyException();
                        })
                ),
                Arguments.of("16. pointHistory NotReadyException", new TestExtensions.ServerGraphExtension()
                        .pointHistory(() -> {
                            throw new NotReadyException();
                        })
                ),
                Arguments.of("17. seriesMetadata NotReadyException", new TestExtensions.ServerGraphExtension()
                        .seriesMetadata(() -> {
                            throw new NotReadyException();
                        })
                )
        );
    }

    static Stream<Arguments> groupTestCases() {
        return Stream.of(
                Arguments.of("1. Green path: n values and n metadata", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> Optional.of(new DataPoint(currentTimestamp, 10.0, 20.0)))
                        .pointHistory((currentTimestamp, groupName) -> List.of(
                                new DataPoint(currentTimestamp - 1000, 5.0, 15.0),
                                new DataPoint(currentTimestamp, 10.0, 20.0)
                        ))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series A", "ms", GraphFormatType.MILLISECONDS, "#ff0000"),
                                new SeriesMetadata("Series B", "MB", GraphFormatType.BYTES, "#00ff00")
                        )), true),
                Arguments.of("2. Empty defaults (omit builder methods)", new TestExtensions.GroupValuesExtension(), false),
                Arguments.of("3. Nulls returned: point returns null", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> null), false),
                Arguments.of("4. Nulls returned: pointHistory returns null", new TestExtensions.GroupValuesExtension()
                        .pointHistory((currentTimestamp, groupName) -> null), false),
                Arguments.of("5. Nulls returned: seriesMetadata returns null", new TestExtensions.GroupValuesExtension()
                        .seriesMetadata(() -> null), false),
                Arguments.of("6. Nulls returned: all return null", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> null)
                        .pointHistory((currentTimestamp, groupName) -> null)
                        .seriesMetadata(() -> null), false),
                Arguments.of("7. Nulls returned: DataPoint contains null values and series metadata contains null fields", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> Optional.of(new DataPoint(currentTimestamp, Arrays.asList(null, 42.0))))
                        .pointHistory((currentTimestamp, groupName) -> Collections.singletonList(null))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata(null, null, null, null),
                                new SeriesMetadata("Series 2", null, GraphFormatType.NONE, null)
                        )), false),
                Arguments.of("8. Length mismatch: metadata > dataPoint values", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> Optional.of(new DataPoint(currentTimestamp, 10.0)))
                        .pointHistory((currentTimestamp, groupName) -> List.of(new DataPoint(currentTimestamp, 10.0)))
                        .seriesMetadata(() -> List.of(
                                new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null),
                                new SeriesMetadata("Series 2", "ms", GraphFormatType.MILLISECONDS, null),
                                new SeriesMetadata("Series 3", "ms", GraphFormatType.MILLISECONDS, null)
                        )), false),
                Arguments.of("9. Length mismatch: metadata < dataPoint values", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> Optional.of(new DataPoint(currentTimestamp, 10.0, 20.0, 30.0)))
                        .pointHistory((currentTimestamp, groupName) -> List.of(new DataPoint(currentTimestamp, 10.0, 20.0, 30.0)))
                        .seriesMetadata(() -> List.of(new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null))), false),
                Arguments.of("10. Length mismatch: empty metadata, non-empty data points", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> Optional.of(new DataPoint(currentTimestamp, 10.0, 20.0)))
                        .pointHistory((currentTimestamp, groupName) -> List.of(new DataPoint(currentTimestamp, 10.0, 20.0)))
                        .seriesMetadata(List::of), false),
                Arguments.of("11. Length mismatch: non-empty metadata, empty data points", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> Optional.of(new DataPoint(currentTimestamp)))
                        .pointHistory((currentTimestamp, groupName) -> List.of(new DataPoint(currentTimestamp)))
                        .seriesMetadata(() -> List.of(new SeriesMetadata("Series 1", "ms", GraphFormatType.MILLISECONDS, null))), false),
                Arguments.of("12. Exceptions: point throws RuntimeException", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> {
                            throw new RuntimeException("Error in getPoint");
                        }), false),
                Arguments.of("13. Exceptions: pointHistory throws RuntimeException", new TestExtensions.GroupValuesExtension()
                        .pointHistory((currentTimestamp, groupName) -> {
                            throw new RuntimeException("Error in getPointHistory");
                        }), false),
                Arguments.of("15. point NotReadyException", new TestExtensions.GroupValuesExtension()
                        .point((currentTimestamp, groupName) -> {
                            throw new NotReadyException();
                        }), false),
                Arguments.of("16. pointHistory NotReadyException", new TestExtensions.GroupValuesExtension()
                        .pointHistory((currentTimestamp, groupName) -> {
                            throw new NotReadyException();
                        }), false),
                Arguments.of("17. seriesMetadata NotReadyException", new TestExtensions.GroupValuesExtension()
                        .seriesMetadata(() -> {
                            throw new NotReadyException();
                        }), false)
        );
    }

    @BeforeEach
    void setUp(Database database, ServerUUID serverUUID, ChromeDriver driver) {
        storePlayer(database, serverUUID);
    }

    @AfterEach
    void tearDownTest(WebDriver driver, AsyncJSONResolverService asyncJSONResolverService, ExtensionSvc extensionService, DBSystem dbSystem, Database database, PlanConfig config, ServerUUID serverUUID) {
        SeleniumExtension.newTab(driver);
        // Remove data
        config.getExtensionSettings().setEnabled("PlayerGraphExtension", false);
        config.getExtensionSettings().setEnabled("ServerGraphExtension", false);
        config.getExtensionSettings().setEnabled("GroupValuesExtension", false);
        database.executeTransaction(new RemoveOldExtensionsTransaction(new ExtensionMetadataStorage(dbSystem),
                        config.getExtensionSettings(), -TimeUnit.MINUTES.toMillis(60), serverUUID))
                .join();
        assertEquals(Map.of(), database.query(new ExtensionPlayerDataQuery(TestConstants.PLAYER_ONE_UUID)));
        assertEquals(List.of(), database.query(new ExtensionServerDataQuery(serverUUID)));
        assertEquals(List.of(), database.query(new ExtensionGroupDataQuery(serverUUID, "Miner", "GroupValuesExtension", "groups")));
        assertEquals(List.of(), database.query(new ExtensionGroupDataQuery(serverUUID, "Woodcutter", "GroupValuesExtension", "groups")));
        // Clear caches
        extensionService.getGraphSamplers().enableDisabled();
        asyncJSONResolverService.clearCache();
    }

    @DisplayName("Player extension graph functionality")
    @ParameterizedTest(name = "{0}")
    @MethodSource("playerTestCases")
    void playerGraphVisible(String testCase, TestExtensions.PlayerGraphExtension graphExtension, PlanConfig config, Database database, ServerUUID serverUUID, ExtensionSvc extensionService, ChromeDriver driver) {
        try {
            TestErrorLogger.throwErrors(!testCase.contains("throws"));
            config.getExtensionSettings().setEnabled("PlayerGraphExtension", true);
            assertDoesNotThrow(() -> extensionService.register(graphExtension));
            // Player join registers the sampler
            assertDoesNotThrow(() -> extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.PLAYER_JOIN));
            // Player leave calls the sampler
            assertDoesNotThrow(() -> extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.PLAYER_LEAVE));
            TestErrorLogger.throwErrors(true);

            Awaitility.await()
                    .atMost(2, TimeUnit.SECONDS)
                    .until(() -> database.getTransactionQueueSize() == 0
                            && !database.query(new ExtensionPlayerDataQuery(TestConstants.PLAYER_ONE_UUID)).isEmpty());

            String serverName = database.query(ServerQueries.fetchServerMatchingIdentifier(serverUUID)).map(Server::getIdentifiableName).orElse(serverUUID.toString())
                    .replace(" ", "%20");
            String address = "http://localhost:" + TEST_PORT_NUMBER + "/player/" + TestConstants.PLAYER_ONE_UUID_STRING + "/plugins/" + serverName;
            driver.get(address);

            String element = "plan_extension_graph_playergraphextension_playergraph";
            SeleniumExtension.waitForElementToBeVisible(By.id("player-plugin-data"), driver);
            assertAll(
                    () -> assertDoesNotThrow(() -> driver.findElement(By.id(element)), () -> "Did not see #" + element + " at " + address),
                    () -> assertNoLogs(driver, address)
            );
        } finally {
            extensionService.unregister(graphExtension);
        }
    }

    @DisplayName("Group extension graph functionality")
    @ParameterizedTest(name = "{0}")
    @MethodSource("groupTestCases")
    void groupGraphVisible(String testCase, TestExtensions.GroupValuesExtension graphExtension, boolean pointStored, PlanConfig config, ServerUUID serverUUID, ExtensionSvc extensionService, ChromeDriver driver, Database database) {
        String groupName = "Woodcutter";
        String graphName = "plan_extension_graph_groupvaluesextension_groupgraph";
        try {
            TestErrorLogger.throwErrors(!testCase.contains("throws"));
            config.getExtensionSettings().setEnabled("GroupValuesExtension", true);
            assertDoesNotThrow(() -> extensionService.register(graphExtension));
            // Player join registers the group and gathers its extension data
            assertDoesNotThrow(() -> extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.PLAYER_JOIN));
            assertDoesNotThrow(() -> extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.PLAYER_LEAVE));

            Awaitility.await()
                    .atMost(5, TimeUnit.SECONDS)
                    .until(() -> database.getTransactionQueueSize() == 0
                            && database.query(new ExtensionGroupDataQuery(serverUUID, groupName, graphExtension.getPluginName(), "groups"))
                            .stream()
                            .anyMatch(extension -> extension.getTabs().stream()
                                    .anyMatch(tab -> tab.getGraphNames().contains(graphName))));

            Awaitility.await()
                    .atMost(4, TimeUnit.SECONDS)
                    .until(() -> extensionService.getGraphSamplers().getActiveGroupGraphSamplers()
                            .containsKey(graphExtension.getPluginName()));
            extensionService.getGraphSamplers().getActiveGroupGraphSamplers().get(graphExtension.getPluginName())
                    .forEach(GroupGraphSampler::run);
            TestErrorLogger.throwErrors(true);

            Awaitility.await()
                    .atMost(6, TimeUnit.SECONDS)
                    .until(() -> !graphExtension.getGraphGroupNamesReceived().isEmpty());

            Awaitility.await()
                    .atMost(3, TimeUnit.SECONDS)
                    .until(() -> database.getTransactionQueueSize() == 0
                            && (!pointStored || database.query(ExtensionGraphQueries.findLastModified(serverUUID, groupName, graphName)).isPresent()));

            String address = "http://localhost:" + TEST_PORT_NUMBER + "/server/" + serverUUID + "/plugins-overview";
            driver.get(address);

            SeleniumExtension.waitForElementToBeVisible(By.id("server-plugin-data"), driver);
            By groupNameButton = By.cssSelector("button[id^='extension-group-name-'][id$='-" + groupName + "']");
            SeleniumExtension.waitForElementToBeVisible(groupNameButton, driver);
            driver.findElement(groupNameButton).click();
            SeleniumExtension.waitForElementToBeVisible(By.id("extension-group-modal"), driver);
            SeleniumExtension.waitForElementToBeVisible(By.id(graphName), driver, 15);
            assertAll(
                    () -> assertDoesNotThrow(() -> driver.findElement(By.id(graphName)), () -> "Did not see #" + graphName + " at " + address),
                    () -> assertNoLogs(driver, address)
            );
        } finally {
            extensionService.unregister(graphExtension);
        }
    }

    @DisplayName("Server extension graph functionality")
    @ParameterizedTest(name = "{0}")
    @MethodSource("serverTestCases")
    void serverGraphVisible(String testCase, TestExtensions.ServerGraphExtension graphExtension, PlanConfig config, ServerUUID serverUUID, ExtensionSvc extensionService, ChromeDriver driver, Database database) {
        try {
            TestErrorLogger.throwErrors(!testCase.contains("throws"));
            config.getExtensionSettings().setEnabled("ServerGraphExtension", true);
            assertDoesNotThrow(() -> extensionService.register(graphExtension));
            // Stores point history
            assertDoesNotThrow(() -> extensionService.updateServerValues(CallEvents.SERVER_EXTENSION_REGISTER));
            // calls the sampler
            assertDoesNotThrow(() -> extensionService.getGraphSamplers().getActiveServerGraphSamplers()
                    .values().stream()
                    .flatMap(Collection::stream)
                    .forEach(ServerGraphSampler::run)
            );
            TestErrorLogger.throwErrors(true);

            Awaitility.await()
                    .atMost(2, TimeUnit.SECONDS)
                    .until(() -> database.getTransactionQueueSize() == 0
                            && !database.query(new ExtensionServerDataQuery(serverUUID)).isEmpty());

            String address = "http://localhost:" + TEST_PORT_NUMBER + "/server/" + serverUUID + "/plugins-overview";
            driver.get(address);

            String element = "plan_extension_graph_servergraphextension_servergraph";
            SeleniumExtension.waitForElementToBeVisible(By.id("server-plugin-data"), driver);
            assertAll(
                    () -> assertDoesNotThrow(() -> driver.findElement(By.id(element)), () -> "Did not see #" + element + " at " + address),
                    () -> assertNoLogs(driver, address)
            );
        } finally {
            extensionService.unregister(graphExtension);
        }
    }
}
