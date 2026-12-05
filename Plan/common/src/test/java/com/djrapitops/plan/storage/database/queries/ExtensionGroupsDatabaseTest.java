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
package com.djrapitops.plan.storage.database.queries;

import com.djrapitops.plan.delivery.domain.datatransfer.extension.ExtensionDataDto;
import com.djrapitops.plan.delivery.domain.datatransfer.extension.ExtensionGraphDto;
import com.djrapitops.plan.extension.CallEvents;
import com.djrapitops.plan.extension.ExtensionSvc;
import com.djrapitops.plan.extension.graph.DataPoint;
import com.djrapitops.plan.extension.implementation.providers.gathering.GroupGraphSampler;
import com.djrapitops.plan.extension.implementation.results.*;
import com.djrapitops.plan.extension.implementation.storage.queries.*;
import com.djrapitops.plan.extension.implementation.storage.queries.graph.ExtensionGraphQueries;
import com.djrapitops.plan.extension.implementation.storage.queries.graph.ExtensionServerGraphQuery;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.settings.config.ExtensionSettings;
import com.djrapitops.plan.storage.database.DatabaseTestPreparer;
import com.djrapitops.plan.storage.database.sql.tables.ServerTable;
import com.djrapitops.plan.storage.database.sql.tables.extension.TableType;
import com.djrapitops.plan.storage.database.sql.tables.extension.graph.ExtensionGraphMetadataTable;
import com.djrapitops.plan.storage.database.transactions.events.PlayerRegisterTransaction;
import com.djrapitops.plan.storage.database.transactions.init.RemoveOldExtensionsTransaction;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import utilities.OptionalAssert;
import utilities.TestConstants;
import utilities.TestExtensions.*;

import java.util.*;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for Extension groups storage.
 *
 * @author AuroraLS3
 */
public interface ExtensionGroupsDatabaseTest extends DatabaseTestPreparer {

    @BeforeEach
    default void unregisterGroupExtensions() {
        componentService().register();
        ExtensionSvc extensionService = extensionService();
        extensionService.register();
        extensionService.unregister(new GroupValuesExtension());
        extensionService.unregister(new DuplicateGroupValuesExtension());
        extensionService.unregister(new MultipleGroupProvidersExtension());
        extensionService.unregister(new OtherGroupValuesExtension());
        ExtensionSettings extensionSettings = config().getExtensionSettings();
        extensionSettings.setEnabled("GroupValuesExtension", true);
        extensionSettings.setEnabled("DuplicateGroupValuesExtension", true);
        extensionSettings.setEnabled("MultipleGroupProvidersExtension", true);
        extensionSettings.setEnabled("OtherGroupValuesExtension", true);
    }

    @Test
    default void removeOldExtensionDataCleansGroupGraphs() {
        ExtensionSvc extensionService = extensionService();
        GroupValuesExtension extension = new GroupValuesExtension();
        String graphTableName = ExtensionGraphMetadataTable.getTableName("GroupValuesExtension", "groupGraph");
        ExtensionSettings extensionSettings = config().getExtensionSettings();
        extensionSettings.setEnabled("GroupValuesExtension", true);

        try {
            extensionService.register(extension);
            Awaitility.await().atMost(5, TimeUnit.SECONDS)
                    .until(() -> db().query(ExtensionGraphQueries.findGraphTableNames(TableType.GROUP)).contains(graphTableName));

            extensionSettings.setEnabled("GroupValuesExtension", false);
            db().executeTransaction(new RemoveOldExtensionsTransaction(extensionService.getExtensionMetadataStorage(), extensionSettings, TimeUnit.DAYS.toMillis(1), serverUUID())).join();

            assertFalse(db().query(ExtensionGraphQueries.findGraphTableNames(TableType.GROUP)).contains(graphTableName));
        } finally {
            extensionService.unregister(extension);
        }
    }

    @Test
    default void extensionGroupValuesAreStoredForDistinctMemberships() {
        db().executeTransaction(new PlayerRegisterTransaction(TestConstants.PLAYER_ONE_UUID, System::currentTimeMillis, TestConstants.PLAYER_ONE_NAME));

        ExtensionSvc extensionService = extensionService();
        extensionService.register(new GroupValuesExtension());
        extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.MANUAL);
        extensionService.updateGroupValues(CallEvents.GROUP_EXTENSION_REGISTER);

