/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.android.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.wallpaper.picker.preview.ui.view

import android.content.Intent
import android.view.SurfaceView
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.MutableSceneTransitionLayoutState
import com.android.wallpaper.R
import com.android.wallpaper.model.Screen.HOME_SCREEN
import com.android.wallpaper.model.Screen.LOCK_SCREEN
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel.DisplaySizes
import kotlinx.coroutines.launch

/**
 * [DesktopPreviewScene] is a semantic desktop-focused scene wrapper that extends
 * [SmallWallpaperPreviewScene] by configuring it with a single-page layout and the streamlined
 * [ApplyButton] toolbar action.
 */
@Composable
fun ContentScope.DesktopPreviewScene(
    viewModel: WallpaperPreviewViewModel,
    sceneState: MutableSceneTransitionLayoutState,
    pagerState: PagerState,
    lockScreenPreview: SurfaceView,
    homeScreenPreview: SurfaceView,
    displaySizes: DisplaySizes,
    logger: UserEventLogger,
    onNavigateToEditScreen: (Intent) -> Unit,
    onStartShareActivity: (Intent) -> Unit,
    extendedWallpaperEffectActivityLauncher: ActivityResultLauncher<Intent>,
    editorActivityLauncher: ActivityResultLauncher<Intent>,
    onWallpaperApplied: () -> Unit,
) {
    LaunchedEffect(Unit) {
        viewModel.initSetWallpaperDialogScreenSelected(setOf(LOCK_SCREEN, HOME_SCREEN))
    }

    SmallWallpaperPreviewScene(
        isFoldable = false, // Desktop never folds
        viewModel = viewModel,
        sceneState = sceneState,
        pagerState = pagerState,
        lockScreenPreview = lockScreenPreview,
        lockScreenUnfoldedPreview = null,
        homeScreenPreview = homeScreenPreview,
        homeScreenUnfoldedPreview = null,
        displaySizes = displaySizes,
        logger = logger,
        onFinishActivity = onWallpaperApplied,
        onNavigateToEditScreen = onNavigateToEditScreen,
        onStartShareActivity = onStartShareActivity,
        extendedWallpaperEffectActivityLauncher = extendedWallpaperEffectActivityLauncher,
        editorActivityLauncher = editorActivityLauncher,
        topBarActionButton = { modifier ->
            ApplyButton(
                viewModel = viewModel,
                onWallpaperApplied = onWallpaperApplied,
                modifier = modifier,
            )
        },
    )
}

@Composable
private fun ApplyButton(
    viewModel: WallpaperPreviewViewModel,
    onWallpaperApplied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val isApplyButtonEnabled: Boolean by
        viewModel.isDesktopApplyButtonEnabled.collectAsStateWithLifecycle(false)
    val onApplyWallpaper: (suspend () -> Unit)? by
        viewModel.setWallpaperDialogOnConfirmButtonClicked.collectAsStateWithLifecycle(null)

    Button(
        modifier =
            modifier
                .height(40.dp)
                .semantics { testTagsAsResourceId = true }
                .testTag(NEXT_BUTTON_TEST_RES_ID),
        onClick = {
            coroutineScope.launch {
                onApplyWallpaper?.invoke()
                onWallpaperApplied.invoke()
            }
        },
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        shape = RoundedCornerShape(percent = 50),
        enabled = isApplyButtonEnabled,
    ) {
        Text(text = stringResource(R.string.apply_btn))
    }
}

private const val NEXT_BUTTON_TEST_RES_ID = "com.google.android.apps.wallpaper:id/button_next"
