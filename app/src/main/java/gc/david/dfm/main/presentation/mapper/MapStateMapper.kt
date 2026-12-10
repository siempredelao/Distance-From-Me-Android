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
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.DrawDistanceUiModel
import gc.david.dfm.main.presentation.model.MapUiState
import gc.david.dfm.main.presentation.model.MarkerData
import gc.david.dfm.main.presentation.model.PolygonData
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
        val polygon = model.closedShape?.let { toPolygon(model.positionList, model.source) }
        val cameraUpdate = createCameraUpdate(model)

        return MapUiState(
            markers = markers,
            polylines = polylines,
            polygon = polygon,
            cameraUpdate = cameraUpdate,
            clearMap = true
        )
    }

    private fun createMarkers(model: DrawDistanceUiModel): ImmutableList<MarkerData> {
        val coordinates = model.positionList
        if (coordinates.isEmpty()) return persistentListOf()

        // Every point is marked, so that the user can move it, except the location that the path starts from. The ends
        // have a pin and the points in between a dot.
        return buildList {
            coordinates.forEachIndexed { index, coordinate ->
                val isLastMarker = index == coordinates.lastIndex
                if (index == 0 && model.startsAtLocation) return@forEachIndexed

                add(
                    MarkerData(
                        position = coordinate.toUiModel(),
                        index = index,
                        infoWindow = createInfoWindow(isLastMarker, model),
                        icon = if (index == 0 || isLastMarker) MarkerData.Icon.PIN else MarkerData.Icon.DOT
                    )
                )
            }
        }.toImmutableList()
    }

    private fun createInfoWindow(isLastMarker: Boolean, model: DrawDistanceUiModel) =
        when {
            !isLastMarker -> MarkerData.InfoWindow.None
            // A shape tells its area first, since that is what closing it was for
            model.closedShape != null -> MarkerData.InfoWindow.Visible(
                title = model.closedShape.areaLabel,
                snippet = model.closedShape.perimeterLabel
            )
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

    /** The shape that [coordinates] enclose, which are the corners of a closed shape: at least three. */
    fun toPolygon(coordinates: List<Coordinates>, source: DrawDistanceUiModel.Source) =
        PolygonData(
            points = coordinates.map(Coordinates::toUiModel).toImmutableList(),
            color = createLineColor(source),
            strokeWidth = context.resources.getDimension(R.dimen.map_line_width)
        )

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