        assertEquals(Set.of("Miner", "Woodcutter"), db().query(ExtensionGroupNamesQuery.forPlugin(serverUUID(), "GroupValuesExtension")));
        assertEquals(Set.of("Miner", "Woodcutter"), db().query(ExtensionGroupNamesQuery.forProvider(serverUUID(), "GroupValuesExtension", "groups")));
        assertTrue(db().query(ExtensionGroupNamesQuery.forProvider(serverUUID(), "GroupValuesExtension", "missingProvider")).isEmpty());
        assertTrue(db().query(ExtensionGroupNamesQuery.forPlugin(ServerUUID.randomUUID(), "GroupValuesExtension")).isEmpty());
        assertEquals(Set.of("Miner", "Woodcutter"), db().query(ExtensionGroupNamesQuery.allGroups()));

        ExtensionData membershipData = db().query(new ExtensionServerDataQuery(serverUUID())).stream()
                .filter(data -> "GroupValuesExtension".equals(data.getExtensionInformation().getPluginName()))
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertTrue(membershipData.getTabs().stream().allMatch(tab -> tab.getTableData().isEmpty()));
        assertEquals(1, membershipData.getTabs().stream().mapToInt(tab -> tab.getGroupsData().size()).sum());
        ExtensionDataDto membershipDto = new ExtensionDataDto(membershipData);
        assertTrue(membershipDto.tabs().stream().allMatch(tab -> tab.tableData().isEmpty()));
        assertEquals(1, membershipDto.tabs().stream().mapToInt(tab -> tab.groupsData().size()).sum());

        ExtensionData minerData = db().query(new ExtensionGroupDataQuery(serverUUID(), "Miner", "GroupValuesExtension", "groups")).stream()
                .filter(data -> "GroupValuesExtension".equals(data.getExtensionInformation().getPluginName()))
                .findFirst()
                .orElseThrow(AssertionError::new);
        ExtensionTabData minerTab = minerData.getTabs().get(0);
        assertEquals("planExtensionGroupPlayerCount", minerTab.getValueOrder().get(0));
        assertEquals(1L, minerTab.getNumber("planExtensionGroupPlayerCount").orElseThrow().getRawValue());
        var minerUserIds = db().query(new ExtensionGroupPlayerCountQuery(List.of(serverUUID()), List.of("Miner"), "GroupValuesExtension", "groups"));
        assertEquals(1, minerUserIds);
        assertEquals(1, db().query(new ExtensionGroupPlayerCountQuery(List.of(serverUUID()), List.of("Miner"), "GroupValuesExtension", "groups")));
        assertEquals(1, db().query(new ExtensionGroupPlayerCountQuery(List.of(serverUUID()), List.of("Miner"), "GroupValuesExtension", "groups")));
        assertEquals(0, db().query(new ExtensionGroupPlayerCountQuery(List.of(serverUUID()), List.of("Miner"), "GroupValuesExtension", "missingProvider")));
        OptionalAssert.equals("Miner", minerTab.getString("groupName").map(ExtensionStringData::getFormattedValue));
        OptionalAssert.equals("5", minerTab.getNumber("groupNameLength").map(data -> data.getFormattedValue(Object::toString)));
        assertEquals(1, minerTab.getTableData().size());
        assertEquals(1, minerTab.getStatisticsData().size());
        assertEquals(1, minerTab.getFlagsData().size());
        assertEquals("Miner", minerTab.getTableData().get(0).getTable().getRows().get(0)[0]);
        assertEquals("5", minerTab.getTableData().get(0).getTable().getRows().get(0)[1]);
        assertEquals(Map.of("group_length", 5L), minerTab.getStatisticsData().get(0).getStatistics().getValueByKey());
        assertEquals(Map.of("is_miner", true), minerTab.getFlagsData().get(0).flags().getValueByKey());

