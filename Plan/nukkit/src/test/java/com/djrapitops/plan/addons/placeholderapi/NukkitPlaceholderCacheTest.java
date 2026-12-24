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

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class NukkitPlaceholderCacheTest {

    private final List<Runnable> background = new ArrayList<>();
    private final AtomicLong time = new AtomicLong();

    private NukkitPlaceholderCache cache(boolean serverThread) {
        return new NukkitPlaceholderCache(() -> serverThread, background::add, time::get);
    }

    private NukkitPlaceholderCache staleCache() {
        NukkitPlaceholderCache underTest = cache(true);
        underTest.get("key", () -> "old");
        time.set(NukkitPlaceholderCache.REFRESH_AFTER_MS);
        return underTest;
    }

    @Test
    void firstRequestReturnsValue() {
        assertEquals("value", cache(true).get("key", () -> "value"));
    }

    @Test
    void serverThreadGetsOldValueWhileRefreshing() {
        assertEquals("old", staleCache().get("key", () -> "new"));
    }

    @Test
    void serverThreadGetsNewValueAfterBackgroundRefresh() {
        NukkitPlaceholderCache underTest = staleCache();
        underTest.get("key", () -> "new");
        background.forEach(Runnable::run);

        assertEquals("new", underTest.get("key", () -> "other"));
    }
}
