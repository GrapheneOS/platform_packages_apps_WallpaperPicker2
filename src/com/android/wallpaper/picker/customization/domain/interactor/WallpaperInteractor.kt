/*
 * Copyright (C) 2023 The Android Open Source Project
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
 *
 */

package com.android.wallpaper.picker.customization.domain.interactor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.stats.style.StyleEnums
import android.util.Log
import com.android.wallpaper.asset.Asset
import com.android.wallpaper.config.DirectSetWallpaperUtils
import com.android.wallpaper.model.Screen
import com.android.wallpaper.module.logging.UserEventLogger.SetWallpaperEntryPoint
import com.android.wallpaper.picker.customization.data.repository.WallpaperRepository
import com.android.wallpaper.picker.customization.shared.model.LegacyRecentWallpaperModel
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.LiveWallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.StaticWallpaperModel
import com.android.wallpaper.picker.preview.shared.model.FullPreviewCropModel
import com.android.wallpaper.util.decodeBitmap
import com.android.wallpaper.util.decodeRawDimensions
import com.android.wallpaper.util.wallpaperconnection.HeadlessWallpaperConnector
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Handles business logic for wallpaper-related use-cases. */
@Singleton
class WallpaperInteractor
@Inject
constructor(
    private val repository: WallpaperRepository,
    private val directSetWallpaperUtils: DirectSetWallpaperUtils,
    private val headlessWallpaperConnector: HeadlessWallpaperConnector,
    @ApplicationContext private val context: Context,
) {
    val areRecentsAvailable: Boolean = repository.areRecentsAvailable
    val maxOptions = repository.maxOptions

    /** Returns a flow that is updated whenever the wallpaper has been updated */
    fun wallpaperUpdateEvents(screen: Screen): Flow<LegacyRecentWallpaperModel?> {
        return when (screen) {
            Screen.LOCK_SCREEN ->
                previews(WallpaperDestination.LOCK, 1).map { recentWallpapers ->
                    if (recentWallpapers.isEmpty()) null else recentWallpapers[0]
                }
            Screen.HOME_SCREEN ->
                previews(WallpaperDestination.HOME, 1).map { recentWallpapers ->
                    if (recentWallpapers.isEmpty()) null else recentWallpapers[0]
                }
        }
    }

    /** Returns the ID of the currently-selected wallpaper. */
    fun selectedWallpaperId(destination: WallpaperDestination): StateFlow<String> {
        return repository.selectedWallpaperId(destination = destination)
    }

    /**
     * Returns the ID of the wallpaper that is in the process of becoming the selected wallpaper or
     * `null` if no such transaction is currently taking place.
     */
    fun selectingWallpaperId(destination: WallpaperDestination): Flow<String?> {
        return repository.selectingWallpaperId.map { it[destination] }
    }

    /** This is true when a wallpaper is selected but not yet set to the System. */
    fun isSelectingWallpaper(destination: WallpaperDestination): Flow<Boolean> {
        return selectingWallpaperId(destination).distinctUntilChanged().map { it != null }
    }

    /**
     * Lists the [maxResults] most recent wallpapers.
     *
     * The first one is the most recent (current) wallpaper.
     */
    fun previews(
        destination: WallpaperDestination,
        maxResults: Int,
    ): Flow<List<LegacyRecentWallpaperModel>> {
        return repository.recentWallpapers(destination = destination, limit = maxResults).map {
            previews ->
            if (previews.size > maxResults) {
                previews.subList(0, maxResults)
            } else {
                previews
            }
        }
    }

    /** Sets the wallpaper to the one with the given ID. */
    suspend fun setRecentWallpaper(
        @SetWallpaperEntryPoint setWallpaperEntryPoint: Int,
        destination: WallpaperDestination,
        wallpaperId: String,
    ) {
        repository.setRecentWallpaper(
            setWallpaperEntryPoint = setWallpaperEntryPoint,
            destination = destination,
            wallpaperId = wallpaperId,
        )
    }

    /** Returns a thumbnail for the wallpaper with the given ID and destination. */
    suspend fun loadThumbnail(
        wallpaperId: String,
        lastUpdatedTimestamp: Long,
        destination: WallpaperDestination,
    ): Bitmap? {
        return repository.loadThumbnail(
            wallpaperId = wallpaperId,
            lastUpdatedTimestamp = lastUpdatedTimestamp,
            destination = destination,
        )
    }

    suspend fun setStaticWallpaper(
        @SetWallpaperEntryPoint setWallpaperEntryPoint: Int,
        destination: WallpaperDestination,
        wallpaperModel: StaticWallpaperModel,
        bitmap: Bitmap,
        wallpaperSize: Point,
        asset: Asset,
        fullPreviewCropModels: Map<Point, FullPreviewCropModel>? = null,
    ) {
        repository.setStaticWallpaper(
            setWallpaperEntryPoint = setWallpaperEntryPoint,
            destination = destination,
            wallpaperModel = wallpaperModel,
            bitmap = bitmap,
            wallpaperSize = wallpaperSize,
            asset = asset,
            fullPreviewCropModels = fullPreviewCropModels,
        )
    }

    suspend fun setWallpaperDirectly(wallpaperModel: WallpaperModel): Boolean {
        if (
            !directSetWallpaperUtils.isDirectSetEnabled(context) ||
                !directSetWallpaperUtils.shouldDirectSet(wallpaperModel)
        ) {
            Log.e(
                TAG,
                "Unexpected call to setWallpaperDirectly: direct set is disabled or not allowed.",
            )
            return false
        }
        return try {
            when (wallpaperModel) {
                is LiveWallpaperModel -> {
                    val description =
                        headlessWallpaperConnector.applyWallpaper(
                            wallpaperModel,
                            WallpaperDestination.BOTH,
                        )
                    if (description == null) {
                        Log.e(
                            TAG,
                            "Failed to retrieve wallpaper description from headless connector.",
                        )
                        return false
                    }

                    val sourceLiveData = wallpaperModel.liveWallpaperData
                    val updatedLiveData = sourceLiveData.copy(description = description)
                    val updatedWallpaperModel =
                        wallpaperModel.copy(liveWallpaperData = updatedLiveData)

                    repository.setLiveWallpaper(
                        setWallpaperEntryPoint = StyleEnums.SET_WALLPAPER_ENTRY_POINT_UNSPECIFIED,
                        destination = WallpaperDestination.BOTH,
                        wallpaperModel = updatedWallpaperModel,
                    )
                    true
                }
                is StaticWallpaperModel -> {
                    val asset = wallpaperModel.staticWallpaperData.asset
                    val dimensions =
                        runCatching { asset.decodeRawDimensions() }
                            .getOrElse { e ->
                                Log.e(TAG, "Failed decoding dimensions", e)
                                null
                            } ?: return false
                    val bitmap =
                        runCatching { asset.decodeBitmap(dimensions) }
                            .getOrElse { e ->
                                Log.e(TAG, "Failed decoding bitmap", e)
                                null
                            } ?: return false

                    repository.setStaticWallpaper(
                        setWallpaperEntryPoint = StyleEnums.SET_WALLPAPER_ENTRY_POINT_UNSPECIFIED,
                        destination = WallpaperDestination.BOTH,
                        wallpaperModel = wallpaperModel,
                        bitmap = bitmap,
                        wallpaperSize = dimensions,
                        asset = asset,
                        fullPreviewCropModels = null,
                    )
                    true
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to set wallpaper directly", e)
            false
        } catch (e: SecurityException) {
            Log.e(TAG, "Failed to set wallpaper directly", e)
            false
        }
    }

    companion object {
        private const val TAG = "WallpaperInteractor"
    }
}
