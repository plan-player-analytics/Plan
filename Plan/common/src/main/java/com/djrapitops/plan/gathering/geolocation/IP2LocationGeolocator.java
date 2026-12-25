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

import com.djrapitops.plan.exceptions.PreparationException;
import com.djrapitops.plan.settings.config.PlanConfig;
import com.djrapitops.plan.settings.config.paths.DataGatheringSettings;
import com.djrapitops.plan.storage.file.PlanFiles;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ip2location.IP2Location;
import com.ip2location.IPResult;
import com.maxmind.db.Reader;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * {@link Geolocator} implementation for IP2Location databases and the IP2Location.io API.
 * <p>
 * Supports IP2Location BIN files (read with the IP2Location Java library) and IP2Location
 * MMDB files (read with the MaxMind DB reader). If the configured database file is missing,
 * the IP2Location LITE DB1 database is downloaded. When the provider is set to
 * "ip2location.io", the IP2Location.io API is queried instead of a local database.
 * <p>
 * {@code <your product>} uses the IP2Location LITE database for IP geolocation.
 *
 * @see <a href="https://www.ip2location.com">https://www.ip2location.com</a>
 */
@Singleton
public class IP2LocationGeolocator implements Geolocator {

    static final String PROVIDER_DATABASE = "ip2location";
    static final String PROVIDER_API = "ip2location.io";

    private static final String API_URL = "https://api.ip2location.io/";
    private static final String NOT_FOUND = "-";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final PlanFiles files;
    private final PlanConfig config;

    private File databaseFile;
    private boolean useApi;

    @Inject
    public IP2LocationGeolocator(PlanFiles files, PlanConfig config) {
        this.files = files;
        this.config = config;
    }

    @Override
    public void prepare() throws IOException {
        String provider = config.get(DataGatheringSettings.GEOLOCATION_PROVIDER);
        useApi = provider != null && PROVIDER_API.equals(provider.trim().toLowerCase(Locale.ROOT));
        if (useApi) {
            return; // The API does not need a local database
        }

        databaseFile = getDatabaseFile();
        if (!databaseFile.isFile()) {
            downloadDatabase();
        }
        checkDatabaseCanBeRead();
    }

    private File getDatabaseFile() {
        String path = config.get(DataGatheringSettings.IP2LOCATION_DATABASE_PATH);
        File file = new File(path);
        return file.isAbsolute() ? file : files.getFileFromPluginFolder(path);
    }

    private void downloadDatabase() throws IOException {
        String downloadUrl = config.get(DataGatheringSettings.IP2LOCATION_DOWNLOAD_URL);
        File parent = databaseFile.getAbsoluteFile().getParentFile();
        Files.createDirectories(parent.toPath());

        File tempFile = File.createTempFile("ip2location", ".tmp", parent);
        try {
            HttpResponse<InputStream> response = sendGet(downloadUrl, null);
            copyDownloadedDatabase(response, tempFile);
            Files.move(tempFile.toPath(), databaseFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tempFile.toPath());
        }
    }

