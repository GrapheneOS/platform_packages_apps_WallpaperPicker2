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

package com.android.wallpaper.picker.category.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ResolveInfo
import android.service.wallpaper.WallpaperService
import android.stats.style.StyleEnums
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.wallpaper.R
import com.android.wallpaper.asset.ContentUriAsset
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.config.DirectSetWallpaperUtils
import com.android.wallpaper.model.Screen
import com.android.wallpaper.module.PackageStatusNotifier
import com.android.wallpaper.module.PackageStatusNotifier.PackageStatus
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.broadcast.BroadcastDispatcher
import com.android.wallpaper.picker.category.domain.interactor.CategoriesLoadingStatusInteractor
import com.android.wallpaper.picker.category.domain.interactor.CategoryInteractor
import com.android.wallpaper.picker.category.domain.interactor.CreativeCategoryInteractor
import com.android.wallpaper.picker.category.domain.interactor.CuratedPhotosInteractor
import com.android.wallpaper.picker.category.domain.interactor.MyPhotosInteractor
import com.android.wallpaper.picker.category.domain.interactor.ThirdPartyCategoryInteractor
import com.android.wallpaper.picker.category.ui.view.SectionCardinality
import com.android.wallpaper.picker.customization.domain.interactor.WallpaperInteractor
import com.android.wallpaper.picker.customization.shared.model.CategoryType
import com.android.wallpaper.picker.customization.ui.util.PhotoMediaUtils
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.category.CategoryModel
import com.android.wallpaper.picker.di.modules.BackgroundDispatcher
import com.android.wallpaper.picker.network.domain.NetworkStatusInteractor
import com.android.wallpaper.picker.wallpapers.domain.interactor.CategoryWallpapersInteractor
import com.android.wallpaper.util.WallpaperAppliedStatusChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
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

