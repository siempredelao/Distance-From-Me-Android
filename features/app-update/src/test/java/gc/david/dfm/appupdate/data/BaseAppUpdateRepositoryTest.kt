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

package gc.david.dfm.appupdate.data

import com.google.android.gms.tasks.OnSuccessListener
import com.google.android.gms.tasks.Task
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.install.model.UpdateAvailability
import gc.david.dfm.appupdate.data.mapper.AppUpdateStatusMapper
import gc.david.dfm.appupdate.domain.model.AppUpdateStatus
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class BaseAppUpdateRepositoryTest {

    private val appUpdateManager = mock<AppUpdateManager>()

    private val repository = BaseAppUpdateRepository(appUpdateManager, AppUpdateStatusMapper())

    @Test
    fun `asks Play for the status of the update`() = runTest {
        val info = mock<AppUpdateInfo> {
            on { updateAvailability() }.thenReturn(UpdateAvailability.UPDATE_NOT_AVAILABLE)
        }
        val infoTask = succeededTask(info)
        whenever(appUpdateManager.appUpdateInfo).thenReturn(infoTask)

        assertEquals(listOf(AppUpdateStatus.NotAvailable), repository.status().toList())
    }

    @Test
    fun `installs the update`() = runTest {
        val completion = succeededTask<Void?>(null)
        whenever(appUpdateManager.completeUpdate()).thenReturn(completion)

        repository.completeUpdate()

        verify(appUpdateManager).completeUpdate()
    }

    /** A [Task] that succeeds with [result] as soon as something listens to it. */
    @Suppress("UNCHECKED_CAST")
    private fun <T> succeededTask(result: T): Task<T> {
        val task = mock<Task<T>>()
        whenever(task.addOnSuccessListener(any())).thenAnswer {
            (it.arguments.single() as OnSuccessListener<T>).onSuccess(result)
            task
        }
        whenever(task.addOnFailureListener(any())).thenReturn(task)
        return task
    }
}
