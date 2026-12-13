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

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.handlers.GridManager;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.missions.Mission;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import com.bgsoftware.superiorskyblock.api.world.Dimension;
import com.djrapitops.plan.extension.CallEvents;
import com.djrapitops.plan.extension.DataExtension;
import com.djrapitops.plan.extension.ElementOrder;
import com.djrapitops.plan.extension.NotReadyException;
import com.djrapitops.plan.extension.annotation.BooleanProvider;
import com.djrapitops.plan.extension.annotation.Conditional;
import com.djrapitops.plan.extension.annotation.DoubleProvider;
import com.djrapitops.plan.extension.annotation.FlagsProvider;
import com.djrapitops.plan.extension.annotation.NumberProvider;
import com.djrapitops.plan.extension.annotation.PluginInfo;
import com.djrapitops.plan.extension.annotation.StringProvider;
import com.djrapitops.plan.extension.annotation.Tab;
import com.djrapitops.plan.extension.annotation.TabInfo;
import com.djrapitops.plan.extension.annotation.TabOrder;
import com.djrapitops.plan.extension.annotation.TableProvider;
import com.djrapitops.plan.extension.icon.Color;
import com.djrapitops.plan.extension.icon.Icon;
import com.djrapitops.plan.extension.statistic.Flags;
import com.djrapitops.plan.extension.table.Table;
import org.bukkit.World;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;

/**
 * DataExtension for SuperiorSkyblock2 islands.
 * <p>
 * Provides server wide island totals, top island tables and per player island
 * data (worth, level, placement, rating, bank balance, upgrades and missions).
 * <p>
 * Placement trend over past days can not be provided: the DataExtension API
 * does not allow reading back previously stored values, so only the current
 * placement is given.
 */
@PluginInfo(name = "SuperiorSkyblock2", iconName = "street-view", color = Color.GREEN)
@TabInfo(
        tab = "Islands",
        iconName = "street-view",
        elementOrder = {ElementOrder.VALUES, ElementOrder.TABLE, ElementOrder.FLAGS}
)
@TabOrder({"Islands"})
public class SuperiorSkyblock2Extension implements DataExtension {

    static final int TOP_TABLE_LIMIT = 10;

    static final Comparator<Island> BY_WORTH_DESC = Comparator
            .comparing((Island island) -> valueOrZero(island.getWorth()))
            .reversed();
    static final Comparator<Island> BY_LEVEL_DESC = Comparator
            .comparing((Island island) -> valueOrZero(island.getIslandLevel()))
            .reversed();
    static final Comparator<Island> BY_RATING_DESC = Comparator
            .comparingDouble(Island::getTotalRating)
            .reversed();

    public SuperiorSkyblock2Extension() {
        if (SuperiorSkyblockAPI.getSuperiorSkyblock() == null) {
            throw new NotReadyException();
        }
    }

    SuperiorSkyblock2Extension(boolean forTesting) {
        // Skip the SuperiorSkyblock2 availability check in tests.
    }

    @Override
    public CallEvents[] callExtensionMethodsOn() {
        return new CallEvents[]{
                CallEvents.PLAYER_JOIN,
                CallEvents.PLAYER_LEAVE,
                CallEvents.PLAYER_PERIODICAL,
                CallEvents.SERVER_EXTENSION_REGISTER,
                CallEvents.SERVER_PERIODICAL
        };
    }

    // Server wide providers

    @Tab("Islands")
    @NumberProvider(
            text = "Total Islands",
            description = "Total number of islands on the server",
            priority = 100,
            iconName = "street-view",
            iconColor = Color.GREEN
    )
    public long totalIslands() {
        return getIslands().size();
    }

    @Tab("Islands")
    @NumberProvider(
            text = "Combined Island Worth",
            description = "Sum of the worth of all islands on the server",
            priority = 99,
            iconName = "coins",
            iconColor = Color.GREEN
    )
    public long combinedIslandWorth() {
        return toLongClamped(getGrid().getTotalWorth());
    }

    @Tab("Islands")
    @NumberProvider(
            text = "Total Island Level",
            description = "Sum of the level of all islands on the server",
            priority = 98,
            iconName = "star",
            iconColor = Color.AMBER
    )
    public long totalIslandLevel() {
        return toLongClamped(getGrid().getTotalLevel());
    }

