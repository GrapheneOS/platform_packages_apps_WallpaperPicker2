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

package com.android.wallpaper.picker.customization.ui.binder

import android.content.Intent
import android.content.res.ColorStateList
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.RecyclerView
import com.android.customization.picker.icon.shared.model.IconStyle
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.Screen
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.category.ui.view.adapter.CuratedPhotosAdapter
import com.android.wallpaper.picker.category.ui.view.adapter.LoadingAnimationAdapter
import com.android.wallpaper.picker.customization.shared.model.CategoryType
import com.android.wallpaper.picker.customization.ui.binder.WallpaperPickerEntryBinder.bindWallpaperCarouselDesktop
import com.android.wallpaper.picker.customization.ui.compose.desktop.WallpaperCarouselDesktop
import com.android.wallpaper.picker.customization.ui.view.WallpaperPickerEntry
import com.android.wallpaper.picker.customization.ui.view.listener.CarouselHorizontalScrollEnforcer
import com.android.wallpaper.picker.customization.ui.view.listener.WallpaperTitleScrollListener
import com.android.wallpaper.picker.customization.ui.viewmodel.ColorUpdateViewModel
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationPickerViewModel2
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToClockEditor
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToExtendedWallpaperEffects
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToIconStyle
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToIntent
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToPackTheme
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToPreviewScreen
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToWallpaperCollection
import com.android.wallpaper.picker.customization.ui.viewmodel.WallpaperCarouselViewModel
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.category.CategoryModel
import com.android.wallpaper.util.CuratedPhotosTimeUtil
import com.google.android.material.carousel.CarouselLayoutManager
import com.google.android.material.carousel.CarouselSnapHelper
import kotlinx.coroutines.launch

/**
 * This binder binds the carousel view with the view model. The carousel view can be used as
 * suggested photos, as well as the promo thumbnails that bring users to the new features.
 */
object WallpaperPickerEntryBinder {

    private class CustomScrollableCarouselLayoutManager : CarouselLayoutManager() {
        private var isScrollable = false

        override fun canScrollHorizontally(): Boolean {
            return if (isScrollable) super.canScrollHorizontally() else false
        }

        override fun canScrollVertically(): Boolean {
            return false
        }

        fun setIsScrollable(isScrollable: Boolean) {
            this.isScrollable = isScrollable
        }
    }

