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
package net.playeranalytics.extension.betonquest;

import com.djrapitops.plan.extension.DataExtension;
import com.djrapitops.plan.extension.extractor.ExtensionExtractor;
import com.djrapitops.plan.extension.table.Table;
import org.betonquest.betonquest.api.BetonQuestApi;
import org.betonquest.betonquest.api.data.Persistence;
import org.betonquest.betonquest.api.data.PersistentDataHolder;
import org.betonquest.betonquest.api.data.PointHolder;
import org.betonquest.betonquest.api.data.TagHolder;
import org.betonquest.betonquest.api.profile.Profile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BetonQuestExtensionTest {

    private final BetonQuestApi api = mock(BetonQuestApi.class);
    private final Persistence persistence = mock(Persistence.class);
    private final PersistentDataHolder playerData = mock(PersistentDataHolder.class);
    private final PersistentDataHolder globalData = mock(PersistentDataHolder.class);
    private final Profile profile = mock(Profile.class);
    private final BetonQuestExtension extension = new BetonQuestExtension(api, ignored -> profile);

    @BeforeEach
    void setUp() {
        when(api.persistence()).thenReturn(persistence);
        when(persistence.of(profile)).thenReturn(playerData);
        when(persistence.global()).thenReturn(globalData);
    }

    @Test
    void playerPointsAreReturnedAsSortedTableRows() {
        PointHolder points = mock(PointHolder.class);
        when(playerData.points()).thenReturn(points);
        when(points.get()).thenReturn(Map.of("zombies", 12, "mobs", 3));

        Table result = extension.playerPoints(UUID.randomUUID());

        assertEquals(
                List.of(List.of("mobs", 3), List.of("zombies", 12)),
                result.getRows().stream().map(row -> List.of(row[0], row[1])).toList()
        );
    }

    @Test
    void playerTagsAreReturnedAsTableRows() {
        TagHolder tags = mock(TagHolder.class);
        when(playerData.tags()).thenReturn(tags);
        when(tags.get()).thenReturn(Set.of("completed_intro"));

        Table result = extension.playerTags(UUID.randomUUID());

        assertArrayEquals(new Object[]{"completed_intro", null, null, null, null}, result.getRows().get(0));
    }

    @Test
    void globalPointsAreReturnedAsTableRows() {
        PointHolder points = mock(PointHolder.class);
        when(globalData.points()).thenReturn(points);
        when(points.get()).thenReturn(Map.of("community", 30));

        Table result = extension.globalPoints();

        assertArrayEquals(new Object[]{"community", 30, null, null, null}, result.getRows().get(0));
    }

    @Test
    void globalTagsAreReturnedAsTableRows() {
        TagHolder tags = mock(TagHolder.class);
        when(globalData.tags()).thenReturn(tags);
        when(tags.get()).thenReturn(Set.of("event_started"));

        Table result = extension.globalTags();

        assertArrayEquals(new Object[]{"event_started", null, null, null, null}, result.getRows().get(0));
    }

    @Test
    void extensionAnnotationsFollowPlanApiContract() {
        DataExtension dataExtension = extension;

        assertDoesNotThrow(() -> new ExtensionExtractor(dataExtension).validateAnnotations());
    }
}
