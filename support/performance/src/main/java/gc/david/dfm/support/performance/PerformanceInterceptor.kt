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
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Reports each request to Firebase Performance Monitoring: its URL without the query, method, response code, size and
 * type, and how long the response took to start arriving. The SDK drops a request that got no response.
 */
class PerformanceInterceptor internal constructor(
    private val firebasePerformance: FirebasePerformance,
) : Interceptor {

    constructor() : this(FirebasePerformance.getInstance())

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        // The query holds what the user searched for, so it doesn't even reach the SDK
        val url = request.url.newBuilder().query(null).build()
        val metric = firebasePerformance.newHttpMetric(url.toString(), request.method)

        metric.start()
        try {
            val response = chain.proceed(request)
            metric.setHttpResponseCode(response.code)
            response.body.contentType()?.let { metric.setResponseContentType(it.toString()) }
            // Unknown, as -1, when the response is compressed or chunked
            response.body.contentLength().takeIf { it >= 0 }?.let { metric.setResponsePayloadSize(it) }
            return response
        } finally {
            metric.stop()
        }
    }
}
