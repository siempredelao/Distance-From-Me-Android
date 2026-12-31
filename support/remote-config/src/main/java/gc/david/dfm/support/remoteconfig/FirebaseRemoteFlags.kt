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

import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import timber.log.Timber
import java.util.concurrent.TimeUnit

/**
 * [RemoteFlags] backed by the boolean parameters of Firebase Remote Config, which keeps the last downloaded values.
 */
class FirebaseRemoteFlags internal constructor(
    private val remoteConfig: FirebaseRemoteConfig,
    private val minimumFetchIntervalSeconds: Long,
) : RemoteFlags {

    // Debug builds always download, so that a change in the Firebase console can be checked at once
    constructor() : this(
        FirebaseRemoteConfig.getInstance(),
        if (BuildConfig.DEBUG) 0L else TimeUnit.HOURS.toSeconds(RELEASE_FETCH_INTERVAL_HOURS),
    )

    override fun isEnabled(key: String, default: Boolean): Boolean =
        // Static is what Firebase calls the value of a parameter it hasn't got
        if (remoteConfig.getValue(key).source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) {
            default
        } else {
            remoteConfig.getBoolean(key)
        }

    override fun refresh() {
        remoteConfig.fetch(minimumFetchIntervalSeconds)
            .onSuccessTask { remoteConfig.activate() }
            // Without the exception, so that starting offline isn't reported to Crashlytics
            .addOnFailureListener { Timber.tag(TAG).w("Fetch failed: %s", it.toString()) }
    }

    private companion object {

        const val TAG = "FirebaseRemoteFlags"

        // Shorter than Firebase's default of 12 hours, so that a change reaches users soon
        const val RELEASE_FETCH_INTERVAL_HOURS = 1L
    }
}
