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

package gc.david.dfm.appupdate.domain

import gc.david.dfm.appupdate.domain.model.AppUpdateStatus
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class ObserveAppUpdateUseCaseTest {

    private val repository = mock<AppUpdateRepository>()
    private val refusalRepository = mock<UpdateRefusalRepository>()
    private val clock = object : Clock {
        override fun now() = NOW
    }

    private val useCase = ObserveAppUpdateUseCase(repository, refusalRepository, clock)

    @Test
    fun `offers an update that Play has known about for three days`() = runTest {
        givenStatus(AppUpdateStatus.Available(stalenessDays = 3))

        assertEquals(AppUpdateStatus.Available(stalenessDays = 3), useCase().single())
    }

    @Test
    fun `doesn't offer an update newer than three days`() = runTest {
        givenStatus(AppUpdateStatus.Available(stalenessDays = 2))

        assertEquals(AppUpdateStatus.NotAvailable, useCase().single())
    }

    @Test
    fun `doesn't offer an update of unknown age`() = runTest {
        givenStatus(AppUpdateStatus.Available(stalenessDays = null))

        assertEquals(AppUpdateStatus.NotAvailable, useCase().single())
    }

    @Test
    fun `doesn't offer an update within seven days of a refusal`() = runTest {
        givenStatus(AppUpdateStatus.Available(stalenessDays = 30))
        whenever(refusalRepository.lastRefusal()).thenReturn(NOW - 7.days + 1.seconds)

        assertEquals(AppUpdateStatus.NotAvailable, useCase().single())
    }

    @Test
    fun `offers an update again seven days after a refusal`() = runTest {
        givenStatus(AppUpdateStatus.Available(stalenessDays = 30))
        whenever(refusalRepository.lastRefusal()).thenReturn(NOW - 7.days)

        assertEquals(AppUpdateStatus.Available(stalenessDays = 30), useCase().single())
    }

    @Test
    fun `reports a download whatever the user refused`() = runTest {
        whenever(refusalRepository.lastRefusal()).thenReturn(NOW)

        listOf(AppUpdateStatus.Downloading, AppUpdateStatus.Downloaded, AppUpdateStatus.NotAvailable).forEach {
            givenStatus(it)

            assertEquals(it, useCase().single())
        }
    }

    private fun givenStatus(status: AppUpdateStatus) {
        whenever(repository.status()).thenReturn(flowOf(status))
    }

    private companion object {

        val NOW = Instant.fromEpochSeconds(1_800_000_000)
    }
}
