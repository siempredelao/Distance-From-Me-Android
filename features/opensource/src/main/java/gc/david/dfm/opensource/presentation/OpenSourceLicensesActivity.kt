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

package gc.david.dfm.opensource.presentation

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import gc.david.dfm.designsystem.DfmTheme
import gc.david.dfm.opensource.presentation.model.OpenSourceUiState
import gc.david.dfm.opensource.presentation.screen.OpenSourceDetailScreen
import gc.david.dfm.opensource.presentation.screen.OpenSourceListScreen
import gc.david.dfm.support.android.UiUtils
import gc.david.dfm.support.android.tryStartActivity
import kotlinx.serialization.Serializable
import org.koin.androidx.viewmodel.ext.android.viewModel
import gc.david.dfm.support.android.R as SupportAndroidR

class OpenSourceLicensesActivity : ComponentActivity() {

    private val viewModel: OpenSourceViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The top bar is always green, so the status bar keeps light icons; the navigation bar follows the system theme
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val navController = rememberNavController()

            DfmTheme {
                SharedTransitionLayout {
                    NavHost(navController = navController, startDestination = LicenseList) {
                        composable<LicenseList> {
                            OpenSourceListScreen(
                                uiState = uiState,
                                animatedVisibilityScope = this@composable,
                                onLibraryClick = { index -> navController.navigate(LicenseDetail(index)) },
                                onBack = { onBackPressedDispatcher.onBackPressed() },
                            )
                        }
                        composable<LicenseDetail> { backStackEntry ->
                            val index = backStackEntry.toRoute<LicenseDetail>().index
                            val library = (uiState as? OpenSourceUiState.Content)
                                ?.libraries
                                ?.getOrNull(index)
                                ?: return@composable

                            OpenSourceDetailScreen(
                                library = library,
                                index = index,
                                animatedVisibilityScope = this@composable,
                                onBack = { navController.popBackStack() },
                                onOpenInBrowser = { url ->
                                    if (!tryStartActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                url.toUri()
                                            )
                                        )
                                    ) {
                                        UiUtils.toastIt(
                                            SupportAndroidR.string.toast_no_browser_app,
                                            this@OpenSourceLicensesActivity
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        viewModel.onStart()
    }

    // The two screens of the NavHost
    @Serializable
    private data object LicenseList

    @Serializable
    private data class LicenseDetail(val index: Int)

    companion object {

        fun open(activity: Activity) {
            val openOpenSourceLicensesActivityIntent =
                Intent(activity, OpenSourceLicensesActivity::class.java)
            activity.startActivity(openOpenSourceLicensesActivityIntent)
        }
    }
}