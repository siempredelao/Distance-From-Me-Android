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

/**
 * Whether the app may call the Geocoding and Elevation APIs. Those calls can cost money, so they can be turned off
 * without publishing a new version of the app. They are on until a value has been downloaded, so they work on a first
 * start and when Firebase is unreachable.
 */
class IsGoogleApiEnabledUseCase(private val remoteFlags: RemoteFlags) {

    operator fun invoke(): Boolean = remoteFlags.isEnabled(KEY, default = true)

    private companion object {

        const val KEY = "google_api_enabled"
    }
}