    private void copyDownloadedDatabase(HttpResponse<InputStream> response, File target) throws IOException {
        try (InputStream in = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("Downloading the IP2Location database failed with HTTP " + response.statusCode()
                        + ". Download it from https://download.ip2location.com/lite/ and place it at "
                        + databaseFile.getAbsolutePath());
            }
            extractDatabase(in, target);
        }
    }

    private void extractDatabase(InputStream in, File target) throws IOException {
        String expectedExtension = isMmdb(databaseFile) ? ".mmdb" : ".bin";
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry = zip.getNextEntry();
            while (entry != null) {
                // Only the database file is needed, the archive also contains license and readme files
                if (!entry.isDirectory() && entry.getName().toLowerCase(Locale.ROOT).endsWith(expectedExtension)) {
                    try (OutputStream out = Files.newOutputStream(target.toPath())) {
                        zip.transferTo(out);
                    }
                    return;
                }
                entry = zip.getNextEntry();
            }
        }
        throw new IOException("The downloaded IP2Location archive did not contain a " + expectedExtension + " file.");
    }

    private void checkDatabaseCanBeRead() throws IOException {
        if (isMmdb(databaseFile)) {
            try (Reader reader = new Reader(databaseFile)) {
                reader.getMetadata();
            }
            return;
        }
        IP2Location ip2Location = new IP2Location();
        try {
            ip2Location.Open(databaseFile.getAbsolutePath());
        } finally {
            ip2Location.Close();
        }
    }

    private static boolean isMmdb(File file) {
        return file.getName().toLowerCase(Locale.ROOT).endsWith(".mmdb");
    }

    @Override
    public Optional<String> getCountry(InetAddress inetAddress) {
        if (inetAddress == null) return Optional.empty();
        if (inetAddress.getHostAddress().contains("127.0.0.1")) return Optional.of("Local Machine");
        if (inetAddress.isSiteLocalAddress()) return Optional.of("Local Private Network");

        String address = inetAddress.getHostAddress();
        int scopeIndex = address.indexOf('%');
        if (scopeIndex != -1) {
            address = address.substring(0, scopeIndex);
        }

        try {
            if (useApi) {
                return queryApi(address);
            }
            if (databaseFile == null) {
                return Optional.empty();
            }
            return isMmdb(databaseFile) ? queryMmdb(inetAddress) : queryBin(address);
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private Optional<String> queryBin(String address) throws IOException {
        IP2Location ip2Location = new IP2Location();
        IPResult result;
        try {
            ip2Location.Open(databaseFile.getAbsolutePath());
            result = ip2Location.IPQuery(address);
        } finally {
            ip2Location.Close();
        }
        if (!"OK".equals(result.getStatus())) {
            return Optional.empty();
        }
        return toCountryName(result.getCountryShort(), result.getCountryLong());
    }

    private Optional<String> queryMmdb(InetAddress inetAddress) throws IOException {
        Map<?, ?> record;
        // InputStream is used for the same Windows file lock reason as in GeoLite2Geolocator
        try (InputStream in = Files.newInputStream(databaseFile.toPath());
             Reader reader = new Reader(in)) {
            record = reader.get(inetAddress, Map.class);
        }
        if (record == null) {
            return Optional.empty();
        }
        Object country = record.get("country");
        if (!(country instanceof Map)) {
            country = record.get("registered_country");
        }
        if (!(country instanceof Map)) {
            return Optional.empty();
        }
        Map<?, ?> countryRecord = (Map<?, ?>) country;
        Object code = countryRecord.get("iso_code");
        String name = null;
        Object names = countryRecord.get("names");
        if (names instanceof Map) {
            Object english = ((Map<?, ?>) names).get("en");
            if (english instanceof String) {
                name = (String) english;
            }
        }
        return toCountryName(code instanceof String ? (String) code : null, name);
    }

    private Optional<String> queryApi(String address) throws IOException {
        String apiKey = config.get(DataGatheringSettings.IP2LOCATION_API_KEY);
        boolean hasKey = apiKey != null && !apiKey.trim().isEmpty();
        String url = API_URL + "?ip=" + URLEncoder.encode(address, StandardCharsets.UTF_8);

        HttpResponse<InputStream> response = sendGet(url, hasKey ? apiKey.trim() : null);
        String body;
        try (InputStream in = response.body()) {
            body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        // Errors such as an invalid key (401), invalid IP (400) or rate limit (429) have no country
        if (response.statusCode() != 200) {
            return Optional.empty();
        }

        JsonElement parsed = JsonParser.parseString(body);
        if (!parsed.isJsonObject()) {
            return Optional.empty();
        }
        JsonObject json = parsed.getAsJsonObject();
        return toCountryName(getString(json, "country_code"), getString(json, "country_name"));
    }

    private static String getString(JsonObject json, String member) {
        JsonElement element = json.get(member);
        return element == null || element.isJsonNull() ? null : element.getAsString();
    }

    private static Optional<String> toCountryName(String countryCode, String countryName) {
        if (countryCode == null || countryCode.isEmpty() || NOT_FOUND.equals(countryCode)) {
            return Optional.empty();
        }
        String fallback = countryName == null || NOT_FOUND.equals(countryName) ? null : countryName;
        return Optional.ofNullable(CountryNames.getCountryName(countryCode, fallback));
    }

    private static HttpResponse<InputStream> sendGet(String url, String bearerToken) throws IOException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                .timeout(TIMEOUT)
                .header("User-Agent", "Plan")
                .GET();
        if (bearerToken != null) {
            // Bearer auth keeps the API key out of the request URL
            request.header("Authorization", "Bearer " + bearerToken);
        }
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        try {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Request to " + URI.create(url).getHost() + " was interrupted", e);
        } catch (IllegalArgumentException e) {
            throw new PreparationException("Invalid URL: " + url);
        }
    }
}
