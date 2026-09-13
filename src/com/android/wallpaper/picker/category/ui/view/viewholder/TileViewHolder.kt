/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.wallpaper.picker.category.ui.view.viewholder

import android.content.Context
import android.graphics.Point
import android.view.KeyEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.RecyclerView
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.picker.category.ui.view.SectionCardinality
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.picker.customization.ui.binder.ColorUpdateBinder
import com.android.wallpaper.picker.customization.ui.viewmodel.ColorUpdateViewModel
import com.android.wallpaper.util.ResourceUtilsKt
import com.android.wallpaper.util.SizeCalculator
import com.bumptech.glide.Glide
import com.google.android.material.focus.FocusRingDrawable

/** Binds [TileViewModel] to the category tile view. */
class TileViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

    private val title: TextView = itemView.requireViewById(R.id.tile_title)
    private val categorySubtitle: TextView = itemView.requireViewById(R.id.category_title)
    private val wallpaperCategoryImage: ImageView = itemView.requireViewById(R.id.image)
    private val categoryCardView: CardView = itemView.requireViewById(R.id.category)

    private val overlayIcon: ImageView = itemView.findViewById(R.id.overlay_icon)

    var currentBinding: Binding? = null

    interface Binding {
        /** Destroys the binding in spite of lifecycle state. */
        fun destroy()
    }

    fun bind(
        item: TileViewModel,
        context: Context,
        /** The number of spans (spanSize) the category occupies */
        columnCount: Int,
        /** The number of tiles in the category */
        tileCount: Int,
        windowWidth: Int,
        colorUpdateViewModel: ColorUpdateViewModel,
        shouldAnimateColor: () -> Boolean,
        lifecycleOwner: LifecycleOwner,
    ) {
        currentBinding?.destroy()

        wallpaperCategoryImage.contentDescription = item.contentDescription

        title.visibility = View.GONE

        categorySubtitle.setTextAppearance(R.style.TextAppearance_DeviceDefault_Small_LabelMedium)
        val textBinding =
            ColorUpdateBinder.bind(
                setColor = { color ->
                    title.setTextColor(color)
                    categorySubtitle.setTextColor(color)
                },
                color = colorUpdateViewModel.colorOnSurface,
                shouldAnimate = shouldAnimateColor,
                lifecycleOwner = lifecycleOwner,
            )

        val tileSize: Point
        val tileRadius: Int
        // calculate the height
        if (columnCount == 1 && tileCount == 1) {
            // sections that take 1 column and have 1 tile
            tileSize = SizeCalculator.getCategoryTileSize(itemView.context, windowWidth)
            tileRadius = context.resources.getDimension(R.dimen.grid_item_all_radius_small).toInt()
        } else if (
            columnCount > 1 &&
                tileCount == 1 &&
                item.maxCategoriesInRow == SectionCardinality.Single
        ) {
            // sections with more than 1 column and 1 tile
            tileSize = SizeCalculator.getFeaturedCategoryTileSize(itemView.context, windowWidth)
            tileRadius =
                if (BaseFlags.get(context).isMagicPortraitEntryPointsEnabled()) {
                    context.resources.getDimension(R.dimen.grid_item_all_radius).toInt()
                } else {
                    tileSize.y
                }
        } else {
            // sections witch take more than 1 column and have more than 1 tile
            tileSize = SizeCalculator.getFeaturedCategoryTileSize(itemView.context, windowWidth)
            tileSize.y /= 2
            tileRadius = context.resources.getDimension(R.dimen.grid_item_all_radius).toInt()
        }

        wallpaperCategoryImage.getLayoutParams().height = tileSize.y
        categoryCardView.radius = tileRadius.toFloat()
        FocusRingDrawable.findAndMutate(categoryCardView.foreground)?.focusRingRadius =
            categoryCardView.radius

        if (item.overlayIcon != null) {
            overlayIcon.setImageDrawable(item.overlayIcon)
        }

        var imageBackgroundBinding: ColorUpdateBinder.Binding? = null
        if (item.thumbnailAsset != null) {
            val placeHolderColor =
                ResourceUtilsKt.getColorAttr(context, android.R.attr.colorSecondary)
                    ?: context.getColor(
                        com.android.systemui.dynamiccolors.R.color.materialColorSecondary
                    )
            item.thumbnailAsset.loadDrawable(context, wallpaperCategoryImage, placeHolderColor)
        } else {
            item.defaultDrawable?.let {
                Glide.with(itemView.context).load(it).into(wallpaperCategoryImage)
                imageBackgroundBinding =
                    ColorUpdateBinder.bind(
                        setColor = { color -> wallpaperCategoryImage.setBackgroundColor(color) },
                        color = colorUpdateViewModel.colorSurfaceContainerHighest,
                        shouldAnimate = shouldAnimateColor,
                        lifecycleOwner = lifecycleOwner,
                    )
            }
                ?: wallpaperCategoryImage.setBackgroundColor(
                    context.getColor(R.color.myphoto_background_color)
                )
        }
        categorySubtitle.text = item.text

        // bind the tile action to the button
        itemView.setOnClickListener { _ -> item.onClicked?.invoke() }

        // Set up key listener to handle keyboard Enter presses as clicks
        categoryCardView.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_UP && keyCode == KeyEvent.KEYCODE_ENTER) {
                item.onClicked?.invoke()
                return@setOnKeyListener true
            }
            return@setOnKeyListener false
        }

        currentBinding =
            object : Binding {
                override fun destroy() {
                    textBinding.destroy()
                    imageBackgroundBinding?.destroy()
                }
            }
    }

    fun destroy() {
        currentBinding?.destroy()
    }
}
