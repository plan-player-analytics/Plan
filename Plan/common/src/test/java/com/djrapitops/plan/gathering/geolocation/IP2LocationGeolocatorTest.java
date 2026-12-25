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

import com.djrapitops.plan.PlanSystem;
import com.djrapitops.plan.processing.Processing;
import com.djrapitops.plan.settings.ConfigSystem;
import com.djrapitops.plan.settings.config.PlanConfig;
import com.djrapitops.plan.settings.config.paths.DataGatheringSettings;
import com.djrapitops.plan.settings.locale.Locale;
import com.djrapitops.plan.storage.file.PlanFiles;
import extension.FullSystemExtension;
import net.playeranalytics.plugin.server.PluginLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import utilities.TestErrorLogger;
import utilities.TestPluginLogger;
import utilities.mocks.TestProcessing;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for IP2Location geolocation lookups.
 */
@ExtendWith({MockitoExtension.class, FullSystemExtension.class})
class IP2LocationGeolocatorTest {

    private static final String BIN_DOWNLOAD = "https://download.ip2location.com/lite/IP2LOCATION-LITE-DB1.IPV6.BIN.ZIP";
    private static final String MMDB_DOWNLOAD = "https://download.ip2location.com/lite/IP2LOCATION-LITE-DB1.MMDB.ZIP";

    private static final Map<String, String> TEST_DATA = Map.of(
            "156.53.159.86", "United States", // Oregon, US
            "208.67.220.220", "United States", // California, US
            "205.210.42.205", "Canada",
            "64.68.200.200", "Canada",
            "2001:4860:4860::8888", "United States",
            "0.0.0.0", "Not Found", // Invalid IP
            "127.0.0.1", "Local Machine",
            "192.168.1.1", "Local Private Network"
    );

    private PlanFiles files;
    private PlanConfig config;
    private GeolocationCache underTest;

    @BeforeEach
    void setUp(PlanFiles files, ConfigSystem configSystem, PlanConfig config) {
        this.files = files;
        this.config = config;
        files.enable();
        configSystem.enable();
        config.set(DataGatheringSettings.GEOLOCATIONS, true);
    }

    @AfterEach
    void tearDown(PlanSystem system) throws IOException {
        if (underTest != null) {
            underTest.disable();
        }
        Files.deleteIfExists(files.getFileFromPluginFolder("IP2LOCATION-LITE-DB1.IPV6.BIN").toPath());
        Files.deleteIfExists(files.getFileFromPluginFolder("IP2LOCATION-LITE-DB1.MMDB").toPath());
        system.disable();
    }

    private GeolocationCache createCache() {
        PluginLogger logger = new TestPluginLogger();
        Processing processing = new TestProcessing(Locale::new, logger, new TestErrorLogger());
        return new GeolocationCache(
                new Locale(), config,
                new GeoLite2Geolocator(files, config),
                new IP2LocationGeolocator(files, config),
                logger, processing
        );
    }

    private void assertTestDataCountries() {
        assertTrue(underTest.canGeolocate(), "Geolocation was not enabled");
        for (Map.Entry<String, String> entry : TEST_DATA.entrySet()) {
            String ip = entry.getKey();
            String expected = entry.getValue();
            String result = underTest.getCountry(ip);

            assertEquals(expected, result, "Tested " + ip + ", expected: <" + expected + "> but was: <" + result + '>');
        }
    }

    @Test
    void countryIsFetchedFromDownloadedBinDatabase() {
        config.set(DataGatheringSettings.GEOLOCATION_PROVIDER, "ip2location");
        config.set(DataGatheringSettings.IP2LOCATION_DATABASE_PATH, "IP2LOCATION-LITE-DB1.IPV6.BIN");
        config.set(DataGatheringSettings.IP2LOCATION_DOWNLOAD_URL, BIN_DOWNLOAD);
        assertFalse(files.getFileFromPluginFolder("IP2LOCATION-LITE-DB1.IPV6.BIN").exists());

        underTest = createCache();
        underTest.enable();
        underTest.tryToPrepareGeolocator();

        assertTrue(files.getFileFromPluginFolder("IP2LOCATION-LITE-DB1.IPV6.BIN").isFile(), "Database was not downloaded");
        assertTestDataCountries();
    }

    @Test
    void countryIsFetchedFromMmdbDatabase() throws IOException {
        config.set(DataGatheringSettings.GEOLOCATION_PROVIDER, "ip2location");
        config.set(DataGatheringSettings.IP2LOCATION_DATABASE_PATH, "IP2LOCATION-LITE-DB1.MMDB");
        config.set(DataGatheringSettings.IP2LOCATION_DOWNLOAD_URL, MMDB_DOWNLOAD);

        underTest = createCache();
        underTest.enable();
        underTest.tryToPrepareGeolocator();

        File database = files.getFileFromPluginFolder("IP2LOCATION-LITE-DB1.MMDB");
        assertTrue(database.isFile(), "Database was not downloaded");
        assertTestDataCountries();
    }

    @Test
    void unknownProviderUsesGeoLite2() {
        config.set(DataGatheringSettings.GEOLOCATION_PROVIDER, "something-else");
        config.set(DataGatheringSettings.ACCEPT_GEOLITE2_EULA, false);

        underTest = createCache();
        underTest.tryToPrepareGeolocator();

        // GeoLite2 is selected, and it refuses to prepare without the EULA acceptance
        assertFalse(underTest.canGeolocate());
    }
}
