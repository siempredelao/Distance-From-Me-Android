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

package gc.david.dfm.faq.presentation

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import gc.david.dfm.designsystem.DfmTheme
import gc.david.dfm.faq.presentation.model.faqs
import gc.david.dfm.faq.presentation.screen.FaqScreen

class FaqActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The top bar is always green, so the status bar keeps light icons; the navigation bar follows the system theme
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            DfmTheme {
                FaqScreen(
                    faqs = faqs,
                    onBack = { onBackPressedDispatcher.onBackPressed() },
                )
            }
        }
    }

    companion object {

        fun open(activity: Activity) {
            val openFaqActivityIntent = Intent(activity, FaqActivity::class.java)
            activity.startActivity(openFaqActivityIntent)
        }
    }
}
