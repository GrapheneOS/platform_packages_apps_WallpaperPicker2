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
 */
package com.android.wallpaper.picker.preview.ui.viewmodel

import android.app.wallpaper.WallpaperDescription
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.stats.style.StyleEnums
import android.view.accessibility.AccessibilityManager
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.customization.picker.clock.shared.ClockSize
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.Screen
import com.android.wallpaper.model.Screen.HOME_SCREEN
import com.android.wallpaper.model.Screen.LOCK_SCREEN
import com.android.wallpaper.model.wallpaper.DeviceDisplayType
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.FOLDED
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.SINGLE
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.UNFOLDED
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.BasePreviewActivity.EXTRA_VIEW_AS_HOME
import com.android.wallpaper.picker.customization.shared.model.WallpaperColorsModel
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination.Companion.toScreens
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationPickerViewModel2.Companion.PREVIEW_FADE_ALPHA
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationPickerViewModel2.Companion.PREVIEW_HIDE_ALPHA
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationPickerViewModel2.Companion.PREVIEW_SHOW_ALPHA
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.LiveWallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.StaticWallpaperModel
import com.android.wallpaper.picker.di.modules.HomeScreenPreviewUtils
import com.android.wallpaper.picker.di.modules.LockScreenPreviewUtils
import com.android.wallpaper.picker.preview.data.repository.ImageEffectsRepository
import com.android.wallpaper.picker.preview.domain.interactor.PreviewActionsInteractor
import com.android.wallpaper.picker.preview.domain.interactor.WallpaperPreviewInteractor
import com.android.wallpaper.picker.preview.shared.model.FullPreviewCropModel
import com.android.wallpaper.picker.preview.shared.model.toPreviewConfigModel
import com.android.wallpaper.picker.preview.ui.WallpaperPreviewActivity
import com.android.wallpaper.picker.preview.ui.WallpaperPreviewActivity.Companion.DEFAULT_EFFECT_TYPE
import com.android.wallpaper.picker.preview.ui.WallpaperPreviewActivity.Companion.LAUNCH_SETTINGS_ACTIVITY
import com.android.wallpaper.picker.preview.ui.WallpaperPreviewActivity.Companion.SHOULD_NAVIGATE_TO_EXTENDED_WALLPAPER_EFFECTS
import com.android.wallpaper.picker.preview.ui.binder.ApplyWallpaperOptionsProvider
import com.android.wallpaper.picker.preview.ui.binder.PreviewTooltipBinder
import com.android.wallpaper.picker.preview.ui.util.AccessibilityUtil
import com.android.wallpaper.util.DisplayUtils
import com.android.wallpaper.util.PreviewUtils
import com.android.wallpaper.util.WallpaperAppliedStatusChecker
import com.android.wallpaper.util.WallpaperConnection.WhichPreview
import com.android.wallpaper.util.wallpaperconnection.LiveWallpaperConnectionUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Top level [ViewModel] for [WallpaperPreviewActivity] and its fragments */
@HiltViewModel
class WallpaperPreviewViewModel
@Inject
constructor(
    private val interactor: WallpaperPreviewInteractor,
    actionsInteractor: PreviewActionsInteractor,
    staticWallpaperPreviewViewModelFactory: StaticWallpaperPreviewViewModel.Factory,
    val previewActionsViewModel: PreviewActionsViewModel,
    private val displayUtils: DisplayUtils,
    private val applyWallpaperOptionsProvider: ApplyWallpaperOptionsProvider,
    @HomeScreenPreviewUtils private val homePreviewUtils: PreviewUtils,
    @LockScreenPreviewUtils private val lockPreviewUtils: PreviewUtils,
    @ApplicationContext private val context: Context,
    private val wallpaperAppliedStatusChecker: WallpaperAppliedStatusChecker,
    private val liveWallpaperConnectionUtils: LiveWallpaperConnectionUtils,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /**
     * Data class defining the target alpha that a preview should be set to. If shouldAnimate is
     * true, the preview will animate to the target alpha value.
     */
    data class PreviewAlpha(val alpha: Float, val shouldAnimate: Boolean)

    /** Data class containing the display size for single, folded and unfolded screens. */
    data class DisplaySizes(val single: Point, val folded: Point, val unfolded: Point) {

        /** Get display size according to [DeviceDisplayType] */
        fun getDisplaySize(displayType: DeviceDisplayType): Point {
            return when (displayType) {
                SINGLE -> single
                FOLDED -> folded
                UNFOLDED -> unfolded
            }
        }

        /**
         * Get engine display size for rendering live wallpapers.
         *
         * @param forceSingleEngine In the case of forcing single engine, always use the larger
         *   display size to render the preview that covers all displays.
         */
        fun getEngineDisplaySize(
            displayType: DeviceDisplayType,
            forceSingleEngine: Boolean,
        ): Point {
            return when (displayType) {
                SINGLE -> single
                FOLDED -> if (forceSingleEngine) unfolded else folded
                UNFOLDED -> unfolded
            }
        }
    }

    /** Data class encapsulating [Screen] and [DeviceDisplayType] */
    data class PreviewTarget(val screen: Screen, val deviceDisplayType: DeviceDisplayType)

    // Don't update smaller display since we always use portrait, always use wallpaper display on
    // single display device.
    val smallerDisplaySize: Point = displayUtils.getRealSize(displayUtils.getSmallerDisplay())
    private val wallpaperDisplaySizeInitValue: Point =
        displayUtils.getRealSize(displayUtils.getWallpaperDisplay())
    private val _wallpaperDisplaySize = MutableStateFlow(wallpaperDisplaySizeInitValue)
    val wallpaperDisplaySize: StateFlow<Point> = _wallpaperDisplaySize.asStateFlow()

    val displaySizes: StateFlow<DisplaySizes> =
        wallpaperDisplaySize
            .map { DisplaySizes(single = it, folded = smallerDisplaySize, unfolded = it) }
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                DisplaySizes(
                    single = wallpaperDisplaySizeInitValue,
                    folded = smallerDisplaySize,
                    unfolded = wallpaperDisplaySizeInitValue,
                ),
            )

    val isDesktopUi = BaseFlags.get(context).shouldShowDesktopUi(context)

    val staticWallpaperPreviewViewModel =
        staticWallpaperPreviewViewModelFactory.create(viewModelScope)

    var isNewTask = false

    val isViewAsHome = savedStateHandle.get<Boolean>(EXTRA_VIEW_AS_HOME) ?: false

    val launchedForWallpaperEffects =
        savedStateHandle.get<Boolean>(SHOULD_NAVIGATE_TO_EXTENDED_WALLPAPER_EFFECTS) ?: false

    val defaultSelectedEffect = savedStateHandle.get<String?>(DEFAULT_EFFECT_TYPE)

    // We allow launching the effects Activity only once when entering the wallpaper preview screen
    // with the intent flag of launchedForWallpaperEffects true.
    var wallpaperEffectsLaunched = false

    val launchedWithSettings: Boolean =
        savedStateHandle.get<Boolean>(LAUNCH_SETTINGS_ACTIVITY) ?: false

    // We allow launching the settings Activity only once when entering the wallpaper preview screen
    // with the intent flag of launchedWithSettings true.
    var settingsActivityLaunched = false

    private fun getWallpaperPreviewSource(): Screen = if (isViewAsHome) HOME_SCREEN else LOCK_SCREEN

    val wallpaper: StateFlow<WallpaperModel?> = interactor.wallpaperModel

    val livePreviewConfigViewModel: Flow<PreviewConfigViewModel?> =
        wallpaper
            .map { wallpaperModel ->
                (wallpaperModel as? LiveWallpaperModel)?.let { liveModel ->
                    val configModel =
                        liveModel.liveWallpaperData.description.toPreviewConfigModel(context)
                    val options = configModel?.options
                    options?.let {
                        PreviewConfigViewModel(
                            options = it,
                            label = configModel.option?.label,
                            liveModel = liveModel,
                            getCurrentDescription = { previewDescription },
                            updateCurrentDescription = ::updateCurrentDescription,
                        )
                    }
                }
            }
            // Make this a shared flow so config change restarts do not trigger re-emit and reset
            // LivePreviewConfigViewModel
            .shareIn(scope = viewModelScope, started = SharingStarted.Lazily, replay = 1)

    val preferredClockSize: Flow<ClockSize?> = interactor.preferredClockSize

    /**
     * PreviewConfigScene allows specifying a temporary description that is different from the one
     * in the current model during the option selection process. [previewDescription] tracks that
     * value until it is either accepted or discarded.
     */
    var previewDescription: WallpaperDescription? = null

    fun setPreviewWallpaperModel(wallpaperModel: WallpaperModel) {
        interactor.setPreviewWallpaper(wallpaperModel)
    }

    fun reEmitWallpaperModel() {
        interactor.reEmitWallpaperModel()
    }

    // Updates all preview engines to use the given temporary description
    fun updateCurrentDescription(description: WallpaperDescription) {
        previewDescription = description
        liveWallpaperConnectionUtils.getPreviewEngines(description.id).forEach { engine ->
            engine.updateDescription(description)
        }
    }

    // Accepts the temporary description by updating the current preview model to use it
    fun updatePreviewWithCurrentDescription(liveModel: LiveWallpaperModel) {
        previewDescription?.let {
            val updatedModel = liveModel.updateDescription(it)
            setPreviewWallpaperModel(updatedModel)
            previewDescription = null
        }
    }

    // Rejects the temporary description and resets the preview engines to the one in the current
    // preview model
    fun resetCurrentDescription() {
        (interactor.wallpaperModel.value as? LiveWallpaperModel)
            ?.liveWallpaperData
            ?.description
            ?.let { updateCurrentDescription(it) }
        previewDescription = null
    }

    @UserEventLogger.SetWallpaperEntryPoint
    var wallpaperEntryPoint: Int = StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW

    fun setWallpaperEntryPointValue(setWallpaperEntryPoint: Int) {
        this.wallpaperEntryPoint = setWallpaperEntryPoint
    }

    // Used to display loading indication on the preview.
    val imageEffectsModel = actionsInteractor.imageEffectsModel

    // This flag prevents launching the creative edit activity again when orientation change.
    // On orientation change, the fragment's onCreateView will be called again.
    var isCurrentlyEditingCreativeWallpaper = false

    private val _currentPreviewScreen = MutableStateFlow(PreviewScreen.SMALL_PREVIEW)
    val currentPreviewScreen = _currentPreviewScreen.asStateFlow()
    val previousAndCurrentPreviewScreen =
        currentPreviewScreen.runningFold<PreviewScreen, Pair<PreviewScreen?, PreviewScreen?>>(
            null to null
        ) { accumulator, currentValue ->
            accumulator.second to currentValue
        }

    // Only read when `refactor_wallpaper_preview_screen_flag` is active.
    private val _shouldForceDesktopFullscreen: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val shouldForceDesktopFullscreen: Flow<Boolean> = _shouldForceDesktopFullscreen.asStateFlow()

    fun setShouldForceDesktopFullscreen(value: Boolean) {
        _shouldForceDesktopFullscreen.value = value
    }

    val shouldEnableClickOnPager: Flow<Boolean> = _currentPreviewScreen.map {
        it != PreviewScreen.FULL_PREVIEW
    }

    val smallPreviewTabs = Screen.entries.toList()

    private val _smallPreviewSelectedTab: MutableStateFlow<Screen> =
        MutableStateFlow(getWallpaperPreviewSource())
    val smallPreviewSelectedTab: StateFlow<Screen> = _smallPreviewSelectedTab.asStateFlow()

    private val _shouldUpdateSelectedPreviewTab = MutableStateFlow(false)
    val shouldUpdateSelectedPreviewTab = _shouldUpdateSelectedPreviewTab.asStateFlow()

    fun setShouldUpdateSelectedPreviewTab(shouldUpdate: Boolean) {
        _shouldUpdateSelectedPreviewTab.value = shouldUpdate
    }

    private val _applyWallpaperPreviewSelectedTab = MutableStateFlow<Screen?>(null)
    val applyWallpaperPreviewSelectedTab = _applyWallpaperPreviewSelectedTab.asStateFlow()

    val smallPreviewSelectedTabIndex = smallPreviewSelectedTab.map { smallPreviewTabs.indexOf(it) }

    private val isLockPreviewReady: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val isLockUnfoldedPreviewReady: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val isHomePreviewReady: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val isHomeUnfoldedPreviewReady: MutableStateFlow<Boolean> = MutableStateFlow(false)

    @Deprecated("Use setPreviewReady2 instead to specify device display type")
    fun setPreviewReady(screen: Screen, isReady: Boolean) {
        when (screen) {
            LOCK_SCREEN -> isLockPreviewReady.value = isReady
            HOME_SCREEN -> isHomePreviewReady.value = isReady
        }
    }

    // setPreviewReady2 is used when flag refactorWallpaperPreviewScreenFlag is true. After the flag
    // is launched, we should remove setPreviewReady.
    fun setPreviewReady2(previewTarget: PreviewTarget, isReady: Boolean) {
        when (previewTarget.screen) {
            LOCK_SCREEN ->
                when (previewTarget.deviceDisplayType) {
                    SINGLE,
                    FOLDED -> isLockPreviewReady.value = isReady
                    UNFOLDED -> isLockUnfoldedPreviewReady.value = isReady
                }
            HOME_SCREEN ->
                when (previewTarget.deviceDisplayType) {
                    SINGLE,
                    FOLDED -> isHomePreviewReady.value = isReady
                    UNFOLDED -> isHomeUnfoldedPreviewReady.value = isReady
                }
        }
    }

    // Set readiness to false for all previews.
    fun resetPreviews() {
        isLockPreviewReady.value = false
        isLockUnfoldedPreviewReady.value = false
        isHomePreviewReady.value = false
        isHomeUnfoldedPreviewReady.value = false
    }

    private val lockPreviewShadeAlpha: StateFlow<Float> =
        combine(isLockPreviewReady, previewActionsViewModel.isDownloading) {
                isLockPreviewReady,
                isDownloading ->
                if (isLockPreviewReady && !isDownloading) 0f else 1f
            }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 1f)
    private val lockPreviewUnfoldedShadeAlpha: StateFlow<Float> =
        combine(isLockUnfoldedPreviewReady, previewActionsViewModel.isDownloading) {
                isLockUnfoldedPreviewReady,
                isDownloading ->
                if (isLockUnfoldedPreviewReady && !isDownloading) 0f else 1f
            }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 1f)
    private val homePreviewShadeAlpha: StateFlow<Float> =
        combine(isHomePreviewReady, previewActionsViewModel.isDownloading) {
                isHomePreviewReady,
                isDownloading ->
                if (isHomePreviewReady && !isDownloading) 0f else 1f
            }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 1f)
    private val homePreviewUnfoldedShadeAlpha: StateFlow<Float> =
        combine(isHomeUnfoldedPreviewReady, previewActionsViewModel.isDownloading) {
                isHomeUnfoldedPreviewReady,
                isDownloading ->
                if (isHomeUnfoldedPreviewReady && !isDownloading) 0f else 1f
            }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 1f)

    /**
     * Returns a flow of the shade alpha value. The shade can be a blurred low resolution image, or
     * the surface container color to cover the preview until it is ready to show.
     */
    fun previewShadeAlpha(previewTarget: PreviewTarget): StateFlow<Float> {
        return when (previewTarget.screen) {
            LOCK_SCREEN ->
                when (previewTarget.deviceDisplayType) {
                    SINGLE,
                    FOLDED -> lockPreviewShadeAlpha
                    UNFOLDED -> lockPreviewUnfoldedShadeAlpha
                }
            HOME_SCREEN ->
                when (previewTarget.deviceDisplayType) {
                    SINGLE,
                    FOLDED -> homePreviewShadeAlpha
                    UNFOLDED -> homePreviewUnfoldedShadeAlpha
                }
        }
    }

    /** Flow of float that emits to trigger the lock screen preview to animate to an alpha value. */
    val smallLockPreviewAlpha: Flow<PreviewAlpha?> =
        combine(isLockPreviewReady, currentPreviewScreen, smallPreviewSelectedTab) {
            isPreviewReady,
            previewScreen,
            selectedTab ->
            if (previewScreen == PreviewScreen.SMALL_PREVIEW) {
                getPreviewAlpha(
                    isPreviewReady = isPreviewReady,
                    isSelectedPreview = selectedTab == LOCK_SCREEN,
                )
            } else {
                null
            }
        }

    /** Flow of float that emits to trigger the home screen preview to animate to an alpha value. */
    val smallHomePreviewAlpha: Flow<PreviewAlpha?> =
        combine(isHomePreviewReady, currentPreviewScreen, smallPreviewSelectedTab) {
            isPreviewReady,
            previewScreen,
            selectedTab ->
            if (previewScreen == PreviewScreen.SMALL_PREVIEW) {
                getPreviewAlpha(
                    isPreviewReady = isPreviewReady,
                    isSelectedPreview = selectedTab == HOME_SCREEN,
                )
            } else {
                null
            }
        }

    private fun getPreviewAlpha(isPreviewReady: Boolean, isSelectedPreview: Boolean): PreviewAlpha {
        return if (isPreviewReady) {
            PreviewAlpha(
                alpha = if (isSelectedPreview) PREVIEW_SHOW_ALPHA else PREVIEW_FADE_ALPHA,
                shouldAnimate = true,
            )
        } else {
            PreviewAlpha(alpha = PREVIEW_HIDE_ALPHA, shouldAnimate = false)
        }
    }

    /**
     * Returns true if back pressed is handled due to conditions like users at a secondary screen.
     *
     * [PreviewScreen.SMALL_PREVIEW] with floating sheet should collapse sheet and consume press.
     * [PreviewScreen.APPLY_WALLPAPER] to [PreviewScreen.SMALL_PREVIEW] should consume press.
     * [PreviewScreen.FULL_PREVIEW] to [PreviewScreen.SMALL_PREVIEW] shouldn't consume press. Other
     * cases shouldn't consume press.
     */
    fun handleBackPressed(): Boolean {
        if (
            _currentPreviewScreen.value == PreviewScreen.SMALL_PREVIEW &&
                previewActionsViewModel.isFloatingSheetVisible()
        ) {
            previewActionsViewModel.onFloatingSheetCollapsed()
            return true
        } else if (_currentPreviewScreen.value == PreviewScreen.APPLY_WALLPAPER) {
            _currentPreviewScreen.value = PreviewScreen.SMALL_PREVIEW
            return true
        } else if (_currentPreviewScreen.value == PreviewScreen.FULL_PREVIEW) {
            _currentPreviewScreen.value = PreviewScreen.SMALL_PREVIEW
            return false
        }
        return false
    }

    private val _hasClickedOnSmallPreview = MutableStateFlow(false)
    val hasClickedOnSmallPreview = _hasClickedOnSmallPreview.asStateFlow()

    fun onTransitionToFullPreview() {
        _currentPreviewScreen.value = PreviewScreen.FULL_PREVIEW
    }

    fun getSmallPreviewTabIndex(): Int {
        return smallPreviewTabs.indexOf(smallPreviewSelectedTab.value)
    }

    fun setApplyWallpaperPreviewSelectedTab(screen: Screen) {
        _applyWallpaperPreviewSelectedTab.value = screen
    }

    fun setSmallPreviewSelectedTab(screen: Screen) {
        _smallPreviewSelectedTab.value = screen
    }

    fun setSmallPreviewSelectedTabIndex(index: Int) {
        _smallPreviewSelectedTab.value = smallPreviewTabs[index]
    }

    fun updateDisplayConfiguration() {
        _wallpaperDisplaySize.value = displayUtils.getRealSize(displayUtils.getWallpaperDisplay())
    }

    private val isWallpaperCroppable: Flow<Boolean> = wallpaper.map { wallpaper ->
        wallpaper?.isCroppable() ?: false
    }

    val smallTooltipViewModel =
        object : PreviewTooltipBinder.TooltipViewModel {
            override val shouldShowTooltip: Flow<Boolean> =
                combine(
                        isWallpaperCroppable,
                        interactor.hasSmallPreviewTooltipBeenShown,
                        currentPreviewScreen,
                    ) { isCroppable, hasTooltipBeenShown, previewScreen ->
                        // Only show tooltip if it has not been shown before.
                        isCroppable &&
                            !hasTooltipBeenShown &&
                            previewScreen == PreviewScreen.SMALL_PREVIEW
                    }
                    .distinctUntilChanged()

            override fun dismissTooltip() = interactor.hideSmallPreviewTooltip()
        }

    val fullTooltipViewModel =
        object : PreviewTooltipBinder.TooltipViewModel {
            override val shouldShowTooltip: Flow<Boolean> =
                combine(isWallpaperCroppable, interactor.hasFullPreviewTooltipBeenShown) {
                        isCroppable,
                        hasTooltipBeenShown ->
                        // Only show tooltip if it has not been shown before.
                        isCroppable && !hasTooltipBeenShown
                    }
                    .distinctUntilChanged()

            override fun dismissTooltip() = interactor.hideFullPreviewTooltip()
        }

    private val _whichPreview = MutableStateFlow<WhichPreview?>(null)
    private val whichPreview: Flow<WhichPreview> = _whichPreview.asStateFlow().filterNotNull()

    fun setWhichPreview(whichPreview: WhichPreview) {
        _whichPreview.value = whichPreview
    }

    fun setCropHints(cropHints: Map<Point, Rect>) {
        wallpaper.value?.let { model ->
            if (model is StaticWallpaperModel && !model.isDownloadableWallpaper()) {
                staticWallpaperPreviewViewModel.updateCropHintsInfo(
                    cropHints.mapValues {
                        FullPreviewCropModel(cropHint = it.value, cropSizeModel = null)
                    }
                )
            }
        }
    }

    private val _isWallpaperColorPreviewEnabled = MutableStateFlow(false)
    val isWallpaperColorPreviewEnabled = _isWallpaperColorPreviewEnabled.asStateFlow()

    fun setIsWallpaperColorPreviewEnabled(isWallpaperColorPreviewEnabled: Boolean) {
        _isWallpaperColorPreviewEnabled.value = isWallpaperColorPreviewEnabled
    }

    private val _wallpaperConnectionColors: MutableStateFlow<WallpaperColorsModel> =
        MutableStateFlow(WallpaperColorsModel.Loading as WallpaperColorsModel).apply {
            viewModelScope.launch {
                delay(1000)
                if (value == WallpaperColorsModel.Loading) {
                    emit(WallpaperColorsModel.Loaded(null))
                }
            }
        }
    private val liveWallpaperColors: Flow<WallpaperColorsModel> =
        wallpaper
            .filter { it is LiveWallpaperModel }
            .combine(_wallpaperConnectionColors) { _, wallpaperConnectionColors ->
                wallpaperConnectionColors
            }
            .filter { it is WallpaperColorsModel.Loaded }
            .distinctUntilChanged()
    val wallpaperColorsModel: Flow<WallpaperColorsModel> =
        merge(liveWallpaperColors, staticWallpaperPreviewViewModel.wallpaperColors).combine(
            isWallpaperColorPreviewEnabled
        ) { colors, isEnabled ->
            if (isEnabled) colors else WallpaperColorsModel.Loaded(null)
        }

    // This is only used for the full screen preview.
    private val _fullPreviewConfigViewModel: MutableStateFlow<FullPreviewConfigViewModel?> =
        MutableStateFlow(null)
    val fullPreviewConfigViewModel = _fullPreviewConfigViewModel.asStateFlow()

    // This is only used for the small screen wallpaper preview.
    val smallWallpaper: Flow<Pair<WallpaperModel, WhichPreview>> =
        combine(wallpaper.filterNotNull(), whichPreview) { wallpaper, whichPreview ->
            Pair(wallpaper, whichPreview)
        }

    // This is only used for the full screen wallpaper preview.
    val fullWallpaper: Flow<FullWallpaperPreviewViewModel> =
        combine(
            wallpaper.filterNotNull(),
            fullPreviewConfigViewModel.filterNotNull(),
            whichPreview,
            wallpaperDisplaySize,
        ) { wallpaper, config, whichPreview, wallpaperDisplaySize ->
            val displaySize =
                when (config.deviceDisplayType) {
                    SINGLE -> wallpaperDisplaySize
                    FOLDED -> smallerDisplaySize
                    UNFOLDED -> wallpaperDisplaySize
                }
            FullWallpaperPreviewViewModel(
                wallpaper = wallpaper,
                config = FullPreviewConfigViewModel(config.screen, config.deviceDisplayType),
                displaySize = displaySize,
                allowUserCropping =
                    wallpaper is StaticWallpaperModel && !wallpaper.isDownloadableWallpaper(),
                whichPreview = whichPreview,
            )
        }

    // This is only used for the full screen workspace preview.
    val fullWorkspacePreviewConfigViewModel: Flow<WorkspacePreviewConfigViewModel> =
        fullPreviewConfigViewModel.filterNotNull().map {
            getWorkspacePreviewConfig(it.screen, it.deviceDisplayType)
        }

    val onCropButtonClick: Flow<(() -> Unit)?> =
        combine(wallpaper, fullPreviewConfigViewModel.filterNotNull(), fullWallpaper) {
            wallpaper,
            _,
            fullWallpaper ->
            if (wallpaper is StaticWallpaperModel && !wallpaper.isDownloadableWallpaper()) {
                {
                    staticWallpaperPreviewViewModel.run {
                        updateCropHintsInfo(
                            fullPreviewCropModels.filterKeys { it == fullWallpaper.displaySize }
                        )
                    }
                }
            } else {
                null
            }
        }

    val onCancelCrop: Flow<(() -> Unit)?> = wallpaper.map { wallpaper ->
        if (wallpaper is StaticWallpaperModel && !wallpaper.isDownloadableWallpaper()) {
            { staticWallpaperPreviewViewModel.forceEmitFullResWallpaperViewModel() }
        } else {
            null
        }
    }

    // Set wallpaper button and set wallpaper dialog
    val isSetWallpaperButtonVisible: Flow<Boolean> = wallpaper.map {
        it != null && !it.isDownloadableWallpaper()
    }

    val isSetWallpaperButtonEnabled: Flow<Boolean> =
        combine(
            isSetWallpaperButtonVisible,
            wallpaper,
            staticWallpaperPreviewViewModel.fullResWallpaperViewModel,
            actionsInteractor.imageEffectsModel,
        ) { isSetWallpaperButtonVisible, wallpaper, fullResWallpaperViewModel, imageEffectsModel ->
            isSetWallpaperButtonVisible &&
                !(wallpaper is StaticWallpaperModel && fullResWallpaperViewModel == null) &&
                imageEffectsModel.status !=
                    ImageEffectsRepository.EffectStatus.EFFECT_APPLY_IN_PROGRESS
        }

    val isWallpaperApplied: Flow<Boolean> = wallpaper.map { wallpaperModel ->
        wallpaperModel?.let { wallpaperAppliedStatusChecker.isApplied(it) } ?: false
    }

    val isDesktopApplyButtonEnabled: Flow<Boolean> =
        combine(isSetWallpaperButtonEnabled, hasClickedOnSmallPreview, isWallpaperApplied) {
            isEnabled,
            hasClickedOnSmallPreview,
            isWallpaperApplied ->
            isEnabled && (hasClickedOnSmallPreview || !isWallpaperApplied)
        }

    val onSetWallpaperButtonClicked: Flow<(() -> Unit)?> =
        combine(isSetWallpaperButtonVisible, isSetWallpaperButtonEnabled) {
            isSetWallpaperButtonVisible,
            isSetWallpaperButtonEnabled ->
            if (isSetWallpaperButtonVisible && isSetWallpaperButtonEnabled) {
                { _showSetWallpaperDialog.value = true }
            } else null
        }

    val onCancelButtonClicked: Flow<() -> Unit> = flowOf {
        applyWallpaperPreviewSelectedTab.value?.let { setSmallPreviewSelectedTab(it) }
        _currentPreviewScreen.value = PreviewScreen.SMALL_PREVIEW
    }

    private val _showSetWallpaperDialog = MutableStateFlow(false)
    val showSetWallpaperDialog = _showSetWallpaperDialog.asStateFlow()

    private val _setWallpaperDialogSelectedScreens: MutableStateFlow<Set<Screen>> =
        MutableStateFlow(setOf())
    val setWallpaperDialogSelectedScreens: StateFlow<Set<Screen>> =
        _setWallpaperDialogSelectedScreens.asStateFlow()

    val isApplyButtonEnabled: Flow<Boolean> = setWallpaperDialogSelectedScreens.map {
        it.isNotEmpty()
    }

    val applyWallpaperSubTitle: Flow<String?> = wallpaper.map { model ->
        (model as? LiveWallpaperModel)?.liveWallpaperData?.description?.let {
            applyWallpaperOptionsProvider.getSuggestedWallpaperDestinationReason(it)
        }
    }

    val isHomeCheckBoxChecked: Flow<Boolean> = setWallpaperDialogSelectedScreens.map {
        it.contains(HOME_SCREEN)
    }

    val isLockCheckBoxChecked: Flow<Boolean> = setWallpaperDialogSelectedScreens.map {
        it.contains(LOCK_SCREEN)
    }

    val onHomeCheckBoxChecked: Flow<() -> Unit> = flowOf {
        onSetWallpaperDialogScreenSelected(HOME_SCREEN)
    }

    val onLockCheckBoxChecked: Flow<() -> Unit> = flowOf {
        onSetWallpaperDialogScreenSelected(LOCK_SCREEN)
    }

    fun initSetWallpaperDialogScreenSelected(screen: Set<Screen>) {
        _setWallpaperDialogSelectedScreens.value = screen
    }

    fun onSetWallpaperDialogScreenSelected(screen: Screen) {
        val previousSelection = _setWallpaperDialogSelectedScreens.value
        _setWallpaperDialogSelectedScreens.value =
            if (previousSelection.contains(screen)) {
                previousSelection.minus(screen)
            } else {
                previousSelection.plus(screen)
            }
    }

    val suggestedWallpaperDestination: Flow<WallpaperDestination?> = wallpaper.map { model ->
        (model as? LiveWallpaperModel)?.liveWallpaperData?.description?.let {
            applyWallpaperOptionsProvider.getSuggestedWallpaperDestination(it)
        }
    }

    val disableApplyWallpaperSelectionCheckBox: Flow<Boolean> = suggestedWallpaperDestination.map {
        it != null
    }

    val onNextButtonClicked: Flow<(() -> Unit)?> =
        combine(isSetWallpaperButtonEnabled, suggestedWallpaperDestination, ::Pair).map {
            (enabledSet, dest) ->
            if (enabledSet) {
                {
                    val screens = dest?.toScreens() ?: WallpaperDestination.BOTH.toScreens()
                    initSetWallpaperDialogScreenSelected(screens)
                    setApplyWallpaperPreviewSelectedTab(smallPreviewSelectedTab.value)
                    _currentPreviewScreen.value = PreviewScreen.APPLY_WALLPAPER
                }
            } else null
        }

    private val _isSetWallpaperProgressBarVisible = MutableStateFlow(false)
    val isSetWallpaperProgressBarVisible: Flow<Boolean> =
        _isSetWallpaperProgressBarVisible.asStateFlow()

    private val _onApplyLiveWallpaper:
        MutableStateFlow<((destination: WallpaperDestination) -> WallpaperDescription?)?> =
        MutableStateFlow(null)
    private val onApplyLiveWallpaper:
        StateFlow<((destination: WallpaperDestination) -> WallpaperDescription?)?> =
        _onApplyLiveWallpaper.asStateFlow()

    fun setOnApplyLiveWallpaper(
        listener: (destination: WallpaperDestination) -> WallpaperDescription?
    ) {
        _onApplyLiveWallpaper.value = listener
    }

    val setWallpaperDialogOnConfirmButtonClicked: Flow<suspend () -> Unit> =
        combine(
            wallpaper.filterNotNull(),
            staticWallpaperPreviewViewModel.fullResWallpaperViewModel,
            setWallpaperDialogSelectedScreens,
            onApplyLiveWallpaper,
        ) { wallpaper, fullResWallpaperViewModel, selectedScreens, onApplyLiveWallpaper ->
            {
                _isSetWallpaperProgressBarVisible.value = true
                val destination = selectedScreens.getDestination()
                _showSetWallpaperDialog.value = false
                when (wallpaper) {
                    is StaticWallpaperModel ->
                        fullResWallpaperViewModel?.let {
                            val cropModelsToUse =
                                if (
                                    staticWallpaperPreviewViewModel.fullPreviewCropModels
                                        .isNotEmpty()
                                ) {
                                    staticWallpaperPreviewViewModel.fullPreviewCropModels
                                } else {
                                    it.fullPreviewCropModels
                                }
                            interactor.setStaticWallpaper(
                                setWallpaperEntryPoint = wallpaperEntryPoint,
                                destination = destination,
                                wallpaperModel = wallpaper,
                                bitmap = it.rawWallpaperBitmap,
                                wallpaperSize = it.rawWallpaperSize,
                                asset = it.asset,
                                fullPreviewCropModels = cropModelsToUse,
                            )
                        }
                    is LiveWallpaperModel -> {
                        interactor.setLiveWallpaper(
                            setWallpaperEntryPoint = wallpaperEntryPoint,
                            destination = destination,
                            wallpaperModel = wallpaper,
                            onApplyLiveWallpaper = onApplyLiveWallpaper,
                        )
                    }
                }
            }
        }

    private fun Set<Screen>.getDestination(): WallpaperDestination {
        return if (containsAll(Screen.entries)) {
            WallpaperDestination.BOTH
        } else if (contains(HOME_SCREEN)) {
            WallpaperDestination.HOME
        } else if (contains(LOCK_SCREEN)) {
            WallpaperDestination.LOCK
        } else {
            throw IllegalArgumentException("Unknown screens selected: $this")
        }
    }

    fun dismissSetWallpaperDialog() {
        _showSetWallpaperDialog.value = false
    }

    fun setWallpaperConnectionColors(wallpaperColors: WallpaperColorsModel.Loaded) {
        // Don't update the color if:
        // 1. It's still loading and the update is null
        // 2. It already had a color and the new color is null
        if (
            wallpaperColors.colors == null &&
                (_wallpaperConnectionColors.value is WallpaperColorsModel.Loading ||
                    (_wallpaperConnectionColors.value as? WallpaperColorsModel.Loaded)?.colors !=
                        null)
        ) {
            return
        }

        if (_wallpaperConnectionColors.value != wallpaperColors) {
            _wallpaperConnectionColors.value = wallpaperColors
        }
    }

    fun getWorkspacePreviewConfig(
        screen: Screen,
        deviceDisplayType: DeviceDisplayType,
    ): WorkspacePreviewConfigViewModel {
        val previewUtils =
            when (screen) {
                HOME_SCREEN -> {
                    homePreviewUtils
                }
                LOCK_SCREEN -> {
                    lockPreviewUtils
                }
            }
        // Do not directly store display Id in the view model because display Id can change on fold
        // and unfold whereas view models persist. Store FoldableDisplay instead and convert in the
        // binder.
        return WorkspacePreviewConfigViewModel(
            previewUtils = previewUtils,
            deviceDisplayType = deviceDisplayType,
        )
    }

    fun getDisplayId(deviceDisplayType: DeviceDisplayType): Int {
        return when (deviceDisplayType) {
            SINGLE -> {
                displayUtils.getWallpaperDisplay().displayId
            }
            FOLDED -> {
                displayUtils.getSmallerDisplay().displayId
            }
            UNFOLDED -> {
                displayUtils.getWallpaperDisplay().displayId
            }
        }
    }

    val isSmallPreviewClickable =
        actionsInteractor.imageEffectsModel
            .map { (it.status != ImageEffectsRepository.EffectStatus.EFFECT_APPLY_IN_PROGRESS) }
            .stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = false)

    fun onSmallPreviewClicked(
        screen: Screen,
        deviceDisplayType: DeviceDisplayType,
        navigate: () -> Unit,
    ): Flow<(() -> Unit)?> =
        combine(isSmallPreviewClickable, smallPreviewSelectedTab) { isClickable, selectedTab ->
            if (isClickable) {
                if (selectedTab == screen) {
                    // If the selected preview matches the selected tab, navigate to full preview.
                    {
                        smallTooltipViewModel.dismissTooltip()
                        _hasClickedOnSmallPreview.value = true
                        _fullPreviewConfigViewModel.value =
                            FullPreviewConfigViewModel(screen, deviceDisplayType)
                        navigate()
                    }
                } else {
                    // If the selected preview doesn't match the selected tab, switch tab to match.
                    { setSmallPreviewSelectedTab(screen) }
                }
            } else {
                null
            }
        }

    /** On preview clicked. This is called in the small wallpaper preview scene. */
    fun onPreviewClicked(
        screen: Screen,
        deviceDisplayType: DeviceDisplayType,
        navigate: () -> Unit,
    ) {
        val isClickable = isSmallPreviewClickable.value
        val selectedTab = smallPreviewSelectedTab.value
        if (isClickable) {
            if (selectedTab == screen) {
                // If the selected preview matches the selected tab, navigate to full preview.
                smallTooltipViewModel.dismissTooltip()
                _hasClickedOnSmallPreview.value = true
                _fullPreviewConfigViewModel.value =
                    FullPreviewConfigViewModel(screen, deviceDisplayType)
                navigate()
            } else {
                // If the selected preview doesn't match the selected tab, switch tab to match.
                setSmallPreviewSelectedTab(screen)
            }
        }
    }

    fun setDefaultFullPreviewConfigViewModel(deviceDisplayType: DeviceDisplayType) {
        _fullPreviewConfigViewModel.value =
            FullPreviewConfigViewModel(HOME_SCREEN, deviceDisplayType)
    }

    fun resetFullPreviewConfigViewModel() {
        _fullPreviewConfigViewModel.value = null
    }

    fun isAccessibilityEnabled(): Boolean {
        return isAccessibilityEnabled(
            context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        )
    }

    @VisibleForTesting
    fun isAccessibilityEnabled(am: AccessibilityManager): Boolean {
        return AccessibilityUtil.isAccessibilityEnabled(am)
    }

    private fun LiveWallpaperModel.updateDescription(
        newDescription: WallpaperDescription
    ): LiveWallpaperModel {
        val updatedLiveData = liveWallpaperData.copy(description = newDescription)
        return LiveWallpaperModel(
            commonWallpaperData,
            updatedLiveData,
            creativeWallpaperData,
            internalLiveWallpaperData,
        )
    }

    companion object {
        fun WallpaperModel.isCroppable(): Boolean {
            return this is StaticWallpaperModel && !this.isDownloadableWallpaper()
        }

        private fun WallpaperModel.isDownloadableWallpaper(): Boolean {
            return this is StaticWallpaperModel && downloadableWallpaperData != null
        }

        /** The current preview screen or the screen being transition to. */
        enum class PreviewScreen {
            SMALL_PREVIEW,
            FULL_PREVIEW,
            APPLY_WALLPAPER,
        }
    }
}
