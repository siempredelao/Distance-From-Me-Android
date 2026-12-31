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

package gc.david.dfm.main.presentation

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.model.LatLng
import gc.david.dfm.R
import gc.david.dfm.address.presentation.AddressViewModel
import gc.david.dfm.address.presentation.model.AddressUiModel
import gc.david.dfm.appupdate.presentation.AppUpdateStarter
import gc.david.dfm.appupdate.presentation.AppUpdateViewModel
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.designsystem.DfmTheme
import gc.david.dfm.distance.domain.model.DistanceMode
import gc.david.dfm.elevation.presentation.ElevationViewModel
import gc.david.dfm.feedback.InAppReviewHandler
import gc.david.dfm.main.presentation.components.ButtonActions
import gc.david.dfm.main.presentation.components.DialogActions
import gc.david.dfm.main.presentation.components.MapActions
import gc.david.dfm.main.presentation.components.PermissionRationaleDialog
import gc.david.dfm.main.presentation.components.RailActions
import gc.david.dfm.main.presentation.model.MainDialogsUiState
import gc.david.dfm.main.presentation.model.MapChartUiState
import gc.david.dfm.main.presentation.model.SideNavigationItemId
import gc.david.dfm.main.presentation.screen.MainScreen
import gc.david.dfm.main.presentation.screen.MainScreenActions
import gc.david.dfm.main.presentation.screen.TopActions
import gc.david.dfm.support.android.UiUtils
import gc.david.dfm.support.android.collectOnStarted
import gc.david.dfm.support.android.tryStartActivity
import gc.david.dfm.support.navigation.Navigator
import gc.david.dfm.support.navigation.Route
import gc.david.dfm.support.performance.PerformanceTracer
import org.koin.android.ext.android.inject
import org.koin.core.parameter.parametersOf
import org.koin.androidx.viewmodel.ext.android.viewModel
import timber.log.Timber

class MainActivity : FragmentActivity() {

    private val appContext: Context by inject()
    private val navigator: Navigator by inject { parametersOf(this) }
    private val mainViewModel: MainViewModel by viewModel()
    private val elevationViewModel: ElevationViewModel by viewModel()
    private val addressViewModel: AddressViewModel by viewModel()
    private val appUpdateViewModel: AppUpdateViewModel by viewModel()
    private val performanceTracer: PerformanceTracer by inject()
    private val appUpdateStarter: AppUpdateStarter by inject()

    // Android's permission dialog is open, so nothing else should open over it
    private var isAskingLocationPermission by mutableStateOf(false)

