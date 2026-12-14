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

package gc.david.dfm.appupdate.data.mapper

import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.ktx.AppUpdateResult
import gc.david.dfm.appupdate.domain.model.AppUpdateStatus

class AppUpdateStatusMapper {

    fun transform(result: AppUpdateResult): AppUpdateStatus = when (result) {
        AppUpdateResult.NotAvailable -> AppUpdateStatus.NotAvailable
        is AppUpdateResult.Available -> transform(result.updateInfo)
        // A failed or cancelled download leaves nothing to do
        is AppUpdateResult.InProgress ->
            if (isDownloading(result.installState.installStatus())) {
                AppUpdateStatus.Downloading
            } else {
                AppUpdateStatus.NotAvailable
            }
        is AppUpdateResult.Downloaded -> AppUpdateStatus.Downloaded
    }

    private fun transform(info: AppUpdateInfo): AppUpdateStatus = when {
        // Play also answers "available" for a download the user accepted before the app was restarted
        isDownloading(info.installStatus()) -> AppUpdateStatus.Downloading
        info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) ->
            AppUpdateStatus.Available(info.clientVersionStalenessDays())
        else -> AppUpdateStatus.NotAvailable
    }

    private fun isDownloading(installStatus: Int): Boolean =
        installStatus == InstallStatus.PENDING ||
            installStatus == InstallStatus.DOWNLOADING ||
            installStatus == InstallStatus.INSTALLING
}
