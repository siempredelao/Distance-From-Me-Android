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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.time.Instant

class BaseUpdateRefusalRepositoryTest {

    private val dataSource = mock<UpdateRefusalDiskDataSource>()

    private val repository = BaseUpdateRefusalRepository(dataSource)

    @Test
    fun `has no refusal until one is saved`() {
        whenever(dataSource.getLastRefusalMillis()).thenReturn(null)

        assertNull(repository.lastRefusal())
    }

    @Test
    fun `reads the last refusal`() {
        whenever(dataSource.getLastRefusalMillis()).thenReturn(MILLIS)

        assertEquals(Instant.fromEpochMilliseconds(MILLIS), repository.lastRefusal())
    }

    @Test
    fun `saves a refusal`() {
        repository.saveRefusal(Instant.fromEpochMilliseconds(MILLIS))

        verify(dataSource).setLastRefusalMillis(MILLIS)
    }

    private companion object {

        const val MILLIS = 1_800_000_000_000L
    }
}
