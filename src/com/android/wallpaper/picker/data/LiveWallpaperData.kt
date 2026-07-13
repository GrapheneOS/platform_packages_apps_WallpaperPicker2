/*
 * Copyright 2023 The Android Open Source Project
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

package com.android.wallpaper.picker.data

import android.app.WallpaperInfo
import android.app.wallpaper.WallpaperDescription

/**
 * Represents set of attributes that are specific to live wallpapers.
 *
 * This is no longer a data class because we need different equality behavior per b/442618219.
 */
class LiveWallpaperData(
    val groupName: String,
    val systemWallpaperInfo: WallpaperInfo,
    val isTitleVisible: Boolean,
    val isApplied: Boolean,
    val isEffectWallpaper: Boolean,
    val effectNames: String?,
    val contextDescription: CharSequence? = null,
    val description: WallpaperDescription =
        WallpaperDescription.Builder().setComponent(systemWallpaperInfo.component).build(),
    val supportsMultipleEngines: Boolean = false,
) {
    val settingsActivity: String?
        get() = description.getSettingsActivityOverride() ?: systemWallpaperInfo.settingsActivity

    /**
     * Returns a copy of this [LiveWallpaperData] with the specified fields updated.
     *
     * A manual copy method is required because this class is explicitly not a data class (to
     * preserve reference equality, see class-level comment), but we still need a way to copy it to
     * update the [description] field after headlessly retrieving it.
     */
    fun copy(
        groupName: String = this.groupName,
        systemWallpaperInfo: WallpaperInfo = this.systemWallpaperInfo,
        isTitleVisible: Boolean = this.isTitleVisible,
        isApplied: Boolean = this.isApplied,
        isEffectWallpaper: Boolean = this.isEffectWallpaper,
        effectNames: String? = this.effectNames,
        contextDescription: CharSequence? = this.contextDescription,
        description: WallpaperDescription = this.description,
        supportsMultipleEngines: Boolean = this.supportsMultipleEngines,
    ) =
        LiveWallpaperData(
            groupName,
            systemWallpaperInfo,
            isTitleVisible,
            isApplied,
            isEffectWallpaper,
            effectNames,
            contextDescription,
            description,
            supportsMultipleEngines,
        )
}
