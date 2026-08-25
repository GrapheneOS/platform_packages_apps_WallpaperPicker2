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

package com.android.wallpaper.picker.preview.ui.view.previewpager

import android.view.SurfaceView
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.MutableSceneTransitionLayoutState
import com.android.wallpaper.R
import com.android.wallpaper.model.Screen
import com.android.wallpaper.model.Screen.HOME_SCREEN
import com.android.wallpaper.model.Screen.LOCK_SCREEN
import com.android.wallpaper.model.wallpaper.DeviceDisplayType
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.FOLDED
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.SINGLE
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.UNFOLDED
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.Companion.toBack
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.Companion.toFront
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.Elements
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.Scenes
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.SharedElements
import com.android.wallpaper.picker.preview.ui.view.ApplyWallpaperScene
import com.android.wallpaper.picker.preview.ui.view.LabelCheckbox
import com.android.wallpaper.picker.preview.ui.view.PreviewScreen
import com.android.wallpaper.picker.preview.ui.view.SmallWallpaperPreviewScene
import com.android.wallpaper.picker.preview.ui.view.getRoundedCornerShape
import com.android.wallpaper.picker.preview.ui.view.rememberPreviewIndication
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel.DisplaySizes
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel.PreviewTarget
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val MIN_HORIZONTAL_PADDING = 48.dp
private val MIN_VERTICAL_PADDING = 8.dp
private val SPACE_BETWEEN_PREVIEWS = 8.dp
private val PAGE_SPACING = 16.dp
private val CHECKBOX_MIN_HEIGHT = 48.dp
private val CHECKBOX_TOP_SPACING = 8.dp

data class PagerCheckBoxViewModel(
    val disableApplyWallpaperSelectionCheckBox: Boolean,
    val isLockScreenChecked: Boolean,
    val isHomeScreenChecked: Boolean,
    val onCheckChanged: ((screen: Screen) -> Unit),
)

/**
 * The preview pager that is used in [SmallWallpaperPreviewScene] and [ApplyWallpaperScene]. It is
 * used for the case when the device is a foldable that has 2 screens (folded and unfolded).
 *
 * @param enableNavToFullPreview This should be true when we want to navigate to full preview on
 *   preview clicked.
 */
