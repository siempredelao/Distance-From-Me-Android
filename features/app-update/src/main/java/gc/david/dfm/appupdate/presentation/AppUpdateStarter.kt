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

package gc.david.dfm.appupdate.presentation

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.ktx.requestAppUpdateInfo
import gc.david.dfm.support.coroutines.suspendRunCatching
import timber.log.Timber

/** Opens Google's dialog, which offers to download the update while the app is in use. */
class AppUpdateStarter(private val appUpdateManager: AppUpdateManager) {

    suspend fun start(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        suspendRunCatching {
            // Asked again every time, because one answer can only open one dialog
            val info = appUpdateManager.requestAppUpdateInfo()
            appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build(),
            )
        }.onFailure { Timber.tag(TAG).w("Couldn't offer the update: %s", it) }
    }

    private companion object {

        const val TAG = "AppUpdateStarter"
    }
}
