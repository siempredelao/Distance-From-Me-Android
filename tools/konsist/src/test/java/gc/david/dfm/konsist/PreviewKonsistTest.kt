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
import com.lemonappdev.konsist.api.ext.list.withAnnotationNamed
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The app follows the system's dark mode, so a preview drawn with its theme shows both modes.
 */
class PreviewKonsistTest {

    @Test
    fun `previews in the app theme show light and dark mode`() {
        val lightOnly = Konsist.scopeFromProduction()
            .functions()
            .withAnnotationNamed("Preview")
            .filter { "DfmTheme" in it.text }
            .map { it.name }

        // @PreviewLightDark draws the preview twice, once with the system in dark mode
        assertEquals(emptyList<String>(), lightOnly)
    }
}
