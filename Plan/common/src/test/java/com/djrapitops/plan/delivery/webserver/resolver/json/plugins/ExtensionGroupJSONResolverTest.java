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
package com.djrapitops.plan.delivery.webserver.resolver.json.plugins;

import com.djrapitops.plan.delivery.domain.auth.WebPermission;
import com.djrapitops.plan.delivery.formatting.Formatter;
import com.djrapitops.plan.delivery.formatting.Formatters;
import com.djrapitops.plan.delivery.web.resolver.exception.BadRequestException;
import com.djrapitops.plan.delivery.web.resolver.request.Request;
import com.djrapitops.plan.delivery.web.resolver.request.WebUser;
import com.djrapitops.plan.delivery.webserver.cache.AsyncJSONResolverService;
import com.djrapitops.plan.delivery.webserver.cache.DataID;
import com.djrapitops.plan.extension.implementation.storage.queries.ExtensionGroupNamesQuery;
import com.djrapitops.plan.identification.Identifiers;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.storage.database.DBSystem;
import com.djrapitops.plan.storage.database.Database;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ExtensionGroupJSONResolverTest {

    private final DBSystem dbSystem = mock(DBSystem.class);
    private final Database database = mock(Database.class);
    private final Identifiers identifiers = mock(Identifiers.class);
    private final AsyncJSONResolverService jsonResolverService = mock(AsyncJSONResolverService.class);
    private final ServerUUID serverUUID = ServerUUID.randomUUID();
    private final ExtensionGroupJSONResolver resolver = new ExtensionGroupJSONResolver(
            dbSystem, identifiers, jsonResolverService, mock(Formatters.class)
    ) {
        @Override
        protected Formatter<Long> getHttpLastModifiedFormatter() {
            return String::valueOf;
        }
    };

    @BeforeEach
    void setUp() {
        when(identifiers.getServerUUID("server")).thenReturn(Optional.of(serverUUID));
        when(dbSystem.getDatabase()).thenReturn(database);
    }

    @Test
    void groupParameterIsRequired() {
        Request request = new Request("GET", "/v1/extensionGroupData?server=server", null, Map.of(), "127.0.0.1");

        assertThrows(BadRequestException.class, () -> resolver.resolve(request));
    }

    @Test
    void blankGroupParameterIsRejected() {
        Request request = new Request("GET", "/v1/extensionGroupData?server=server&group=", null, Map.of(), "127.0.0.1");

        assertThrows(BadRequestException.class, () -> resolver.resolve(request));
    }

    @Test
    void pluginNameParameterIsRequired() {
        Request request = new Request("GET", "/v1/extensionGroupData?server=server&group=Miner", null, Map.of(), "127.0.0.1");

        assertThrows(BadRequestException.class, () -> resolver.resolve(request));
    }

    @Test
    void blankPluginNameParameterIsRejected() {
        Request request = new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=", null, Map.of(), "127.0.0.1");

        assertThrows(BadRequestException.class, () -> resolver.resolve(request));
    }

    @Test
    void providerNameParameterIsRequired() {
        Request request = new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=Example", null, Map.of(), "127.0.0.1");

        assertThrows(BadRequestException.class, () -> resolver.resolve(request));
    }

    @Test
    void blankProviderNameParameterIsRejected() {
        Request request = new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=Example&providerName=", null, Map.of(), "127.0.0.1");

        assertThrows(BadRequestException.class, () -> resolver.resolve(request));
    }

    @Test
    void groupPluginAndProviderNamesArePartOfExtensionResponseCacheIdentity() {
        when(database.query(any(ExtensionGroupNamesQuery.class))).thenReturn(Set.of("Miner", "Woodcutter", "Miner Woodcutter"));

        resolver.resolve(new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=Example&providerName=groups", null, Map.of(), "127.0.0.1"));
        resolver.resolve(new Request("GET", "/v1/extensionGroupData?server=server&group=Woodcutter&pluginName=Example&providerName=groups", null, Map.of(), "127.0.0.1"));
        resolver.resolve(new Request("GET", "/v1/extensionGroupData?server=server&group=Miner%20Woodcutter&pluginName=Example&providerName=groups", null, Map.of(), "127.0.0.1"));
        resolver.resolve(new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=AnotherExample&providerName=groups", null, Map.of(), "127.0.0.1"));
        resolver.resolve(new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=Example&providerName=otherGroups", null, Map.of(), "127.0.0.1"));

        verify(jsonResolverService).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), eq("Miner_Example_groups"), any(Supplier.class));
        verify(jsonResolverService).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), eq("Woodcutter_Example_groups"), any(Supplier.class));
        verify(jsonResolverService).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), eq("Miner_Woodcutter_Example_groups"), any(Supplier.class));
        verify(jsonResolverService).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), eq("Miner_AnotherExample_groups"), any(Supplier.class));
        verify(jsonResolverService).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), eq("Miner_Example_otherGroups"), any(Supplier.class));
    }

    @Test
    void groupNotRegisteredForRequestedProviderIsNotUsedAsCacheKey() {
        when(database.query(any(ExtensionGroupNamesQuery.class))).thenReturn(Set.of());

        Optional<com.djrapitops.plan.delivery.web.resolver.Response> response = resolver.resolve(
                new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=Example&providerName=otherGroups", null, Map.of(), "127.0.0.1")
        );

        assertTrue(response.isPresent());
        assertTrue(response.get().getAsString().contains("\"extensions\":[]"));
        verify(jsonResolverService, never()).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), any(String.class), any(Supplier.class));
    }

    @Test
    void pluginPagePermissionIsRequired() {
        WebUser user = mock(WebUser.class);
        when(user.hasPermission(WebPermission.PAGE_SERVER_PLUGINS)).thenReturn(true);
        Request allowed = new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=Example&providerName=groups", user, Map.of(), "127.0.0.1");
        Request denied = new Request("GET", "/v1/extensionGroupData?server=server&group=Miner&pluginName=Example&providerName=groups", null, Map.of(), "127.0.0.1");

        assertTrue(resolver.canAccess(allowed));
        assertFalse(resolver.canAccess(denied));
    }
}