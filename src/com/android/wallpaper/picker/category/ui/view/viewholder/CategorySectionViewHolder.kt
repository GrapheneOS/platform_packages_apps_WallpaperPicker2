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

import android.graphics.Rect
import android.view.View
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.RecyclerView
import com.android.wallpaper.R
import com.android.wallpaper.picker.category.ui.view.adapter.CategoryAdapter
import com.android.wallpaper.picker.category.ui.viewmodel.SectionViewModel
import com.android.wallpaper.picker.customization.ui.binder.ColorUpdateBinder
import com.android.wallpaper.picker.customization.ui.viewmodel.ColorUpdateViewModel
import com.google.android.flexbox.AlignItems
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayoutManager
import com.google.android.flexbox.JustifyContent

/** This view holder caches reference to pertinent views in a list of section view */
class CategorySectionViewHolder(itemView: View, private val windowWidth: Int) :
    RecyclerView.ViewHolder(itemView) {

    // recycler view for the tiles
    private val sectionTiles: RecyclerView = itemView.requireViewById(R.id.category_wallpaper_tiles)

    // title for the section, added for cases when we need to a stand-alone title like "Collections"
    private val sectionTitle: TextView = itemView.requireViewById(R.id.section_title)

    // category header is for all things photos, since this view holder is not for photos, we will
    // simply mark it as gone.
    private val categoryHeader: RelativeLayout = itemView.requireViewById(R.id.category_header)

    fun bind(
        item: SectionViewModel,
        colorUpdateViewModel: ColorUpdateViewModel,
        shouldAnimateColor: () -> Boolean,
        lifecycleOwner: LifecycleOwner,
    ) {

        sectionTitle.setTextAppearance(R.style.TextAppearance_DeviceDefault_Small_TitleMedium)
        ColorUpdateBinder.bind(
            setColor = { color -> sectionTitle.setTextColor(color) },
            color = colorUpdateViewModel.colorOnSurface,
            shouldAnimate = shouldAnimateColor,
            lifecycleOwner = lifecycleOwner,
        )
        categoryHeader.visibility = View.GONE

        if (item.sectionTitle != null) {
            sectionTitle.text = item.sectionTitle
            sectionTitle.visibility = View.VISIBLE
            sectionTitle.setAccessibilityHeading(true)
            itemView.setAccessibilityHeading(item.tileViewModels.isEmpty())
        } else {
            sectionTitle.visibility = View.GONE
            itemView.setAccessibilityHeading(false)
        }

        if (item.tileViewModels.isEmpty()) {
            sectionTiles.isVisible = false
            return
        } else {
            sectionTiles.isVisible = true
        }

        sectionTiles.adapter =
            CategoryAdapter(
                item.tileViewModels,
                item.columnCount,
                windowWidth,
                colorUpdateViewModel,
                shouldAnimateColor,
                lifecycleOwner,
            )

        val layoutManager = FlexboxLayoutManager(itemView.context)

        // Horizontal orientation
        layoutManager.flexDirection = FlexDirection.ROW

        // disable wrapping to make sure everything fits on a single row
        layoutManager.flexWrap = FlexWrap.NOWRAP

        // Stretch items to fill the horizontal axis
        layoutManager.alignItems = AlignItems.STRETCH

        // Distribute items evenly on the horizontal axis
        layoutManager.justifyContent = JustifyContent.SPACE_AROUND

        sectionTiles.layoutManager = layoutManager

        val itemDecoration =
            HorizontalSpaceItemDecoration(
                itemView.context.resources
                    .getDimension(R.dimen.creative_category_grid_padding_horizontal)
                    .toInt()
            )
        sectionTiles.addItemDecoration(itemDecoration)
    }

    class HorizontalSpaceItemDecoration(private val horizontalSpace: Int) :
        RecyclerView.ItemDecoration() {

        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State,
        ) {
            if (parent.getChildAdapterPosition(view) != 0) {
                outRect.left = horizontalSpace
            }
        }
    }
}
