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

package com.android.wallpaper.util

import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.Context
import android.text.TextUtils
import com.android.wallpaper.module.WallpaperPreferences
import com.android.wallpaper.picker.data.Destination
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.LiveWallpaperModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Helper class to dynamically check the applied status and destination of wallpapers. */
@Singleton
class WallpaperAppliedStatusChecker
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val wallpaperPreferences: WallpaperPreferences,
) {
    private val wallpaperManager = WallpaperManager.getInstance(context)

    fun getDestination(wallpaperModel: WallpaperModel): Destination {
        return if (wallpaperModel is LiveWallpaperModel) {
            val currentHomeWallpaper = wallpaperManager.getWallpaperInfo(FLAG_SYSTEM)
            val currentLockWallpaper = wallpaperManager.getWallpaperInfo(FLAG_LOCK)
            val component = wallpaperModel.liveWallpaperData.systemWallpaperInfo
            val serviceName = component.serviceName
            val isServiceAppliedToHome =
                currentHomeWallpaper != null &&
                    TextUtils.equals(currentHomeWallpaper.serviceName, serviceName)
            val isServiceAppliedToLock =
                currentLockWallpaper != null &&
                    TextUtils.equals(currentLockWallpaper.serviceName, serviceName)

            val isCreative = wallpaperModel.creativeWallpaperData != null
            val isCurrent = wallpaperModel.creativeWallpaperData?.isCurrent ?: false

            val isAppliedToHome =
                if (isCreative) isServiceAppliedToHome && isCurrent else isServiceAppliedToHome
            val isAppliedToLock =
                if (isCreative) isServiceAppliedToLock && isCurrent else isServiceAppliedToLock

            when {
                isAppliedToHome && isAppliedToLock -> Destination.APPLIED_TO_SYSTEM_LOCK
                isAppliedToHome -> Destination.APPLIED_TO_SYSTEM
                isAppliedToLock -> Destination.APPLIED_TO_LOCK
                else -> Destination.NOT_APPLIED
            }
        } else {
            val activeHomeId = getActiveHomeWallpaperId()
            val activeLockId = getActiveLockWallpaperId()
            val uniqueId = wallpaperModel.commonWallpaperData.id.uniqueId
            val isAppliedToHome = activeHomeId != null && activeHomeId == uniqueId
            val isAppliedToLock = activeLockId != null && activeLockId == uniqueId

            when {
                isAppliedToHome && isAppliedToLock -> Destination.APPLIED_TO_SYSTEM_LOCK
                isAppliedToHome -> Destination.APPLIED_TO_SYSTEM
                isAppliedToLock -> Destination.APPLIED_TO_LOCK
                else -> Destination.NOT_APPLIED
            }
        }
    }

    fun isApplied(wallpaperModel: WallpaperModel): Boolean {
        return getDestination(wallpaperModel) != Destination.NOT_APPLIED
    }

    private fun getActiveHomeWallpaperId(): String? {
        val wallpaperInfo = wallpaperManager.getWallpaperInfo(FLAG_SYSTEM)
        return wallpaperInfo?.serviceName ?: wallpaperPreferences.getHomeWallpaperRemoteId()
    }

    private fun getActiveLockWallpaperId(): String? {
        val isLockWallpaperApplied = wallpaperManager.getWallpaperId(FLAG_LOCK) >= 0
        if (!isLockWallpaperApplied) return null
        val wallpaperInfo = wallpaperManager.getWallpaperInfo(FLAG_LOCK)
        return wallpaperInfo?.serviceName ?: wallpaperPreferences.getLockWallpaperRemoteId()
    }
}
