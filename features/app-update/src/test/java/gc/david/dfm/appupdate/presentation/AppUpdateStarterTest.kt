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
import com.google.android.gms.tasks.OnSuccessListener
import com.google.android.gms.tasks.Task
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class AppUpdateStarterTest {

    private val appUpdateManager = mock<AppUpdateManager>()
    private val launcher = mock<ActivityResultLauncher<IntentSenderRequest>>()

    private val starter = AppUpdateStarter(appUpdateManager)

    @Test
    fun `opens the dialog of a flexible update`() = runTest {
        val info = mock<AppUpdateInfo>()
        val task = mock<Task<AppUpdateInfo>>()
        whenever(task.addOnSuccessListener(any())).thenAnswer {
            @Suppress("UNCHECKED_CAST")
            (it.arguments.single() as OnSuccessListener<AppUpdateInfo>).onSuccess(info)
            task
        }
        whenever(task.addOnFailureListener(any())).thenReturn(task)
        whenever(appUpdateManager.appUpdateInfo).thenReturn(task)

        starter.start(launcher)

        verify(appUpdateManager).startUpdateFlowForResult(
            info,
            launcher,
            AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build(),
        )
    }

    @Test
    fun `doesn't fail when Play can't answer`() = runTest {
        whenever(appUpdateManager.appUpdateInfo).thenThrow(IllegalStateException("no Play"))

        starter.start(launcher)
    }
}
