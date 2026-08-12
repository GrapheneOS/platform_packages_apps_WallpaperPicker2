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

package com.android.wallpaper.picker.customization.ui.viewmodel

import android.content.Intent
import com.android.customization.picker.icon.shared.model.IconStyle
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.customization.shared.model.CategoryType
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.category.CategoryModel

sealed class NavigationEvent {
    data class NavigateToPreviewScreen(
        val wallpaperModel: WallpaperModel,
        val categoryType: CategoryType,
        val entryPoint: Int,
    ) : NavigationEvent()

    data class NavigateToWallpaperCollection(
        val categoryModel: CategoryModel,
        val categoryType: CategoryType,
    ) : NavigationEvent()

    data class NavigateToExtendedWallpaperEffects(
        val defaultSelectedEffect: String?,
        @UserEventLogger.SetWallpaperEntryPoint val setWallpaperEntryPoint: Int,
    ) : NavigationEvent()

    data class NavigateToPackTheme(val intent: Intent) : NavigationEvent()

    data class NavigateToIntent(
        val wallpaperModel: WallpaperModel,
        @UserEventLogger.SetWallpaperEntryPoint val setWallpaperEntryPoint: Int,
    ) : NavigationEvent()

    data class NavigateToIconStyle(val iconStyle: IconStyle) : NavigationEvent()

    data class NavigateToClockEditor(val intent: Intent) : NavigationEvent()
}
