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
import com.djrapitops.plan.identification.Identifiers;
import com.djrapitops.plan.identification.ServerUUID;
import com.djrapitops.plan.storage.database.DBSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExtensionGroupJSONResolverTest {

    private final DBSystem dbSystem = mock(DBSystem.class);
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
    void groupNameIsPartOfExtensionResponseCacheIdentity() {
        resolver.resolve(new Request("GET", "/v1/extensionGroupData?server=server&group=alpha", null, Map.of(), "127.0.0.1"));
        resolver.resolve(new Request("GET", "/v1/extensionGroupData?server=server&group=beta", null, Map.of(), "127.0.0.1"));
        resolver.resolve(new Request("GET", "/v1/extensionGroupData?server=server&group=alpha%20beta", null, Map.of(), "127.0.0.1"));

        verify(jsonResolverService).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), eq("alpha"), any(Supplier.class));
        verify(jsonResolverService).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), eq("beta"), any(Supplier.class));
        verify(jsonResolverService).resolve(any(), eq(DataID.EXTENSION_JSON), eq(serverUUID), eq("alpha beta"), any(Supplier.class));
    }

    @Test
    void pluginPagePermissionIsRequired() {
        WebUser user = mock(WebUser.class);
        when(user.hasPermission(WebPermission.PAGE_SERVER_PLUGINS)).thenReturn(true);
        Request allowed = new Request("GET", "/v1/extensionGroupData?server=server&group=alpha", user, Map.of(), "127.0.0.1");
        Request denied = new Request("GET", "/v1/extensionGroupData?server=server&group=alpha", null, Map.of(), "127.0.0.1");

        assertTrue(resolver.canAccess(allowed));
        assertFalse(resolver.canAccess(denied));
    }
}