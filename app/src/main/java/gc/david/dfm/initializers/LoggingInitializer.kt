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

import android.app.Application
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import gc.david.dfm.BuildConfig
import timber.log.Timber
import java.io.PrintWriter
import java.io.StringWriter

class LoggingInitializer(private val context: Context) : Initializer {

    override fun init(application: Application) {
        Timber.plant(if (shouldLogToCrashlytics()) ReleaseTree(FirebaseCrashReporter(context)) else Timber.DebugTree())
    }

    // Screenshots builds turn Crashlytics collection off in their manifest, so they log to logcat like debug builds
    private fun shouldLogToCrashlytics(): Boolean {
        return !BuildConfig.DEBUG && isInitialized() && FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled
    }

    private fun isInitialized(): Boolean {
        return FirebaseApp.getApps(context).isNotEmpty()
    }
}

/** Where release logs go: Crashlytics breadcrumbs and non-fatal reports */
interface CrashReporter {

    fun log(message: String)

    fun recordException(throwable: Throwable)
}

class FirebaseCrashReporter(private val context: Context) : CrashReporter {

    override fun log(message: String) {
        if (!isInitialized()) return
        FirebaseCrashlytics.getInstance().log(message)
    }

    override fun recordException(throwable: Throwable) {
        if (!isInitialized()) return
        FirebaseCrashlytics.getInstance().recordException(throwable)
    }

    private fun isInitialized(): Boolean {
        return FirebaseApp.getApps(context).isNotEmpty()
    }
}

class ReleaseTree(private val crashReporter: CrashReporter) : Timber.Tree() {

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority < MIN_LOG_LEVEL) return

        // Timber appends the throwable's stack trace to the message, and the report already carries it
        val text = if (t == null) {
            message
        } else {
            message.removeSuffix(t.stackTraceString()).trimEnd()
        }

        // Logged before the exception, so that its report includes the message
        if (text.isNotEmpty()) {
            crashReporter.log("${tag ?: DEFAULT_TAG}: $text")
        }

        if (t != null) {
            crashReporter.recordException(t)
        }
    }

    // The same text Timber appends
    private fun Throwable.stackTraceString(): String {
        val writer = StringWriter(STACK_TRACE_BUFFER_SIZE)
        PrintWriter(writer, false).use { printStackTrace(it) }
        return writer.toString()
    }

    companion object {

        private const val DEFAULT_TAG = "DFM"
        private const val MIN_LOG_LEVEL = Log.INFO
        private const val STACK_TRACE_BUFFER_SIZE = 256
    }
}
