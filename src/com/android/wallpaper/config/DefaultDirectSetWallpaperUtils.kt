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
package com.android.wallpaper.config

import android.content.Context
import com.android.wallpaper.picker.data.WallpaperModel
import javax.inject.Inject
import javax.inject.Singleton

/** Default implementation of [DirectSetWallpaperUtils] that disallows all packages by default. */
@Singleton
class DefaultDirectSetWallpaperUtils @Inject constructor() : DirectSetWallpaperUtils {
    override fun shouldDirectSet(wallpaperModel: WallpaperModel): Boolean = false

    override fun isDirectSetEnabled(context: Context): Boolean = false
}
