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
import gc.david.dfm.core.units.domain.model.UnitSystem
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.main.presentation.model.ClosedShapeUiModel
import gc.david.dfm.main.presentation.model.ProjectPointDialogUiModel
import gc.david.dfm.support.android.presentation.ResourceProvider

/**
 * Writes the texts of the map (the distance, the area and perimeter of a closed shape and the unit of the dialog that
 * projects a point) from measures that are already calculated, in the [UnitSystem] it is given.
 */
class MapLabelsMapper(
    private val unitFormatter: UnitFormatter,
    private val resourceProvider: ResourceProvider
) {

    fun toDistanceLabel(distanceInMetres: Double, unitSystem: UnitSystem): String =
        unitFormatter.formatDistance(distanceInMetres, unitSystem)

    fun toClosedShape(areaInSquareMetres: Double, perimeterInMetres: Double, unitSystem: UnitSystem) =
        ClosedShapeUiModel(
            areaLabel = resourceProvider.get(
                R.string.map_shape_area,
                unitFormatter.formatArea(areaInSquareMetres, unitSystem)
            ),
            perimeterLabel = resourceProvider.get(
                R.string.map_shape_perimeter,
                unitFormatter.formatDistance(perimeterInMetres, unitSystem)
            )
        )

    fun toProjectPointDialog(unitSystem: UnitSystem) =
        ProjectPointDialogUiModel(unitFormatter.getLargeDistanceUnitLabel(unitSystem))
}
