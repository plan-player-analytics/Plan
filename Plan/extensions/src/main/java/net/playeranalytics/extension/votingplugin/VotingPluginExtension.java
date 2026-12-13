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
import com.djrapitops.plan.extension.CallEvents;
import com.djrapitops.plan.extension.DataExtension;
import com.djrapitops.plan.extension.annotation.NumberProvider;
import com.djrapitops.plan.extension.annotation.PluginInfo;
import com.djrapitops.plan.extension.annotation.StatisticsProvider;
import com.djrapitops.plan.extension.icon.Color;
import com.djrapitops.plan.extension.icon.Family;
import com.djrapitops.plan.extension.statistic.Statistics;

import java.util.UUID;

/**
 * VotingPlugin DataExtension.
 * <p>
 * Provides the amount of votes a player has cast through VotingPlugin, both as
 * player values (shown in the players table and on the player page) and as
 * statistics (which Plan sums up into server-wide statistics).
 */
@PluginInfo(name = "VotingPlugin", iconName = "vote-yea", iconFamily = Family.SOLID, color = Color.TEAL)
public class VotingPluginExtension implements DataExtension {

    private final VotingPluginMain plugin;

    public VotingPluginExtension() {
        plugin = VotingPluginMain.getPlugin();
        if (plugin == null) throw new IllegalStateException("VotingPlugin is not available");
    }

    VotingPluginExtension(VotingPluginMain plugin) {
        this.plugin = plugin;
    }

    VotingPluginExtension(boolean forTesting) {
        this.plugin = null;
    }

    @Override
    public CallEvents[] callExtensionMethodsOn() {
        return new CallEvents[]{
                CallEvents.PLAYER_JOIN,
                CallEvents.PLAYER_LEAVE,
                CallEvents.PLAYER_PERIODICAL,
                CallEvents.SERVER_EXTENSION_REGISTER
        };
    }

    private VotingPluginUser getUser(UUID playerUUID) {
        if (plugin == null) return null;
        UserManager userManager = plugin.getVotingPluginUserManager();
        if (userManager == null) return null;
        return userManager.getVotingPluginUser(playerUUID);
    }

    @NumberProvider(
            text = "Votes",
            description = "How many times player has voted while VotingPlugin was installed",
            iconName = "vote-yea",
            iconColor = Color.TEAL,
            showInPlayerTable = true,
            priority = 10
    )
    public long votes(UUID playerUUID) {
        VotingPluginUser user = getUser(playerUUID);
        return user != null ? user.getTotal(TopVoter.AllTime) : 0;
    }

    @NumberProvider(
            text = "Monthly votes",
            description = "How many times player has voted this month",
            iconName = "vote-yea",
            iconColor = Color.TEAL,
            priority = 9
    )
    public long monthlyVotes(UUID playerUUID) {
        VotingPluginUser user = getUser(playerUUID);
        return user != null ? user.getTotal(TopVoter.Monthly) : 0;
    }

    @NumberProvider(
            text = "Weekly votes",
            description = "How many times player has voted this week",
            iconName = "vote-yea",
            iconColor = Color.TEAL,
            priority = 8
    )
    public long weeklyVotes(UUID playerUUID) {
        VotingPluginUser user = getUser(playerUUID);
        return user != null ? user.getTotal(TopVoter.Weekly) : 0;
    }

    @NumberProvider(
            text = "Daily votes",
            description = "How many times player has voted today",
            iconName = "vote-yea",
            iconColor = Color.TEAL,
            priority = 7
    )
    public long dailyVotes(UUID playerUUID) {
        VotingPluginUser user = getUser(playerUUID);
        return user != null ? user.getTotal(TopVoter.Daily) : 0;
    }

    @NumberProvider(
            text = "Vote points",
            description = "VotingPlugin vote points the player currently has",
            iconName = "hashtag",
            iconColor = Color.TEAL,
            priority = 6
    )
    public long votePoints(UUID playerUUID) {
        VotingPluginUser user = getUser(playerUUID);
        return user != null ? user.getPoints() : 0;
    }

    @StatisticsProvider
    public Statistics voteStatistics(UUID playerUUID) {
        VotingPluginUser user = getUser(playerUUID);
        if (user == null) return Statistics.create();

        return Statistics.create()
                .put("votes", (long) user.getTotal(TopVoter.AllTime))
                .put("monthly_votes", (long) user.getTotal(TopVoter.Monthly))
                .put("weekly_votes", (long) user.getTotal(TopVoter.Weekly))
                .put("daily_votes", (long) user.getTotal(TopVoter.Daily))
                .put("vote_points", (long) user.getPoints());
    }
}
