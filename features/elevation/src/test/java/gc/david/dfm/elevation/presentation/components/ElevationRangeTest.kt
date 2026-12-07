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

package gc.david.dfm.elevation.presentation.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Locale

class ElevationRangeTest {

    @Test
    fun `the range goes from the lowest to the highest point`() {
        val range = ElevationRange.of(lowest = 9.0, highest = 377.0, locale = Locale.US)

        assertEquals(ElevationRange(lowest = "9", highest = "377"), range)
    }

    @Test
    fun `the values keep one decimal at most`() {
        val range = ElevationRange.of(lowest = 3.04, highest = 5.46, locale = Locale.US)

        assertEquals(ElevationRange(lowest = "3", highest = "5.5"), range)
    }

    @Test
    fun `the values follow the locale`() {
        val range = ElevationRange.of(lowest = 1234.5, highest = 2500.0, locale = Locale.GERMANY)

        assertEquals(ElevationRange(lowest = "1.234,5", highest = "2.500"), range)
    }

    @Test
    fun `a value below sea level keeps its sign`() {
        val range = ElevationRange.of(lowest = -430.0, highest = -250.0, locale = Locale.US)

        assertEquals(ElevationRange(lowest = "-430", highest = "-250"), range)
    }

    @Test
    fun `a profile without points has no range`() {
        assertNull(ElevationRange.of(lowest = null, highest = null, locale = Locale.US))
    }
}
