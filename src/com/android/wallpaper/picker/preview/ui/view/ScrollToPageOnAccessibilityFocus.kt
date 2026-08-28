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

package com.android.wallpaper.picker.preview.ui.view

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import com.android.compose.animation.scene.SceneTransitionLayoutState
import com.android.wallpaper.R
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Observes TalkBack accessibility focus events on Compose virtual nodes and scrolls the pager to
 * the corresponding page so the focused preview card is fully visible.
 */
@Composable
internal fun ScrollToPageOnAccessibilityFocus(
    sceneState: SceneTransitionLayoutState,
    smallPreviewPagerState: PagerState,
    previewConfigPagerState: PagerState?,
    applyWallpaperPagerState: PagerState?,
) {
    val view = LocalView.current
    val lockScreenName = stringResource(R.string.lock_screen_message)
    val homeScreenName = stringResource(R.string.home_screen_message)
    val coroutineScope = rememberCoroutineScope()
    DisposableEffect(view) {
        val parent = view.parent as? ViewGroup
        val originalDelegate = parent?.accessibilityDelegate
        parent?.accessibilityDelegate =
            object : View.AccessibilityDelegate() {
                override fun onRequestSendAccessibilityEvent(
                    host: ViewGroup,
                    child: View,
                    event: AccessibilityEvent,
                ): Boolean {
                    if (event.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED) {
                        val focusedNode =
                            child.accessibilityNodeProvider?.findFocus(
                                AccessibilityNodeInfo.FOCUS_ACCESSIBILITY
                            )
                        val viewId = focusedNode?.viewIdResourceName
                        // Depending on the current scene, select the correspondent pager state for
                        // scrolling to page.
                        val activePagerState =
                            when (sceneState.currentScene) {
                                WallpaperPreviewFragment.Scenes.ApplyWallpaper ->
                                    applyWallpaperPagerState
                                WallpaperPreviewFragment.Scenes.ConfigurePreview ->
                                    previewConfigPagerState
                                else -> smallPreviewPagerState
                            }
                        if (viewId != null && activePagerState != null) {
                            val targetPage =
                                when (viewId) {
                                    PreviewPagerPageId.getPageId(0) -> 0
                                    PreviewPagerPageId.getPageId(1) -> 1
                                    else -> null
                                }
                            if (targetPage != null && activePagerState.currentPage != targetPage) {
                                coroutineScope.launch {
                                    delay(50.milliseconds)
                                    if (activePagerState.currentPage != targetPage) {
                                        try {
                                            activePagerState.animateScrollToPage(targetPage)
                                        } catch (_: Exception) {}
                                    }
                                }
                            }
                        }
                    }
                    return originalDelegate?.onRequestSendAccessibilityEvent(host, child, event)
                        ?: super.onRequestSendAccessibilityEvent(host, child, event)
                }
            }
        onDispose { parent?.accessibilityDelegate = originalDelegate }
    }
}

object PreviewPagerPageId {
    const val PAGE_ID_PREFIX = "preview_pager_page_"

    fun getPageId(page: Int): String {
        return "$PAGE_ID_PREFIX$page"
    }
}
