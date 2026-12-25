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
package com.djrapitops.plan.gathering.geolocation;

import com.djrapitops.plan.SubSystem;
import com.djrapitops.plan.exceptions.PreparationException;
import com.djrapitops.plan.processing.Processing;
import com.djrapitops.plan.settings.config.PlanConfig;
import com.djrapitops.plan.settings.config.paths.DataGatheringSettings;
import com.djrapitops.plan.settings.locale.Locale;
import com.djrapitops.plan.settings.locale.lang.PluginLang;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import net.playeranalytics.plugin.server.PluginLogger;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.IOException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeUnit;

/**
 * This class contains the geolocation cache.
 * <p>
 * It caches all IPs with their matching country.
 *
 * @author AuroraLS3
 * @author Fuzzlemann
 */
@Singleton
public class GeolocationCache implements SubSystem {

    private final Locale locale;
    private final PlanConfig config;
    private final PluginLogger logger;
    private final Processing processing;
    private final Cache<String, String> cache;

    private final Geolocator geoLite2Geolocator;
    private final IP2LocationGeolocator ip2LocationGeolocator;

    private Geolocator inUseGeolocator;

    @Inject
    public GeolocationCache(
            Locale locale,
            PlanConfig config,
            GeoLite2Geolocator geoLite2Geolocator,
            IP2LocationGeolocator ip2LocationGeolocator,
            PluginLogger logger,
            Processing processing
    ) {
        this.locale = locale;
        this.config = config;
        this.geoLite2Geolocator = geoLite2Geolocator;
        this.ip2LocationGeolocator = ip2LocationGeolocator;
        this.logger = logger;
        this.processing = processing;

        this.cache = Caffeine.newBuilder()
                .expireAfterAccess(1, TimeUnit.MINUTES)
                .build();
    }

    @Override
    public void enable() {
        if (config.isTrue(DataGatheringSettings.GEOLOCATIONS)) {
            processing.submitNonCritical(() -> {
                if (inUseGeolocator == null) tryToPrepareGeolocator();
                if (inUseGeolocator == null) logger.error("Failed to enable geolocation.");
            });
        } else {
            logger.info(locale.getString(PluginLang.ENABLE_NOTIFY_GEOLOCATIONS_DISABLED));
        }
    }

    public boolean canGeolocate() {
        return inUseGeolocator != null;
    }

    void tryToPrepareGeolocator() {
        String provider = config.get(DataGatheringSettings.GEOLOCATION_PROVIDER);
        String normalized = provider == null ? "" : provider.trim().toLowerCase(java.util.Locale.ROOT);
        if (IP2LocationGeolocator.PROVIDER_DATABASE.equals(normalized) || IP2LocationGeolocator.PROVIDER_API.equals(normalized)) {
            tryToPrepare(ip2LocationGeolocator);
        } else {
            if (!normalized.isEmpty() && !"geolite2".equals(normalized)) {
                logger.warn("Unknown geolocation provider '" + provider + "' in " + DataGatheringSettings.GEOLOCATION_PROVIDER.getPath()
                        + ", using geolite2. Supported values: geolite2, ip2location, ip2location.io");
            }
            tryToPrepareGeoLite2();
        }
    }

    public void tryToPrepareGeoLite2() {
        tryToPrepare(geoLite2Geolocator);
    }

    private void tryToPrepare(Geolocator geolocator) {
        try {
            geolocator.prepare();
            inUseGeolocator = geolocator;
        } catch (PreparationException e) {
            logger.warn(e.getMessage());
        } catch (UnknownHostException e) {
            logger.error(locale.getString(PluginLang.ENABLE_NOTIFY_GEOLOCATIONS_INTERNET_REQUIRED));
        } catch (IOException e) {
            logger.error(locale.getString(PluginLang.ENABLE_FAIL_GEODB_WRITE) + ": " + e.getMessage());
        }
    }

    /**
     * Retrieves the country in full length (e.g. United States) from the IP Address.
     *
     * @param ipAddress The IP Address for which the country is retrieved
     * @return The name of the country in full length or null if the country could not be fetched.
     */
    public String getCountry(String ipAddress) {
        return cache.get(ipAddress, this::getUnCachedCountry);
    }

    /**
     * Retrieves the country in full length (e.g. United States) from the IP Address.
     */
    private String getUnCachedCountry(String ipAddress) {
        if (inUseGeolocator == null) return null;
        return inUseGeolocator.getCountry(ipAddress).orElse("Not Found");
    }

    /**
     * Checks if the IP Address is cached
     *
     * @param ipAddress The IP Address which is checked
     * @return true if the IP Address is cached
     */
    boolean isCached(String ipAddress) {
        return cache.getIfPresent(ipAddress) != null;
    }

    @Override
    public void disable() {
        clearCache();
    }

    /**
     * Clears the cache
     */
    public void clearCache() {
        cache.invalidateAll();
        cache.cleanUp();
    }
}
