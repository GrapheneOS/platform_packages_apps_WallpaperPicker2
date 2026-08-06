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

package com.android.wallpaper.picker.customization.ui.compose.desktop

import android.content.Context
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.widget.ImageView
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.RippleDefaults.InsetFocusRingRippleThemeConfiguration
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.picker.preview.ui.view.ApplyWallpaperProgressDialog
import com.android.wallpaper.picker.wallpapers.ui.view.compose.LayerListImage
import com.android.wallpaper.util.CuratedPhotosTimeUtil
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target

@Composable
fun WallpaperCarouselDesktop(
    items: List<TileViewModel>,
    curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
    userEventLogger: UserEventLogger,
    modifier: Modifier = Modifier,
    isFocusRingsEnabled: Boolean = BaseFlags.get(LocalContext.current).isFocusRingsEnabled(),
    isWallpaperApplying: Boolean = false,
) {
    val itemWidthThreshold = 80.dp
    val itemSpacing = dimensionResource(id = R.dimen.curated_photo_horizontal_margin)
    val minItems = integerResource(id = R.integer.suggested_wallpapers_desktop_min_column_count)
    val maxItems = integerResource(id = R.integer.suggested_wallpapers_desktop_max_column_count)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val containerWidth = maxWidth
        val itemsCount =
            calculateNumberOfItems(
                containerWidth,
                itemWidthThreshold,
                itemSpacing,
                minItems,
                maxItems,
            )
        val useSpecialItemWidths =
            useSpecialItemWidths(
                containerWidth,
                itemSpacing,
                itemWidthThreshold,
                itemsCount,
                minItems,
            )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        ) {
            items.take(itemsCount).forEachIndexed { index, item ->
                val itemWeight =
                    if (useSpecialItemWidths) {
                        // If `useSpecialItemWidths` is true, the first item takes double
                        // horizontal space than others.
                        if (index == 0) 2f else 1f
                    } else {
                        1f
                    }

                WallpaperItem(
                    item = item,
                    curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                    userEventLogger = userEventLogger,
                    modifier = Modifier.weight(itemWeight),
                    isFocusRingsEnabled = isFocusRingsEnabled,
                    onClick = { item.onClicked?.invoke() },
                )
            }
        }

        if (isWallpaperApplying) {
            Dialog(onDismissRequest = { /* Prevent dismissal */ }) {
                ApplyWallpaperProgressDialog()
            }
        }
    }
}

@Composable
fun WallpaperItem(
    item: TileViewModel,
    curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
    userEventLogger: UserEventLogger,
    modifier: Modifier,
    isFocusRingsEnabled: Boolean = BaseFlags.get(LocalContext.current).isFocusRingsEnabled(),
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val cornerRadius = remember { getDialogCornerRadius(context) }

    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(cornerRadius)

    CompositionLocalProvider(
        LocalRippleThemeConfiguration provides InsetFocusRingRippleThemeConfiguration
    ) {
        val customIndication =
            if (isFocusRingsEnabled) {
                ripple(focusRingShape = shape, enableFocusIndication = true)
            } else {
                LocalIndication.current
            }

        Box(
            modifier =
                modifier
                    .height(dimensionResource(id = R.dimen.curated_photo_desktop_height))
                    .clip(shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = customIndication,
                        onClick = onClick,
                    )
                    .semantics { contentDescription = item.contentDescription ?: "" }
        ) {
            AndroidView(
                factory = {
                    ImageView(it).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
                },
                modifier = Modifier.fillMaxSize(),
                update = { imageView ->
                    val currentAssetTag = item.thumbnailAsset to item.defaultDrawable
                    // Skip redundant image loads on recomposition if the asset and drawable haven't
                    // changed.
                    if (imageView.tag == currentAssetTag) return@AndroidView
                    imageView.tag = currentAssetTag
                    item.thumbnailAsset?.let { asset ->
                        asset.loadDrawableWithTransition(
                            /* context= */ context,
                            /* imageView= */ imageView,
                            /* transitionDurationMillis= */ context.resources.getInteger(
                                android.R.integer.config_mediumAnimTime
                            ),
                            /* drawableLoadedListener= */ {
                                val startTime = curatedPhotosTimeUtil.getStartTime()
                                val timeMilliseconds = System.currentTimeMillis() - startTime
                                userEventLogger.logCuratedPhotosRendered(timeMilliseconds, true)
                            },
                            /* placeholderColor= */ context.getColor(
                                com.android.systemui.dynamiccolors.R.color
                                    .materialColorSurfaceBright
                            ),
                            /* permissionErrorListener= */ null,
                        )
                    }
                        ?: run {
                            Glide.with(context)
                                .load(item.defaultDrawable)
                                .addListener(
                                    object : RequestListener<Drawable> {
                                        override fun onResourceReady(
                                            resource: Drawable,
                                            model: Any,
                                            target: Target<Drawable>,
                                            dataSource: DataSource,
                                            isFirstResource: Boolean,
                                        ): Boolean {
                                            if (resource is AnimatedImageDrawable) {
                                                resource.repeatCount = 0
                                                resource.start()
                                            }
                                            val startTime = curatedPhotosTimeUtil.getStartTime()
                                            val timeMilliseconds =
                                                System.currentTimeMillis() - startTime
                                            userEventLogger.logCuratedPhotosRendered(
                                                timeMilliseconds,
                                                false,
                                            )
                                            return false
                                        }

                                        override fun onLoadFailed(
                                            e: GlideException?,
                                            model: Any?,
                                            target: Target<Drawable>,
                                            isFirstResource: Boolean,
                                        ): Boolean {
                                            return false
                                        }
                                    }
                                )
                                .into(imageView)
                        }
                },
                onRelease = { imageView ->
                    imageView.tag = null
                    Glide.with(context.applicationContext).clear(imageView)
                },
            )
            if (item.isApplied) {
                LayerListImage(
                    id = R.drawable.wallpaper_check_circle_24dp,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                )
            }
        }
    }
}

private fun calculateNumberOfItems(
    containerWidth: Dp,
    itemWidthThreshold: Dp,
    itemSpacing: Dp,
    minItems: Int,
    maxItems: Int,
): Int {
    return when {
        (itemWidthThreshold * maxItems + itemSpacing * (maxItems - 1)) <= containerWidth -> maxItems
        else -> minItems
    }
}

/**
 * Determines whether to use special item widths. This is true when the number of items to be
 * displayed is the minimum, but the container width is not sufficient to display all items with the
 * `itemWidthThreshold`. When this is true, the first item will be given more horizontal space than
 * the others.
 */
private fun useSpecialItemWidths(
    containerWidth: Dp,
    itemSpacing: Dp,
    itemWidthThreshold: Dp,
    itemsCount: Int,
    minItems: Int,
): Boolean {
    return itemsCount == minItems &&
        (itemWidthThreshold * minItems + itemSpacing * (minItems - 1)) > containerWidth
}

private fun getDialogCornerRadius(context: Context): Dp {
    val typedValue = TypedValue()
    context.theme.resolveAttribute(android.R.attr.dialogCornerRadius, typedValue, true)
    val radiusInPx = typedValue.getDimension(context.resources.displayMetrics)
    val radiusInDp = radiusInPx / context.resources.displayMetrics.density
    return radiusInDp.dp
}
