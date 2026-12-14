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
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.ktx.AppUpdateResult
import gc.david.dfm.appupdate.domain.model.AppUpdateStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class AppUpdateStatusMapperTest {

    private val mapper = AppUpdateStatusMapper()

    @Test
    fun `maps no update`() {
        assertEquals(AppUpdateStatus.NotAvailable, mapper.transform(AppUpdateResult.NotAvailable))
    }

    @Test
    fun `maps an available update with its age`() {
        assertEquals(AppUpdateStatus.Available(stalenessDays = 5), mapper.transform(available(stalenessDays = 5)))
        assertEquals(AppUpdateStatus.Available(stalenessDays = null), mapper.transform(available(stalenessDays = null)))
    }

    @Test
    fun `ignores an update that can't be downloaded while the app is in use`() {
        assertEquals(AppUpdateStatus.NotAvailable, mapper.transform(available(isFlexibleAllowed = false)))
    }

    @Test
    fun `maps an update being downloaded since before the app started`() {
        DOWNLOADING.forEach {
            assertEquals(AppUpdateStatus.Downloading, mapper.transform(available(installStatus = it)))
        }
    }

    @Test
    fun `maps the progress of a download`() {
        DOWNLOADING.forEach {
            assertEquals(AppUpdateStatus.Downloading, mapper.transform(inProgress(it)))
        }
    }

    @Test
    fun `maps a failed or cancelled download to no update`() {
        listOf(InstallStatus.FAILED, InstallStatus.CANCELED, InstallStatus.UNKNOWN).forEach {
            assertEquals(AppUpdateStatus.NotAvailable, mapper.transform(inProgress(it)))
        }
    }

    @Test
    fun `maps a downloaded update`() {
        assertEquals(AppUpdateStatus.Downloaded, mapper.transform(AppUpdateResult.Downloaded(mock())))
    }

    private fun available(
        stalenessDays: Int? = 5,
        isFlexibleAllowed: Boolean = true,
        installStatus: Int = InstallStatus.UNKNOWN,
    ): AppUpdateResult.Available {
        val info = mock<AppUpdateInfo> {
            on { installStatus() }.thenReturn(installStatus)
            on { isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) }.thenReturn(isFlexibleAllowed)
            on { clientVersionStalenessDays() }.thenReturn(stalenessDays)
        }
        return AppUpdateResult.Available(mock(), info)
    }

    private fun inProgress(installStatus: Int): AppUpdateResult.InProgress {
        val state = mock<InstallState> { on { installStatus() }.thenReturn(installStatus) }
        return AppUpdateResult.InProgress(state)
    }

    private companion object {

        val DOWNLOADING = listOf(InstallStatus.PENDING, InstallStatus.DOWNLOADING, InstallStatus.INSTALLING)
    }
}
