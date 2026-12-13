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
package net.playeranalytics.extension.votingplugin;

import com.bencodez.votingplugin.VotingPluginMain;
import com.bencodez.votingplugin.topvoter.TopVoter;
import com.bencodez.votingplugin.user.UserManager;
import com.bencodez.votingplugin.user.VotingPluginUser;
import com.djrapitops.plan.extension.DataExtension;
import com.djrapitops.plan.extension.extractor.ExtensionExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VotingPluginExtensionTest {

    private final UUID playerUUID = UUID.fromString("7754a1fc-56e9-4e1a-a07d-680116514f9d");

    @Mock
    private VotingPluginMain plugin;
    @Mock
    private UserManager userManager;
    @Mock
    private VotingPluginUser user;

    private VotingPluginExtension extension;

    @BeforeEach
    void prepareExtension() {
        extension = new VotingPluginExtension(plugin);
    }

    private void stubKnownUser() {
        when(plugin.getVotingPluginUserManager()).thenReturn(userManager);
        when(userManager.getVotingPluginUser(playerUUID)).thenReturn(user);
    }

    private void stubUnknownUser() {
        when(plugin.getVotingPluginUserManager()).thenReturn(userManager);
        when(userManager.getVotingPluginUser(playerUUID)).thenReturn(null);
    }

    @Test
    @DisplayName("API is implemented correctly")
    void noImplementationErrors() {
        ExtensionExtractor extractor = new ExtensionExtractor(new VotingPluginExtension(true));
        assertDoesNotThrow(extractor::validateAnnotations);
    }

    @Test
    @DisplayName("Votes returns all-time total")
    void votesReturnsAllTimeTotal() {
        stubKnownUser();
        when(user.getTotal(TopVoter.AllTime)).thenReturn(42);

        assertEquals(42L, extension.votes(playerUUID));
    }

    @Test
    @DisplayName("Monthly votes returns month total")
    void monthlyVotesReturnsMonthTotal() {
        stubKnownUser();
        when(user.getTotal(TopVoter.Monthly)).thenReturn(7);

        assertEquals(7L, extension.monthlyVotes(playerUUID));
    }

    @Test
    @DisplayName("Weekly votes returns week total")
    void weeklyVotesReturnsWeekTotal() {
        stubKnownUser();
        when(user.getTotal(TopVoter.Weekly)).thenReturn(3);

        assertEquals(3L, extension.weeklyVotes(playerUUID));
    }

    @Test
    @DisplayName("Daily votes returns daily total")
    void dailyVotesReturnsDailyTotal() {
        stubKnownUser();
        when(user.getTotal(TopVoter.Daily)).thenReturn(1);

        assertEquals(1L, extension.dailyVotes(playerUUID));
    }

    @Test
    @DisplayName("Vote points returns points")
    void votePointsReturnsPoints() {
        stubKnownUser();
        when(user.getPoints()).thenReturn(15);

        assertEquals(15L, extension.votePoints(playerUUID));
    }

    @Test
    @DisplayName("Votes returns zero when user is not known to VotingPlugin")
    void votesReturnsZeroForUnknownUser() {
        stubUnknownUser();

        assertEquals(0L, extension.votes(playerUUID));
    }

    @Test
    @DisplayName("Vote statistics contain vote counts")
    void voteStatisticsContainVoteCounts() {
        stubKnownUser();
        when(user.getTotal(TopVoter.AllTime)).thenReturn(42);
        when(user.getTotal(TopVoter.Monthly)).thenReturn(7);
        when(user.getTotal(TopVoter.Weekly)).thenReturn(3);
        when(user.getTotal(TopVoter.Daily)).thenReturn(1);
        when(user.getPoints()).thenReturn(15);

        Map<String, Long> expected = Map.of(
                "votes", 42L,
                "monthly_votes", 7L,
                "weekly_votes", 3L,
                "daily_votes", 1L,
                "vote_points", 15L
        );
        assertEquals(expected, extension.voteStatistics(playerUUID).getValueByKey());
    }

    @Test
    @DisplayName("Vote statistics are empty when user is not known to VotingPlugin")
    void voteStatisticsEmptyForUnknownUser() {
        stubUnknownUser();

        assertTrue(extension.voteStatistics(playerUUID).getValueByKey().isEmpty());
    }

    @Test
    @DisplayName("Factory returns empty when VotingPlugin plugin instance is not available")
    void factoryReturnsEmptyWhenPluginNotAvailable() {
        Optional<DataExtension> created = new VotingPluginExtensionFactory().createExtension();

        assertTrue(created.isEmpty());
    }
}
