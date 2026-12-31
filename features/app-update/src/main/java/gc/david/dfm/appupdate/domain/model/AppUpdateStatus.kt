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

package gc.david.dfm.appupdate.domain.model

/** Where an update of the app stands. */
sealed interface AppUpdateStatus {

    /** There is none to download, or Play doesn't allow downloading it while the app is in use. */
    data object NotAvailable : AppUpdateStatus

    /**
     * There is one, not downloaded yet.
     *
     * @property stalenessDays how long Play has known about it on this device, or null if Play doesn't say
     */
    data class Available(val stalenessDays: Int?) : AppUpdateStatus

    data object Downloading : AppUpdateStatus

    /** Ready to be installed. */
    data object Downloaded : AppUpdateStatus
}
