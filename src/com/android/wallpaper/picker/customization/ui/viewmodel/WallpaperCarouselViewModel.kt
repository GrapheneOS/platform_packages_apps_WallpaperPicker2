/*
 * Copyright (C) 2024 The Android Open Source Project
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

import android.content.Context
import android.content.Intent
import android.stats.style.StyleEnums
import android.stats.style.StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW_SUGGESTED_PHOTOS_HOME_SCREEN
import android.widget.Toast
import com.android.customization.packtheme.ui.viewmodel.PackThemeViewModel
import com.android.wallpaper.R
import com.android.wallpaper.asset.ContentUriAsset
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.config.DirectSetWallpaperUtils
import com.android.wallpaper.model.Screen
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.category.domain.interactor.CreativeCategoryInteractor
import com.android.wallpaper.picker.category.domain.interactor.CuratedPhotosInteractor
import com.android.wallpaper.picker.category.domain.interactor.OnDeviceWallpapersInteractor
import com.android.wallpaper.picker.category.ui.view.SectionCardinality
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.picker.customization.data.content.PromotionUtil
import com.android.wallpaper.picker.customization.domain.interactor.WallpaperInteractor
import com.android.wallpaper.picker.customization.shared.model.CategoryType
import com.android.wallpaper.picker.customization.ui.util.PhotoMediaUtils
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.category.CategoryModel
import com.android.wallpaper.util.WallpaperAppliedStatusChecker
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class WallpaperCarouselViewModel
@AssistedInject
constructor(
    @ApplicationContext private val context: Context,
    packThemeViewModel: PackThemeViewModel,
    private var curatedPhotosInteractor: CuratedPhotosInteractor,
    creativeCategoryInteractor: CreativeCategoryInteractor,
    onDeviceWallpapersInteractor: OnDeviceWallpapersInteractor,
    private val wallpaperAppliedStatusChecker: WallpaperAppliedStatusChecker,
    private val wallpaperInteractor: WallpaperInteractor,
    private val directSetWallpaperUtils: DirectSetWallpaperUtils,
    private val promotionUtil: PromotionUtil,
    @Assisted private val viewModelScope: CoroutineScope,
) {
    private val carouselItemsMinCount =
        context.resources.getInteger(R.integer.wallpaper_carousel_items_min_count)
    private val _navigationEvents = MutableSharedFlow<NavigationEvent>()
    val navigationEvents = _navigationEvents.asSharedFlow()

    private val _isWallpaperApplying = MutableStateFlow(false)
    val isWallpaperApplying: StateFlow<Boolean> = _isWallpaperApplying.asStateFlow()

    fun refreshCuratedPhotos() {
        curatedPhotosInteractor.refreshContent()
    }

    val curatedPhotoCarouselItems: Flow<List<TileViewModel>> =
        combine(
            curatedPhotosInteractor.category.distinctUntilChanged(
                PhotoMediaUtils.distinctPhotosChanged(context)
            ),
            wallpaperInteractor.wallpaperUpdateEvents(Screen.HOME_SCREEN),
        ) { category, _ ->
            category?.categoryModel?.collectionCategoryData?.wallpaperModels?.withIndex()?.map {
                wallpaperModelWithIndex ->
                val staticWallpaperModel =
                    wallpaperModelWithIndex.value as? WallpaperModel.StaticWallpaperModel
                val total = category.categoryModel.collectionCategoryData.wallpaperModels.size
                val isApplied =
                    staticWallpaperModel?.let { wallpaperAppliedStatusChecker.isApplied(it) }
                        ?: false

                TileViewModel(
                    defaultDrawable = null,
                    thumbnailAsset =
                        ContentUriAsset(context, staticWallpaperModel?.imageWallpaperData?.uri),
                    text = category.categoryModel.commonCategoryData.title,
                    showTitle = false,
                    maxCategoriesInRow = SectionCardinality.Single,
                    contentDescription =
                        context.getString(
                            R.string.carousel_content_description_photos,
                            wallpaperModelWithIndex.index + 1,
                            total,
                        ),
                    isApplied = isApplied,
                    onClicked = {
                        onWallpaperSelected(
                            wallpaperModelWithIndex.value,
                            CategoryType.CuratedPhotos,
                            SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW_SUGGESTED_PHOTOS_HOME_SCREEN,
                        )
                    },
                )
            } ?: emptyList()
        }

    /**
     * This [Flow] maps on device [WallpaperModel] to [TileViewModel]. It is consumed by the
     * carousel in the case there is an insufficient number of curated photos
     */
    val defaultWallpapersTileVieModels: Flow<List<TileViewModel>> =
        combine(
            onDeviceWallpapersInteractor.defaultWallpapers.distinctUntilChanged(),
            wallpaperInteractor.wallpaperUpdateEvents(Screen.HOME_SCREEN),
        ) { wallpaperModelList, _ ->
            val totalWallpaperModels = wallpaperModelList.size
            wallpaperModelList.withIndex()?.map { wallpaperModel ->
                val defaultWallpaperContentDescription =
                    if (wallpaperModel.value.commonWallpaperData.title == null) {
                        context.getString(
                            R.string.carousel_content_description_default_wallpapers,
                            wallpaperModel.index + 1,
                            totalWallpaperModels,
                        )
                    } else {
                        wallpaperModel.value.commonWallpaperData.title
                    }
                val staticWallpaperModel =
                    wallpaperModel.value as? WallpaperModel.StaticWallpaperModel
                val isApplied =
                    staticWallpaperModel?.let { wallpaperAppliedStatusChecker.isApplied(it) }
                        ?: false
                TileViewModel(
                    defaultDrawable = null,
                    thumbnailAsset = staticWallpaperModel?.commonWallpaperData?.thumbAsset,
                    text = wallpaperModel.value.commonWallpaperData.title ?: "",
                    showTitle = false,
                    contentDescription = defaultWallpaperContentDescription,
                    maxCategoriesInRow = SectionCardinality.Single,
                    isApplied = isApplied,
                    onClicked = {
                        onWallpaperSelected(
                            wallpaperModel.value,
                            CategoryType.Default,
                            StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
                        )
                    },
                )
            } ?: emptyList()
        }

    /**
     * This [Flow] maps creative categories to [TileViewModel]. This flow is consumed by the
     * carousel in the case there is an insufficient number of curated photos
     */
    val creativeSectionViewModel: Flow<List<TileViewModel>> =
        creativeCategoryInteractor.categories.map { categories ->
            categories
                .map { category ->
                    if (category.collectionCategoryData?.showWallpaperSettingsOnOpen == true)
                        return@map null
                    TileViewModel(
                        defaultDrawable = category.commonCategoryData.thumbnailDrawable,
                        thumbnailAsset = category.collectionCategoryData?.thumbAsset,
                        text = category.commonCategoryData.title,
                        showTitle = true,
                        maxCategoriesInRow = SectionCardinality.Triple,
                        contentDescription = category.commonCategoryData.title,
                        onClicked = {
                            if (
                                category.collectionCategoryData?.isSingleWallpaperCategory == true
                            ) {
                                onWallpaperSelected(
                                    category.collectionCategoryData.wallpaperModels[0],
                                    CategoryType.CreativeCategories,
                                    StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
                                )
                            } else {
                                navigateToWallpaperCollection(
                                    category,
                                    CategoryType.CreativeCategories,
                                )
                            }
                        },
                    )
                }
                .filterNotNull()
        }

    /** This [Flow] maps standalone creative categories to [TileViewModel]. */
    val standaloneSectionViewModel: Flow<List<TileViewModel>> =
        creativeCategoryInteractor.standaloneCategories.map { categories ->
            categories.map { category ->
                TileViewModel(
                    defaultDrawable = category.commonCategoryData?.thumbnailDrawable,
                    thumbnailAsset = category.collectionCategoryData?.thumbAsset,
                    text = category.commonCategoryData.title,
                    showTitle = true,
                    maxCategoriesInRow = SectionCardinality.Triple,
                    onClicked = { navigateToExtendedWallpaperEffects() },
                )
            }
        }

    /**
     * This [Flow] emits the desired [TileViewModel] collection based on the number of individual
     * curated photos, on-device wallpapers and creative wallpapers
     */
    val wallpaperCarouselItems: Flow<List<TileViewModel>> =
        combine(
            curatedPhotoCarouselItems,
            defaultWallpapersTileVieModels,
            creativeSectionViewModel,
            standaloneSectionViewModel,
        ) {
            curatedPhotos: List<TileViewModel>,
            defaultWallpapers: List<TileViewModel>,
            creatives: List<TileViewModel>,
            standAlone: List<TileViewModel> ->
            val creativeCategories =
                if (BaseFlags.get(context).isMagicPortraitEntryPointsEnabled()) {
                    standAlone + creatives
                } else {
                    creatives
                }
            // if more than 3 curated photos return only curated photos
            if (curatedPhotos.size > carouselItemsMinCount) {
                return@combine curatedPhotos
            } else if (creativeCategories.size >= carouselItemsMinCount) {
                // if creatives more or equal to 3 than return only creatives
                return@combine creativeCategories
            } else if (defaultWallpapers.size >= carouselItemsMinCount) {
                // otherwise just return on-device wallpapers
                return@combine defaultWallpapers
            } else {
                return@combine emptyList()
            }
        }

    // This is a data flow of a pair of two creative promotion TileViewModel lists.The first list is
    // the tiles with intent. The second list is the regular tiles.
    private val splitCreativePromotionTiles: Flow<Pair<List<TileViewModel>, List<TileViewModel>>> =
        creativeCategoryInteractor.categories.map { categories ->
            val intentTiles = mutableListOf<TileViewModel>()
            val otherTiles = mutableListOf<TileViewModel>()

            categories.forEach { category ->
                if (category.collectionCategoryData?.showWallpaperSettingsOnOpen == true) {
                    category.collectionCategoryData.wallpaperModels.firstOrNull()?.let { model ->
                        intentTiles.add(
                            TileViewModel(
                                defaultDrawable = category.commonCategoryData.thumbnailDrawable,
                                thumbnailAsset = null,
                                text = category.commonCategoryData.title,
                                maxCategoriesInRow = SectionCardinality.Triple,
                                onClicked = { navigateToIntent(model) },
                            )
                        )
                    }
                } else {
                    otherTiles.add(
                        TileViewModel(
                            defaultDrawable = category.commonCategoryData.thumbnailDrawable,
                            thumbnailAsset = category.collectionCategoryData?.thumbAsset,
                            text = category.commonCategoryData.title,
                            showTitle = true,
                            maxCategoriesInRow = SectionCardinality.Triple,
                            contentDescription = category.commonCategoryData.title,
                            onClicked = {
                                if (
                                    category.collectionCategoryData?.isSingleWallpaperCategory ==
                                        true
                                ) {
                                    onWallpaperSelected(
                                        category.collectionCategoryData.wallpaperModels[0],
                                        CategoryType.CreativeCategories,
                                        StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
                                    )
                                } else {
                                    navigateToWallpaperCollection(
                                        category,
                                        CategoryType.CreativeCategories,
                                    )
                                }
                            },
                        )
                    )
                }
            }
            Pair(intentTiles, otherTiles)
        }

    val wallpaperCarouselPromotionItems: Flow<List<TileViewModel>> =
        combine(
            splitCreativePromotionTiles,
            standaloneSectionViewModel,
            packThemeViewModel.startThemePackActivityIntent,
        ) {
            creatives: Pair<List<TileViewModel>, List<TileViewModel>>,
            standAlone: List<TileViewModel>,
            packThemeIntent: Intent? ->
            val packThemePromotionTileViewModel = packThemeIntent?.let {
                promotionUtil.getPackThemePromotionTile(
                    onTileClicked = {
                        viewModelScope.launch {
                            _navigationEvents.emit(
                                NavigationEvent.NavigateToPackTheme(packThemeIntent)
                            )
                        }
                    }
                )
            }

            val promotionItems: List<TileViewModel> = buildList {
                addAll(creatives.first)
                addAll(
                    promotionUtil.getPromotionTileViewModelList().map {
                        it.copy(
                            onClicked = {
                                it.onClicked?.invoke()
                                viewModelScope.launch {
                                    it.navigationEvent?.let { event ->
                                        _navigationEvents.emit(event)
                                    }
                                }
                            }
                        )
                    }
                )
                packThemePromotionTileViewModel?.let { add(it) }
                if (BaseFlags.get(context).isMagicPortraitEntryPointsEnabled()) {
                    addAll(standAlone)
                }
                addAll(creatives.second)
            }

            if (promotionItems.size >= carouselItemsMinCount) {
                // Only show promotion items when list size is more than carouselItemsMinCount
                return@combine promotionItems
            } else {
                return@combine emptyList()
            }
        }

    /**
     * This [Flow] emits a [Boolean] which signifies whether the suggested photos label should be
     * visible
     */
    val shouldShowSuggestedPhotosLabel: Flow<Boolean> =
        curatedPhotoCarouselItems.map { curatedPhotos: List<TileViewModel> ->
            return@map curatedPhotos.size > carouselItemsMinCount
        }

    private fun navigateToPreviewScreen(
        wallpaperModel: WallpaperModel,
        categoryType: CategoryType,
        @UserEventLogger.SetWallpaperEntryPoint
        setWallpaperEntryPoint: Int = StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
    ) {
        viewModelScope.launch {
            _navigationEvents.emit(
                NavigationEvent.NavigateToPreviewScreen(
                    wallpaperModel = wallpaperModel,
                    categoryType = categoryType,
                    entryPoint = setWallpaperEntryPoint,
                )
            )
        }
    }

    /** Handles wallpaper tile selection for the desktop streamlined experience. */
    private fun onWallpaperSelected(
        wallpaperModel: WallpaperModel,
        categoryType: CategoryType,
        @UserEventLogger.SetWallpaperEntryPoint entryPoint: Int,
    ) {
        viewModelScope.launch {
            if (
                directSetWallpaperUtils.isDirectSetEnabled(context) &&
                    directSetWallpaperUtils.shouldDirectSet(wallpaperModel) &&
                    !wallpaperAppliedStatusChecker.isApplied(wallpaperModel)
            ) {
                // Setting static wallpapers takes time. We will show a status indicating setting is
                // in progress.
                _isWallpaperApplying.value = wallpaperModel is WallpaperModel.StaticWallpaperModel
                try {
                    val success = wallpaperInteractor.setWallpaperDirectly(wallpaperModel)
                    if (success) {
                        Toast.makeText(
                                context,
                                R.string.wallpaper_set_successfully_message,
                                Toast.LENGTH_SHORT,
                            )
                            .show()
                    } else {
                        Toast.makeText(
                                context,
                                R.string.set_wallpaper_error_message,
                                Toast.LENGTH_SHORT,
                            )
                            .show()
                    }
                } finally {
                    _isWallpaperApplying.value = false
                }
            } else {
                navigateToPreviewScreen(wallpaperModel, categoryType, entryPoint)
            }
        }
    }

    private fun navigateToWallpaperCollection(
        categoryModel: CategoryModel,
        categoryType: CategoryType,
    ) {
        viewModelScope.launch {
            _navigationEvents.emit(
                NavigationEvent.NavigateToWallpaperCollection(categoryModel, categoryType)
            )
        }
    }

    private fun navigateToExtendedWallpaperEffects() {
        viewModelScope.launch {
            _navigationEvents.emit(NavigationEvent.NavigateToExtendedWallpaperEffects(null))
        }
    }

    private fun navigateToIntent(wallpaperModel: WallpaperModel) {
        viewModelScope.launch {
            _navigationEvents.emit(NavigationEvent.NavigateToIntent(wallpaperModel))
        }
    }

    @ViewModelScoped
    @AssistedFactory
    interface Factory {
        fun create(viewModelScope: CoroutineScope): WallpaperCarouselViewModel
    }
}
