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

package gc.david.dfm

import android.app.Application
import gc.david.dfm.about.di.aboutModule
import gc.david.dfm.address.di.addressModule
import gc.david.dfm.appupdate.di.appUpdateModule
import gc.david.dfm.core.address.di.coreAddressModule
import gc.david.dfm.core.coordinates.di.coreCoordinatesModule
import gc.david.dfm.core.distances.di.coreDistancesModule
import gc.david.dfm.core.settings.di.coreSettingsModule
import gc.david.dfm.core.units.di.coreUnitsModule
import gc.david.dfm.di.appModule
import gc.david.dfm.elevation.di.elevationModule
import gc.david.dfm.geocoding.di.geocodingModule
import gc.david.dfm.initializers.Initializers
import gc.david.dfm.opensource.di.openSourceModule
import gc.david.dfm.settings.di.settingsModule
import gc.david.dfm.showinfo.di.showInfoModule
import gc.david.dfm.support.android.di.supportAndroidModule
import gc.david.dfm.support.coroutines.coroutinesModule
import gc.david.dfm.support.performance.performanceModule
import gc.david.dfm.support.remoteconfig.remoteConfigModule
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

/**
 * Created by David on 28/10/2014.
 */
open class DFMApplication : Application() {

    val initializers: Initializers by inject()

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidContext(this@DFMApplication)
            modules(
                aboutModule,
                addressModule,
                appModule,
                appUpdateModule,
                coreDistancesModule,
                coreSettingsModule,
                coreUnitsModule,
                coreAddressModule,
                coreCoordinatesModule,
                coroutinesModule,
                elevationModule,
                geocodingModule,
                openSourceModule,
                performanceModule,
                remoteConfigModule,
                settingsModule,
                showInfoModule,
                supportAndroidModule
            )
        }

        initializers.init(this)
    }
}