@Composable
fun ContentScope.FoldablePreviewPager(
    viewModel: WallpaperPreviewViewModel,
    sceneState: MutableSceneTransitionLayoutState,
    pagerState: PagerState,
    lockScreenPreview: SurfaceView,
    lockScreenUnfoldedPreview: SurfaceView,
    homeScreenPreview: SurfaceView,
    homeScreenUnfoldedPreview: SurfaceView,
    displaySizes: DisplaySizes,
    enableNavToFullPreview: Boolean,
    pagerCheckBoxViewModel: PagerCheckBoxViewModel?,
    modifier: Modifier = Modifier,
) {
    val coroutineScope: CoroutineScope = rememberCoroutineScope()
    val customIndication = rememberPreviewIndication(shape = FOLDED.getRoundedCornerShape())
    val customIndicationUnfolded =
        rememberPreviewIndication(shape = UNFOLDED.getRoundedCornerShape())

    val foldedRatio: Float = displaySizes.folded.x.toFloat() / displaySizes.folded.y.toFloat()
    val unfoldedRatio: Float = displaySizes.unfolded.x.toFloat() / displaySizes.unfolded.y.toFloat()
    val combinedRatio: Float = foldedRatio + unfoldedRatio

    // This function will move the selected surface view to the top among all surface views. In the
    // case of overlapping, the animated, selected surface will be always on top.
    fun moveSurfaceViewToTop(previewTarget: PreviewTarget) {
        val screen: Screen = previewTarget.screen
        val deviceDisplayType: DeviceDisplayType = previewTarget.deviceDisplayType
        check(previewTarget.deviceDisplayType != SINGLE) {
            "FoldablePreviewPager does not allow device display type to be SINGLE"
        }
        lockScreenPreview.apply {
            if (screen == LOCK_SCREEN && deviceDisplayType == FOLDED) toFront() else toBack()
        }
        lockScreenUnfoldedPreview.apply {
            if (screen == LOCK_SCREEN && deviceDisplayType == UNFOLDED) toFront() else toBack()
        }
        homeScreenPreview.apply {
            if (screen == HOME_SCREEN && deviceDisplayType == FOLDED) toFront() else toBack()
        }
        homeScreenUnfoldedPreview.apply {
            if (screen == HOME_SCREEN && deviceDisplayType == UNFOLDED) toFront() else toBack()
        }
    }

    BoxWithConstraints(modifier) {
        // When pagerCheckBoxViewModel is no null, show the check box
        val minCheckboxHeight: Dp =
            if (pagerCheckBoxViewModel != null) CHECKBOX_MIN_HEIGHT + CHECKBOX_TOP_SPACING else 0.dp
        val availableWidth: Dp = maxWidth - MIN_HORIZONTAL_PADDING * 2 - SPACE_BETWEEN_PREVIEWS
        val availableHeight: Dp = maxHeight - MIN_VERTICAL_PADDING * 2 - minCheckboxHeight
        val pagerRatio: Float = availableWidth / availableHeight
        val isPreviewFillMaxHeight: Boolean = pagerRatio > combinedRatio
        val pageWidth: Dp =
            (if (isPreviewFillMaxHeight) availableHeight * combinedRatio else availableWidth) +
                SPACE_BETWEEN_PREVIEWS
        val previewHeight: Dp =
            if (isPreviewFillMaxHeight) availableHeight else availableWidth / combinedRatio
        val pageHeight: Dp = previewHeight + minCheckboxHeight

        HorizontalPager(
            pagerState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                // Use content padding to center the selected page horizontally and vertically
                PaddingValues(
                    horizontal = (maxWidth - pageWidth) / 2,
                    vertical = (maxHeight - pageHeight) / 2,
                ),
            pageSpacing = PAGE_SPACING,
            beyondViewportPageCount = 1,
        ) { page ->
            val screen: Screen = if (page == 0) LOCK_SCREEN else HOME_SCREEN
            val previewTarget: PreviewTarget =
                when (screen) {
                    LOCK_SCREEN -> PreviewTarget(LOCK_SCREEN, FOLDED)
                    HOME_SCREEN -> PreviewTarget(HOME_SCREEN, FOLDED)
                }
            val previewTargetUnfolded: PreviewTarget =
                when (screen) {
                    LOCK_SCREEN -> PreviewTarget(LOCK_SCREEN, UNFOLDED)
                    HOME_SCREEN -> PreviewTarget(HOME_SCREEN, UNFOLDED)
                }
            // We have to remember the onClick flow since the function onSmallPreviewClicked() will
            // create a new flow every time when it is called. If we don't remember the flow, this
            // will potentially cause infinite recompositions.
            val onClickFlow = remember {
                viewModel.onSmallPreviewClicked(
                    previewTarget.screen,
                    previewTarget.deviceDisplayType,
                ) {
                    if (enableNavToFullPreview) {
                        moveSurfaceViewToTop(previewTarget)
                        sceneState.setTargetScene(
                            targetScene =
                                when (screen) {
                                    LOCK_SCREEN -> Scenes.FullLockPreview
                                    HOME_SCREEN -> Scenes.FullHomePreview
                                },
                            animationScope = coroutineScope,
                        )
                    }
                }
            }
            val onClickUnfoldedFlow = remember {
                viewModel.onSmallPreviewClicked(
                    screen = previewTargetUnfolded.screen,
                    deviceDisplayType = previewTargetUnfolded.deviceDisplayType,
                ) {
                    if (enableNavToFullPreview) {
                        moveSurfaceViewToTop(previewTargetUnfolded)
                        sceneState.setTargetScene(
                            targetScene =
                                when (screen) {
                                    LOCK_SCREEN -> Scenes.FullLockUnfoldedPreview
                                    HOME_SCREEN -> Scenes.FullHomeUnfoldedPreview
                                },
                            animationScope = coroutineScope,
                        )
                    }
                }
            }
            val onClick: (() -> Unit)? by onClickFlow.collectAsStateWithLifecycle(null)
            val onClickUnfolded by onClickUnfoldedFlow.collectAsStateWithLifecycle(null)

            val foldedPreview = if (page == 0) lockScreenPreview else homeScreenPreview
            val unfoldedPreview =
                if (page == 0) lockScreenUnfoldedPreview else homeScreenUnfoldedPreview

            val interactionSource = remember { MutableInteractionSource() }
            val interactionSourceUnfolded = remember { MutableInteractionSource() }
            val focusInteraction = remember { mutableStateOf<FocusInteraction.Focus?>(null) }
            val focusInteractionUnfolded = remember {
                mutableStateOf<FocusInteraction.Focus?>(null)
            }

            val screenName =
                stringResource(
                    when (screen) {
                        LOCK_SCREEN -> R.string.lock_screen_message
                        HOME_SCREEN -> R.string.home_screen_message
                    }
                )
            val foldedState = stringResource(R.string.folded_device_state_description)
            val unfoldedState = stringResource(R.string.unfolded_device_state_description)
            val descriptionFormat =
                stringResource(R.string.wallpaper_preview_card_content_description_non_editable)

            // Set accessibility, click, and focus listeners on the legacy Views
            DisposableEffect(foldedPreview, unfoldedPreview, onClick, onClickUnfolded, page) {
                foldedPreview.contentDescription =
                    String.format(descriptionFormat, screenName, foldedState)
                unfoldedPreview.contentDescription =
                    String.format(descriptionFormat, screenName, unfoldedState)

                val delegate =
                    object : android.view.View.AccessibilityDelegate() {
                        override fun performAccessibilityAction(
                            host: android.view.View,
                            action: Int,
                            args: android.os.Bundle?,
                        ): Boolean {
                            if (
                                action ==
                                    android.view.accessibility.AccessibilityNodeInfo
                                        .ACTION_ACCESSIBILITY_FOCUS
                            ) {
                                if (pagerState.currentPage != page) {
                                    coroutineScope.launch {
                                        // We introduce a small delay to allow the layout and focus
                                        // pass to settle before initiating the scroll animation.
                                        delay(50.milliseconds)
                                        if (pagerState.currentPage != page) {
                                            try {
                                                pagerState.animateScrollToPage(page)
                                            } catch (e: Exception) {
                                                // Silent fail
                                            }
                                        }
                                    }
                                }
                            }
                            return super.performAccessibilityAction(host, action, args)
                        }
                    }

                foldedPreview.accessibilityDelegate = delegate
                unfoldedPreview.accessibilityDelegate = delegate

                // Folded Click
                foldedPreview.setOnClickListener {
                    if (pagerState.currentPage != page) {
                        coroutineScope.launch { pagerState.animateScrollToPage(page) }
                    }
                    onClick?.invoke()
                }

                // Unfolded Click
                unfoldedPreview.setOnClickListener {
                    if (pagerState.currentPage != page) {
                        coroutineScope.launch { pagerState.animateScrollToPage(page) }
                    }
                    onClickUnfolded?.invoke()
                }

                // Folded Focus (Keyboard)
                foldedPreview.setOnFocusChangeListener { _, hasFocus ->
                    // Trigger scroll on focus. We introduce a small delay to allow the layout
                    // and focus pass to settle before initiating the scroll animation.
                    if (hasFocus && pagerState.currentPage != page) {
                        coroutineScope.launch {
                            delay(50.milliseconds)
                            if (pagerState.currentPage != page) {
                                try {
                                    pagerState.animateScrollToPage(page)
                                } catch (e: Exception) {
                                    // Silent fail
                                }
                            }
                        }
                    }
                    coroutineScope.launch {
                        if (hasFocus) {
                            focusInteraction.value =
                                FocusInteraction.Focus().also { interactionSource.emit(it) }
                        } else {
                            focusInteraction.value?.let {
                                interactionSource.emit(FocusInteraction.Unfocus(it))
                                focusInteraction.value = null
                            }
                        }
                    }
                }

                // Unfolded Focus (Keyboard)
                unfoldedPreview.setOnFocusChangeListener { _, hasFocus ->
                    // Trigger scroll on focus. We introduce a small delay to allow the layout
                    // and focus pass to settle before initiating the scroll animation.
                    if (hasFocus && pagerState.currentPage != page) {
                        coroutineScope.launch {
                            delay(50.milliseconds)
                            if (pagerState.currentPage != page) {
                                try {
                                    pagerState.animateScrollToPage(page)
                                } catch (e: Exception) {
                                    // Silent fail
                                }
                            }
                        }
                    }
                    coroutineScope.launch {
                        if (hasFocus) {
                            focusInteractionUnfolded.value =
                                FocusInteraction.Focus().also { interactionSourceUnfolded.emit(it) }
                        } else {
                            focusInteractionUnfolded.value?.let {
                                interactionSourceUnfolded.emit(FocusInteraction.Unfocus(it))
                                focusInteractionUnfolded.value = null
                            }
                        }
                    }
                }

                onDispose {
                    foldedPreview.accessibilityDelegate = null
                    foldedPreview.setOnClickListener(null)
                    // The shared preview is only clickable in this pager
                    foldedPreview.isClickable = false
                    foldedPreview.onFocusChangeListener = null
                    // Keep the shared preview focusable so that accessibility can pick up
                    foldedPreview.isFocusable = true

                    unfoldedPreview.accessibilityDelegate = null
                    unfoldedPreview.setOnClickListener(null)
                    // The shared preview is only clickable in this pager
                    unfoldedPreview.isClickable = false
                    unfoldedPreview.onFocusChangeListener = null
                    // Keep the shared preview focusable so that accessibility can pick up
                    unfoldedPreview.isFocusable = true
                }
            }

            Column(
                modifier = Modifier.size(pageWidth, pageHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(SPACE_BETWEEN_PREVIEWS, Alignment.CenterHorizontally),
                ) {
                    // The folded preview
                    MovableElement(
                        key =
                            when (screen) {
                                LOCK_SCREEN -> SharedElements.LockScreen
                                HOME_SCREEN -> SharedElements.HomeScreen
                            },
                        modifier = Modifier.fillMaxHeight().aspectRatio(foldedRatio),
                    ) {
                        content {
                            PreviewScreen(
                                preview = foldedPreview,
                                viewModel = viewModel,
                                previewTarget = previewTarget,
                                modifier =
                                    Modifier.fillMaxSize()
                                        .clip(FOLDED.getRoundedCornerShape())
                                        .indication(interactionSource, customIndication),
                            )
                        }
                    }
                    // The unfolded preview
                    MovableElement(
                        key =
                            when (screen) {
                                LOCK_SCREEN -> SharedElements.LockScreenUnfolded
                                HOME_SCREEN -> SharedElements.HomeScreenUnfolded
                            },
                        modifier = Modifier.fillMaxHeight().aspectRatio(unfoldedRatio),
                    ) {
                        content {
                            PreviewScreen(
                                preview = unfoldedPreview,
                                viewModel = viewModel,
                                previewTarget = previewTargetUnfolded,
                                modifier =
                                    Modifier.fillMaxSize()
                                        .clip(UNFOLDED.getRoundedCornerShape())
                                        .indication(
                                            interactionSourceUnfolded,
                                            customIndicationUnfolded,
                                        ),
                            )
                        }
                    }
                }

                if (pagerCheckBoxViewModel != null) {
                    Spacer(modifier = Modifier.height(CHECKBOX_TOP_SPACING))

                    LabelCheckbox(
                        modifier =
                            Modifier.element(
                                    when (screen) {
                                        LOCK_SCREEN -> Elements.ApplyWallpaperLockScreenCheckbox
                                        HOME_SCREEN -> Elements.ApplyWallpaperHomeScreenCheckbox
                                    }
                                )
                                .heightIn(min = CHECKBOX_MIN_HEIGHT)
                                .wrapContentHeight(),
                        enabled = !pagerCheckBoxViewModel.disableApplyWallpaperSelectionCheckBox,
                        isChecked =
                            when (screen) {
                                LOCK_SCREEN -> pagerCheckBoxViewModel.isLockScreenChecked
                                HOME_SCREEN -> pagerCheckBoxViewModel.isHomeScreenChecked
                            },
                        onCheckedChange = { pagerCheckBoxViewModel.onCheckChanged.invoke(screen) },
                        text =
                            stringResource(
                                when (screen) {
                                    LOCK_SCREEN -> R.string.lock_screen_tab
                                    HOME_SCREEN -> R.string.home_screen_tab
                                }
                            ),
                    )
                }
            }
        }
    }
}
