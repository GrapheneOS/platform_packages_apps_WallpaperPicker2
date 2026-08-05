/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.customization.picker.clock.ai

import android.content.Context
import android.content.Intent
import com.android.customization.picker.clock.model.ClockStyleModel
import com.android.wallpaper.picker.option.ui.viewmodel.OptionItemViewModel2
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Singleton
class DefaultClockStyleViewUtil @Inject constructor() : ClockStyleViewUtil {
    override fun getClockEditorEntryPointOptionViewModel(
        context: Context,
        requestNavigation: ((intent: Intent) -> Unit)?,
    ): OptionItemViewModel2<ClockStyleModel>? {
        return null
    }

    override fun getPresetClockViewModelsFlow(
        context: Context,
        requestNavigation: ((intent: Intent) -> Unit)?,
    ): Flow<List<OptionItemViewModel2<ClockStyleModel>>> {
        return emptyFlow()
    }

    override fun refreshPresetClocks() {}

    override fun createClockEditorIntent(clockId: String?): Intent {
        return Intent()
    }
}
