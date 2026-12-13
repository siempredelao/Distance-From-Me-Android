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
import com.google.firebase.perf.metrics.HttpMetric
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import java.io.IOException

class PerformanceInterceptorTest {

    private val metric = mock<HttpMetric>()
    private val firebasePerformance = mock<FirebasePerformance> {
        on { newHttpMetric(any<String>(), any()) } doReturn metric
    }

    @Test
    fun `measures a request and its response`() {
        send(client { response(it, code = 200) })

        inOrder(metric) {
            verify(metric).start()
            verify(metric).setHttpResponseCode(200)
            verify(metric).setResponseContentType("application/json; charset=utf-8")
            verify(metric).setResponsePayloadSize(BODY.length.toLong())
            verify(metric).stop()
        }
    }

    @Test
    fun `leaves the query out of the measured URL but not out of the request`() {
        var sentUrl = ""

        send(client { sentUrl = it.url.toString(); response(it, code = 200) })

        verify(firebasePerformance).newHttpMetric("https://example.com/json", "GET")
        assertEquals(URL, sentUrl)
    }

    @Test
    fun `reports the code of an unsuccessful response`() {
        send(client { response(it, code = 500) })

        verify(metric).setHttpResponseCode(500)
    }

    @Test
    fun `stops the measure of a request that fails, and lets the failure through`() {
        val client = client { throw IOException("No network") }

        assertThrows(IOException::class.java) { send(client) }

        verify(metric).stop()
        verify(metric, never()).setHttpResponseCode(any())
    }

    // Answers in place of the network
    private fun client(answer: (Request) -> Response) = OkHttpClient.Builder()
        .addInterceptor(PerformanceInterceptor(firebasePerformance))
        .addInterceptor { answer(it.request()) }
        .build()

    private fun response(request: Request, code: Int) = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("Test")
        .body(BODY.toResponseBody("application/json".toMediaType()))
        .build()

    private fun send(client: OkHttpClient) {
        client.newCall(Request.Builder().url(URL).build()).execute().close()
    }

    private companion object {

        const val URL = "https://example.com/json?address=Madrid"
        const val BODY = "{}"
    }
}
