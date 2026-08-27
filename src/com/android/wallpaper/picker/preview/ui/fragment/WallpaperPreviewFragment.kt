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
package com.android.wallpaper.picker.preview.ui.fragment

import android.app.Activity.RESULT_OK
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.IBinder
import android.transition.Slide
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.View
import android.view.View.OnAttachStateChangeListener
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.RippleDefaults.InsetFocusRingRippleThemeConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.findNavController
import com.android.compose.animation.scene.Back
import com.android.compose.animation.scene.DefaultElementContentPicker
import com.android.compose.animation.scene.ElementKey
import com.android.compose.animation.scene.MovableElementKey
import com.android.compose.animation.scene.SceneKey
import com.android.compose.animation.scene.SceneTransitionLayout
import com.android.compose.animation.scene.SceneTransitions
import com.android.compose.animation.scene.TransitionBuilder
import com.android.compose.animation.scene.rememberMutableSceneTransitionLayoutState
import com.android.compose.animation.scene.transitions
import com.android.compose.animation.scene.util.ImmutableArraySet.Companion.immutableArraySetOf
import com.android.compose.theme.PlatformTheme
import com.android.systemui.shared.Flags.photoShuffleFlag
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.Screen
import com.android.wallpaper.model.Screen.HOME_SCREEN
import com.android.wallpaper.model.Screen.LOCK_SCREEN
import com.android.wallpaper.model.wallpaper.DeviceDisplayType
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.FOLDED
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.SINGLE
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.UNFOLDED
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.AppbarFragment
import com.android.wallpaper.picker.common.preview.ui.binder.PreviewBinder
import com.android.wallpaper.picker.customization.ui.CustomizationPickerActivity
import com.android.wallpaper.picker.customization.ui.CustomizationPickerActivity.Companion.SHOW_WALLPAPER_APPLIED_TOAST
import com.android.wallpaper.picker.data.WallpaperModel.LiveWallpaperModel
import com.android.wallpaper.picker.di.modules.MainDispatcher
import com.android.wallpaper.picker.preview.ui.util.AnimationUtil
import com.android.wallpaper.picker.preview.ui.view.ApplyWallpaperScene
import com.android.wallpaper.picker.preview.ui.view.DesktopPreviewScene
import com.android.wallpaper.picker.preview.ui.view.FullWallpaperPreviewScene
import com.android.wallpaper.picker.preview.ui.view.PreviewConfigScene
import com.android.wallpaper.picker.preview.ui.view.ScrollToPageOnAccessibilityFocus
import com.android.wallpaper.picker.preview.ui.view.SmallWallpaperPreviewScene
import com.android.wallpaper.picker.preview.ui.viewmodel.PreviewActionsViewModel.Companion.getEditActivityIntent
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel.DisplaySizes
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel.PreviewTarget
import com.android.wallpaper.picker.wallpapers.data.repository.CategoryWallpapersRepository
import com.android.wallpaper.util.DisplayUtils
import com.android.wallpaper.util.ExtendedWallpaperEffectsUtils
import com.android.wallpaper.util.LaunchSourceUtils.LAUNCH_SOURCE_SETTINGS_HOMEPAGE
import com.android.wallpaper.util.LaunchSourceUtils.WALLPAPER_LAUNCH_SOURCE
import com.android.wallpaper.util.wallpaperconnection.LiveWallpaperConnectionUtils
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * This fragment hosts the wallpaper preview screen. The screen has two major functions:
 * 1. preview wallpapers: it displays the preview of the selected wallpaper on all available
 *    workspaces and devices displays.
 * 2. apply wallpapers: users can apply the wallpaper to the devices.
 *
 * [WallpaperPreviewFragment] can only be used by refactor_wallpaper_previewScreen_flag.
 */
@AndroidEntryPoint(AppbarFragment::class)
class WallpaperPreviewFragment : Hilt_WallpaperPreviewFragment() {

    enum class SceneIdentity {
        SmallPreview,
        FullLockPreview,
        FullLockUnfoldedPreview,
        FullHomePreview,
        FullHomeUnfoldedPreview,
        ApplyWallpaper,
        ConfigurePreview,
    }

    object Scenes {
        val SmallPreview = SceneKey(debugName = "SmallPreviewScene", SceneIdentity.SmallPreview)
        val FullLockPreview =
            SceneKey(debugName = "FullLockPreviewScene", SceneIdentity.FullLockPreview)
        val FullLockUnfoldedPreview =
            SceneKey(
                debugName = "FullLockUnfoldedPreviewScene",
                SceneIdentity.FullLockUnfoldedPreview,
            )
        val FullHomePreview =
            SceneKey(debugName = "FullHomePreviewScene", SceneIdentity.FullHomePreview)
        val FullHomeUnfoldedPreview =
            SceneKey(
                debugName = "FullHomeUnfoldedPreviewScene",
                SceneIdentity.FullHomeUnfoldedPreview,
            )
        val ApplyWallpaper =
            SceneKey(debugName = "ApplyWallpaperScene", SceneIdentity.ApplyWallpaper)
        val ConfigurePreview =
            SceneKey(debugName = "ConfigurePreviewScene", SceneIdentity.ConfigurePreview)
    }

