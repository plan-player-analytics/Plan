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
package com.djrapitops.plan.delivery.domain.datatransfer.extension;

import com.djrapitops.plan.extension.ElementOrder;
import com.djrapitops.plan.extension.implementation.TabInformation;
import com.djrapitops.plan.extension.implementation.results.ExtensionDescription;
import com.djrapitops.plan.extension.implementation.results.ExtensionStringData;
import com.djrapitops.plan.extension.implementation.results.ExtensionTabData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExtensionTabDataDtoTest {

    @Test
    void groupValuesAreMarkedSeparatelyFromOrdinaryStrings() {
        ExtensionDescription description = new ExtensionDescription(
                "groups",
                "Groups",
                null,
                TabInformation.defaultIcon(),
                0
        );
        TabInformation tabInformation = new TabInformation("Player", null, new ElementOrder[0], 0);

        ExtensionTabData groupData = new ExtensionTabData.Builder(tabInformation)
                .putGroupData(ExtensionStringData.regularString(description, "member"))
                .build();
        ExtensionTabData stringData = new ExtensionTabData.Builder(tabInformation)
                .putStringData(ExtensionStringData.regularString(description, "ordinary value"))
                .build();

        assertEquals("GROUPS", ExtensionTabDataDto.mapToValue(groupData, "groups").orElseThrow().type());
        assertEquals("member", ExtensionTabDataDto.mapToValue(groupData, "groups").orElseThrow().value());
        assertEquals("STRING", ExtensionTabDataDto.mapToValue(stringData, "groups").orElseThrow().type());
    }
}
