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

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.wallpaper.R

/** Custom shape for the speech bubble that respects screen density. */
private val SpeechBubbleShape =
    object : Shape {
        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density,
        ): Outline {
            val path =
                Path().apply {
                    val tailWidth = with(density) { 16.dp.toPx() } - 1f
                    val tailHeight = with(density) { 10.dp.toPx() }
                    val bodyHeight = size.height - tailHeight
                    val cornerRadius = with(density) { 12.dp.toPx() }

                    addRoundRect(
                        RoundRect(
                            rect = Rect(0f, 0f, size.width, bodyHeight),
                            cornerRadius = CornerRadius(cornerRadius),
                        )
                    )

                    val centerX = size.width / 2
                    moveTo(centerX - (tailWidth / 2), bodyHeight)
                    lineTo(
                        centerX - with(density) { 2.5f.dp.toPx() },
                        size.height - with(density) { 2.5f.dp.toPx() },
                    )
                    quadraticTo(
                        centerX,
                        size.height,
                        centerX + with(density) { 2.5f.dp.toPx() },
                        size.height - with(density) { 2.5f.dp.toPx() },
                    )
                    lineTo(centerX + (tailWidth / 2), bodyHeight)
                    close()
                }
            return Outline.Generic(path)
        }
    }

/** A visual tooltip badge indicating the wallpaper can be edited. */
@Composable
fun EditTooltip(@DrawableRes iconRes: Int, @StringRes textRes: Int, modifier: Modifier = Modifier) {
    val surfaceContainerColor =
        colorResource(id = com.android.systemui.dynamiccolors.R.color.materialColorSurfaceContainer)
    val primaryColor =
        colorResource(id = com.android.systemui.dynamiccolors.R.color.materialColorPrimary)

    Row(
        modifier =
            modifier
                .shadow(elevation = 8.dp, shape = SpeechBubbleShape)
                .background(color = surfaceContainerColor, shape = SpeechBubbleShape)
                // Add extra bottom padding to account for the arrow tip
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = primaryColor,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = stringResource(id = textRes), color = primaryColor)
    }
}
