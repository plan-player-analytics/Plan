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

import cn.nukkit.Player;
import com.creeperface.nukkit.placeholderapi.api.PlaceholderAPI;
import com.creeperface.nukkit.placeholderapi.api.PlaceholderParameters;
import com.creeperface.nukkit.placeholderapi.api.PlaceholderParameters.Parameter;
import com.djrapitops.plan.PlanNukkit;
import com.djrapitops.plan.PlanSystem;
import com.djrapitops.plan.commands.use.Arguments;
import com.djrapitops.plan.delivery.domain.container.PlayerContainer;
import com.djrapitops.plan.delivery.domain.keys.PlayerKeys;
import com.djrapitops.plan.gathering.cache.SessionCache;
import com.djrapitops.plan.placeholder.PlanPlaceholders;
import com.djrapitops.plan.storage.database.queries.containers.PlayerContainerQuery;
import com.djrapitops.plan.utilities.logging.ErrorContext;
import com.djrapitops.plan.utilities.logging.ErrorLogger;
import net.playeranalytics.plugin.server.PluginLogger;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Placeholder expansion used to provide data from Plan on Nukkit.
 *
 * @author developStorm
 */
@Singleton
public class NukkitPlaceholderRegistrar {

    private static final Set<String> REGISTERED = ConcurrentHashMap.newKeySet();
    private static volatile NukkitPlaceholderRegistrar current;

    private final PlanPlaceholders placeholders;
    private final PlanSystem system;
    private final ErrorLogger errorLogger;
    private final NukkitPlaceholderCache cache;

    private final PluginLogger logger;

    @Inject
    public NukkitPlaceholderRegistrar(
            PlanNukkit plugin,
            PlanPlaceholders placeholders,
            PlanSystem system,
            ErrorLogger errorLogger,
            PluginLogger logger
    ) {
        this.placeholders = placeholders;
        this.system = system;
        this.errorLogger = errorLogger;
        this.logger = logger;
        this.cache = new NukkitPlaceholderCache(
                () -> plugin.getServer().isPrimaryThread(),
                task -> system.getProcessing().submitNonCritical(task),
                System::currentTimeMillis);
    }

    public void register() {
        current = this;
        PlaceholderAPI api = PlaceholderAPI.getInstance();
        List<String> conflicts = new ArrayList<>();
        placeholders.getPlaceholders().keySet().forEach(name -> register(name, conflicts, key -> api.builder(key, Serializable.class)
                .visitorLoader(options -> current.playerContainerValue(name, options.getPlayer(), getPlaceholderParameterValues(options.getParameters())))
                .build()));
        placeholders.getPlayerPlaceholders().keySet().forEach(name -> register(name, conflicts, key -> api.builder(key, Serializable.class)
                .visitorLoader(options -> current.playerValue(name, options.getPlayer().getUniqueId(), getPlaceholderParameterValues(options.getParameters())))
                .build()));
        placeholders.getStaticPlaceholders().keySet().forEach(name -> register(name, conflicts, key -> api.builder(key, Serializable.class)
                .loader(options -> current.staticValue(name, getPlaceholderParameterValues(options.getParameters())))
                .build()));

        if (!conflicts.isEmpty()) {
            logger.info("PlaceholderAPI already has " + conflicts.size() + " of the placeholder names, skipped: "
                    + String.join(", ", conflicts.subList(0, Math.min(5, conflicts.size())))
                    + (conflicts.size() > 5 ? ", ..." : ""));
        }
    }

    /**
     * Registers the placeholder under its plain name and with the "plan_" prefix used on other platforms.
     * PlaceholderAPI and other plugins own some of the plain names, such as server_uptime.
     * <p>
     * There is no way to unregister, so a placeholder registered before /plan reload is kept and its loader
     * reads from the {@link #current} registrar.
     */
    private void register(String name, List<String> conflicts, Consumer<String> registration) {
        for (String key : new String[]{name, "plan_" + name}) {
            if (REGISTERED.contains(key)) continue;
            try {
                registration.accept(key);
                REGISTERED.add(key);
            } catch (IllegalArgumentException alreadyExists) {
                conflicts.add(key);
            }
        }
    }

    private Serializable playerContainerValue(String name, Player player, List<String> parameters) {
        return cache.get(name + parameters + player.getUniqueId(),
                () -> load(() -> placeholders.getPlaceholders().get(name).apply(getPlayer(player), parameters)));
    }

    private Serializable playerValue(String name, UUID uuid, List<String> parameters) {
        return cache.get(name + parameters + uuid,
                () -> load(() -> placeholders.getPlayerPlaceholders().get(name).apply(uuid, parameters)));
    }

    private Serializable staticValue(String name, List<String> parameters) {
        return cache.get(name + parameters,
                () -> load(() -> placeholders.getStaticPlaceholders().get(name).apply(new Arguments(parameters))));
    }

    private Serializable load(Supplier<Serializable> loader) {
        try {
            return loader.get();
        } catch (Exception e) {
            errorLogger.warn(e, ErrorContext.builder().related("Registering PlaceholderAPI").build());
            return null;
        }
    }

    private List<String> getPlaceholderParameterValues(PlaceholderParameters parameters) {
        return parameters.getAll().stream()
                .map(Parameter::getValue)
                .toList();
    }

    private PlayerContainer getPlayer(Player player) {
        UUID uuid = player.getUniqueId();

        PlayerContainer container = system.getDatabaseSystem().getDatabase().query(new PlayerContainerQuery(uuid));
        SessionCache.getCachedSession(uuid).ifPresent(session -> container.putRawData(PlayerKeys.ACTIVE_SESSION, session));

        return container;
    }
}
