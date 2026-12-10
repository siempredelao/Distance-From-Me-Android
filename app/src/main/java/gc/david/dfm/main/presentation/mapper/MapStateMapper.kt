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

import android.content.Context
import gc.david.dfm.R
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.settings.domain.model.CameraAnimation
import gc.david.dfm.distance.domain.model.DistanceMode
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.DrawDistanceUiModel
import gc.david.dfm.main.presentation.model.MapUiState
import gc.david.dfm.main.presentation.model.MarkerData
import gc.david.dfm.main.presentation.model.PolylineData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Maps DrawDistanceModel (presentation model) to MapUiState (rendering model).
 * Separates business logic from rendering logic.
 */
class MapStateMapper(private val context: Context) {

    /**
     * Transforms a DrawDistanceModel into a MapUiState ready for rendering.
     */
    fun toMapUiState(model: DrawDistanceUiModel): MapUiState {
        val markers = createMarkers(model)
        val polylines = toPolylines(model.positionList, model.source)
        val cameraUpdate = createCameraUpdate(model)

        return MapUiState(
            markers = markers,
            polylines = polylines,
            cameraUpdate = cameraUpdate,
            clearMap = true
        )
    }

    private fun createMarkers(model: DrawDistanceUiModel): ImmutableList<MarkerData> {
        val coordinates = model.positionList
        if (coordinates.isEmpty()) return persistentListOf()

        return buildList {
            coordinates.forEachIndexed { index, coordinate ->
                val isLastMarker = index == coordinates.lastIndex
                // Show marker at start (for DATABASE or FROM_ANY_POINT) or at end
                val shouldShowMarker =
                    (index == 0 && (model.source == DrawDistanceUiModel.Source.DATABASE ||
                            model.distanceMode == DistanceMode.FROM_ANY_POINT)) ||
                            isLastMarker

                if (shouldShowMarker) {
                    add(
                        MarkerData(
                            position = coordinate.toUiModel(),
                            infoWindow = createInfoWindow(isLastMarker, model)
                        )
                    )
                }
            }
        }.toImmutableList()
    }

    private fun createInfoWindow(isLastMarker: Boolean, model: DrawDistanceUiModel) =
        when {
            !isLastMarker -> MarkerData.InfoWindow.None
            model.distanceName.isBlank() -> MarkerData.InfoWindow.Visible(title = model.formattedDistance)
            else -> MarkerData.InfoWindow.Visible(title = model.distanceName, snippet = model.formattedDistance)
        }

    /** The lines that join [coordinates] one after the other, without the markers or the camera. */
    fun toPolylines(
        coordinates: List<Coordinates>,
        source: DrawDistanceUiModel.Source
    ): ImmutableList<PolylineData> {
        if (coordinates.size < 2) return persistentListOf()

        val lineWidth = context.resources.getDimension(R.dimen.map_line_width)
        val color = createLineColor(source)

        return buildList {
            for (i in 0 until coordinates.lastIndex) {
                add(
                    PolylineData(
                        start = coordinates[i].toUiModel(),
                        end = coordinates[i + 1].toUiModel(),
                        color = color,
                        width = lineWidth
                    )
                )
            }
        }.toImmutableList()
    }

    private fun createLineColor(source: DrawDistanceUiModel.Source) =
        when (source) {
            DrawDistanceUiModel.Source.MANUAL -> PolylineData.LineColor.GREEN
            DrawDistanceUiModel.Source.DATABASE -> PolylineData.LineColor.YELLOW
        }

    private fun createCameraUpdate(model: DrawDistanceUiModel): CameraUpdate? {
        if (model.positionList.isEmpty()) return null

        return when (model.cameraAnimation) {
            CameraAnimation.None -> null

            CameraAnimation.Animate.Centre -> {
                CameraUpdate.FitBounds(
                    coordinates = model.positionList.map(Coordinates::toUiModel).toImmutableList(),
                    padding = 200
                )
            }

            CameraAnimation.Animate.Destination -> {
                CameraUpdate.MoveTo(position = model.positionList.last().toUiModel())
            }
        }
    }
}
