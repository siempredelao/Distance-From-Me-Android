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

package gc.david.dfm.appupdate.data

import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.ktx.requestCompleteUpdate
import com.google.android.play.core.ktx.requestUpdateFlow
import gc.david.dfm.appupdate.data.mapper.AppUpdateStatusMapper
import gc.david.dfm.appupdate.domain.AppUpdateRepository
import gc.david.dfm.appupdate.domain.model.AppUpdateStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BaseAppUpdateRepository(
    private val appUpdateManager: AppUpdateManager,
    private val mapper: AppUpdateStatusMapper,
) : AppUpdateRepository {

    override fun status(): Flow<AppUpdateStatus> = appUpdateManager.requestUpdateFlow().map(mapper::transform)

    override suspend fun completeUpdate() = appUpdateManager.requestCompleteUpdate()
}
