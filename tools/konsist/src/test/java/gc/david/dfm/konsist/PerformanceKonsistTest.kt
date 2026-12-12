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
package gc.david.dfm.konsist

import com.lemonappdev.konsist.api.Konsist
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Builds that aren't a release must not send data to the production Firebase project, so their manifests deactivate
 * Performance Monitoring.
 */
class PerformanceKonsistTest {

    private val sources = File(Konsist.projectRootPath).resolve("app/src")

    @Test
    fun `debug and screenshots builds deactivate Performance Monitoring`() {
        val collecting = listOf("debug", "screenshots").filterNot { buildType ->
            val manifest = sources.resolve("$buildType/AndroidManifest.xml").readText().replace(COMMENT, "")
            DEACTIVATED.containsMatchIn(manifest)
        }

        assertEquals(emptyList<String>(), collecting)
    }

    private companion object {

        val COMMENT = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
        val DEACTIVATED =
            Regex("""android:name="firebase_performance_collection_deactivated"\s+android:value="true"""")
    }
}
