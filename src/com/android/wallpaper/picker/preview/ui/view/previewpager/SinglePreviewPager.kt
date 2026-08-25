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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.MovableElementKey
import com.android.compose.animation.scene.MutableSceneTransitionLayoutState
import com.android.compose.animation.scene.SceneKey
import com.android.wallpaper.R
import com.android.wallpaper.model.Screen
import com.android.wallpaper.model.Screen.HOME_SCREEN
import com.android.wallpaper.model.Screen.LOCK_SCREEN
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.SINGLE
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.Companion.toBack
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.Companion.toFront
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.Scenes
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.SharedElements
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
private val PAGE_SPACING = 12.dp

/**
 * The preview pager that is used in [SmallWallpaperPreviewScene]. It is used for the case when the
 * device has one single screen.
 */
@Composable
fun ContentScope.SinglePreviewPager(
    viewModel: WallpaperPreviewViewModel,
    sceneState: MutableSceneTransitionLayoutState,
    pagerState: PagerState,
    lockScreenPreview: SurfaceView,
    homeScreenPreview: SurfaceView,
    displaySizes: DisplaySizes,
    modifier: Modifier = Modifier,
) {
    val coroutineScope: CoroutineScope = rememberCoroutineScope()
    val lockScreenContentDescription =
        stringResource(R.string.lock_wallpaper_preview_card_content_description)
    val homeScreenContentDescription =
        stringResource(R.string.home_wallpaper_preview_card_content_description)
    val customIndication = rememberPreviewIndication(shape = SINGLE.getRoundedCornerShape())

    val previewRatio: Float = displaySizes.single.x.toFloat() / displaySizes.single.y.toFloat()

    // This function will move the selected surface view to the top among all surface views. In the
    // case of overlapping, the animated, selected surface will be always on top.
    fun moveSurfaceViewToTop(screen: Screen) {
        lockScreenPreview.apply { if (screen == LOCK_SCREEN) toFront() else toBack() }
        homeScreenPreview.apply { if (screen == HOME_SCREEN) toFront() else toBack() }
    }

    BoxWithConstraints(modifier) {
        val availableWidth: Dp = maxWidth - MIN_HORIZONTAL_PADDING * 2
        val availableHeight: Dp = maxHeight - MIN_VERTICAL_PADDING * 2
        val pagerRatio: Float = availableWidth / availableHeight
        val isPreviewFillMaxHeight: Boolean = pagerRatio > previewRatio
        val pageWidth: Dp =
            if (isPreviewFillMaxHeight) availableHeight * previewRatio else availableWidth
        val pageHeight: Dp =
            if (isPreviewFillMaxHeight) availableHeight else availableWidth / previewRatio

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
            // Determine screen type based on page index
            val previewTarget =
                PreviewTarget(
                    screen = if (page == 0) LOCK_SCREEN else HOME_SCREEN,
                    deviceDisplayType = SINGLE,
                )
            val targetScene: SceneKey =
                if (page == 0) Scenes.FullLockPreview else Scenes.FullHomePreview
            val elementKey: MovableElementKey =
                if (page == 0) SharedElements.LockScreen else SharedElements.HomeScreen
            val preview = if (page == 0) lockScreenPreview else homeScreenPreview

            // We have to remember the onClick flow since the function onSmallPreviewClicked() will
            // create a new flow every time when it is called. If we don't remember the flow, this
            // will potentially cause infinite recompositions.
            val onClickFlow = remember {
                viewModel.onSmallPreviewClicked(
                    previewTarget.screen,
                    previewTarget.deviceDisplayType,
                ) {
                    moveSurfaceViewToTop(previewTarget.screen)
                    sceneState.setTargetScene(targetScene, animationScope = coroutineScope)
                }
            }
            val onClick by onClickFlow.collectAsStateWithLifecycle(null)

            val interactionSource = remember { MutableInteractionSource() }
            val focusInteraction = remember { mutableStateOf<FocusInteraction.Focus?>(null) }

            // Set accessibility, click, and focus listeners on the legacy View
            DisposableEffect(preview, onClick, page) {
                preview.contentDescription =
                    when (previewTarget.screen) {
                        LOCK_SCREEN -> lockScreenContentDescription
                        HOME_SCREEN -> homeScreenContentDescription
                    }

                // 1. Accessibility Delegate for TalkBack Focus Scroll
                preview.accessibilityDelegate =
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
                                    // We introduce a small delay to allow the layout and focus pass
                                    // to settle before initiating the scroll animation.
                                    coroutineScope.launch {
                                        delay(50.milliseconds)
                                        if (pagerState.currentPage != page) {
                                            try {
                                                pagerState.animateScrollToPage(page)
                                            } catch (_: Exception) {
                                                // Silent fail
                                            }
                                        }
                                    }
                                }
                            }
                            return super.performAccessibilityAction(host, action, args)
                        }
                    }

                // 2. Click Listener for Normal & TalkBack Click
                preview.setOnClickListener {
                    if (pagerState.currentPage != page) {
                        coroutineScope.launch { pagerState.animateScrollToPage(page) }
                    }
                    onClick?.invoke()
                }

                // 3. Focus Change Listener for Keyboard Focus Scroll & Focus Ring
                preview.setOnFocusChangeListener { _, hasFocus ->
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
                    // Emit focus interaction to Compose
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

                onDispose {
                    preview.accessibilityDelegate = null
                    preview.setOnClickListener(null)
                    // The shared preview is only clickable in this pager
                    preview.isClickable = false
                    preview.onFocusChangeListener = null
                    // Keep the shared preview focusable so that accessibility can pick up
                    preview.isFocusable = true
                }
            }

            // pageModifier is now clean of focus/click/key listeners
            val pageModifier =
                Modifier.size(pageWidth, pageHeight)
                    .indication(interactionSource, customIndication)
                    .semantics {
                        scrollBy { x, _ ->
                            coroutineScope.launch {
                                if (x > 0 && pagerState.currentPage < pagerState.pageCount - 1) {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                } else if (x < 0 && pagerState.currentPage > 0) {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            }
                            true
                        }
                    }

            MovableElement(key = elementKey, modifier = Modifier.size(pageWidth, pageHeight)) {
                content {
                    Box(modifier = pageModifier) {
                        PreviewScreen(
                            preview = preview,
                            viewModel = viewModel,
                            previewTarget = previewTarget,
                            modifier = Modifier.fillMaxSize().clip(SINGLE.getRoundedCornerShape()),
                        )
                    }
                }
            }
        }
    }
}
