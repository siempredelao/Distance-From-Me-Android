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

package gc.david.dfm.main.presentation.components

import android.graphics.Paint
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polygon
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.CoordinatesUiModel
import gc.david.dfm.main.presentation.model.MapUiState
import gc.david.dfm.main.presentation.model.MarkerData
import gc.david.dfm.main.presentation.model.PolygonData
import gc.david.dfm.main.presentation.model.PolylineData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

/**
 * Google Map content with declarative rendering of markers and polylines.
 * Uses maps-compose composables for reactive map rendering.
 */
@Composable
fun MapContent(
    mapState: MapUiState,
    onMapClick: (LatLng) -> Unit,
    onMapLongClick: (LatLng) -> Unit,
    onMarkerClick: (MarkerData) -> Unit,
    onMarkerDrag: (index: Int, position: LatLng) -> Unit,
    onMarkerDragEnd: (index: Int, position: LatLng) -> Unit,
    onCameraUpdateHandled: () -> Unit,
    onMapClearHandled: () -> Unit,
    properties: MapProperties,
    uiSettings: MapUiSettings,
    modifier: Modifier = Modifier,
) {
    val cameraPositionState = rememberCameraPositionState()

    // A camera animation started before the map has loaded has no effect, so hold updates until then
    var isMapLoaded by remember { mutableStateOf(false) }

    // Handle camera updates
    LaunchedEffect(mapState.cameraUpdate, isMapLoaded) {
        if (!isMapLoaded) return@LaunchedEffect
        mapState.cameraUpdate?.let { cameraUpdate ->
            try {
                cameraPositionState.animate(cameraUpdate.toCameraUpdate())
            } catch (_: CancellationException) {
                // A gesture stopped the animation, which is this update's end too. Left unhandled, the next update to
                // the same place would be equal to it and do nothing. When a newer update replaced this one, the
                // effect itself is cancelled, and the newer update must not be marked as handled.
                currentCoroutineContext().ensureActive()
            }
            onCameraUpdateHandled()
        }
    }

    // Handle map clear
    LaunchedEffect(mapState.clearMap) {
        if (mapState.clearMap) {
            onMapClearHandled()
        }
    }

    // Find the marker with visible info window that matches a polyline end coordinate
    val markerToShowInfoWindow = remember(mapState.markers, mapState.polylines) {
        mapState.markers.find { marker ->
            if (marker.infoWindow is MarkerData.InfoWindow.Visible) {
                // Check if this marker's position matches any polyline's end coordinate
                mapState.polylines.any { polyline ->
                    polyline.end == marker.position
                }
            } else {
                false
            }
        }
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraPositionState,
        properties = properties,
        uiSettings = uiSettings,
        contentPadding = WindowInsets.navigationBars.asPaddingValues(),
        onMapClick = onMapClick,
        onMapLongClick = onMapLongClick,
        onMapLoaded = { isMapLoaded = true },
    ) {
        // Render the shape under the lines and the markers
        mapState.polygon?.let { Polygon(it) }

        // Render polylines
        Polylines(mapState.polylines)

        // Render markers with info windows
        Markers(
            markers = mapState.markers,
            markerToShowInfoWindow = markerToShowInfoWindow,
            onMarkerClick = onMarkerClick,
            onMarkerDrag = onMarkerDrag,
            onMarkerDragEnd = onMarkerDragEnd
        )
    }
}

@Composable
private fun Polygon(polygonData: PolygonData) {
    val color = polygonData.color.toComposeColor()
    Polygon(
        points = polygonData.points.map { it.toLatLng() },
        fillColor = color.copy(alpha = POLYGON_FILL_ALPHA),
        strokeColor = color,
        strokeWidth = polygonData.strokeWidth
    )
}

@Composable
private fun Polylines(list: ImmutableList<PolylineData>) {
    list.forEach { polylineData ->
        Polyline(
            points = listOf(
                polylineData.start.toLatLng(),
                polylineData.end.toLatLng()
            ),
            color = polylineData.color.toComposeColor(),
            width = polylineData.width
        )
    }
}

@Composable
private fun Markers(
    markers: ImmutableList<MarkerData>,
    markerToShowInfoWindow: MarkerData?,
    onMarkerClick: (MarkerData) -> Unit,
    onMarkerDrag: (index: Int, position: LatLng) -> Unit,
    onMarkerDragEnd: (index: Int, position: LatLng) -> Unit
) {
    val dotIcon = rememberDotIcon()

    markers.forEach { markerData ->
        // A marker keeps its identity while the user drags it, so it is keyed by the point it stands for, not by where
        // it is
        key(markerData.index) {
            // Not rememberUpdatedMarkerState, which puts the position back on every recomposition and would fight
            // the finger. The position of the model reaches the state only when the model changes it.
            val markerState = remember { MarkerState(markerData.position.toLatLng()) }
            LaunchedEffect(markerData.position) {
                markerState.position = markerData.position.toLatLng()
            }
            DragEffect(markerState, markerData.index, onMarkerDrag, onMarkerDragEnd)

            val infoWindow = when (val infoWindow = markerData.infoWindow) {
                is MarkerData.InfoWindow.Visible -> infoWindow
                MarkerData.InfoWindow.None -> null
            }

            // Check if this marker should show info window
            val shouldShowInfoWindow = markerToShowInfoWindow?.position == markerData.position &&
                                      markerData.infoWindow is MarkerData.InfoWindow.Visible

            // The info window hides while the marker is dragged, and shows again, with the new distance, once it is
            // dropped
            LaunchedEffect(shouldShowInfoWindow, markerData.infoWindow) {
                if (shouldShowInfoWindow) {
                    // Add delay to ensure marker is fully rendered
                    delay(300)
                    markerState.showInfoWindow()
                }
            }

            Marker(
                state = markerState,
                draggable = markerData.isDraggable,
                icon = when (markerData.icon) {
                    MarkerData.Icon.PIN -> null
                    MarkerData.Icon.DOT -> dotIcon
                },
                anchor = when (markerData.icon) {
                    MarkerData.Icon.PIN -> Offset(0.5f, 1.0f)
                    MarkerData.Icon.DOT -> Offset(0.5f, 0.5f)
                },
                title = infoWindow?.title,
                snippet = infoWindow?.snippet,
                onInfoWindowClick = { onMarkerClick(markerData) }
            )
        }
    }
}