        ExtensionData woodcutterData = db().query(new ExtensionGroupDataQuery(serverUUID(), "Woodcutter", "GroupValuesExtension", "groups")).stream()
                .filter(data -> "GroupValuesExtension".equals(data.getExtensionInformation().getPluginName()))
                .findFirst()
                .orElseThrow(AssertionError::new);
        ExtensionTabData woodcutterTab = woodcutterData.getTabs().get(0);
        OptionalAssert.equals("Woodcutter", woodcutterTab.getString("groupName").map(ExtensionStringData::getFormattedValue));
        OptionalAssert.equals("10", woodcutterTab.getNumber("groupNameLength").map(data -> data.getFormattedValue(Object::toString)));
        assertEquals("Woodcutter", woodcutterTab.getTableData().get(0).getTable().getRows().get(0)[0]);
        assertEquals("10", woodcutterTab.getTableData().get(0).getTable().getRows().get(0)[1]);
        assertEquals(Map.of("group_length", 10L), woodcutterTab.getStatisticsData().get(0).getStatistics().getValueByKey());
        assertEquals(Map.of("is_miner", false), woodcutterTab.getFlagsData().get(0).flags().getValueByKey());
        assertTrue(db().query(new ExtensionGroupDataQuery(ServerUUID.randomUUID(), "Miner", "GroupValuesExtension", "groups")).isEmpty());
    }

    @Test
    default void extensionGroupNamesAreScopedToProviderWithinPlugin() {
        db().executeTransaction(new PlayerRegisterTransaction(TestConstants.PLAYER_ONE_UUID, System::currentTimeMillis, TestConstants.PLAYER_ONE_NAME));

        ExtensionSvc extensionService = extensionService();
        extensionService.register(new MultipleGroupProvidersExtension());
        extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.MANUAL);

        assertEquals(Set.of("first-only", "shared"), db().query(ExtensionGroupNamesQuery.forProvider(serverUUID(), "MultipleGroupProvidersExtension", "firstGroups")));
        assertEquals(Set.of("second-only", "shared"), db().query(ExtensionGroupNamesQuery.forProvider(serverUUID(), "MultipleGroupProvidersExtension", "secondGroups")));
        assertEquals(Set.of("first-only", "second-only", "shared"), db().query(ExtensionGroupNamesQuery.forPlugin(serverUUID(), "MultipleGroupProvidersExtension")));
        assertTrue(db().query(ExtensionGroupNamesQuery.forProvider(serverUUID(), "MultipleGroupProvidersExtension", "missingGroups")).isEmpty());
    }

    @Test
    default void extensionGroupDataIdentifiersIncludePluginProviderAndUniqueGroups() {
        db().executeTransaction(new PlayerRegisterTransaction(TestConstants.PLAYER_ONE_UUID, System::currentTimeMillis, TestConstants.PLAYER_ONE_NAME));

        ExtensionSvc extensionService = extensionService();
        extensionService.register(new GroupValuesExtension());
        extensionService.register(new MultipleGroupProvidersExtension());
        extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.MANUAL);

        assertEquals(List.of(
                new ExtensionGroupDataIdentifier("Miner", "GroupValuesExtension", "groups"),
                new ExtensionGroupDataIdentifier("Woodcutter", "GroupValuesExtension", "groups"),
                new ExtensionGroupDataIdentifier("first-only", "MultipleGroupProvidersExtension", "firstGroups"),
                new ExtensionGroupDataIdentifier("shared", "MultipleGroupProvidersExtension", "firstGroups"),
                new ExtensionGroupDataIdentifier("second-only", "MultipleGroupProvidersExtension", "secondGroups"),
                new ExtensionGroupDataIdentifier("shared", "MultipleGroupProvidersExtension", "secondGroups")
        ), db().query(ExtensionInformationQueries.extensionGroupDataIdentifiers(serverUUID())));
    }

    @Test
    default void extensionGroupDataCanBeScopedToPluginName() {
        db().executeTransaction(new PlayerRegisterTransaction(TestConstants.PLAYER_ONE_UUID, System::currentTimeMillis, TestConstants.PLAYER_ONE_NAME));

        ExtensionSvc extensionService = extensionService();
        extensionService.register(new GroupValuesExtension());
        extensionService.register(new DuplicateGroupValuesExtension());
        extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.MANUAL);
        extensionService.updateGroupValues(CallEvents.GROUP_EXTENSION_REGISTER);

        List<ExtensionData> groupValuesData = db().query(new ExtensionGroupDataQuery(serverUUID(), "Miner", "GroupValuesExtension", "groups"));
        List<ExtensionData> duplicateGroupValuesData = db().query(new ExtensionGroupDataQuery(serverUUID(), "Miner", "DuplicateGroupValuesExtension", "groups"));

        assertEquals(1, groupValuesData.size());
        assertEquals("GroupValuesExtension", groupValuesData.get(0).getExtensionInformation().getPluginName());
        assertEquals(1, duplicateGroupValuesData.size());
        assertEquals("DuplicateGroupValuesExtension", duplicateGroupValuesData.get(0).getExtensionInformation().getPluginName());
    }

    @Test
    default void groupValuesAndGraphsAreGatheredOnlyForTheirOwningPlugin() {
        db().executeTransaction(new PlayerRegisterTransaction(TestConstants.PLAYER_ONE_UUID, System::currentTimeMillis, TestConstants.PLAYER_ONE_NAME));

        ExtensionSvc extensionService = extensionService();
        GroupValuesExtension firstExtension = new GroupValuesExtension();
        OtherGroupValuesExtension secondExtension = new OtherGroupValuesExtension();
        extensionService.register(firstExtension);
        extensionService.register(secondExtension);
        extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.MANUAL);
        extensionService.updateGroupValues(CallEvents.GROUP_EXTENSION_REGISTER);

        assertEquals(Set.of("Miner", "Woodcutter"), firstExtension.getGroupNamesReceived());
        assertEquals(Set.of("gamma"), secondExtension.getGroupNamesReceived());

        Awaitility.await().atMost(2, TimeUnit.SECONDS).until(() -> {
            Map<String, Set<GroupGraphSampler>> samplers = extensionService.getGraphSamplers().getActiveGroupGraphSamplers();
            return samplers.containsKey("GroupValuesExtension") && samplers.containsKey("OtherGroupValuesExtension");
        });
        extensionService.getGraphSamplers().getActiveGroupGraphSamplers().get("GroupValuesExtension").forEach(GroupGraphSampler::run);
        extensionService.getGraphSamplers().getActiveGroupGraphSamplers().get("OtherGroupValuesExtension").forEach(GroupGraphSampler::run);

        assertEquals(Set.of("Miner", "Woodcutter"), firstExtension.getGraphGroupNamesReceived());
        assertEquals(Set.of("gamma"), secondExtension.getGraphGroupNamesReceived());
    }

    @Test
    default void extensionGroupGraphPointsAreStoredForDistinctMemberships() {
        db().executeTransaction(new PlayerRegisterTransaction(TestConstants.PLAYER_ONE_UUID, System::currentTimeMillis, TestConstants.PLAYER_ONE_NAME));

        ExtensionSvc extensionService = extensionService();
        extensionService.register(new GroupValuesExtension()
                .point((currentTimestamp, groupName) -> Optional.of(new DataPoint(currentTimestamp, (double) groupName.length()))));
        extensionService.updatePlayerValues(TestConstants.PLAYER_ONE_UUID, TestConstants.PLAYER_ONE_NAME, CallEvents.MANUAL);
        extensionService.updateGroupValues(CallEvents.GROUP_EXTENSION_REGISTER);
        Awaitility.await()
                .atMost(2, TimeUnit.SECONDS)
                .until(() -> extensionService.getGraphSamplers().getActiveGroupGraphSamplers().containsKey("GroupValuesExtension"));
        extensionService.getGraphSamplers().getActiveGroupGraphSamplers().values().stream()
                .flatMap(Set::stream)
                .forEach(GroupGraphSampler::run);

        String tableName = ExtensionGraphMetadataTable.getTableName("GroupValuesExtension", "groupGraph");
        String sql = "SELECT group_name, value_1 FROM " + tableName + " WHERE server_id=" + ServerTable.SELECT_SERVER_ID;
        Awaitility.await()
                .atMost(2, TimeUnit.SECONDS)
                .until(() -> db().getTransactionQueueSize() == 0 && db().queryList(sql, row -> row.getString("group_name"), serverUUID()).size() == 2);

        Set<String> graphPoints = Set.copyOf(db().queryList(sql,
                row -> row.getString("group_name") + ":" + row.getDouble("value_1"), serverUUID()));
        assertEquals(Set.of("Miner:5.0", "Woodcutter:10.0"), graphPoints);
        assertTrue(db().queryList(sql, row -> row.getString("group_name"), ServerUUID.randomUUID()).isEmpty());

        String graphTableName = ExtensionGraphMetadataTable.getTableName("GroupValuesExtension", "groupGraph");
        ExtensionGraphDto minerGraph = db().query(new ExtensionServerGraphQuery(serverUUID(), graphTableName, "Miner")).orElseThrow();
        assertEquals(1, minerGraph.dataPoints().size());
        assertEquals(5.0, minerGraph.dataPoints().get(0)[1].doubleValue());
        assertTrue(db().query(new ExtensionServerGraphQuery(serverUUID(), graphTableName, "unknown")).orElseThrow().dataPoints().isEmpty());
    }
}
