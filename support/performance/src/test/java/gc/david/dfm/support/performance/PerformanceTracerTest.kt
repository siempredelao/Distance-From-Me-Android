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
package gc.david.dfm.support.performance

import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.perf.metrics.Trace
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

class PerformanceTracerTest {

    private val trace = mock<Trace>()
    private val otherTrace = mock<Trace>()
    private val firebasePerformance = mock<FirebasePerformance> {
        on { newTrace(NAME) }.doReturn(trace, otherTrace)
    }
    private val tracer = PerformanceTracer(firebasePerformance)

    @Test
    fun `starts and stops a trace`() {
        tracer.start(NAME)
        tracer.stop(NAME)

        inOrder(trace) {
            verify(trace).start()
            verify(trace).stop()
        }
    }

    @Test
    fun `stops a trace only once`() {
        tracer.start(NAME)
        tracer.stop(NAME)
        tracer.stop(NAME)

        verify(trace, times(1)).stop()
    }

    @Test
    fun `does nothing when stopping a trace that isn't running`() {
        tracer.stop(NAME)

        verifyNoInteractions(firebasePerformance, trace)
    }

    @Test
    fun `discards a running trace that is started again`() {
        tracer.start(NAME)
        tracer.start(NAME)
        tracer.stop(NAME)

        verify(trace, never()).stop()
        verify(otherTrace).stop()
    }

    private companion object {

        const val NAME = "trace"
    }
}
