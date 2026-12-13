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
import android.content.res.Resources
import gc.david.dfm.R
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.settings.domain.model.CameraAnimation
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.ClosedShapeUiModel
import gc.david.dfm.main.presentation.model.CoordinatesUiModel
import gc.david.dfm.main.presentation.model.DrawDistanceUiModel
import gc.david.dfm.main.presentation.model.MapUiState
import gc.david.dfm.main.presentation.model.MarkerData
import gc.david.dfm.main.presentation.model.PolygonData
import gc.david.dfm.main.presentation.model.PolylineData
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

internal class MapStateMapperTest {

    private val context = mock<Context>()
    private val resources = mock<Resources>()
    private val mapper = MapStateMapper(context)

    @BeforeEach
    fun setUp() {
        whenever(context.resources).thenReturn(resources)
        whenever(resources.getDimension(R.dimen.map_line_width)).thenReturn(LINE_WIDTH)
    }

    @Test
    fun `creates an empty state for empty coordinates`() {
        val model = createDrawDistanceModel(coordinates = emptyList())

        val actual = mapper.toMapUiState(model)

        val expected = MapUiState(
            markers = persistentListOf(),
            polylines = persistentListOf(),
            cameraUpdate = null,
            clearMap = true
        )
        assertEquals(expected, actual)
    }

    // TODO add previous behavior where only the end point had a marker?
    @Test
    fun `marks every point of a loaded distance, the ends with a pin and the others with a dot`() {
        val coords = listOf(
            Coordinates(0.0, 0.0),
            Coordinates(1.0, 1.0),
            Coordinates(2.0, 2.0)
        )
        val model = createDrawDistanceModel(
            coordinates = coords,
            source = DrawDistanceUiModel.Source.DATABASE,
            startsAtLocation = false,
            cameraAnimation = CameraAnimation.None
        )

        val actual = mapper.toMapUiState(model)

        val expected = MapUiState(
            markers = persistentListOf(
                MarkerData(position = CoordinatesUiModel(0.0, 0.0), index = 0),
                MarkerData(position = CoordinatesUiModel(1.0, 1.0), index = 1, icon = MarkerData.Icon.DOT),
                MarkerData(
                    position = CoordinatesUiModel(2.0, 2.0),
                    index = 2,
                    infoWindow = MarkerData.InfoWindow.Visible(title = "Home", snippet = "1.0 km")
                )
            ),
            polylines = persistentListOf(
                PolylineData(
                    start = CoordinatesUiModel(0.0, 0.0),
                    end = CoordinatesUiModel(1.0, 1.0),
                    color = PolylineData.LineColor.YELLOW,
                    width = LINE_WIDTH
                ),
                PolylineData(
                    start = CoordinatesUiModel(1.0, 1.0),
                    end = CoordinatesUiModel(2.0, 2.0),
                    color = PolylineData.LineColor.YELLOW,
                    width = LINE_WIDTH
                )
            ),
            cameraUpdate = null,
            clearMap = true
        )
        assertEquals(expected, actual)
    }

    @Test
    fun `marks every point of a path that starts at a point of the user's`() {
        val coords = listOf(
            Coordinates(0.0, 0.0),
            Coordinates(1.0, 1.0),
            Coordinates(2.0, 2.0)
        )
        val model = createDrawDistanceModel(
            coordinates = coords,
            source = DrawDistanceUiModel.Source.MANUAL,
            startsAtLocation = false,
            cameraAnimation = CameraAnimation.None
        )

        val actual = mapper.toMapUiState(model)

        val expected = MapUiState(
            markers = persistentListOf(
                MarkerData(position = CoordinatesUiModel(0.0, 0.0), index = 0),
                MarkerData(position = CoordinatesUiModel(1.0, 1.0), index = 1, icon = MarkerData.Icon.DOT),
                MarkerData(
                    position = CoordinatesUiModel(2.0, 2.0),
                    index = 2,
                    infoWindow = MarkerData.InfoWindow.Visible(title = "Home", snippet = "1.0 km")
                )
            ),
            polylines = persistentListOf(
                PolylineData(
                    start = CoordinatesUiModel(0.0, 0.0),
                    end = CoordinatesUiModel(1.0, 1.0),
                    color = PolylineData.LineColor.GREEN,
                    width = LINE_WIDTH
                ),
                PolylineData(
                    start = CoordinatesUiModel(1.0, 1.0),
                    end = CoordinatesUiModel(2.0, 2.0),
                    color = PolylineData.LineColor.GREEN,
                    width = LINE_WIDTH
                )
            ),
            cameraUpdate = null,
            clearMap = true
        )
        assertEquals(expected, actual)
    }

