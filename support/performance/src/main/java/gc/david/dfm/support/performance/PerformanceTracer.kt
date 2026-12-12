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

/**
 * Times spans of the app that Firebase Performance Monitoring doesn't mark by itself, as custom traces. A trace can
 * start in one place and stop in another, so this keeps the running ones by name. To be used from the main thread.
 */
class PerformanceTracer internal constructor(
    private val firebasePerformance: FirebasePerformance,
) {

    constructor() : this(FirebasePerformance.getInstance())

    private val runningTraces = mutableMapOf<String, Trace>()

    /** Starts the trace [name]. One that is still running under that name is discarded, so it's never reported. */
    fun start(name: String) {
        runningTraces[name] = firebasePerformance.newTrace(name).apply { start() }
    }

    /** Stops and reports the trace [name]. Without a running one, as after a first stop, it does nothing. */
    fun stop(name: String) {
        runningTraces.remove(name)?.stop()
    }
}
