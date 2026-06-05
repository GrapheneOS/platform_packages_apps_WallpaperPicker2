/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.wallpaper.picker.wallpapers.domain.interactor

import android.content.Context
import android.stats.style.StyleEnums
import android.util.Log
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.picker.customization.data.repository.WallpaperRepository
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.LiveWallpaperModel
import com.android.wallpaper.picker.wallpapers.data.repository.CategoryWallpapersRepository
import com.android.wallpaper.util.decodeBitmap
import com.android.wallpaper.util.decodeRawDimensions
import com.android.wallpaper.util.wallpaperconnection.HeadlessWallpaperConnector
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** This class provides the wallpaper related [Flow] data for the selected [CategoryModel] */
@Singleton
class DefaultCategoryWallpapersInteractor
@Inject
constructor(
    private val categoryWallpapersRepository: CategoryWallpapersRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val headlessWallpaperConnector: HeadlessWallpaperConnector,
    private val baseFlags: BaseFlags,
    @ApplicationContext private val context: Context,
) : CategoryWallpapersInteractor {
    override val selectedCategoryWallpapers: StateFlow<List<WallpaperModel>>
        get() = categoryWallpapersRepository.selectedCategoryWallpapers

    override val categoryTitle: Flow<String>
        get() =
            categoryWallpapersRepository.selectedCategoryModel.map {
                it?.commonCategoryData?.title ?: ""
            }

    override val isRotationEnabled: Flow<Boolean>
        get() =
            categoryWallpapersRepository.selectedCategoryModel.map {
                (it?.commonCategoryData?.isRotationEnabled == true)
            }

    override val isWallpapersFetching: StateFlow<Boolean>
        get() = categoryWallpapersRepository.isWallpapersFetching

    override fun selectedWallpaperId(destination: WallpaperDestination): Flow<String> {
        return wallpaperRepository.selectedWallpaperId(destination)
    }

    override fun clearSelectedCategory() {
        categoryWallpapersRepository.clearSelectedCategory()
    }

    override fun refreshCategoryWallpapers(collectionId: String) {
        categoryWallpapersRepository.invalidateCache(collectionId)
        categoryWallpapersRepository.refreshWallpapers()
    }

    override suspend fun startRotation(networkPreference: Int) {
        withContext(Dispatchers.IO) {
            categoryWallpapersRepository.startRotation(networkPreference)
        }
    }

    override suspend fun setWallpaperDirectly(wallpaperModel: WallpaperModel): Boolean {
        // Guardrail: This function should only be reached if the desktop streamline
        // feature flag is active and we are showing the desktop UI.
        if (!baseFlags.isDesktopStreamlineEnabled() || !baseFlags.shouldShowDesktopUi(context)) {
            Log.e(
                TAG,
                "Unexpected call to setWallpaperDirectly: desktop streamline is disabled or desktop UI is not shown.",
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

                    wallpaperRepository.setLiveWallpaper(
                        setWallpaperEntryPoint = StyleEnums.SET_WALLPAPER_ENTRY_POINT_UNSPECIFIED,
                        destination = WallpaperDestination.BOTH,
                        wallpaperModel = updatedWallpaperModel,
                    )
                    refreshCategoryWallpapers(wallpaperModel.commonWallpaperData.id.collectionId)
                    true
                }
                is WallpaperModel.StaticWallpaperModel -> {
                    val asset = wallpaperModel.staticWallpaperData.asset
                    val dimensions =
                        asset.decodeRawDimensions()
                            ?: run {
                                Log.e(TAG, "Failed decoding dimensions")
                                return false
                            }
                    val bitmap =
                        asset.decodeBitmap(dimensions)
                            ?: run {
                                Log.e(TAG, "Failed decoding bitmap")
                                return false
                            }

                    wallpaperRepository.setStaticWallpaper(
                        // TODO(b/514524105): Use a proper logging entry point instead of
                        // UNSPECIFIED.
                        setWallpaperEntryPoint = StyleEnums.SET_WALLPAPER_ENTRY_POINT_UNSPECIFIED,
                        destination = WallpaperDestination.BOTH,
                        wallpaperModel = wallpaperModel,
                        bitmap = bitmap,
                        wallpaperSize = dimensions,
                        asset = asset,
                        fullPreviewCropModels = null,
                    )
                    refreshCategoryWallpapers(wallpaperModel.commonWallpaperData.id.collectionId)
                    true
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set wallpaper directly", e)
            false
        }
    }

    companion object {
        private const val TAG = "CategoryWallpapersInteractor"
    }
}