    @Tab("Islands")
    @NumberProvider(
            text = "Average Island Worth",
            description = "Average worth across all islands on the server",
            priority = 97,
            iconName = "coins",
            iconColor = Color.GREEN
    )
    public long averageIslandWorth() {
        return average(getIslands(), Island::getWorth);
    }

    @Tab("Islands")
    @NumberProvider(
            text = "Average Island Level",
            description = "Average level across all islands on the server",
            priority = 96,
            iconName = "star",
            iconColor = Color.AMBER
    )
    public long averageIslandLevel() {
        return average(getIslands(), Island::getIslandLevel);
    }

    @Tab("Islands")
    @NumberProvider(
            text = "Islands With Nether Unlocked",
            description = "Number of islands that have the nether world unlocked",
            priority = 95,
            iconName = "fire",
            iconColor = Color.RED
    )
    public long islandsWithNetherUnlocked() {
        return getIslands().stream()
                .filter(island -> hasUnlockedWorld(island, World.Environment.NETHER))
                .count();
    }

    @Tab("Islands")
    @NumberProvider(
            text = "Islands With End Unlocked",
            description = "Number of islands that have the end world unlocked",
            priority = 94,
            iconName = "moon",
            iconColor = Color.PURPLE
    )
    public long islandsWithEndUnlocked() {
        return getIslands().stream()
                .filter(island -> hasUnlockedWorld(island, World.Environment.THE_END))
                .count();
    }

    @Tab("Islands")
    @TableProvider(tableColor = Color.GREEN)
    public Table topIslandsByWorth() {
        List<Island> top = topIslands(getIslands(), BY_WORTH_DESC, TOP_TABLE_LIMIT);
        Table.Factory table = topIslandTable();
        for (int i = 0; i < top.size(); i++) {
            Island island = top.get(i);
            table.addRow(i + 1, ownerName(island), islandName(island),
                    toLongClamped(island.getIslandLevel()), toLongClamped(island.getWorth()));
        }
        return table.build();
    }

    @Tab("Islands")
    @TableProvider(tableColor = Color.AMBER)
    public Table topIslandsByLevel() {
        List<Island> top = topIslands(getIslands(), BY_LEVEL_DESC, TOP_TABLE_LIMIT);
        Table.Factory table = topIslandTable();
        for (int i = 0; i < top.size(); i++) {
            Island island = top.get(i);
            table.addRow(i + 1, ownerName(island), islandName(island),
                    toLongClamped(island.getIslandLevel()), toLongClamped(island.getWorth()));
        }
        return table.build();
    }

    @Tab("Islands")
    @TableProvider(tableColor = Color.PURPLE)
    public Table topIslandsByRating() {
        List<Island> top = topIslands(getIslands(), BY_RATING_DESC, TOP_TABLE_LIMIT);
        Table.Factory table = Table.builder()
                .columnOne("Pos", Icon.called("list-ol").build())
                .columnTwo("Owner", Icon.called("user").build())
                .columnThree("Island", Icon.called("home").build())
                .columnFour("Rating", Icon.called("star").build())
                .columnFive("Ratings", Icon.called("star-half-stroke").build());
        for (int i = 0; i < top.size(); i++) {
            Island island = top.get(i);
            table.addRow(i + 1, ownerName(island), islandName(island),
                    island.getTotalRating(), island.getRatingAmount());
        }
        return table.build();
    }

    @Tab("Islands")
    @TableProvider(tableColor = Color.CYAN)
    public Table islandsPerSchematic() {
        Table.Factory table = Table.builder()
                .columnOne("Schematic", Icon.called("cube").build())
                .columnTwo("Islands", Icon.called("street-view").build());
        for (Map.Entry<String, Long> entry : countBySchematic(getIslands()).entrySet()) {
            table.addRow(entry.getKey(), entry.getValue());
        }
        return table.build();
    }

    // Per player providers

    @Tab("Islands")
    @BooleanProvider(
            text = "Has Island",
            description = "Whether or not the player is a member of an island",
            priority = 100,
            conditionName = "hasIsland",
            iconName = "street-view",
            iconColor = Color.GREEN
    )
    public boolean hasIsland(UUID playerUUID) {
        SuperiorPlayer player = getSuperiorPlayer(playerUUID);
        return player != null && player.getIsland() != null;
    }