/**
 * Reports the drag of the marker with [markerState]: its position while the finger is down, and where it was dropped
 * once the finger is up.
 */
@Composable
private fun DragEffect(
    markerState: MarkerState,
    index: Int,
    onMarkerDrag: (index: Int, position: LatLng) -> Unit,
    onMarkerDragEnd: (index: Int, position: LatLng) -> Unit
) {
    val currentOnMarkerDrag by rememberUpdatedState(onMarkerDrag)
    val currentOnMarkerDragEnd by rememberUpdatedState(onMarkerDragEnd)

    LaunchedEffect(markerState, index) {
        var wasDragging = false
        snapshotFlow { markerState.isDragging to markerState.position }.collect { (isDragging, position) ->
            when {
                isDragging -> currentOnMarkerDrag(index, position)
                wasDragging -> currentOnMarkerDragEnd(index, position)
            }
            wasDragging = isDragging
        }
    }
}

/** A small white dot with a dark outline, for the points in between the ends of a path. */
@Composable
private fun rememberDotIcon(): BitmapDescriptor {
    val density = LocalDensity.current.density
    return remember(density) {
        val size = (DOT_SIZE_IN_DP * density).toInt()
        val stroke = DOT_STROKE_IN_DP * density
        val bitmap = createBitmap(size, size).applyCanvas {
            val centre = size / 2f
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
            val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.DKGRAY
                style = Paint.Style.STROKE
                strokeWidth = stroke
            }
            drawCircle(centre, centre, centre - stroke / 2, fill)
            drawCircle(centre, centre, centre - stroke / 2, outline)
        }
        BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}

private const val DOT_SIZE_IN_DP = 16
private const val DOT_STROKE_IN_DP = 2

// Enough to tell the shape from the map below, which still shows through
private const val POLYGON_FILL_ALPHA = 0.25f

/**
 * Extension function to convert CoordinatesUiModel to LatLng
 */
private fun CoordinatesUiModel.toLatLng() = LatLng(latitude, longitude)

/**
 * Extension function to convert CameraUpdate to Google Maps CameraUpdate
 */
private fun CameraUpdate.toCameraUpdate(): com.google.android.gms.maps.CameraUpdate {
    return when (this) {
        is CameraUpdate.FitBounds -> {
            val boundsBuilder = LatLngBounds.Builder()
            coordinates.forEach { coordinate ->
                boundsBuilder.include(coordinate.toLatLng())
            }
            CameraUpdateFactory.newLatLngBounds(
                boundsBuilder.build(),
                padding
            )
        }
        is CameraUpdate.MoveTo -> {
            CameraUpdateFactory.newLatLng(position.toLatLng())
        }
        is CameraUpdate.ZoomTo -> {
            CameraUpdateFactory.newLatLngZoom(
                position.toLatLng(),
                zoom
            )
        }
    }
}

/**
 * Extension function to convert PolylineData.LineColor to Compose Color
 */
private fun PolylineData.LineColor.toComposeColor(): Color {
    return when (this) {
        PolylineData.LineColor.GREEN -> Color.Green
        PolylineData.LineColor.YELLOW -> Color.Yellow
    }
}

@Preview(showBackground = true)
@Composable
private fun MapContentPreview() {
    // Note: Run the preview on the emulator/device to see the actual preview
    val position = CoordinatesUiModel(40.7128, -74.0060)

    MapContent(
        mapState = MapUiState(
            markers = persistentListOf(
                MarkerData(
                    position = position,
                    index = 0,
                    infoWindow = MarkerData.InfoWindow.Visible(title = "New York City")
                )
            ),
            polylines = persistentListOf(),
            clearMap = false,
            cameraUpdate = CameraUpdate.ZoomTo(position = position)
        ),
        onMapClick = {},
        onMapLongClick = {},
        onMarkerClick = {},
        onMarkerDrag = { _, _ -> },
        onMarkerDragEnd = { _, _ -> },
        onCameraUpdateHandled = {},
        onMapClearHandled = {},
        properties = MapProperties(),
        uiSettings = MapUiSettings(zoomControlsEnabled = false),
    )
}

