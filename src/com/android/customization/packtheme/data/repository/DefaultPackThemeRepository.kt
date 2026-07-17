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

package com.android.customization.packtheme.data.repository

import com.android.customization.packtheme.data.PackThemeData
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Implementation of [PackThemeRepository]. */
@Singleton
internal class DefaultPackThemeRepository @Inject constructor() : PackThemeRepository {

    private val _packThemeData: MutableStateFlow<PackThemeData> = MutableStateFlow(PackThemeData())
    override val packThemeData: StateFlow<PackThemeData>
        get() = _packThemeData.asStateFlow()

    override fun refetchPackTheme() {}
}