    @Test
    fun `creates a FitBounds camera update for Centre animation`() {
        val coords = listOf(
            Coordinates(0.0, 0.0),
            Coordinates(1.0, 1.0)
        )
        val model = createDrawDistanceModel(
            coordinates = coords,
            cameraAnimation = CameraAnimation.Animate.Centre
        )

        val actual = mapper.toMapUiState(model)

        val expectedCameraUpdate = CameraUpdate.FitBounds(
            coordinates = coords.map { it.toUiModel() }.toImmutableList(),
            padding = 200
        )
        assertEquals(expectedCameraUpdate, actual.cameraUpdate)
    }

    @Test
    fun `creates a MoveTo camera update for Destination animation`() {
        val coords = listOf(
            Coordinates(0.0, 0.0),
            Coordinates(1.0, 1.0)
        )
        val model = createDrawDistanceModel(
            coordinates = coords,
            cameraAnimation = CameraAnimation.Animate.Destination
        )

        val actual = mapper.toMapUiState(model)

        val expectedCameraUpdate = CameraUpdate.MoveTo(position = coords.last().toUiModel())
        assertEquals(expectedCameraUpdate, actual.cameraUpdate)
    }

    @Test
    fun `does not create a camera update for None animation`() {
        val coords = listOf(
            Coordinates(0.0, 0.0),
            Coordinates(1.0, 1.0)
        )
        val model = createDrawDistanceModel(
            coordinates = coords,
            cameraAnimation = CameraAnimation.None
        )

        val result = mapper.toMapUiState(model)

        assertNull(result.cameraUpdate)
    }

