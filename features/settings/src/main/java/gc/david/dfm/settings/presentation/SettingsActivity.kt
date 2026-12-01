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

package gc.david.dfm.settings.presentation

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import gc.david.dfm.settings.R
import gc.david.dfm.settings.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    public override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The same system bars as the other screens: the toolbar green runs under the status bar and the display
        // cutout, so no strip of window background shows there, and the insets below keep the content clear of them
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        ActivitySettingsBinding.inflate(layoutInflater).apply {
            setContentView(root)
            setSupportActionBar(tbMain)
            ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
                val insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
                )
                // A navigation bar on the side (three buttons in landscape) keeps the whole screen beside it, as About
                // does, so the toolbar doesn't run under the buttons while the status bar stops there
                val sideBar = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars())
                root.updatePadding(left = sideBar.left, right = sideBar.right)
                val left = insets.left - sideBar.left
                val right = insets.right - sideBar.right
                tbMain.updatePadding(left = left, top = insets.top, right = right)
                settingsActivityContainerFramelayout.updatePadding(left = left, right = right, bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
        }

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // After a recreation the fragment is restored. Replacing it would leave an open preference dialog without its
        // target, and the next recreation would crash.
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                    .replace(R.id.settings_activity_container_framelayout, SettingsFragment())
                    .commit()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    companion object {

        fun open(activity: Activity) {
            val openSettingsActivityIntent = Intent(activity, SettingsActivity::class.java)
            activity.startActivity(openSettingsActivityIntent)
        }
    }
}
