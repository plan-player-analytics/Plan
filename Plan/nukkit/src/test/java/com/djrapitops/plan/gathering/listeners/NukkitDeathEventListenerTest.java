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
package com.djrapitops.plan.gathering.listeners;

import com.djrapitops.plan.gathering.listeners.nukkit.DeathEventListener;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NukkitDeathEventListenerTest {

    private static StackTraceElement[] trace(String... methods) {
        return Arrays.stream(methods)
                .map(method -> new StackTraceElement("Example", method, null, -1))
                .toArray(StackTraceElement[]::new);
    }

    @Test
    void attackDamageIsNotASetHealthDeath() {
        assertFalse(DeathEventListener.isCausedBySetHealthCall(
                trace("kill", "setHealth", "setHealth", "setHealth", "attack", "onInteract")));
    }

    @Test
    void directSetHealthIsDetected() {
        assertTrue(DeathEventListener.isCausedBySetHealthCall(
                trace("kill", "setHealth", "setHealth", "somePlugin")));
    }

    @Test
    void deathWithoutSetHealthIsNotDetected() {
        assertFalse(DeathEventListener.isCausedBySetHealthCall(trace("kill", "onCommand")));
    }
}
