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

package com.android.wallpaper.picker.preview.ui.view

import android.graphics.Bitmap
import android.view.View
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.Screen.HOME_SCREEN
import com.android.wallpaper.model.Screen.LOCK_SCREEN
import com.android.wallpaper.model.wallpaper.DeviceDisplayType
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.FOLDED
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.SINGLE
import com.android.wallpaper.model.wallpaper.DeviceDisplayType.UNFOLDED
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel.PreviewTarget

/** The screen that hosts the lock/home screen preview */
@Composable
fun PreviewScreen(
    preview: View,
    viewModel: WallpaperPreviewViewModel,
    previewTarget: PreviewTarget,
    modifier: Modifier,
    applyRoundedCorner: Boolean = true,
) {
    val context = LocalContext.current
    val isDesktopMode = remember {
        val flags = BaseFlags.get(context)
        flags.isDesktopStreamlineEnabled() && flags.shouldShowDesktopUi(context)
    }
    val shouldShowTooltip by
        viewModel.smallTooltipViewModel.shouldShowTooltip.collectAsStateWithLifecycle(false)

    // Suppress semantics by clearAndSetSemantics with an empty body
    Box(modifier = modifier.clip(previewTarget.deviceDisplayType.getRoundedCornerShape())) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { preview })

        PreviewShade(
            viewModel = viewModel,
            previewTarget = previewTarget,
            modifier = Modifier.fillMaxSize(),
        )

        if (shouldShowTooltip) {
            val iconRes = if (isDesktopMode) R.drawable.ic_edit else R.drawable.ic_tap_screen
            val textRes =
                if (isDesktopMode) R.string.desktop_preview_tooltip
                else R.string.small_preview_tooltip
            EditTooltip(
                iconRes = iconRes,
                textRes = textRes,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
fun PreviewShade(
    viewModel: WallpaperPreviewViewModel,
    previewTarget: PreviewTarget,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme

    val lowResBitmap: Bitmap? by
        viewModel.staticWallpaperPreviewViewModel.lowResBitmap.collectAsStateWithLifecycle()

    val shadeAlpha: Float by
        viewModel.previewShadeAlpha(previewTarget).collectAsStateWithLifecycle()
    val shadeAnimateAlpha: Float by
        animateFloatAsState(
            targetValue = shadeAlpha,
            animationSpec = if (shadeAlpha == 1f) snap() else tween(durationMillis = 300),
            label = PREVIEW_SHADE_ALPHA_LABEL,
        )

    Box(modifier = modifier.alpha(shadeAnimateAlpha).background(colorScheme.surfaceContainer)) {
        lowResBitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                modifier =
                    Modifier.fillMaxSize()
                        .blur(radius = 50.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** Remembers the indication for wallpaper preview with focus rings if enabled. */
@Composable
fun rememberPreviewIndication(shape: Shape): Indication {
    val context = LocalContext.current
    val isFocusRingsEnabled = remember { BaseFlags.get(context).isFocusRingsEnabled() }

    return if (isFocusRingsEnabled) {
        ripple(focusRingShape = shape, enableFocusIndication = true)
    } else {
        LocalIndication.current
    }
}

/** Gets preview's content description for accessibility based on [PreviewTarget] */
@Composable
fun getPreviewDescription(previewTarget: PreviewTarget): String {
    return if (previewTarget.deviceDisplayType == SINGLE) {
        @StringRes
        val stringRes =
            when (previewTarget.screen) {
                LOCK_SCREEN -> R.string.lock_wallpaper_preview_card_content_description
                HOME_SCREEN -> R.string.home_wallpaper_preview_card_content_description
            }
        stringResource(stringRes)
    } else {
        @StringRes
        val screenRes =
            when (previewTarget.screen) {
                LOCK_SCREEN -> R.string.lock_screen_message
                HOME_SCREEN -> R.string.home_screen_message
            }
        @StringRes
        val stateRes =
            when (previewTarget.deviceDisplayType) {
                SINGLE,
                FOLDED -> R.string.folded_device_state_description
                UNFOLDED -> R.string.unfolded_device_state_description
            }
        stringResource(
            id = R.string.wallpaper_preview_card_content_description_non_editable,
            stringResource(screenRes),
            stringResource(stateRes),
        )
    }
}

fun DeviceDisplayType.getRoundedCornerShape(): Shape {
    return RoundedCornerShape(
        percent =
            when (this) {
                DeviceDisplayType.SINGLE,
                DeviceDisplayType.FOLDED -> DEFAULT_PREVIEW_CORNER_RADIUS_PERCENT
                DeviceDisplayType.UNFOLDED -> DEFAULT_PREVIEW_CORNER_RADIUS_UNFOLDED_PERCENT
            }
    )
}

internal const val DEFAULT_PREVIEW_CORNER_RADIUS_PERCENT = 10
internal const val DEFAULT_PREVIEW_CORNER_RADIUS_UNFOLDED_PERCENT = 5
internal const val PREVIEW_SHADE_ALPHA_LABEL = "previewShadeAlpha"