/** Top level [ViewModel] for the categories screen */
@HiltViewModel
class CategoriesViewModel
@Inject
constructor(
    private val singleCategoryInteractor: CategoryInteractor,
    private val creativeCategoryInteractor: CreativeCategoryInteractor,
    private val curatedPhotosInteractor: CuratedPhotosInteractor,
    private val myPhotosInteractor: MyPhotosInteractor,
    private val thirdPartyCategoryInteractor: ThirdPartyCategoryInteractor,
    private val categoryWallpapersInteractor: CategoryWallpapersInteractor,
    loadindStatusInteractor: CategoriesLoadingStatusInteractor,
    networkStatusInteractor: NetworkStatusInteractor,
    private val packageStatusNotifier: PackageStatusNotifier,
    @ApplicationContext private val context: Context,
    private val broadcastDispatcher: BroadcastDispatcher,
    @BackgroundDispatcher private val bgScope: CoroutineScope,
    private val wallpaperInteractor: WallpaperInteractor,
    private val directSetWallpaperUtils: DirectSetWallpaperUtils,
    private val wallpaperAppliedStatusChecker: WallpaperAppliedStatusChecker,
) : ViewModel() {

    private val _navigationEvents = MutableSharedFlow<NavigationEvent>()
    val navigationEvents = _navigationEvents.asSharedFlow()

    private val _isWallpaperApplying = MutableStateFlow(false)
    val isWallpaperApplying: StateFlow<Boolean> = _isWallpaperApplying.asStateFlow()

    // Calling this method ensures that we are able to trigger loading of categories when user
    // enters the picker main page.
    fun initialize() {
        Log.i(TAG, "Initializing Categories!")
        // Fetch delayed categories
        bgScope.launch { singleCategoryInteractor.fetchDelayedCategories() }
    }

    init {
        registerLiveWallpaperReceiver()
        registerThirdPartyWallpaperCategories()
        if (BaseFlags.get(context).isPackThemeEnabled()) {
            refetchPackThemeCategoryReceiver()
        }
        registerLocaleChangeReceiver()
    }

    fun registerLocaleChangeReceiver() {
        val localeChangeReceiver =
            broadcastDispatcher.broadcastFlow(IntentFilter(Intent.ACTION_LOCALE_CHANGED))

        bgScope.launch {
            localeChangeReceiver.collect {
                singleCategoryInteractor.refreshDueToLocaleChange()
                categoryWallpapersInteractor.refreshCategoryWallpapers("")
            }
        }
    }

    fun refetchPackThemeCategoryReceiver() {
        val refetchCategoryReceiver =
            broadcastDispatcher.broadcastFlow(IntentFilter(REFETCH_PACK_THEME_CATEGORY_ACTION)) {
                _,
                _ ->
            }

        bgScope.launch {
            refetchCategoryReceiver.collect {
                categoryWallpapersInteractor.refreshCategoryWallpapers("")
                creativeCategoryInteractor.updatePackThemeCategory()
            }
        }
    }

    // TODO: b/379138560: Add tests for this method and method below
    private fun registerLiveWallpaperReceiver() {
        packageStatusNotifier.addListener(
            { packageName, status ->
                if (packageName != null) {
                    updateLiveWallpapersCategories(packageName, status)
                }
            },
            WallpaperService.SERVICE_INTERFACE,
        )
    }

    private fun registerThirdPartyWallpaperCategories() {
        packageStatusNotifier.addListener(
            { packageName, status ->
                if (packageName != null) {
                    updateThirdPartyAppCategories(packageName, status)
                }
            },
            Intent.ACTION_SET_WALLPAPER,
        )
    }

    fun refreshCuratedPhotos() {
        curatedPhotosInteractor.refreshContent()
    }

    private fun updateLiveWallpapersCategories(packageName: String, @PackageStatus status: Int) {
        refreshThirdPartyLiveWallpaperCategories()
    }

    private fun updateThirdPartyAppCategories(packageName: String, @PackageStatus status: Int) {
        refreshThirdPartyCategories()
    }

    private fun refreshThirdPartyLiveWallpaperCategories() {
        singleCategoryInteractor.refreshThirdPartyLiveWallpaperCategories()
    }

    private fun refreshThirdPartyCategories() {
        thirdPartyCategoryInteractor.refreshThirdPartyAppCategories()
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

    private fun navigateToPreviewScreen(
        wallpaperModel: WallpaperModel,
        categoryType: CategoryType,
        @UserEventLogger.SetWallpaperEntryPoint
        setWallpaperEntryPoint: Int = StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
    ) {
        viewModelScope.launch {
            _navigationEvents.emit(
                NavigationEvent.NavigateToPreviewScreen(
                    wallpaperModel,
                    categoryType,
                    setWallpaperEntryPoint,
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

    private fun handleCategorySelection(category: CategoryModel, categoryType: CategoryType) {
        val baseFlags = BaseFlags.get(context)
        if (baseFlags.shouldShowDesktopUi(context) && baseFlags.isDesktopStreamlineEnabled()) {
            navigateToWallpaperCollection(category, categoryType)
        } else if (category.collectionCategoryData?.isSingleWallpaperCategory == true) {
            navigateToPreviewScreen(
                category.collectionCategoryData.wallpaperModels[0],
                categoryType,
            )
        } else {
            navigateToWallpaperCollection(category, categoryType)
        }
    }

    private fun navigateToPhotosPicker(wallpaperModel: WallpaperModel?) {
        viewModelScope.launch {
            _navigationEvents.emit(NavigationEvent.NavigateToPhotosPicker(wallpaperModel))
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

    private fun navigateToThirdPartyApp(resolveInfo: ResolveInfo) {
        viewModelScope.launch {
            _navigationEvents.emit(NavigationEvent.NavigateToThirdParty(resolveInfo))
        }
    }

    val categoryModelListDifferentiator =
        { oldList: List<CategoryModel>, newList: List<CategoryModel> ->
            if (oldList.size != newList.size) {
                false
            } else {
                oldList.containsAll(newList)
            }
        }

    /**
     * This section is only for third party category apps, and not third party live wallpaper
     * category apps which are handled as part of default category sections.
     */
    private val thirdPartyCategorySections: Flow<List<SectionViewModel>> =
        thirdPartyCategoryInteractor.categories
            .distinctUntilChanged { old, new -> categoryModelListDifferentiator(old, new) }
            .map { categories ->
                return@map categories.map { category ->
                    SectionViewModel(
                        tileViewModels =
                            listOf(
                                TileViewModel(
                                    defaultDrawable =
                                        category.thirdPartyCategoryData?.defaultDrawable,
                                    thumbnailAsset = null,
                                    overlayIcon = category.commonCategoryData.overlayIcon,
                                    text = category.commonCategoryData.title,
                                    onClicked = {
                                        category.thirdPartyCategoryData?.resolveInfo?.let {
                                            navigateToThirdPartyApp(it)
                                        }
                                    },
                                )
                            ),
                        columnCount = 1,
                        sectionTitle = null,
                    )
                }
            }

    private val defaultCategorySections: Flow<List<SectionViewModel>> =
        singleCategoryInteractor.categories
            .distinctUntilChanged { old, new -> categoryModelListDifferentiator(old, new) }
            .map { categories ->
                return@map categories.map { category ->
                    SectionViewModel(
                        tileViewModels =
                            listOf(
                                TileViewModel(
                                    defaultDrawable = null,
                                    thumbnailAsset = category.collectionCategoryData?.thumbAsset,
                                    overlayIcon = category.commonCategoryData.overlayIcon,
                                    text = category.commonCategoryData.title,
                                    onClicked = {
                                        handleCategorySelection(
                                            category,
                                            CategoryType.DefaultCategories,
                                        )
                                    },
                                )
                            ),
                        columnCount = 1,
                        sectionTitle = null,
                    )
                }
            }

    private val individualSectionViewModels: Flow<List<SectionViewModel>> =
        combine(defaultCategorySections, thirdPartyCategorySections) { list1, list2 ->
            listOf(
                SectionViewModel(
                    tileViewModels = listOf(),
                    columnCount = context.resources.getInteger(R.integer.category_span_count),
                    sectionTitle = context.getString(R.string.categories_collection_label),
                )
            ) + list1 + list2
        }

    private val standaloneCreativeSectionViewModel: Flow<SectionViewModel?> =
        creativeCategoryInteractor.standaloneCategories
            .distinctUntilChanged { old, new -> categoryModelListDifferentiator(old, new) }
            .map { categories ->
                val tiles = categories.map { category ->
                    TileViewModel(
                        defaultDrawable = category.commonCategoryData.thumbnailDrawable,
                        thumbnailAsset = category.collectionCategoryData?.thumbAsset,
                        overlayIcon = category.commonCategoryData.overlayIcon,
                        text = category.commonCategoryData.title,
                        maxCategoriesInRow = SectionCardinality.Single,
                        onClicked = { navigateToExtendedWallpaperEffects() },
                    )
                }

                if (tiles.isEmpty()) {
                    return@map null
                }
                return@map SectionViewModel(
                    tileViewModels = tiles,
                    columnCount = context.resources.getInteger(R.integer.category_span_count),
                    sectionTitle = context.getString(R.string.wallpaper_studio_title),
                )
            }

    private val creativeSectionViewModel: Flow<SectionViewModel?> =
        combine(
            creativeCategoryInteractor.categories.distinctUntilChanged { old, new ->
                categoryModelListDifferentiator(old, new)
            },
            creativeCategoryInteractor.standaloneCategories.distinctUntilChanged { old, new ->
                categoryModelListDifferentiator(old, new)
            },
        ) { categories, standaloneCategories ->
            val tiles =
                categories
                    .map { category ->
                        if (category.collectionCategoryData?.showWallpaperSettingsOnOpen == true) {
                            val model =
                                category.collectionCategoryData.wallpaperModels.firstOrNull()
                                    ?: return@map null
                            TileViewModel(
                                defaultDrawable = category.commonCategoryData.thumbnailDrawable,
                                thumbnailAsset = null,
                                overlayIcon = category.commonCategoryData.overlayIcon,
                                text = category.commonCategoryData.title,
                                maxCategoriesInRow = SectionCardinality.Triple,
                                onClicked = { navigateToIntent(model) },
                            )
                        } else {
                            TileViewModel(
                                defaultDrawable = null,
                                thumbnailAsset = category.collectionCategoryData?.thumbAsset,
                                overlayIcon = category.commonCategoryData.overlayIcon,
                                text = category.commonCategoryData.title,
                                maxCategoriesInRow = SectionCardinality.Triple,
                                onClicked = {
                                    handleCategorySelection(
                                        category,
                                        CategoryType.CreativeCategories,
                                    )
                                },
                            )
                        }
                    }
                    .filterNotNull()

            if (tiles.isEmpty()) {
                return@combine null
            }
            return@combine SectionViewModel(
                tileViewModels = tiles,
                columnCount = context.resources.getInteger(R.integer.category_span_count),
                sectionTitle =
                    if (standaloneCategories.isEmpty()) {
                        context.getString(R.string.wallpaper_studio_title)
                    } else {
                        null
                    },
            )
        }

    private val myPhotosSectionViewModel: Flow<SectionViewModel> =
        combine(
            curatedPhotosInteractor.category.distinctUntilChanged(
                PhotoMediaUtils.distinctPhotosChanged(context)
            ),
            wallpaperInteractor.wallpaperUpdateEvents(Screen.HOME_SCREEN),
            isWallpaperApplying,
        ) { category, _, isApplying ->
            val tileViewModels =
                category
                    ?.categoryModel
                    ?.collectionCategoryData
                    ?.wallpaperModels
                    ?.withIndex()
                    ?.map { wallpaperModel ->
                        val staticWallpaperModel =
                            wallpaperModel.value as? WallpaperModel.StaticWallpaperModel
                        val total =
                            category.categoryModel.collectionCategoryData.wallpaperModels.size
                        val isApplied =
                            staticWallpaperModel?.let {
                                wallpaperAppliedStatusChecker.isApplied(it)
                            } ?: false

                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset =
                                ContentUriAsset(
                                    context,
                                    staticWallpaperModel?.imageWallpaperData?.uri,
                                ),
                            overlayIcon = category.categoryModel.commonCategoryData.overlayIcon,
                            text = category.categoryModel.commonCategoryData.title,
                            maxCategoriesInRow = SectionCardinality.Single,
                            contentDescription =
                                context.getString(
                                    R.string.carousel_content_description_photos,
                                    wallpaperModel.index + 1,
                                    total,
                                ),
                            isApplied = isApplied,
                            onClicked = {
                                onWallpaperSelected(
                                    wallpaperModel.value,
                                    CategoryType.MyPhotosCategories,
                                    StyleEnums
                                        .SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW_SUGGESTED_PHOTOS_CATEGORY_SCREEN,
                                )
                            },
                        )
                    } ?: emptyList()

            val isSuggestedPhotoCarouselVisible = tileViewModels.size >= 3
            PhotosViewModel(
                tileViewModels = tileViewModels,
                columnCount = context.resources.getInteger(R.integer.category_span_count),
                sectionTitle = context.getString(R.string.choose_a_curated_photo_section_title),
                displayType = DisplayType.Carousel,
                status = category?.status,
                isDismissed = curatedPhotosInteractor.dismissBanner.value,
                pendingIntent = category?.pendingIntent,
                isSuggestedPhotoCarouselVisible = isSuggestedPhotoCarouselVisible,
                isWallpaperApplying = isApplying,
            ) {
                navigateToPhotosPicker(null)
            }
        }

    // The ordering of addition of viewModels here decides the final ordering how sections would
    // appear in the categories page.
    // TODO (b/406526975): Improve the ordering of sections based on priority values instead
    //  of relying on order of addition here.
    val sections: Flow<List<SectionViewModel>> =
        combine(
            individualSectionViewModels,
            creativeSectionViewModel,
            myPhotosSectionViewModel,
            standaloneCreativeSectionViewModel,
        ) { individualViewModels, creativeViewModel, myPhotosViewModel, standaloneCreativeViewModel
            ->
            buildList {
                add(myPhotosViewModel)
                if (BaseFlags.get(context).isMagicPortraitEntryPointsEnabled()) {
                    standaloneCreativeViewModel?.let { add(it) }
                }
                creativeViewModel?.let { add(it) }
                addAll(individualViewModels)
            }
        }

    val isLoading: Flow<Boolean> = loadindStatusInteractor.isLoading

    /** A [Flow] to indicate when the network status has been made enabled */
    val isConnectionObtained: Flow<Boolean> =
        networkStatusInteractor.isConnectionObtained.map { status ->
            return@map status
        }

    /**
     * A [Flow] whether the categories should be updated
     * 1. when network gets connected and network categories are cached, there should be no refresh
     *    when first entering the categories page
     * 2. when network gets connected and network categories are not cached, there should be a
     *    refresh when entering the categories page
     * 3. when network gets disconnected and network categories are cached, there should be a
     *    refresh (purge)
     * 4. when network gets disconnected and network categories are not cached, then no-op when
     *    entering the categories page
     */
    val shouldRefreshCategories: Flow<Boolean> =
        combine(
            networkStatusInteractor.isConnectionObtained,
            singleCategoryInteractor.isNetworkCategoriesNotEmpty,
        ) { isConnected, isCategoriesCached ->
            // if there is connection and empty cache, then refetch
            if (isConnected) {
                if (!isCategoriesCached) {
                    // if categories are not cached then we load them
                    return@combine true
                } else {
                    // if categories are already cached, then no need to refresh
                    return@combine false
                }
            } else { // not connected
                if (isCategoriesCached) {
                    // if no connection and categories are cached we need to purge them
                    return@combine true
                } else {
                    // if no connection and no categories in cache, then no-op
                    return@combine false
                }
            }
        }

    /** This method sets whether the banner is dismissed by the user. */
    fun setBannerDismissed(dismissed: Boolean) {
        curatedPhotosInteractor.setBannerDismissed(dismissed)
    }

    /** This method updates network categories */
    fun refreshNetworkCategories() {
        singleCategoryInteractor.refreshNetworkCategories()
    }

    /** This method updates the photos category */
    fun updateMyPhotosCategory() {
        myPhotosInteractor.updateMyPhotos()
    }

    /** This method updates the specified category */
    fun refreshCategory() {
        // update creative categories at this time only
        creativeCategoryInteractor.updateCreativeCategories()
    }

    enum class DisplayType {
        Carousel,
        Default,
    }

    sealed class NavigationEvent {
        data class NavigateToWallpaperCollection(
            val categoryModel: CategoryModel,
            val categoryType: CategoryType,
        ) : NavigationEvent()

        data class NavigateToPreviewScreen(
            val wallpaperModel: WallpaperModel,
            val categoryType: CategoryType,
            val entryPoint: Int,
        ) : NavigationEvent()

        data class NavigateToPhotosPicker(val wallpaperModel: WallpaperModel?) : NavigationEvent()

        data class NavigateToThirdParty(val resolveInfo: ResolveInfo) : NavigationEvent()

        data class NavigateToExtendedWallpaperEffects(val wallpaperModel: WallpaperModel?) :
            NavigationEvent()

        data class NavigateToIntent(val wallpaperModel: WallpaperModel) : NavigationEvent()
    }

    companion object {
        private const val TAG = "CategoriesViewModel"
        private const val REFETCH_PACK_THEME_CATEGORY_ACTION =
            "com.google.android.apps.wallpaper.action.REFETCH_PACK_THEME_CATEGORY_ACTION"
        const val PREVIEW_LIVE_WALLPAPER_REQUEST_CODE: Int = 4
        const val PREVIEW_WALLPAPER_REQUEST_CODE: Int = 1
    }
}