    fun bind(
        view: WallpaperPickerEntry,
        viewModel: CustomizationPickerViewModel2,
        colorUpdateViewModel: ColorUpdateViewModel,
        lifecycleOwner: LifecycleOwner,
        expandPrimaryHeader: () -> Unit,
        navigateToWallpaperCategoriesScreen: (screen: Screen) -> Unit,
        navigateToPreviewScreen:
            ((wallpaperModel: WallpaperModel, setWallpaperEntryPoint: Int) -> Unit)?,
        navigateToWallpaperCollectionScreen:
            ((categoryModel: CategoryModel, categoryType: CategoryType) -> Unit)?,
        navigateToExtendedWallpaperEffects:
            ((defaultSelectedEffect: String?, setWallpaperEntryPoint: Int) -> Unit)?,
        navigateToPackThemeActivity: (intent: Intent) -> Unit,
        navigateToIntent: ((wallpaperModel: WallpaperModel, setWallpaperEntryPoint: Int) -> Unit),
        navigateToIconStyle: (iconStyle: IconStyle) -> Unit,
        navigateToClockEditor: (intent: Intent) -> Unit,
        curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
        userEventLogger: UserEventLogger,
    ) {
        val isPromoUi = BaseFlags.get(view.context).isPromoUi()
        val isOnMainScreen = {
            viewModel.customizationOptionsViewModel.selectedOption.value == null
        }
        val wallpaperCarouselViewModel =
            viewModel.customizationOptionsViewModel.wallpaperCarouselViewModel

        bindNavigationEvents(
            viewModel = wallpaperCarouselViewModel,
            lifecycleOwner = lifecycleOwner,
            navigateToPreviewScreen = navigateToPreviewScreen,
            navigateToWallpaperCollectionScreen = navigateToWallpaperCollectionScreen,
            navigateToExtendedWallpaperEffects = navigateToExtendedWallpaperEffects,
            navigateToPackThemeActivity = navigateToPackThemeActivity,
            navigateToIntent = navigateToIntent,
            navigateToIconStyle = navigateToIconStyle,
            navigateToClockEditor = navigateToClockEditor,
        )

        val shouldShowDesktopUi = BaseFlags.get(view.context).shouldShowDesktopUi(view.context)

        if (shouldShowDesktopUi) {
            bindWallpaperCarouselDesktop(
                wallpaperPickerEntryView = view,
                viewModel = wallpaperCarouselViewModel,
                lifecycleOwner = lifecycleOwner,
                curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                userEventLogger = userEventLogger,
            )
        } else {
            bindWallpaperCarousel(
                wallpaperPickerEntryView = view,
                viewModel = wallpaperCarouselViewModel,
                colorUpdateViewModel = colorUpdateViewModel,
                shouldAnimateColor = isOnMainScreen,
                lifecycleOwner = lifecycleOwner,
                curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                userEventLogger = userEventLogger,
            )

            if (!isPromoUi) {
                view.suggestedPhotosText?.let { suggestedPhotoText ->
                    bindWallpaperPickerEntryLabels(
                        container =
                            view.requireViewById<ConstraintLayout>(
                                R.id.wallpaper_picker_entry_expanded_container
                            ),
                        suggestedPhotosLabel = suggestedPhotoText,
                        viewModel =
                            viewModel.customizationOptionsViewModel.wallpaperCarouselViewModel,
                        lifecycleOwner = lifecycleOwner,
                    )
                }
            }
        }

        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.selectedPreviewScreen.collect { previewScreen ->
                    if (isPromoUi) {
                        view.collapsedButton.setOnClickListener { expandPrimaryHeader.invoke() }
                    } else {
                        view.collapsedButton.setOnClickListener {
                            navigateToWallpaperCategoriesScreen.invoke(previewScreen)
                        }
                        view.moreWallpapersButton?.let { moreWallpapersButton ->
                            moreWallpapersButton.setOnClickListener {
                                navigateToWallpaperCategoriesScreen.invoke(previewScreen)
                            }
                        }
                    }
                }
            }
        }

        ColorUpdateBinder.bind(
            setColor = { color ->
                DrawableCompat.setTint(DrawableCompat.wrap(view.background), color)
            },
            color = colorUpdateViewModel.colorSurfaceBright,
            shouldAnimate = isOnMainScreen,
            lifecycleOwner = lifecycleOwner,
        )

        ColorUpdateBinder.bind(
            setColor = { color ->
                if (!isPromoUi) {
                    view.moreWallpapersButton?.let { moreWallpapersButton ->
                        TextViewCompat.setCompoundDrawableTintList(
                            moreWallpapersButton,
                            ColorStateList.valueOf(color),
                        )
                        moreWallpapersButton.setTextColor(color)
                    }
                }
                TextViewCompat.setCompoundDrawableTintList(
                    view.collapsedButton,
                    ColorStateList.valueOf(color),
                )
                view.collapsedButton.setTextColor(color)
            },
            color = colorUpdateViewModel.colorPrimary,
            shouldAnimate = isOnMainScreen,
            lifecycleOwner = lifecycleOwner,
        )

        if (!isPromoUi) {
            view.moreWallpapersButton?.let { moreWallpapersButton ->
                moreWallpapersButton.background?.let { background ->
                    ColorUpdateBinder.bind(
                        setColor = { color ->
                            DrawableCompat.setTint(DrawableCompat.wrap(background), color)
                        },
                        color = colorUpdateViewModel.colorSurfaceContainer,
                        shouldAnimate = isOnMainScreen,
                        lifecycleOwner = lifecycleOwner,
                    )
                }
            }
        }

        if (!isPromoUi || shouldShowDesktopUi) {
            view.suggestedPhotosText?.let { suggestedPhotosText ->
                ColorUpdateBinder.bind(
                    setColor = { color -> suggestedPhotosText.setTextColor(color) },
                    color = colorUpdateViewModel.colorSecondary,
                    shouldAnimate = isOnMainScreen,
                    lifecycleOwner = lifecycleOwner,
                )
            }
        }
    }

    /**
     * Sets up the RecyclerView's LayoutManager and attaches mode-specific listeners based on
     * whether the application is in desktop mode.
     */
    private fun setupWallpaperCarouselRecyclerView(recyclerView: RecyclerView) {
        if (recyclerView.layoutManager is CustomScrollableCarouselLayoutManager) {
            return
        }

        // Mobile/Tablet mode: Use CustomScrollableCarouselLayoutManager to enable carousel
        // experience.
        recyclerView.layoutManager = CustomScrollableCarouselLayoutManager()
        if (recyclerView.onFlingListener == null) {
            CarouselSnapHelper().attachToRecyclerView(recyclerView)
        }
        val horizontalScrollEnforcer = CarouselHorizontalScrollEnforcer(recyclerView.context)
        recyclerView.addOnScrollListener(horizontalScrollEnforcer)
        recyclerView.addOnItemTouchListener(horizontalScrollEnforcer)
        recyclerView.isNestedScrollingEnabled = false
    }

    private fun bindNavigationEvents(
        viewModel: WallpaperCarouselViewModel,
        lifecycleOwner: LifecycleOwner,
        navigateToPreviewScreen:
            ((wallpaperModel: WallpaperModel, setWallpaperEntryPoint: Int) -> Unit)?,
        navigateToWallpaperCollectionScreen:
            ((categoryModel: CategoryModel, categoryType: CategoryType) -> Unit)?,
        navigateToExtendedWallpaperEffects:
            ((defaultSelectedEffect: String?, setWallpaperEntryPoint: Int) -> Unit)?,
        navigateToPackThemeActivity: (intent: Intent) -> Unit,
        navigateToIntent: ((wallpaperModel: WallpaperModel, setWallpaperEntryPoint: Int) -> Unit),
        navigateToIconStyle: (iconStyle: IconStyle) -> Unit,
        navigateToClockEditor: (intent: Intent) -> Unit,
    ) {
        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Collect and handle navigation events once.
                viewModel.navigationEvents.collect { navigationEvent: NavigationEvent ->
                    when (navigationEvent) {
                        is NavigateToWallpaperCollection -> {
                            navigateToWallpaperCollectionScreen?.invoke(
                                navigationEvent.categoryModel,
                                navigationEvent.categoryType,
                            )
                        }
                        is NavigateToPreviewScreen -> {
                            navigateToPreviewScreen?.invoke(
                                navigationEvent.wallpaperModel,
                                navigationEvent.entryPoint,
                            )
                        }
                        is NavigateToExtendedWallpaperEffects -> {
                            navigateToExtendedWallpaperEffects?.invoke(
                                navigationEvent.defaultSelectedEffect,
                                navigationEvent.setWallpaperEntryPoint,
                            )
                        }
                        is NavigateToPackTheme -> {
                            navigateToPackThemeActivity.invoke(navigationEvent.intent)
                        }
                        is NavigateToIntent -> {
                            navigateToIntent.invoke(
                                navigationEvent.wallpaperModel,
                                navigationEvent.setWallpaperEntryPoint,
                            )
                        }
                        is NavigateToIconStyle -> {
                            navigateToIconStyle.invoke(navigationEvent.iconStyle)
                        }
                        is NavigateToClockEditor -> {
                            navigateToClockEditor.invoke(navigationEvent.intent)
                        }
                    }
                }
            }
        }
    }

    /**
     * Bind wallpaper carousel is only for nondesktop device. For desktop device, see
     * [bindWallpaperCarouselDesktop].
     */
    private fun bindWallpaperCarousel(
        wallpaperPickerEntryView: WallpaperPickerEntry,
        viewModel: WallpaperCarouselViewModel,
        colorUpdateViewModel: ColorUpdateViewModel,
        shouldAnimateColor: () -> Boolean,
        lifecycleOwner: LifecycleOwner,
        curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
        userEventLogger: UserEventLogger,
    ) {
        val isPromoUi = BaseFlags.get(wallpaperPickerEntryView.context).isPromoUi()
        val wallpaperCarousel: RecyclerView = wallpaperPickerEntryView.wallpaperCarousel ?: return

        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    setupWallpaperCarouselRecyclerView(wallpaperCarousel)
                    val itemsFlow =
                        if (isPromoUi) {
                            viewModel.wallpaperCarouselPromotionItems
                        } else {
                            viewModel.wallpaperCarouselItems
                        }

                    if (!isPromoUi) {
                        // When promo UI, there is no wait time to fetch the local promo thumbnails.
                        wallpaperCarousel.adapter =
                            LoadingAnimationAdapter(
                                size = 3,
                                colorUpdateViewModel = colorUpdateViewModel,
                                shouldAnimateColor = shouldAnimateColor,
                                lifecycleOwner = lifecycleOwner,
                                curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                                userEventLogger = userEventLogger,
                            )
                    }
                    itemsFlow.collect { items ->
                        if (items.isNotEmpty()) {
                            wallpaperPickerEntryView.setExpandable(expandable = true)

                            // Only swap adapters if list contents actually differ to prevent
                            // jumpiness
                            val existingAdapter = wallpaperCarousel.adapter as? CuratedPhotosAdapter
                            if (existingAdapter != null) {
                                if (existingAdapter.items != items) {
                                    existingAdapter.updateItems(items)
                                    existingAdapter.notifyDataSetChanged()
                                }
                            } else {
                                val adapter =
                                    CuratedPhotosAdapter(
                                        initialItems = items,
                                        curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                                        userEventLogger = userEventLogger,
                                        onInvalidPhoto = { viewModel.refreshCuratedPhotos() },
                                    )
                                wallpaperCarousel.swapAdapter(adapter, false)
                            }

                            // handle scroll listeners using view tags
                            val tagId = R.id.wallpaper_carousel
                            var scrollListener =
                                wallpaperCarousel.getTag(tagId) as? WallpaperTitleScrollListener
                            if (scrollListener == null) {
                                scrollListener = WallpaperTitleScrollListener()
                                wallpaperCarousel.setTag(tagId, scrollListener)
                            } else {
                                wallpaperCarousel.removeOnScrollListener(scrollListener)
                            }

                            if (items.first().showTitle) {
                                scrollListener.reset()
                                wallpaperCarousel.addOnScrollListener(scrollListener)
                                wallpaperCarousel.post {
                                    scrollListener.onScrolled(wallpaperCarousel, 0, 0)
                                }
                            }

                            (wallpaperCarousel.layoutManager
                                    as? CustomScrollableCarouselLayoutManager)
                                ?.setIsScrollable(true)
                        } else {
                            if (wallpaperCarousel.adapter !is CuratedPhotosAdapter && !isPromoUi) {
                                val loadingAnimationAdapter =
                                    LoadingAnimationAdapter(
                                        size = 3,
                                        colorUpdateViewModel = colorUpdateViewModel,
                                        shouldAnimateColor = shouldAnimateColor,
                                        lifecycleOwner = lifecycleOwner,
                                        curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                                        userEventLogger = userEventLogger,
                                    )
                                wallpaperCarousel.adapter = loadingAnimationAdapter
                            }
                            wallpaperPickerEntryView.post {
                                wallpaperPickerEntryView.setExpandable(expandable = false)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun bindWallpaperCarouselDesktop(
        wallpaperPickerEntryView: WallpaperPickerEntry,
        viewModel: WallpaperCarouselViewModel,
        lifecycleOwner: LifecycleOwner,
        curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
        userEventLogger: UserEventLogger,
    ) {
        val isPromoUi = BaseFlags.get(wallpaperPickerEntryView.context).isPromoUi()
        val wallpaperCarouselDesktop: ComposeView =
            wallpaperPickerEntryView.wallpaperCarouselDesktop ?: return

        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.wallpaperCarouselItems.collect { items ->
                        if (items.isNotEmpty()) {
                            if (isPromoUi) {
                                wallpaperPickerEntryView.isVisible = true
                            }
                            wallpaperPickerEntryView.setExpandable(expandable = true)
                            wallpaperCarouselDesktop.setContent {
                                val isWallpaperApplying by
                                    viewModel.isWallpaperApplying.collectAsStateWithLifecycle()
                                WallpaperCarouselDesktop(
                                    items = items,
                                    curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                                    userEventLogger = userEventLogger,
                                    isWallpaperApplying = isWallpaperApplying,
                                )
                            }
                        } else {
                            wallpaperPickerEntryView.post {
                                if (isPromoUi) {
                                    wallpaperPickerEntryView.isVisible = false
                                } else {
                                    wallpaperPickerEntryView.setExpandable(expandable = false)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun bindWallpaperPickerEntryLabels(
        container: ConstraintLayout,
        suggestedPhotosLabel: TextView,
        viewModel: WallpaperCarouselViewModel,
        lifecycleOwner: LifecycleOwner,
    ) {
        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.shouldShowSuggestedPhotosLabel.collect {
                        suggestedPhotosLabel.isVisible = it
                        if (it) {
                            applyEndAlignedConstraints(container)
                        } else {
                            applyCenteredConstraints(container)
                        }
                    }
                }
            }
        }
    }

    private fun applyEndAlignedConstraints(
        wallpaperPickerEntryExpandedContainer: ConstraintLayout
    ) {
        val constraintSet = ConstraintSet()
        constraintSet.clone(wallpaperPickerEntryExpandedContainer)

        constraintSet.clear(R.id.more_wallpapers_button, ConstraintSet.START)
        constraintSet.connect(
            R.id.more_wallpapers_button,
            ConstraintSet.END,
            ConstraintSet.PARENT_ID,
            ConstraintSet.END,
        )

        constraintSet.applyTo(wallpaperPickerEntryExpandedContainer)
    }

    private fun applyCenteredConstraints(wallpaperPickerEntryExpandedContainer: ConstraintLayout) {
        val constraintSet = ConstraintSet()
        constraintSet.clone(wallpaperPickerEntryExpandedContainer)

        constraintSet.clear(R.id.more_wallpapers_button, ConstraintSet.END)
        constraintSet.connect(
            R.id.more_wallpapers_button,
            ConstraintSet.START,
            ConstraintSet.PARENT_ID,
            ConstraintSet.START,
        )
        constraintSet.connect(
            R.id.more_wallpapers_button,
            ConstraintSet.END,
            ConstraintSet.PARENT_ID,
            ConstraintSet.END,
        )
        constraintSet.setHorizontalBias(R.id.more_wallpapers_button, 0.5f)

        constraintSet.applyTo(wallpaperPickerEntryExpandedContainer)
    }
}
