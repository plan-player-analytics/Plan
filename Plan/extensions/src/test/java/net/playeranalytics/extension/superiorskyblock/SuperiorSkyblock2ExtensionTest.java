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
package net.playeranalytics.extension.superiorskyblock;

import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.world.Dimension;
import com.djrapitops.plan.extension.extractor.ExtensionExtractor;
import org.bukkit.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SuperiorSkyblock2ExtensionTest {

    @Test
    @DisplayName("API is implemented correctly")
    void noImplementationErrors() {
        SuperiorSkyblock2Extension extension = new SuperiorSkyblock2Extension(true);
        new ExtensionExtractor(extension).validateAnnotations();
    }

    @Test
    @DisplayName("Factory is unavailable without SuperiorSkyblock2 plugin instance")
    void factoryUnavailableWithoutPlugin() {
        assertFalse(new SuperiorSkyblock2ExtensionFactory().isAvailable());
    }

    @Test
    @DisplayName("Top islands are sorted by worth descending and limited")
    void topIslandsByWorthLimited() {
        Island low = islandWithWorth("10");
        Island high = islandWithWorth("30");
        Island mid = islandWithWorth("20");

        List<Island> top = SuperiorSkyblock2Extension.topIslands(
                List.of(low, high, mid), SuperiorSkyblock2Extension.BY_WORTH_DESC, 2);

        assertEquals(List.of(high, mid), top);
    }

    @Test
    @DisplayName("Placement is 1-based index in sorted list")
    void placementOfSecondIsland() {
        Island first = islandWithWorth("30");
        Island second = islandWithWorth("20");

        long placement = SuperiorSkyblock2Extension.placement(List.of(first, second), second);

        assertEquals(2L, placement);
    }

    @Test
    @DisplayName("Placement of island not in list is 0")
    void placementOfAbsentIsland() {
        Island listed = islandWithWorth("30");
        Island absent = islandWithWorth("20");

        long placement = SuperiorSkyblock2Extension.placement(List.of(listed), absent);

        assertEquals(0L, placement);
    }

    @Test
    @DisplayName("Average worth divides sum by island count")
    void averageWorth() {
        long average = SuperiorSkyblock2Extension.average(
                List.of(islandWithWorth("10"), islandWithWorth("21")), Island::getWorth);

        assertEquals(15L, average);
    }

    @Test
    @DisplayName("Average of no islands is 0")
    void averageOfEmpty() {
        long average = SuperiorSkyblock2Extension.average(List.of(), Island::getWorth);

        assertEquals(0L, average);
    }

    @Test
    @DisplayName("Null worth is treated as 0 in average")
    void averageWithNullWorth() {
        long average = SuperiorSkyblock2Extension.average(
                List.of(islandWithWorth(null), islandWithWorth("20")), Island::getWorth);

        assertEquals(10L, average);
    }

    @Test
    @DisplayName("Oversized worth is clamped to Long.MAX_VALUE")
    void toLongClampedOverflow() {
        long value = SuperiorSkyblock2Extension.toLongClamped(new BigDecimal("99999999999999999999999"));

        assertEquals(Long.MAX_VALUE, value);
    }

    @Test
    @DisplayName("Islands are counted per schematic")
    void countBySchematic() {
        Map<String, Long> counts = SuperiorSkyblock2Extension.countBySchematic(
                List.of(islandWithSchematic("Normal"), islandWithSchematic("Desert"), islandWithSchematic("Normal")));

        assertEquals(Map.of("Desert", 1L, "Normal", 2L), counts);
    }

    @Test
    @DisplayName("Nether unlocked is detected from unlocked worlds")
    void netherUnlocked() {
        Island island = mock(Island.class);
        Dimension nether = mock(Dimension.class);
        when(nether.getEnvironment()).thenReturn(World.Environment.NETHER);
        when(island.getUnlockedWorlds()).thenReturn(List.of(nether));

        boolean unlocked = SuperiorSkyblock2Extension.hasUnlockedWorld(island, World.Environment.NETHER);

        assertTrue(unlocked);
    }

    @Test
    @DisplayName("End is not unlocked when only nether is unlocked")
    void endNotUnlocked() {
        Island island = mock(Island.class);
        Dimension nether = mock(Dimension.class);
        when(nether.getEnvironment()).thenReturn(World.Environment.NETHER);
        when(island.getUnlockedWorlds()).thenReturn(List.of(nether));

        boolean unlocked = SuperiorSkyblock2Extension.hasUnlockedWorld(island, World.Environment.THE_END);

        assertFalse(unlocked);
    }

    private Island islandWithWorth(String worth) {
        Island island = mock(Island.class);
        when(island.getWorth()).thenReturn(worth != null ? new BigDecimal(worth) : null);
        return island;
    }

    private Island islandWithSchematic(String schematic) {
        Island island = mock(Island.class);
        when(island.getSchematicName()).thenReturn(schematic);
        return island;
    }
}
