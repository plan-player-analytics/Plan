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
package com.djrapitops.plan.extension.implementation.providers.gathering;

import com.djrapitops.plan.TaskSystem;
import com.djrapitops.plan.exceptions.DataExtensionMethodCallException;
import com.djrapitops.plan.extension.NotReadyException;
import com.djrapitops.plan.extension.annotation.GraphProvider;
import com.djrapitops.plan.extension.graph.DataPoint;
import com.djrapitops.plan.extension.graph.GroupGraphDataSource;
import com.djrapitops.plan.extension.implementation.providers.ProviderIdentifier;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionGroupNamesQuery;
import com.djrapitops.plan.extension.implementation.storage.queries.graph.ExtensionGraphQueries;
import com.djrapitops.plan.extension.implementation.storage.transactions.results.StoreGroupGraphPoint;
import com.djrapitops.plan.storage.database.DBSystem;
import com.djrapitops.plan.utilities.logging.ErrorContext;
import com.djrapitops.plan.utilities.logging.ErrorLogger;
import net.playeranalytics.plugin.scheduling.RunnableFactory;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * Samples graph data for each known group at an interval defined by the extension.
 */
public class GroupGraphSampler extends TaskSystem.Task {

    private final GroupGraphDataSource dataSource;
    private final GraphProvider annotation;
    private final DBSystem dbSystem;
    private final ProviderIdentifier providerIdentifier;
    private final ErrorLogger errorLogger;
    private final Runnable refreshMetadata;
    private Integer lastSeenColumnCount = 1;

    public GroupGraphSampler(
            GroupGraphDataSource dataSource,
            GraphProvider annotation,
            DBSystem dbSystem,
            ProviderIdentifier providerIdentifier,
            ErrorLogger errorLogger,
            Runnable refreshMetadata
    ) {
        this.dataSource = dataSource;
        this.annotation = annotation;
        this.dbSystem = dbSystem;
        this.providerIdentifier = providerIdentifier;
        this.errorLogger = errorLogger;
        this.refreshMetadata = refreshMetadata;
    }

    @Override
    public void register(RunnableFactory runnableFactory) {
        lastSeenColumnCount = dbSystem.getDatabase().query(ExtensionGraphQueries.getColumnCount(
                providerIdentifier.getPluginName(), providerIdentifier.getProviderName(), providerIdentifier.getServerUUID()));
        if (lastSeenColumnCount == null) lastSeenColumnCount = 1;

        Duration minimumInterval = Duration.of(30, TimeUnit.SECONDS.toChronoUnit());
        Duration interval = Duration.of(annotation.sampleInterval(), annotation.sampleIntervalUnit().toChronoUnit());
        int randomDelay = 5 + ThreadLocalRandom.current().nextInt(10);
        if (interval.minus(minimumInterval).isNegative()) {
            runnableFactory.create(this).runTaskTimerAsynchronously(randomDelay, 30, TimeUnit.SECONDS);
        } else {
            runnableFactory.create(this).runTaskTimerAsynchronously(randomDelay, annotation.sampleInterval(), annotation.sampleIntervalUnit());
        }
    }

    @Override
    public void run() {
        try {
            storePoints();
        } catch (DataExtensionMethodCallException e) {
            errorLogger.warn(e, ErrorContext.builder()
                    .related(providerIdentifier)
                    .whatToDo("Graph sampler for " + providerIdentifier.getPluginName() + "." + providerIdentifier.getProviderName() + " ran into error and was disabled.")
                    .build());
            cancel();
        }
    }

    private void storePoints() {
        try {
            for (String groupName : dbSystem.getDatabase().query(ExtensionGroupNamesQuery.forPlugin(
                    providerIdentifier.getServerUUID(), providerIdentifier.getPluginName()))) {
                var point = dataSource.getPoint(System.currentTimeMillis(), groupName);
                if (point == null || point.isEmpty()) continue;

                DataPoint dataPoint = point.get();
                int size = dataPoint.getValues().size();
                if (size > lastSeenColumnCount) {
                    refreshMetadata.run();
                    lastSeenColumnCount = size;
                }
                dbSystem.getDatabase().executeTransaction(new StoreGroupGraphPoint(dataPoint, groupName, providerIdentifier));
            }
        } catch (NotReadyException | UnsupportedOperationException ignored) {
            // Data or API not available to make the call, no-op.
        } catch (Exception | IllegalAccessError | NoClassDefFoundError | NoSuchFieldError | NoSuchMethodError e) {
            throw new DataExtensionMethodCallException("", e, providerIdentifier.getPluginName(), providerIdentifier.getProviderName());
        }
    }
}
