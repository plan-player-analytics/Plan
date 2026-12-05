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

import com.djrapitops.plan.delivery.domain.ServerMinecraftStatistics;
import com.djrapitops.plan.gathering.domain.MinecraftStatistics;
import com.djrapitops.plan.storage.database.DatabaseTestPreparer;
import com.djrapitops.plan.storage.database.queries.objects.StatisticsQueries;
import com.djrapitops.plan.storage.database.transactions.events.PlayerRegisterTransaction;
import com.djrapitops.plan.storage.database.transactions.events.StoreMinecraftStatisticsTransaction;
import com.djrapitops.plan.storage.database.transactions.events.StoreMinecraftStatisticsValuesTransaction;
import org.junit.jupiter.api.Test;
import utilities.TestConstants;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

public interface StatisticsQueriesTest extends DatabaseTestPreparer {

    String STATISTIC = "minecraft.custom:minecraft.damage_taken";
    int HALF_OF_INT_RANGE = 1_500_000_000;
    long SUM = 2L * HALF_OF_INT_RANGE;

    private void storeValueForTwoPlayers() throws Exception {
        db().executeTransaction(new PlayerRegisterTransaction(playerUUID, () -> 1L, TestConstants.PLAYER_ONE_NAME)).get();
        db().executeTransaction(new PlayerRegisterTransaction(player2UUID, () -> 1L, TestConstants.PLAYER_TWO_NAME)).get();
        db().executeTransaction(new StoreMinecraftStatisticsTransaction(Set.of(STATISTIC))).get();
        int statisticId = db().query(StatisticsQueries.fetchStatisticNameToId()).get(STATISTIC);
        for (UUID uuid : List.of(playerUUID, player2UUID)) {
            db().executeTransaction(new StoreMinecraftStatisticsValuesTransaction(
                    new MinecraftStatistics(uuid, serverUUID(), Map.of(statisticId, HALF_OF_INT_RANGE))
            )).get();
        }
    }

    @Test
    default void serverStatisticsSumLargerThanIntegerMaxValue() throws Exception {
        storeValueForTwoPlayers();

        List<ServerMinecraftStatistics> result = db().query(StatisticsQueries.fetchStatistics(serverUUID()));

        assertEquals(1, result.size());
        assertEquals(SUM, result.get(0).statistics().get(STATISTIC));
    }

    @Test
    default void networkStatisticsSumLargerThanIntegerMaxValue() throws Exception {
        storeValueForTwoPlayers();

        List<ServerMinecraftStatistics> result = db().query(StatisticsQueries.fetchStatistics());

        assertEquals(1, result.size());
        assertEquals(SUM, result.get(0).statistics().get(STATISTIC));
    }

    @Test
    default void networkStatisticsAggregateSumLargerThanIntegerMaxValue() throws Exception {
        storeValueForTwoPlayers();

        List<ServerMinecraftStatistics> result = db().query(StatisticsQueries.fetchStatisticsAggregate());

        assertEquals(1, result.size());
        assertEquals(SUM, result.get(0).statistics().get(STATISTIC));
    }

    @Test
    default void playerStatisticsAreReturnedAsLong() throws Exception {
        storeValueForTwoPlayers();

        List<ServerMinecraftStatistics> result = db().query(StatisticsQueries.fetchStatistics(playerUUID));

        assertEquals(1, result.size());
        assertEquals((long) HALF_OF_INT_RANGE, result.get(0).statistics().get(STATISTIC));
    }
}
