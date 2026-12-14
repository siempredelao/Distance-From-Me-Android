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
package gc.david.dfm.support.remoteconfig

import com.google.android.gms.tasks.OnFailureListener
import com.google.android.gms.tasks.SuccessContinuation
import com.google.android.gms.tasks.Task
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigValue
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class FirebaseRemoteFlagsTest {

    private val fetchTask = mock<Task<Void>>()
    private val activateTask = mock<Task<Boolean>>()
    private val remoteConfig = mock<FirebaseRemoteConfig> {
        on { fetch(INTERVAL) }.thenReturn(fetchTask)
        on { activate() }.thenReturn(activateTask)
    }
    private val remoteFlags = FirebaseRemoteFlags(remoteConfig, INTERVAL)

    @Test
    fun `reads a flag from the activated values`() {
        givenSource("on", FirebaseRemoteConfig.VALUE_SOURCE_REMOTE)
        givenSource("off", FirebaseRemoteConfig.VALUE_SOURCE_REMOTE)
        whenever(remoteConfig.getBoolean("on")).thenReturn(true)
        whenever(remoteConfig.getBoolean("off")).thenReturn(false)

        assertTrue(remoteFlags.isEnabled("on", default = false))
        assertFalse(remoteFlags.isEnabled("off", default = true))
    }

    @Test
    fun `takes the default for a flag without a value`() {
        givenSource("unknown", FirebaseRemoteConfig.VALUE_SOURCE_STATIC)

        assertTrue(remoteFlags.isEnabled("unknown", default = true))
        assertFalse(remoteFlags.isEnabled("unknown", default = false))
    }

    @Test
    fun `activates the values once they are fetched`() {
        whenever(fetchTask.onSuccessTask(any<SuccessContinuation<Void, Boolean>>())).thenReturn(activateTask)

        remoteFlags.refresh()

        val continuation = argumentCaptor<SuccessContinuation<Void, Boolean>>()
        verify(fetchTask).onSuccessTask(continuation.capture())
        continuation.firstValue.then(null)
        verify(remoteConfig).activate()
    }

    @Test
    fun `doesn't throw when the fetch fails`() {
        whenever(fetchTask.onSuccessTask(any<SuccessContinuation<Void, Boolean>>())).thenReturn(activateTask)

        remoteFlags.refresh()

        val listener = argumentCaptor<OnFailureListener>()
        verify(activateTask).addOnFailureListener(listener.capture())
        assertDoesNotThrow { listener.firstValue.onFailure(RuntimeException("offline")) }
    }

    private fun givenSource(key: String, source: Int) {
        val value = mock<FirebaseRemoteConfigValue> { on { this.source }.thenReturn(source) }
        whenever(remoteConfig.getValue(key)).thenReturn(value)
    }

    private companion object {

        const val INTERVAL = 60L
    }
}