    @Tab("Islands")
    @FlagsProvider(text = "Island Flags", tableColor = Color.GREEN)
    public Flags islandFlags(UUID playerUUID) {
        SuperiorPlayer player = getSuperiorPlayer(playerUUID);
        Island island = player != null ? player.getIsland() : null;
        Flags flags = Flags.create().put("has_island", island != null);
        if (island == null) {
            flags.put("nether_unlocked", null)
                    .put("end_unlocked", null)
                    .put("is_island_owner", null);
        } else {
            boolean isOwner = island.getOwner() != null
                    && playerUUID.equals(island.getOwner().getUniqueId());
            flags.put("nether_unlocked", hasUnlockedWorld(island, World.Environment.NETHER))
                    .put("end_unlocked", hasUnlockedWorld(island, World.Environment.THE_END))
                    .put("is_island_owner", isOwner);
        }
        return flags;
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @StringProvider(
            text = "Island Name",
            description = "Name of the player's island",
            priority = 99,
            iconName = "home",
            iconColor = Color.GREEN,
            showInPlayerTable = true
    )
    public String islandName(UUID playerUUID) {
        return islandName(getIsland(playerUUID));
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @NumberProvider(
            text = "Island Worth",
            description = "Worth of the player's island",
            priority = 98,
            iconName = "coins",
            iconColor = Color.GREEN,
            showInPlayerTable = true
    )
    public long islandWorth(UUID playerUUID) {
        return toLongClamped(getIsland(playerUUID).getWorth());
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @DoubleProvider(
            text = "Island Level",
            description = "Level of the player's island",
            priority = 97,
            iconName = "star",
            iconColor = Color.AMBER
    )
    public double islandLevel(UUID playerUUID) {
        return valueOrZero(getIsland(playerUUID).getIslandLevel()).doubleValue();
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @NumberProvider(
            text = "Island Worth Placement",
            description = "Placement of the player's island on the worth top list (1 is top)",
            priority = 96,
            iconName = "trophy",
            iconColor = Color.AMBER,
            showInPlayerTable = true
    )
    public long islandWorthPlacement(UUID playerUUID) {
        Island island = getIsland(playerUUID);
        List<Island> sorted = topIslands(getIslands(), BY_WORTH_DESC, Integer.MAX_VALUE);
        return placement(sorted, island);
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @DoubleProvider(
            text = "Island Rating",
            description = "Average rating of the player's island",
            priority = 95,
            iconName = "star",
            iconColor = Color.PURPLE
    )
    public double islandRating(UUID playerUUID) {
        return getIsland(playerUUID).getTotalRating();
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @NumberProvider(
            text = "Island Ratings Received",
            description = "Amount of ratings the player's island has received",
            priority = 94,
            iconName = "star-half-stroke",
            iconColor = Color.PURPLE
    )
    public long islandRatingAmount(UUID playerUUID) {
        return getIsland(playerUUID).getRatingAmount();
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @NumberProvider(
            text = "Island Bank Balance",
            description = "Bank balance of the player's island",
            priority = 93,
            iconName = "landmark",
            iconColor = Color.GREEN
    )
    public long islandBankBalance(UUID playerUUID) {
        Island island = getIsland(playerUUID);
        if (island.getIslandBank() == null) return 0L;
        return toLongClamped(island.getIslandBank().getBalance());
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @NumberProvider(
            text = "Mission Completions",
            description = "Total amount of island missions completed by the player's island",
            priority = 92,
            iconName = "flag-checkered",
            iconColor = Color.CYAN
    )
    public long missionCompletions(UUID playerUUID) {
        long total = 0;
        for (Integer amount : getIsland(playerUUID).getCompletedMissionsWithAmounts().values()) {
            if (amount != null) total += amount;
        }
        return total;
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @TableProvider(tableColor = Color.AMBER)
    public Table islandUpgrades(UUID playerUUID) {
        Table.Factory table = Table.builder()
                .columnOne("Upgrade", Icon.called("arrow-up").build())
                .columnTwo("Level", Icon.called("signal").build());
        Map<String, Integer> upgrades = getIsland(playerUUID).getUpgrades();
        if (upgrades != null) {
            for (Map.Entry<String, Integer> entry : new TreeMap<>(upgrades).entrySet()) {
                table.addRow(entry.getKey(), entry.getValue());
            }
        }
        return table.build();
    }

    @Conditional("hasIsland")
    @Tab("Islands")
    @TableProvider(tableColor = Color.CYAN)
    public Table completedMissions(UUID playerUUID) {
        Table.Factory table = Table.builder()
                .columnOne("Mission", Icon.called("flag").build())
                .columnTwo("Completions", Icon.called("check").build());
        Map<Mission<?>, Integer> missions = getIsland(playerUUID).getCompletedMissionsWithAmounts();
        if (missions != null) {
            List<Map.Entry<Mission<?>, Integer>> entries = new ArrayList<>(missions.entrySet());
            entries.sort(Comparator.comparing(entry -> missionName(entry.getKey())));
            for (Map.Entry<Mission<?>, Integer> entry : entries) {
                table.addRow(missionName(entry.getKey()), entry.getValue());
            }
        }
        return table.build();
    }

    // Helpers

    private GridManager getGrid() {
        GridManager grid = SuperiorSkyblockAPI.getGrid();
        if (grid == null) throw new NotReadyException();
        return grid;
    }

    private List<Island> getIslands() {
        List<Island> islands = getGrid().getIslands();
        return islands != null ? islands : List.of();
    }

    private SuperiorPlayer getSuperiorPlayer(UUID playerUUID) {
        try {
            return SuperiorSkyblockAPI.getPlayer(playerUUID);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Island getIsland(UUID playerUUID) {
        SuperiorPlayer player = getSuperiorPlayer(playerUUID);
        if (player == null || player.getIsland() == null) {
            throw new NotReadyException();
        }
        return player.getIsland();
    }

    private static Table.Factory topIslandTable() {
        return Table.builder()
                .columnOne("Pos", Icon.called("list-ol").build())
                .columnTwo("Owner", Icon.called("user").build())
                .columnThree("Island", Icon.called("home").build())
                .columnFour("Level", Icon.called("star").build())
                .columnFive("Worth", Icon.called("coins").build());
    }

    static boolean hasUnlockedWorld(Island island, World.Environment environment) {
        Collection<Dimension> unlockedWorlds = island.getUnlockedWorlds();
        if (unlockedWorlds == null) return false;
        for (Dimension dimension : unlockedWorlds) {
            if (dimension != null && environment.equals(dimension.getEnvironment())) {
                return true;
            }
        }
        return false;
    }

    static List<Island> topIslands(List<Island> islands, Comparator<Island> comparator, int limit) {
        List<Island> sorted = new ArrayList<>(islands);
        sorted.sort(comparator);
        if (sorted.size() > limit) {
            return new ArrayList<>(sorted.subList(0, limit));
        }
        return sorted;
    }

    static long placement(List<Island> sortedIslands, Island target) {
        for (int i = 0; i < sortedIslands.size(); i++) {
            Island candidate = sortedIslands.get(i);
            if (candidate == target || candidate.equals(target)) {
                return i + 1L;
            }
        }
        return 0L;
    }

    static long average(List<Island> islands, Function<Island, BigDecimal> valueFunction) {
        if (islands.isEmpty()) return 0L;
        BigDecimal sum = BigDecimal.ZERO;
        for (Island island : islands) {
            sum = sum.add(valueOrZero(valueFunction.apply(island)));
        }
        return toLongClamped(sum.divide(BigDecimal.valueOf(islands.size()), 0, RoundingMode.DOWN));
    }

    static Map<String, Long> countBySchematic(List<Island> islands) {
        Map<String, Long> counts = new TreeMap<>();
        for (Island island : islands) {
            String schematic = island.getSchematicName();
            if (schematic == null || schematic.isEmpty()) {
                schematic = "Unknown";
            }
            counts.merge(schematic, 1L, Long::sum);
        }
        return counts;
    }

    static String ownerName(Island island) {
        if (island.getOwner() == null || island.getOwner().getName() == null) {
            return "";
        }
        return island.getOwner().getName();
    }

    static String islandName(Island island) {
        String name = island.getStrippedName();
        if (name == null || name.isEmpty()) {
            return ownerName(island);
        }
        return name;
    }

    static String missionName(Mission<?> mission) {
        if (mission == null || mission.getName() == null) {
            return "Unknown";
        }
        return mission.getName();
    }

    static BigDecimal valueOrZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    static long toLongClamped(BigDecimal value) {
        if (value == null) return 0L;
        if (value.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) > 0) {
            return Long.MAX_VALUE;
        }
        if (value.compareTo(BigDecimal.valueOf(Long.MIN_VALUE)) < 0) {
            return Long.MIN_VALUE;
        }
        return value.longValue();
    }
}
