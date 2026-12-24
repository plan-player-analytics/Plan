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
package com.djrapitops.plan.addons.placeholderapi;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.io.Serializable;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Keeps repeated database queries of placeholders off the server thread. Only the first request of a
 * placeholder is calculated on the calling thread, since PlaceholderAPI shows the placeholder name for
 * a missing value. Later requests get the cached value while a new one is calculated in the background.
 */
class NukkitPlaceholderCache {

    static final long REFRESH_AFTER_MS = TimeUnit.SECONDS.toMillis(30);
    static final long EXPIRE_AFTER_MS = TimeUnit.MINUTES.toMillis(10);

    private final BooleanSupplier isServerThread;
    private final Executor background;
    private final LongSupplier clock;
    private final Set<String> currentlyProcessing = ConcurrentHashMap.newKeySet();
    private final Cache<String, CachedValue> cache = Caffeine.newBuilder()
            .expireAfterAccess(EXPIRE_AFTER_MS, TimeUnit.MILLISECONDS)
            .build();

    NukkitPlaceholderCache(BooleanSupplier isServerThread, Executor background, LongSupplier clock) {
        this.isServerThread = isServerThread;
        this.background = background;
        this.clock = clock;
    }

    Serializable get(String key, Supplier<Serializable> loader) {
        CachedValue cached = cache.getIfPresent(key);
        if (cached == null) return load(key, loader);

        boolean stale = clock.getAsLong() - cached.computedAt() >= REFRESH_AFTER_MS;
        if (stale) {
            if (!isServerThread.getAsBoolean()) return load(key, loader);
            if (currentlyProcessing.add(key)) {
                background.execute(() -> {
                    try {
                        load(key, loader);
                    } finally {
                        currentlyProcessing.remove(key);
                    }
                });
            }
        }
        return cached.value();
    }

    private Serializable load(String key, Supplier<Serializable> loader) {
        Serializable value = loader.get();
        if (value != null) cache.put(key, new CachedValue(value, clock.getAsLong()));
        return value;
    }

    record CachedValue(Serializable value, long computedAt) {}
}