    object Elements {
        val SmallPreviewTopToolbar = ElementKey(debugName = "SmallPreviewTopToolbar")
        val SmallPreviewBottomActionBar = ElementKey(debugName = "SmallPreviewBottomActionBar")
        val FullPreviewTopToolbar = ElementKey(debugName = "FullPreviewTopToolbar")
        val FullPreviewBackground = ElementKey(debugName = "FullPreviewBackground")
        val FullPreviewTooltip = ElementKey(debugName = "FullPreviewTooltip")
        val ApplyWallpaperTitle = ElementKey(debugName = "ApplyWallpaperTitle")
        val ApplyWallpaperSubTitle = ElementKey(debugName = "ApplyWallpaperSubTitle")
        val ApplyWallpaperLockScreenCheckbox =
            ElementKey(debugName = "ApplyWallpaperLockScreenCheckbox")
        val ApplyWallpaperHomeScreenCheckbox =
            ElementKey(debugName = "ApplyWallpaperHomeScreenCheckbox")
        val ApplyWallpaperBottomButtons = ElementKey(debugName = "ApplyWallpaperBottomButtons")
        val PreviewConfigTopToolbar = ElementKey(debugName = "PreviewConfigTopToolbar")
        val PreviewConfigFloatingSheet = ElementKey(debugName = "PreviewConfigFloatingSheet")
        // Shared container for the bottom floating sheet / action bar
        val BottomFloatingSheetContainer = ElementKey(debugName = "BottomFloatingSheetContainer")
    }

    object SharedElements {
        val LockScreen =
            MovableElementKey(
                debugName = "LockScreen",
                contentPicker =
                    DefaultElementContentPicker(
                        contents =
                            immutableArraySetOf(
                                Scenes.SmallPreview,
                                Scenes.FullLockPreview,
                                Scenes.ApplyWallpaper,
                                Scenes.ConfigurePreview,
                            )
                    ),
            )
        val LockScreenUnfolded =
            MovableElementKey(
                debugName = "LockScreenUnfolded",
                contentPicker =
                    DefaultElementContentPicker(
                        contents =
                            immutableArraySetOf(
                                Scenes.SmallPreview,
                                Scenes.FullLockUnfoldedPreview,
                                Scenes.ApplyWallpaper,
                                Scenes.ConfigurePreview,
                            )
                    ),
            )
        val HomeScreen =
            MovableElementKey(
                debugName = "HomeScreen",
                contentPicker =
                    DefaultElementContentPicker(
                        contents =
                            immutableArraySetOf(
                                Scenes.SmallPreview,
                                Scenes.FullHomePreview,
                                Scenes.ApplyWallpaper,
                                Scenes.ConfigurePreview,
                            )
                    ),
            )
        val HomeScreenUnfolded =
            MovableElementKey(
                debugName = "HomeScreenUnfolded",
                contentPicker =
                    DefaultElementContentPicker(
                        contents =
                            immutableArraySetOf(
                                Scenes.SmallPreview,
                                Scenes.FullHomeUnfoldedPreview,
                                Scenes.ApplyWallpaper,
                                Scenes.ConfigurePreview,
                            )
                    ),
            )
    }

    @Inject lateinit var displayUtils: DisplayUtils
    @Inject lateinit var liveWallpaperConnectionUtils: LiveWallpaperConnectionUtils
    @Inject lateinit var logger: UserEventLogger
    @Inject lateinit var categoryWallpapersRepository: CategoryWallpapersRepository
    @Inject @MainDispatcher lateinit var mainScope: CoroutineScope

    private val wallpaperPreviewViewModel by activityViewModels<WallpaperPreviewViewModel>()

    private var previewBindings: List<PreviewBinder.PreviewBinding>? = null
    private val isDesktopUi: Boolean by lazy {
        val context = requireContext()
        BaseFlags.get(context).isDesktopStreamlineEnabled() &&
            BaseFlags.get(context).shouldShowDesktopUi(context)
    }

