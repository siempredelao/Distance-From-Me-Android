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

package gc.david.dfm.appupdate.di

import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import gc.david.dfm.appupdate.data.BaseAppUpdateRepository
import gc.david.dfm.appupdate.data.BaseUpdateRefusalRepository
import gc.david.dfm.appupdate.data.UpdateRefusalDiskDataSource
import gc.david.dfm.appupdate.data.mapper.AppUpdateStatusMapper
import gc.david.dfm.appupdate.domain.AppUpdateRepository
import gc.david.dfm.appupdate.domain.CompleteAppUpdateUseCase
import gc.david.dfm.appupdate.domain.ObserveAppUpdateUseCase
import gc.david.dfm.appupdate.domain.RefuseAppUpdateUseCase
import gc.david.dfm.appupdate.domain.UpdateRefusalRepository
import gc.david.dfm.appupdate.presentation.AppUpdateStarter
import gc.david.dfm.appupdate.presentation.AppUpdateViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.Clock

val appUpdateModule = module {
    single<AppUpdateManager> { AppUpdateManagerFactory.create(get()) }
    factory { AppUpdateStatusMapper() }
    single<AppUpdateRepository> { BaseAppUpdateRepository(get(), get()) }
    single { UpdateRefusalDiskDataSource(get()) }
    single<UpdateRefusalRepository> { BaseUpdateRefusalRepository(get()) }
    factory { ObserveAppUpdateUseCase(get(), get(), Clock.System) }
    factory { CompleteAppUpdateUseCase(get()) }
    factory { RefuseAppUpdateUseCase(get(), Clock.System) }
    factory { AppUpdateStarter(get()) }
    viewModel { AppUpdateViewModel(get(), get(), get()) }
}