    private val updateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        // A dialog that failed isn't an answer of the user
        if (result.resultCode == Activity.RESULT_CANCELED) appUpdateViewModel.onOfferRefused()
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        isAskingLocationPermission = false
        mainViewModel.onLocationPermissionChanged()
        // Either precise or approximate location is enough
        val granted = permissions.values.any { it }
        if (granted) {
            Timber.tag(TAG).d("permissions GRANTED")
            // onLocationPermissionChanged above starts location tracking
            UiUtils.toastIt(R.string.toast_loading_position, appContext)
        } else {
            Timber.tag(TAG).d("permissions DENIED/INTERRUPTED")
            // Right after a refusal, no rationale means Android won't show its permission dialog again
            mainViewModel.onLocationPermissionDenied(
                permanently = PERMISSIONS.none { shouldShowRequestPermissionRationale(it) },
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Timber.tag(TAG).d("onCreate savedInstanceState=%s", savedInstanceState)
        // Only a new screen is timed: after a recreation, as on a theme change, the map loads from its cache
        if (savedInstanceState == null) performanceTracer.start(MAP_LOAD_TRACE)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        isAskingLocationPermission = savedInstanceState?.getBoolean(STATE_ASKING_LOCATION_PERMISSION) == true

        // Location updates follow the screen: they stop below STARTED and resume when it's visible again
        collectOnStarted { mainViewModel.trackLocation() }
        // Asked again on every return, so that a downloaded update isn't forgotten
        collectOnStarted { appUpdateViewModel.trackUpdate() }

        setContent {
            DfmTheme {
                val mainUiState by mainViewModel.uiState.collectAsStateWithLifecycle()
                val hint by mainViewModel.hint.collectAsStateWithLifecycle()
                val buttons by mainViewModel.buttons.collectAsStateWithLifecycle()
                val elevationUiState by elevationViewModel.uiState.collectAsStateWithLifecycle()
                val addressUiState by addressViewModel.uiState.collectAsStateWithLifecycle()
                val appUpdateUiState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
                
                val snackbarHostState = remember { SnackbarHostState() }
                var showChart by rememberSaveable { mutableStateOf(false) }

                // Handle elevation state
                LaunchedEffect(elevationUiState.elevation) {
                    if (elevationUiState.elevation != null) {
                        showChart = true
                    }
                }

                // The hint about the line of sight only makes sense while its switch is on the screen
                val isLineOfSightSwitchVisible = showChart && elevationUiState.elevation?.lineOfSight != null
                LaunchedEffect(isLineOfSightSwitchVisible) {
                    mainViewModel.onLineOfSightSwitchVisibilityChanged(isLineOfSightSwitchVisible)
                }

                // Chart visibility is still to be decided. Until then this keeps what the app does today: a new profile
                // and every Activity creation close the chart, also right after the effect above has opened it, so only
                // the chart button opens it.
                LaunchedEffect(elevationUiState.showChart) {
                    if (elevationUiState.showChart) {
                        showChart = true
                        elevationViewModel.onShowChartHandled()
                    }
                    if (showChart) {
                        showChart = false
                    }
                }

                // Handle address state
                LaunchedEffect(addressUiState.errorMessage) {
                    addressUiState.errorMessage?.let {
                        UiUtils.toastIt(it, appContext)
                        addressViewModel.onErrorMessageShown()
                    }
                }

                LaunchedEffect(addressUiState.addressFound) {
                    addressUiState.addressFound?.let { address ->
                        mainViewModel.onPositionByNameResolved(address.toCoordinates())
                        addressViewModel.onAddressHandled()
                    }
                }

                LaunchedEffect(addressUiState.showConnectionIssue) {
                    if (addressUiState.showConnectionIssue) {
                        UiUtils.toastIt(R.string.toast_no_internet_connection, appContext)
                        addressViewModel.onConnectionIssueShown()
                    }
                }

                // Handle main state
                LaunchedEffect(mainUiState.showConnectionIssue) {
                    if (mainUiState.showConnectionIssue) {
                        UiUtils.toastIt(R.string.toast_no_internet_connection, appContext)
                        mainViewModel.onConnectionIssueShown()
                    }
                }

                LaunchedEffect(mainUiState.errorMessage) {
                    mainUiState.errorMessage?.let {
                        UiUtils.toastIt(it, appContext)
                        mainViewModel.onErrorMessageShown()
                    }
                }

                LaunchedEffect(mainUiState.triggerElevationUpdate) {
                    mainUiState.triggerElevationUpdate?.let { coordinates ->
                        elevationViewModel.onCoordinatesSelected(coordinates)
                        mainViewModel.onElevationUpdateHandled()
                    }
                }

                LaunchedEffect(mainUiState.searchAddress) {
                    mainUiState.searchAddress?.let {
                        addressViewModel.onAddressSearch(it)
                        mainViewModel.onSearchAddressHandled()
                    }
                }

                LaunchedEffect(mainUiState.openShowInfo) {
                    if (mainUiState.openShowInfo) {
                        navigator.navigate(Route.ShowInfo)
                        mainViewModel.onOpenShowInfoHandled()
                    }
                }

                LaunchedEffect(mainUiState.showLocationPermissionSnackbar) {
                    if (mainUiState.showLocationPermissionSnackbar) {
                        val result = snackbarHostState.showSnackbar(
                            message = getString(R.string.snackbar_location_permission_needed),
                            actionLabel = getString(R.string.snackbar_location_permission_action),
                            withDismissAction = true,
                            // With an action it would otherwise stay over the buttons until it's tapped
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            intent.data = "package:$packageName".toUri()
                            tryStartActivity(intent)
                        }
                        mainViewModel.onLocationPermissionSnackbarShown()
                    }
                }

                // Handle app update state
                val canOfferUpdate = appUpdateUiState.offerUpdate &&
                        !mainUiState.requestLocationPermission && !isAskingLocationPermission
                LaunchedEffect(canOfferUpdate) {
                    if (canOfferUpdate) {
                        // Marked as shown afterwards: doing it first would cancel this effect
                        appUpdateStarter.start(updateLauncher)
                        appUpdateViewModel.onOfferShown()
                    }
                }

                LaunchedEffect(appUpdateUiState.readyToInstall) {
                    if (appUpdateUiState.readyToInstall) {
                        val result = snackbarHostState.showSnackbar(
                            message = getString(R.string.snackbar_update_ready),
                            actionLabel = getString(R.string.snackbar_update_restart),
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) appUpdateViewModel.onRestartClick()
                        appUpdateViewModel.onReadyShown()
                    }
                }

                // Permission rationale dialog - shown when permission is needed
                if (mainUiState.requestLocationPermission) {
                    PermissionRationaleDialog(
                        onRequestPermission = {
                            isAskingLocationPermission = true
                            mainViewModel.onLocationPermissionRequestHandled()
                            permissionLauncher.launch(PERMISSIONS)
                        },
                        onDismiss = {
                            mainViewModel.onLocationPermissionRequestHandled()
                            mainViewModel.onDistanceFromAnyPositionSet()
                        }
                    )
                }

                // Made once, so that the screen sees the same actions through every recomposition
                val actions = remember(mainViewModel, elevationViewModel, addressViewModel) {
                    mainScreenActions(onShowChart = { showChart = true }, onHideChart = { showChart = false })
                }

                MainScreen(
                    mapState = mainUiState.mapState,
                    sideNavigationState = mainUiState.sideNavigationState,
                    snackbarHostState = snackbarHostState,
                    isLoading = addressUiState.isLoading,
                    chart = MapChartUiState(
                        elevation = elevationUiState.elevation,
                        // The chart keeps its last drawing, which belongs to another distance, until it has a profile
                        isVisible = showChart && elevationUiState.elevation != null,
                        showButton = elevationUiState.elevation != null && !showChart
                    ),
                    buttons = buttons,
                    dialogs = MainDialogsUiState(
                        projectPoint = mainUiState.projectPointDialog,
                        distancesToLoad = mainUiState.selectFromDistancesLoaded,
                        addressSuggestions = addressUiState.multipleAddressesFound
                    ),
                    isMyLocationEnabled = mainUiState.distanceMode == DistanceMode.FROM_CURRENT_POINT
                            && mainUiState.isLocationPermissionGranted,
                    hint = hint.takeUnless { mainUiState.requestLocationPermission },
                    actions = actions
                )
            }
        }

        mainViewModel.onStart()
    }

    private fun mainScreenActions(onShowChart: () -> Unit, onHideChart: () -> Unit) = MainScreenActions(
        map = MapActions(
            onMapClick = { mainViewModel.onMapClick(it.toCoordinates()) },
            onMapLongClick = { mainViewModel.onMapLongClick(it.toCoordinates()) },
            onMarkerClick = { mainViewModel.onInfoWindowClick() },
            onMarkerDrag = { index, latLng -> mainViewModel.onMarkerDrag(index, latLng.toCoordinates()) },
            onMarkerDragEnd = { index, latLng -> mainViewModel.onMarkerDragEnd(index, latLng.toCoordinates()) },
            onCameraUpdateHandled = { mainViewModel.onCameraUpdateHandled() },
            onMapClearHandled = { mainViewModel.onMapClearHandled() },
            onMapLoaded = { performanceTracer.stop(MAP_LOAD_TRACE) }
        ),
        buttons = ButtonActions(
            onMyLocationClick = { mainViewModel.onMyLocationButtonClick() },
            onUndoClick = { mainViewModel.onUndoClick() },
            onCloseShapeClick = { mainViewModel.onCloseShapeClick() },
            onProjectPointClick = { mainViewModel.onProjectPointClick() },
            onShowChartClick = onShowChart
        ),
        top = TopActions(
            onSearchQuery = { mainViewModel.onAddressSearch(it) },
            onHintClose = { mainViewModel.onHintClosed(it) },
            onElevationChartClose = onHideChart,
            onLineOfSightToggle = {
                elevationViewModel.onLineOfSightToggled()
                mainViewModel.onLineOfSightSwitched()
            }
        ),
        rail = RailActions(onItemClick = ::onNavigationItemClick),
        dialogs = DialogActions(
            onDistanceSelected = { id, name ->
                mainViewModel.onDistanceToShowSelected(id, name)
                mainViewModel.onDistancesLoadedHandled()
            },
            onRateAppClick = { InAppReviewHandler.rateApp(this, skipFallbackDialog = true) },
            onDistanceSelectionDismiss = { mainViewModel.onDistancesLoadedHandled() },
            onAddressSelected = { address ->
                addressViewModel.onAddressSelected(address)
                addressViewModel.onMultipleAddressesHandled()
            },
            onAddressSuggestionsDismiss = { addressViewModel.onMultipleAddressesHandled() },
            onProjectPoint = { distance, bearing -> mainViewModel.onProjectPoint(distance, bearing) },
            onProjectPointDismiss = { mainViewModel.onProjectPointDismiss() }
        )
    )

    private fun onNavigationItemClick(itemId: SideNavigationItemId) {
        when (itemId) {
            SideNavigationItemId.CURRENT_POSITION -> mainViewModel.onDistanceFromCurrentPositionSet()
            SideNavigationItemId.ANY_POSITION -> mainViewModel.onDistanceFromAnyPositionSet()
            SideNavigationItemId.RATE_APP -> InAppReviewHandler.rateApp(this)
            SideNavigationItemId.SETTINGS -> navigator.navigate(Route.Settings)
            SideNavigationItemId.HELP_FEEDBACK -> navigator.navigate(Route.Faq)
            SideNavigationItemId.ABOUT -> navigator.navigate(Route.About)
            SideNavigationItemId.LOAD -> mainViewModel.onLoadDistancesClick()
            SideNavigationItemId.CRASH -> mainViewModel.onForceCrashClick()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_ASKING_LOCATION_PERMISSION, isAskingLocationPermission)
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.onLocationPermissionChanged()
    }

    companion object {

        private const val TAG = "MainActivity"
        private const val MAP_LOAD_TRACE = "map_load"
        private const val STATE_ASKING_LOCATION_PERMISSION = "asking_location_permission"
        private val PERMISSIONS = arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
    }
}

private fun LatLng.toCoordinates() = Coordinates(latitude, longitude)

private fun AddressUiModel.toCoordinates() = Coordinates(latitude, longitude)
