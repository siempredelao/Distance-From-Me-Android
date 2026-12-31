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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Follows the update of the app. An update that shouldn't be offered yet is reported as
 * [AppUpdateStatus.NotAvailable].
 */
class ObserveAppUpdateUseCase(
    private val repository: AppUpdateRepository,
    private val refusalRepository: UpdateRefusalRepository,
    private val clock: Clock,
) {

    operator fun invoke(): Flow<AppUpdateStatus> = repository.status().map { status ->
        if (status is AppUpdateStatus.Available && !canBeOffered(status)) AppUpdateStatus.NotAvailable else status
    }

    private fun canBeOffered(update: AppUpdateStatus.Available): Boolean {
        // A release with a problem is found in its first days, so it isn't pushed to anyone during them
        val stalenessDays = update.stalenessDays ?: return false
        if (stalenessDays < MIN_STALENESS_DAYS) return false

        val refusal = refusalRepository.lastRefusal() ?: return true
        return clock.now() - refusal >= PAUSE_AFTER_REFUSAL
    }

    private companion object {

        const val MIN_STALENESS_DAYS = 3
        val PAUSE_AFTER_REFUSAL = 7.days
    }
}
