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

package gc.david.dfm.geocoding.domain

import gc.david.dfm.support.remoteconfig.RemoteFlags
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class IsGoogleApiEnabledUseCaseTest {

    private val remoteFlags = mock<RemoteFlags>()
    private val isGoogleApiEnabled = IsGoogleApiEnabledUseCase(remoteFlags)

    @Test
    fun `is enabled when its flag is on`() {
        whenever(remoteFlags.isEnabled(FLAG_KEY, default = true)).thenReturn(true)

        assertTrue(isGoogleApiEnabled())
    }

    @Test
    fun `is disabled when its flag is off`() {
        whenever(remoteFlags.isEnabled(FLAG_KEY, default = true)).thenReturn(false)

        assertFalse(isGoogleApiEnabled())
    }

    private companion object {

        const val FLAG_KEY = "google_api_enabled"
    }
}