    @Test
    fun `sets the name as the title and the distance as the snippet`() {
        val coords = listOf(Coordinates(0.0, 0.0), Coordinates(1.0, 1.0), Coordinates(2.0, 2.0))
        val model = createDrawDistanceModel(
            coordinates = coords,
            distanceName = "Home",
            formattedDistance = "1.5 km"
        )

        val result = mapper.toMapUiState(model)

        val expectedMarkers = listOf(
            MarkerData(position = CoordinatesUiModel(1.0, 1.0), index = 1, icon = MarkerData.Icon.DOT),
            MarkerData(
                position = CoordinatesUiModel(2.0, 2.0),
                index = 2,
                infoWindow = MarkerData.InfoWindow.Visible(title = "Home", snippet = "1.5 km")
            )
        )
        assertEquals(expectedMarkers, result.markers)
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "  "])
    fun `sets the distance as the title without a name`(distanceName: String) {
        val coords = listOf(Coordinates(0.0, 0.0), Coordinates(1.0, 1.0))
        val model = createDrawDistanceModel(
            coordinates = coords,
            distanceName = distanceName,
            formattedDistance = "1.5 km"
        )

        val result = mapper.toMapUiState(model)

        assertEquals(MarkerData.InfoWindow.Visible(title = "1.5 km"), result.markers.last().infoWindow)
    }

    @Test
    fun `leaves out the marker of the location that the path starts from`() {
        val coords = listOf(Coordinates(0.0, 0.0), Coordinates(1.0, 1.0), Coordinates(2.0, 2.0))
        val model = createDrawDistanceModel(coordinates = coords, startsAtLocation = true)

        val result = mapper.toMapUiState(model)

        assertEquals(listOf(1, 2), result.markers.map { it.index })
    }

    @Test
    fun `gives each marker the index of its point and lets the user drag it`() {
        val coords = listOf(Coordinates(0.0, 0.0), Coordinates(1.0, 1.0), Coordinates(2.0, 2.0), Coordinates(3.0, 3.0))
        val model = createDrawDistanceModel(coordinates = coords, startsAtLocation = false)

        val result = mapper.toMapUiState(model)

        assertEquals(listOf(0, 1, 2, 3), result.markers.map { it.index })
        assertEquals(
            listOf(MarkerData.Icon.PIN, MarkerData.Icon.DOT, MarkerData.Icon.DOT, MarkerData.Icon.PIN),
            result.markers.map { it.icon }
        )
        assertEquals(listOf(true, true, true, true), result.markers.map { it.isDraggable })
    }

    @Test
    fun `marks the two points of a short path with a pin each`() {
        val coords = listOf(Coordinates(0.0, 0.0), Coordinates(1.0, 1.0))
        val model = createDrawDistanceModel(coordinates = coords, startsAtLocation = false)

        val result = mapper.toMapUiState(model)

        assertEquals(listOf(MarkerData.Icon.PIN, MarkerData.Icon.PIN), result.markers.map { it.icon })
    }

    @Test
    fun `toPolylines joins the points one after the other in the colour of the source`() {
        val coords = listOf(Coordinates(0.0, 0.0), Coordinates(1.0, 1.0), Coordinates(2.0, 2.0))

        val actual = mapper.toPolylines(coords, DrawDistanceUiModel.Source.MANUAL)

        val expected = persistentListOf(
            PolylineData(CoordinatesUiModel(0.0, 0.0), CoordinatesUiModel(1.0, 1.0), PolylineData.LineColor.GREEN, LINE_WIDTH),
            PolylineData(CoordinatesUiModel(1.0, 1.0), CoordinatesUiModel(2.0, 2.0), PolylineData.LineColor.GREEN, LINE_WIDTH)
        )
        assertEquals(expected, actual)
    }

    @Test
    fun `toPolylines draws nothing for fewer than two points`() {
        assertEquals(persistentListOf<PolylineData>(), mapper.toPolylines(emptyList(), DrawDistanceUiModel.Source.MANUAL))
        assertEquals(
            persistentListOf<PolylineData>(),
            mapper.toPolylines(listOf(Coordinates(0.0, 0.0)), DrawDistanceUiModel.Source.DATABASE)
        )
    }

    @Test
    fun `a closed shape has a polygon and tells its area and perimeter on the last marker`() {
        val corners = listOf(Coordinates(0.0, 0.0), Coordinates(0.0, 1.0), Coordinates(1.0, 0.5))
        val model = createDrawDistanceModel(
            coordinates = corners,
            startsAtLocation = false,
            closedShape = ClosedShapeUiModel(areaLabel = "Area: 6.18 km²", perimeterLabel = "Perimeter: 333.58 km")
        )

        val actual = mapper.toMapUiState(model)

        assertEquals(
            PolygonData(
                points = persistentListOf(
                    CoordinatesUiModel(0.0, 0.0),
                    CoordinatesUiModel(0.0, 1.0),
                    CoordinatesUiModel(1.0, 0.5)
                ),
                color = PolylineData.LineColor.GREEN,
                strokeWidth = LINE_WIDTH
            ),
            actual.polygon
        )
        assertEquals(
            MarkerData.InfoWindow.Visible(title = "Area: 6.18 km²", snippet = "Perimeter: 333.58 km"),
            actual.markers.last().infoWindow
        )
        assertEquals(MarkerData.InfoWindow.None, actual.markers.first().infoWindow)
    }

    @Test
    fun `a shape that is not closed has no polygon`() {
        val model = createDrawDistanceModel(
            coordinates = listOf(Coordinates(0.0, 0.0), Coordinates(0.0, 1.0), Coordinates(1.0, 0.5))
        )

        assertNull(mapper.toMapUiState(model).polygon)
    }

    @Test
    fun `toPolygon takes the colour of the source`() {
        val corners = listOf(Coordinates(0.0, 0.0), Coordinates(0.0, 1.0), Coordinates(1.0, 0.5))

        assertEquals(
            PolylineData.LineColor.YELLOW,
            mapper.toPolygon(corners, DrawDistanceUiModel.Source.DATABASE).color
        )
    }

    private fun createDrawDistanceModel(
        coordinates: List<Coordinates> = emptyList(),
        source: DrawDistanceUiModel.Source = DrawDistanceUiModel.Source.MANUAL,
        startsAtLocation: Boolean = true,
        cameraAnimation: CameraAnimation = CameraAnimation.Animate.Centre,
        distanceName: String = "Home",
        formattedDistance: String = "1.0 km",
        closedShape: ClosedShapeUiModel? = null
    ): DrawDistanceUiModel {
        return DrawDistanceUiModel(
            positionList = coordinates,
            distanceName = distanceName,
            formattedDistance = formattedDistance,
            source = source,
            startsAtLocation = startsAtLocation,
            cameraAnimation = cameraAnimation,
            closedShape = closedShape
        )
    }

    private companion object {

        const val LINE_WIDTH = 5f
    }
}

