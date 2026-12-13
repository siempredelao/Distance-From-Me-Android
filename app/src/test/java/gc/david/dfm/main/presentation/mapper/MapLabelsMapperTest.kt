/*
 * Copyright (c) 2026 David Aguiar Gonzalez
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package gc.david.dfm.main.presentation.mapper

import gc.david.dfm.R
import gc.david.dfm.core.units.domain.UnitConverter
import gc.david.dfm.core.units.domain.model.UnitSystem
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.main.presentation.model.ClosedShapeUiModel
import gc.david.dfm.main.presentation.model.ProjectPointDialogUiModel
import gc.david.dfm.support.android.presentation.ResourceProvider
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.anyVararg
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.Locale

class MapLabelsMapperTest {

    private val resourceProvider = mock<ResourceProvider>()
    private val unitFormatter = UnitFormatter(UnitConverter())
    private val mapper = MapLabelsMapper(unitFormatter, resourceProvider)

    @BeforeEach
    fun setup() {
        Locale.setDefault(Locale.US)
        // The strings that the resources would write in the user's language
        whenever(resourceProvider.get(eq(R.string.map_shape_area), anyVararg()))
            .thenAnswer { "Area: ${it.getArgument<Any>(1)}" }
        whenever(resourceProvider.get(eq(R.string.map_shape_perimeter), anyVararg()))
            .thenAnswer { "Perimeter: ${it.getArgument<Any>(1)}" }
    }

    @Test
    fun `the distance label formats the distance in the metric system`() {
        assertEquals("1.50 km", mapper.toDistanceLabel(1_500.0, UnitSystem.METRIC))
    }

    @Test
    fun `the distance label formats the distance in the imperial system`() {
        assertEquals(
            unitFormatter.formatDistance(1_500.0, UnitSystem.IMPERIAL),
            mapper.toDistanceLabel(1_500.0, UnitSystem.IMPERIAL)
        )
        assertNotEquals(
            mapper.toDistanceLabel(1_500.0, UnitSystem.METRIC),
            mapper.toDistanceLabel(1_500.0, UnitSystem.IMPERIAL)
        )
    }

    @Test
    fun `the closed shape tells its area and its perimeter`() {
        val closedShape = mapper.toClosedShape(2_500_000.0, 7_000.0, UnitSystem.METRIC)

        assertEquals(
            ClosedShapeUiModel(
                areaLabel = "Area: " + unitFormatter.formatArea(2_500_000.0, UnitSystem.METRIC),
                perimeterLabel = "Perimeter: " + unitFormatter.formatDistance(7_000.0, UnitSystem.METRIC)
            ),
            closedShape
        )
    }

    @Test
    fun `the project dialog asks for kilometres in the metric system`() {
        assertEquals(ProjectPointDialogUiModel("km"), mapper.toProjectPointDialog(UnitSystem.METRIC))
    }

    @Test
    fun `the project dialog asks for miles in the imperial system`() {
        assertEquals(ProjectPointDialogUiModel("mi"), mapper.toProjectPointDialog(UnitSystem.IMPERIAL))
    }
}