    private val shareActivityResultLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    private val fullLockPreviewOnDispatchTouchEventFlow:
        MutableStateFlow<((event: MotionEvent) -> Unit)?> =
        MutableStateFlow(null)
    private val fullLockUnfoldedPreviewOnDispatchTouchEventFlow:
        MutableStateFlow<((event: MotionEvent) -> Unit)?> =
        MutableStateFlow(null)
    private val fullHomePreviewOnDispatchTouchEventFlow:
        MutableStateFlow<((event: MotionEvent) -> Unit)?> =
        MutableStateFlow(null)
    private val fullHomeUnfoldedPreviewOnDispatchTouchEventFlow:
        MutableStateFlow<((event: MotionEvent) -> Unit)?> =
        MutableStateFlow(null)
    private var launchExtendedEffectWallpaperJob: Job? = null
    private var startIntentOnLaunchJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BaseFlags.get(requireContext()).isRefactorWallpaperPreviewScreenEnabled()) {
            throw IllegalStateException(
                "$this can only be used when " +
                    "refactor_wallpaper_preview_screen_flag is turned on."
            )
        }
        exitTransition = AnimationUtil.getFastFadeOutTransition()
        reenterTransition = AnimationUtil.getFastFadeInTransition()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        postponeEnterTransition()
        val isFoldable = displayUtils.hasMultiInternalDisplays()

        val displaySizes: DisplaySizes = wallpaperPreviewViewModel.displaySizes.value
        val lockScreenPreview = SurfaceView(context).apply { init() }
        val homeScreenPreview = SurfaceView(context).apply { init() }
        val lockScreenUnfoldedPreview: SurfaceView? =
            if (isFoldable) SurfaceView(context).apply { init() } else null
        val homeScreenUnfoldedPreview: SurfaceView? =
            if (isFoldable) SurfaceView(context).apply { init() } else null
        val onDispatchTouchEventReady:
            (
                previewTarget: PreviewTarget, onDispatchTouchEvent: (event: MotionEvent) -> Unit,
            ) -> Unit =
            { targetPreview, onDispatchTouchEvent ->
                when (targetPreview.screen) {
                    LOCK_SCREEN ->
                        when (targetPreview.deviceDisplayType) {
                            SINGLE,
                            FOLDED ->
                                fullLockPreviewOnDispatchTouchEventFlow.value = onDispatchTouchEvent
                            UNFOLDED ->
                                fullLockUnfoldedPreviewOnDispatchTouchEventFlow.value =
                                    onDispatchTouchEvent
                        }
                    HOME_SCREEN ->
                        when (targetPreview.deviceDisplayType) {
                            SINGLE,
                            FOLDED ->
                                fullHomePreviewOnDispatchTouchEventFlow.value = onDispatchTouchEvent
                            UNFOLDED ->
                                fullHomeUnfoldedPreviewOnDispatchTouchEventFlow.value =
                                    onDispatchTouchEvent
                        }
                }
            }

        fun bindPreviews(rootView: View) {
            val applicationContext: Context = context?.applicationContext ?: return
            val hostToken: IBinder =
                rootView.rootSurfaceControl?.inputTransferToken?.token ?: return
            val windowToken: IBinder = rootView.windowToken ?: return
            previewBindings?.forEach { it.releasePreview() }
            previewBindings =
                if (isFoldable)
                    PreviewBinder.bindFoldablePreviews(
                        applicationContext = applicationContext,
                        viewModel = wallpaperPreviewViewModel,
                        viewLifecycleOwner = viewLifecycleOwner,
                        liveWallpaperConnectionUtils = liveWallpaperConnectionUtils,
                        display = requireActivity().display,
                        hostToken = hostToken,
                        windowToken = windowToken,
                        lockScreenPreview = lockScreenPreview,
                        lockScreenUnfoldedPreview =
                            checkNotNull(lockScreenUnfoldedPreview) {
                                "lockScreenUnfoldedPreview can not be null for foldables."
                            },
                        homeScreenPreview = homeScreenPreview,
                        homeScreenUnfoldedPreview =
                            checkNotNull(homeScreenUnfoldedPreview) {
                                "lockScreenUnfoldedPreview can not be null for foldables."
                            },
                        displaySizes = displaySizes,
                        onDispatchTouchEventReady = onDispatchTouchEventReady,
                    )
                else
                    PreviewBinder.bindSinglePreviews(
                        applicationContext = applicationContext,
                        viewModel = wallpaperPreviewViewModel,
                        viewLifecycleOwner = viewLifecycleOwner,
                        liveWallpaperConnectionUtils = liveWallpaperConnectionUtils,
                        display = requireActivity().display,
                        hostToken = hostToken,
                        windowToken = windowToken,
                        lockScreenPreview = lockScreenPreview,
                        homeScreenPreview = homeScreenPreview,
                        displaySizes = displaySizes,
                        onDispatchTouchEventReady = onDispatchTouchEventReady,
                    )
        }

        // Note that we need to make sure the parent container view is attached to window, so that
        // the surface control's token and the container's window token are ready.
        // The host token is used by the external rendering to listen to its lifecycle, so that when
        // the token is dead, the external rendering can release resources accordingly.
        if (container?.isAttachedToWindow == true) {
            bindPreviews(container)
        } else {
            container?.addOnAttachStateChangeListener(
                object : OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(view: View) {
                        bindPreviews(container)
                    }

                    override fun onViewDetachedFromWindow(p0: View) {
                        // Do nothing intended
                    }
                }
            )
        }

        val extendedWallpaperEffectActivityLauncher: ActivityResultLauncher<Intent> =
            ExtendedWallpaperEffectsUtils.registerExtendedWallpaperEffectsActivityLauncher2(
                activity = requireActivity(),
                getApplicationContext = { context?.applicationContext },
                lifecycleOwner = viewLifecycleOwner,
                wallpaperPreviewViewModel = wallpaperPreviewViewModel,
                exitActivityOnCancel = wallpaperPreviewViewModel.launchedForWallpaperEffects,
                liveWallpaperConnectionUtils = liveWallpaperConnectionUtils,
                cleanWallpaperPreview = { previewBindings?.forEach { it.cleanWallpaperPreview() } },
            )

        val editorActivityLauncher =
            ExtendedWallpaperEffectsUtils.registerIntentLauncher(
                activity = requireActivity(),
                lifecycleOwner = viewLifecycleOwner,
                context = requireContext(),
                wallpaperPreviewViewModel = wallpaperPreviewViewModel,
                liveWallpaperConnectionUtils = liveWallpaperConnectionUtils,
                exitActivityOnCancel = wallpaperPreviewViewModel.launchSettingsOnStart,
            )

        // We allow launching the effects Activity only once when entering the wallpaper preview
        // screen with the intent flag of launchedForWallpaperEffects true.
        // This can prevent the effect Activity unexpected being started with Activity config
        // changes, e.g. orientation change and fold/unfold.
        if (
            wallpaperPreviewViewModel.launchedForWallpaperEffects &&
                !wallpaperPreviewViewModel.wallpaperEffectsLaunched
        ) {
            wallpaperPreviewViewModel.wallpaperEffectsLaunched = true
            wallpaperPreviewViewModel.wallpaper.value?.let { wallpaper ->
                launchExtendedEffectWallpaperJob = mainScope.launch {
                    ExtendedWallpaperEffectsUtils.startExtendedWallpaperEffects2(
                        wallpaper,
                        extendedWallpaperEffectActivityLauncher,
                        requireActivity().applicationContext,
                        liveWallpaperConnectionUtils,
                        defaultSelectedEffect = wallpaperPreviewViewModel.defaultSelectedEffect,
                    )
                }
            }
        } else if (wallpaperPreviewViewModel.launchSettingsOnStart) {
            (wallpaperPreviewViewModel.wallpaper.value as? LiveWallpaperModel)
                ?.liveWallpaperData
                ?.getEditActivityIntent(isCreateNew = false)
                ?.let { editIntent ->
                    wallpaperPreviewViewModel.launchSettingsOnStart = false
                    startIntentOnLaunchJob = mainScope.launch {
                        navigateToEditScreen(editIntent, editorActivityLauncher)
                    }
                }
        }

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                PlatformTheme {
                    val isFocusRingsEnabled = remember {
                        BaseFlags.get(requireContext()).isFocusRingsEnabled()
                    }

                    val rippleConfiguration =
                        if (isFocusRingsEnabled) {
                            InsetFocusRingRippleThemeConfiguration
                        } else {
                            LocalRippleThemeConfiguration.current
                        }

                    CompositionLocalProvider(
                        LocalRippleThemeConfiguration provides rippleConfiguration
                    ) {
                        WallpaperPreviewRootContent(
                            isFoldable = isFoldable,
                            lockScreenPreview = lockScreenPreview,
                            lockScreenUnfoldedPreview = lockScreenUnfoldedPreview,
                            homeScreenPreview = homeScreenPreview,
                            homeScreenUnfoldedPreview = homeScreenUnfoldedPreview,
                            displaySizes = displaySizes,
                            extendedWallpaperEffectActivityLauncher =
                                extendedWallpaperEffectActivityLauncher,
                            editorActivityLauncher = editorActivityLauncher,
                        )
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        previewBindings?.forEach { it.releasePreview() }
        previewBindings = null
        Screen.entries.forEach { screen ->
            DeviceDisplayType.entries.forEach { deviceDisplayType ->
                wallpaperPreviewViewModel.setPreviewReady2(
                    PreviewTarget(screen, deviceDisplayType),
                    false,
                )
            }
        }
        launchExtendedEffectWallpaperJob?.cancel()
        launchExtendedEffectWallpaperJob = null
        startIntentOnLaunchJob?.cancel()
        startIntentOnLaunchJob = null
        super.onDestroyView()
    }

    @Composable
    fun WallpaperPreviewRootContent(
        isFoldable: Boolean,
        lockScreenPreview: SurfaceView,
        lockScreenUnfoldedPreview: SurfaceView?,
        homeScreenPreview: SurfaceView,
        homeScreenUnfoldedPreview: SurfaceView?,
        displaySizes: DisplaySizes,
        extendedWallpaperEffectActivityLauncher: ActivityResultLauncher<Intent>,
        editorActivityLauncher: ActivityResultLauncher<Intent>,
        modifier: Modifier = Modifier,
    ) {
        var initialSceneIdentity by rememberSaveable { mutableStateOf(SceneIdentity.SmallPreview) }
        val initialScene =
            getInitialScene(initialSceneIdentity, activity?.isInMultiWindowMode == true)
        val sceneState =
            rememberMutableSceneTransitionLayoutState(
                initialScene = initialScene,
                transitions = remember { sceneTransitions(isFoldable) },
            )

        LaunchedEffect(sceneState.currentScene) {
            initialSceneIdentity = sceneState.currentScene.identity as SceneIdentity
            wallpaperPreviewViewModel.setShouldForceDesktopFullscreen(
                !isSceneCompatibleWithWindowedMode(sceneState.currentScene)
            )
        }

        // Pager state needs to be outside the scope of the SceneTransitionLayout so that after
        // transitioning back to the small preview scene, the selected page index can be retained.
        val smallPreviewPagerState: PagerState =
            rememberPagerState(
                initialPage = wallpaperPreviewViewModel.getSmallPreviewTabIndex(),
                pageCount = { wallpaperPreviewViewModel.smallPreviewTabs.size },
            )
        // Separate page states are needed for the preview config scene and apply wallpaper scenes
        // on foldables, because when alwaysCompose is true, the scene is composed even when not
        // active. Having a separate PagerState allows the other scenes to manage their pagers
        // independently while still syncing with the main pagerState used in SmallPreviewScene.
        // TODO (b/543895910): combine PreviewConfigScene with SmallPreviewScene & remove pagerState
        val previewConfigPagerState: PagerState? =
            if (isFoldable) {
                rememberPagerState(
                        initialPage = smallPreviewPagerState.currentPage,
                        pageCount = { smallPreviewPagerState.pageCount },
                    )
                    .also { LaunchedSyncPagerState(smallPreviewPagerState, it) }
            } else {
                null
            }
        val applyWallpaperScenePagerState: PagerState? =
            if (isFoldable) {
                rememberPagerState(
                        initialPage = smallPreviewPagerState.currentPage,
                        pageCount = { smallPreviewPagerState.pageCount },
                    )
                    .also { LaunchedSyncPagerState(smallPreviewPagerState, it) }
            } else {
                null
            }

        // Observes TalkBack accessibility focus events on Compose virtual nodes and scrolls the
        // pager to the corresponding page so the focused preview card is fully visible.
        ScrollToPageOnAccessibilityFocus(
            sceneState = sceneState,
            smallPreviewPagerState = smallPreviewPagerState,
            previewConfigPagerState = previewConfigPagerState,
            applyWallpaperPagerState = applyWallpaperScenePagerState,
        )

        val fullLockPreviewOnDispatchTouchEvent: ((event: MotionEvent) -> Unit)? by
            fullLockPreviewOnDispatchTouchEventFlow.collectAsStateWithLifecycle(null)
        val fullLockUnfoldedPreviewOnDispatchTouchEvent: ((event: MotionEvent) -> Unit)? by
            fullLockUnfoldedPreviewOnDispatchTouchEventFlow.collectAsStateWithLifecycle(null)
        val fullHomePreviewOnDispatchTouchEvent: ((event: MotionEvent) -> Unit)? by
            fullHomePreviewOnDispatchTouchEventFlow.collectAsStateWithLifecycle(null)
        val fullHomeUnfoldedPreviewOnDispatchTouchEvent: ((event: MotionEvent) -> Unit)? by
            fullHomeUnfoldedPreviewOnDispatchTouchEventFlow.collectAsStateWithLifecycle(null)

        SceneTransitionLayout(state = sceneState, modifier = modifier) {
            // The order of the scene here matters. During transitions the first defined scene will
            // be drawn below the second, scene, which will be drawn below the third one, etc.
            scene(Scenes.SmallPreview) {
                if (isDesktopUi) {
                    DesktopPreviewScene(
                        viewModel = wallpaperPreviewViewModel,
                        sceneState = sceneState,
                        pagerState = smallPreviewPagerState,
                        lockScreenPreview = lockScreenPreview,
                        homeScreenPreview = homeScreenPreview,
                        displaySizes = displaySizes,
                        logger = logger,
                        onNavigateToEditScreen = { intent ->
                            navigateToEditScreen(intent, editorActivityLauncher)
                        },
                        onStartShareActivity = { intent ->
                            shareActivityResultLauncher.launch(intent)
                        },
                        extendedWallpaperEffectActivityLauncher =
                            extendedWallpaperEffectActivityLauncher,
                        editorActivityLauncher = editorActivityLauncher,
                        onWallpaperApplied = ::onWallpaperApplied,
                    )
                } else {
                    SmallWallpaperPreviewScene(
                        isFoldable = isFoldable,
                        viewModel = wallpaperPreviewViewModel,
                        sceneState = sceneState,
                        pagerState = smallPreviewPagerState,
                        lockScreenPreview = lockScreenPreview,
                        lockScreenUnfoldedPreview = lockScreenUnfoldedPreview,
                        homeScreenPreview = homeScreenPreview,
                        homeScreenUnfoldedPreview = homeScreenUnfoldedPreview,
                        displaySizes = displaySizes,
                        logger = logger,
                        onFinishActivity = ::onWallpaperApplied,
                        onNavigateToEditScreen = { intent ->
                            navigateToEditScreen(intent, editorActivityLauncher)
                        },
                        onStartShareActivity = { intent ->
                            shareActivityResultLauncher.launch(intent)
                        },
                        extendedWallpaperEffectActivityLauncher =
                            extendedWallpaperEffectActivityLauncher,
                        editorActivityLauncher = editorActivityLauncher,
                    )
                }
            }
            if (photoShuffleFlag()) {
                scene(
                    key = Scenes.ConfigurePreview,
                    userActions = mapOf(Back to Scenes.SmallPreview),
                    // For foldables, we need to compose the scene first since the scene is
                    // comparatively heavier to compose. It can introduce jank if it composes on the
                    // fly when transition starts.
                    alwaysCompose = isFoldable,
                ) {
                    val configViewModel by
                        wallpaperPreviewViewModel.livePreviewConfigViewModel
                            .collectAsStateWithLifecycle(initialValue = null)
                    configViewModel?.let { viewModel ->
                        val liveModel = viewModel.liveModel
                        val title = viewModel.label ?: stringResource(R.string.preview)
                        PreviewConfigScene(
                            title = title,
                            isFoldable = isFoldable,
                            previewViewModel = wallpaperPreviewViewModel,
                            sceneState = sceneState,
                            pagerState = previewConfigPagerState ?: smallPreviewPagerState,
                            lockScreenPreview = lockScreenPreview,
                            lockScreenUnfoldedPreview = lockScreenUnfoldedPreview,
                            homeScreenPreview = homeScreenPreview,
                            homeScreenUnfoldedPreview = homeScreenUnfoldedPreview,
                            displaySizes = displaySizes,
                            configViewModel = viewModel,
                            onCancel = {
                                wallpaperPreviewViewModel.resetCurrentDescription()
                                viewModel.reset()
                            },
                            onDone = {
                                wallpaperPreviewViewModel.updatePreviewWithCurrentDescription(
                                    liveModel
                                )
                            },
                        )
                    }
                }
            }
            // Apply wallpaper scene
            scene(
                key = Scenes.ApplyWallpaper,
                userActions = mapOf(Back to Scenes.SmallPreview),
                // For foldables, we need to compose the scene first since the scene is
                // comparatively heavier to compose. It can introduce jank if it composes on the fly
                // when transition starts.
                alwaysCompose = isFoldable,
            ) {
                ApplyWallpaperScene(
                    isFoldable = isFoldable,
                    viewModel = wallpaperPreviewViewModel,
                    sceneState = sceneState,
                    foldablePreviewPagerState = applyWallpaperScenePagerState,
                    lockScreenPreview = lockScreenPreview,
                    lockScreenUnfoldedPreview = lockScreenUnfoldedPreview,
                    homeScreenPreview = homeScreenPreview,
                    homeScreenUnfoldedPreview = homeScreenUnfoldedPreview,
                    displaySizes = displaySizes,
                    onWallpaperApplied = ::onWallpaperApplied,
                )
            }
            // Full preview scene
            if (isFoldable) {
                scene(Scenes.FullLockPreview, userActions = mapOf(Back to Scenes.SmallPreview)) {
                    FullWallpaperPreviewScene(
                        viewModel = wallpaperPreviewViewModel,
                        sceneState = sceneState,
                        previewTarget = PreviewTarget(LOCK_SCREEN, FOLDED),
                        displaySizes = displaySizes,
                        preview = lockScreenPreview,
                        onDispatchTouchEvent = fullLockPreviewOnDispatchTouchEvent,
                    )
                }
                scene(Scenes.FullHomePreview, userActions = mapOf(Back to Scenes.SmallPreview)) {
                    FullWallpaperPreviewScene(
                        viewModel = wallpaperPreviewViewModel,
                        sceneState = sceneState,
                        previewTarget = PreviewTarget(HOME_SCREEN, FOLDED),
                        displaySizes = displaySizes,
                        preview = homeScreenPreview,
                        onDispatchTouchEvent = fullHomePreviewOnDispatchTouchEvent,
                    )
                }
                scene(
                    Scenes.FullLockUnfoldedPreview,
                    userActions = mapOf(Back to Scenes.SmallPreview),
                ) {
                    FullWallpaperPreviewScene(
                        viewModel = wallpaperPreviewViewModel,
                        sceneState = sceneState,
                        previewTarget = PreviewTarget(LOCK_SCREEN, UNFOLDED),
                        displaySizes = displaySizes,
                        preview = checkNotNull(lockScreenUnfoldedPreview),
                        onDispatchTouchEvent = fullLockUnfoldedPreviewOnDispatchTouchEvent,
                    )
                }
                scene(
                    Scenes.FullHomeUnfoldedPreview,
                    userActions = mapOf(Back to Scenes.SmallPreview),
                ) {
                    FullWallpaperPreviewScene(
                        viewModel = wallpaperPreviewViewModel,
                        sceneState = sceneState,
                        previewTarget = PreviewTarget(HOME_SCREEN, UNFOLDED),
                        displaySizes = displaySizes,
                        preview = checkNotNull(homeScreenUnfoldedPreview),
                        onDispatchTouchEvent = fullHomeUnfoldedPreviewOnDispatchTouchEvent,
                    )
                }
            } else {
                scene(Scenes.FullLockPreview, userActions = mapOf(Back to Scenes.SmallPreview)) {
                    FullWallpaperPreviewScene(
                        viewModel = wallpaperPreviewViewModel,
                        sceneState = sceneState,
                        previewTarget = PreviewTarget(LOCK_SCREEN, SINGLE),
                        displaySizes = displaySizes,
                        preview = lockScreenPreview,
                        onDispatchTouchEvent = fullLockPreviewOnDispatchTouchEvent,
                    )
                }
                scene(Scenes.FullHomePreview, userActions = mapOf(Back to Scenes.SmallPreview)) {
                    FullWallpaperPreviewScene(
                        viewModel = wallpaperPreviewViewModel,
                        sceneState = sceneState,
                        previewTarget = PreviewTarget(HOME_SCREEN, SINGLE),
                        displaySizes = displaySizes,
                        preview = homeScreenPreview,
                        onDispatchTouchEvent = fullHomePreviewOnDispatchTouchEvent,
                    )
                }
            }
        }
    }

    private fun sceneTransitions(isFoldable: Boolean): SceneTransitions {
        return transitions {
            from(Scenes.SmallPreview, to = Scenes.ApplyWallpaper) {
                spec = tween(durationMillis = 350)
                timestampRange(endMillis = 150) {
                    fade(Elements.SmallPreviewTopToolbar)
                    fade(Elements.SmallPreviewBottomActionBar)
                }
                timestampRange(startMillis = 200) {
                    fade(Elements.ApplyWallpaperTitle)
                    fade(Elements.ApplyWallpaperLockScreenCheckbox)
                    fade(Elements.ApplyWallpaperHomeScreenCheckbox)
                    fade(Elements.ApplyWallpaperBottomButtons)
                }
            }
            from(Scenes.SmallPreview, to = Scenes.FullLockPreview) {
                smallPreviewToFullPreviewTransitionSpec()
            }
            from(Scenes.SmallPreview, to = Scenes.FullHomePreview) {
                smallPreviewToFullPreviewTransitionSpec()
            }
            if (isFoldable) {
                from(Scenes.SmallPreview, to = Scenes.FullLockUnfoldedPreview) {
                    smallPreviewToFullPreviewTransitionSpec()
                }
                from(Scenes.SmallPreview, to = Scenes.FullHomeUnfoldedPreview) {
                    smallPreviewToFullPreviewTransitionSpec()
                }
            }
            from(Scenes.SmallPreview, to = Scenes.ConfigurePreview) {
                spec = tween(durationMillis = 350)
                timestampRange(endMillis = 150) {
                    fade(Elements.SmallPreviewTopToolbar)
                    fade(Elements.SmallPreviewBottomActionBar)
                }
                timestampRange(startMillis = 200) {
                    fade(Elements.PreviewConfigTopToolbar)
                    fade(Elements.PreviewConfigFloatingSheet)
                }
            }
            from(Scenes.ConfigurePreview, to = Scenes.FullLockPreview) {
                previewConfigToFullPreviewTransitionSpec()
            }
            from(Scenes.ConfigurePreview, to = Scenes.FullHomePreview) {
                previewConfigToFullPreviewTransitionSpec()
            }
            if (isFoldable) {
                from(Scenes.ConfigurePreview, to = Scenes.FullLockUnfoldedPreview) {
                    previewConfigToFullPreviewTransitionSpec()
                }
                from(Scenes.ConfigurePreview, to = Scenes.FullHomeUnfoldedPreview) {
                    previewConfigToFullPreviewTransitionSpec()
                }
            }
        }
    }

    private fun TransitionBuilder.smallPreviewToFullPreviewTransitionSpec() {
        spec = tween(durationMillis = 350)
        timestampRange(endMillis = 150) {
            fade(Elements.SmallPreviewTopToolbar)
            fade(Elements.SmallPreviewBottomActionBar)
        }
        timestampRange(startMillis = 200) {
            fade(Elements.FullPreviewTopToolbar)
            fade(Elements.FullPreviewBackground)
        }
        timestampRange(startMillis = 350) { fade(Elements.FullPreviewTooltip) }
    }

    private fun TransitionBuilder.previewConfigToFullPreviewTransitionSpec() {
        spec = tween(durationMillis = 350)
        timestampRange(endMillis = 150) {
            fade(Elements.PreviewConfigTopToolbar)
            fade(Elements.PreviewConfigFloatingSheet)
        }
        timestampRange(startMillis = 200) {
            fade(Elements.FullPreviewTopToolbar)
            fade(Elements.FullPreviewBackground)
        }
        timestampRange(startMillis = 350) { fade(Elements.FullPreviewTooltip) }
    }

    @Composable
    private fun LaunchedSyncPagerState(pagerStateA: PagerState, pagerStateB: PagerState) {
        LaunchedEffect(pagerStateA, pagerStateB) {
            snapshotFlow {
                    // Pair the current pages of both states
                    pagerStateA.currentPage to pagerStateB.currentPage
                }
                .collect { (currentPageA, currentPageB) ->
                    if (currentPageA != currentPageB) {
                        // Sync the 'inactive' pager to the primary.
                        if (pagerStateA.isScrollInProgress) {
                            pagerStateB.scrollToPage(currentPageA)
                        } else if (pagerStateB.isScrollInProgress) {
                            pagerStateA.scrollToPage(currentPageB)
                        } else {
                            // This is to prevent infinite loop if both of the pager states
                            // are not scroll in progress, which should not happen.
                            pagerStateB.scrollToPage(currentPageA)
                        }
                    }
                }
        }
    }

    private fun onWallpaperApplied() {
        // should invalidate live wallpaper cache for any wallpaper that is set
        wallpaperPreviewViewModel.wallpaper.value?.let {
            categoryWallpapersRepository.invalidateCache(it.commonWallpaperData.id.collectionId)
        }

        activity?.let { activityReference ->
            if (wallpaperPreviewViewModel.isNewTask) {
                activityReference.window?.exitTransition = Slide(Gravity.END)
                val launchSource =
                    activityReference.intent.getStringExtra(WALLPAPER_LAUNCH_SOURCE)
                        ?: LAUNCH_SOURCE_SETTINGS_HOMEPAGE
                val intent = Intent(activityReference, CustomizationPickerActivity::class.java)
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)

                intent.putExtra(WALLPAPER_LAUNCH_SOURCE, launchSource)

                intent.putExtra(SHOW_WALLPAPER_APPLIED_TOAST, true)

                activityReference.startActivity(
                    intent,
                    ActivityOptions.makeSceneTransitionAnimation(activityReference).toBundle(),
                )
            } else {
                activityReference.setResult(RESULT_OK)
            }

            if (
                BaseFlags.get(activityReference.applicationContext).enableMagicFlow() &&
                    wallpaperPreviewViewModel.isNewTask
            ) {
                activityReference.finishAndRemoveTask()
            } else {
                activityReference.finish()
            }
        }
    }

    private fun getInitialScene(
        sceneIdentity: SceneIdentity,
        isInMultiWindowMode: Boolean,
    ): SceneKey {
        val sceneKey = getSceneKeyFromSceneIdentity(sceneIdentity)
        if (!isInMultiWindowMode) {
            return sceneKey
        }
        return if (isSceneCompatibleWithWindowedMode(sceneKey)) sceneKey else Scenes.SmallPreview
    }

    private fun getSceneKeyFromSceneIdentity(sceneIdentity: SceneIdentity): SceneKey {
        return when (sceneIdentity) {
            SceneIdentity.SmallPreview -> Scenes.SmallPreview
            SceneIdentity.ApplyWallpaper -> Scenes.ApplyWallpaper
            SceneIdentity.FullLockPreview -> Scenes.FullLockPreview
            SceneIdentity.FullLockUnfoldedPreview -> Scenes.FullLockUnfoldedPreview
            SceneIdentity.FullHomePreview -> Scenes.FullHomePreview
            SceneIdentity.FullHomeUnfoldedPreview -> Scenes.FullHomeUnfoldedPreview
            SceneIdentity.ConfigurePreview -> Scenes.ConfigurePreview
        }
    }

    private fun navigateToEditScreen(intent: Intent, launcher: ActivityResultLauncher<Intent>) {
        val liveModel = (wallpaperPreviewViewModel.wallpaper.value as? LiveWallpaperModel) ?: return
        val isCreative = liveModel.creativeWallpaperData != null
        val isExtended =
            ExtendedWallpaperEffectsUtils.isExtendedEffectWallpaper(
                requireContext(),
                liveModel.liveWallpaperData.systemWallpaperInfo.component,
            )
        if (isCreative && !isExtended) {
            // Creative wallpapers should follow the creative wallpaper flow, except for extended
            // effects - extended shouldn't end up here, this is just a failsafe
            findNavController()
                .navigate(
                    resId = R.id.action_wallpaperPreviewFragment_to_creativeEditPreviewFragment,
                    args = Bundle().apply { putParcelable(ARG_EDIT_INTENT, intent) },
                )
        } else {
            // For other edit events, just launch the edit intent directly
            ExtendedWallpaperEffectsUtils.launchIntent(intent, wallpaperPreviewViewModel, launcher)
        }
    }

    companion object {
        const val ARG_EDIT_INTENT = "arg_edit_intent"

        fun isSceneCompatibleWithWindowedMode(sceneKey: SceneKey): Boolean {
            return when (sceneKey) {
                Scenes.FullLockPreview,
                Scenes.FullLockUnfoldedPreview,
                Scenes.FullHomePreview,
                Scenes.FullHomeUnfoldedPreview -> false
                else -> true
            }
        }

        // Z-order of the surface view. -1 positions the surface view immediately behind the
        // application's main window.
        private const val SURFACE_VIEW_ORDER_FRONT: Int = -1
        // Z-order of the surface view. -2 positions the surface view behind the one of composition
        // order -1.
        private const val SURFACE_VIEW_ORDER_BACK: Int = -2

        fun SurfaceView.init() {
            compositionOrder = SURFACE_VIEW_ORDER_FRONT
            isVisible = false
            // Disables click and focus to avoid accessibility. We should implement accessibility
            // directly on the Compose component, rather than the tranditioncal Android view.
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }

        // Bring the surface view to the composition order of -1
        fun SurfaceView.toFront() {
            compositionOrder = SURFACE_VIEW_ORDER_FRONT
        }

        // Bring the surface view to the composition order of -2
        fun SurfaceView.toBack() {
            compositionOrder = SURFACE_VIEW_ORDER_BACK
        }
    }
}
