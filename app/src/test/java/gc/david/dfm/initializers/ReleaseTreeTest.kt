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

package gc.david.dfm.initializers

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import timber.log.Timber

class ReleaseTreeTest {

    private val crashReporter = RecordingCrashReporter()

    @BeforeEach
    fun setUp() {
        Timber.plant(ReleaseTree(crashReporter))
    }

    @AfterEach
    fun tearDown() {
        Timber.uprootAll()
    }

    @Test
    fun `a message is logged as a breadcrumb with its tag`() {
        Timber.tag("ElevationViewModel").e("Elevation rejected: %s", "OVER_QUERY_LIMIT")

        assertEquals(listOf("log: ElevationViewModel: Elevation rejected: OVER_QUERY_LIMIT"), crashReporter.calls)
    }

    @Test
    fun `a message without a tag uses the default one`() {
        Timber.w("No tag")

        assertEquals(listOf("log: DFM: No tag"), crashReporter.calls)
    }

    @Test
    fun `a message with a throwable is logged before the exception is recorded`() {
        val throwable = IllegalStateException("Boom")

        Timber.tag("LocationRepository").e(throwable, "Could not get the last location")

        // The breadcrumb leaves out the stack trace that Timber appends, since the report carries it
        assertEquals(
            listOf("log: LocationRepository: Could not get the last location", "exception: $throwable"),
            crashReporter.calls,
        )
    }

    @Test
    fun `a throwable without a message only records the exception`() {
        val throwable = IllegalStateException("Boom")

        Timber.tag("MainViewModel").e(throwable)

        assertEquals(listOf("exception: $throwable"), crashReporter.calls)
    }

    @Test
    fun `debug messages are not sent`() {
        Timber.tag("MainActivity").d("onCreate")

        assertEquals(emptyList<String>(), crashReporter.calls)
    }

    private class RecordingCrashReporter : CrashReporter {

        val calls = mutableListOf<String>()

        override fun log(message: String) {
            calls += "log: $message"
        }

        override fun recordException(throwable: Throwable) {
            calls += "exception: $throwable"
        }
    }
}
