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

package com.android.wallpaper.picker.category.ui.view.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.android.wallpaper.R
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.category.ui.view.viewholder.CuratedPhotoHolder
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.util.CuratedPhotosTimeUtil

/** Custom adaptor for curated photos carousel in the categories page. */
class CuratedPhotosAdapter(
    val initialItems: List<TileViewModel>,
    val curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
    val userEventLogger: UserEventLogger,
    private val onInvalidPhoto: (TileViewModel) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    var items: List<TileViewModel> = initialItems
        private set

    init {
        setHasStableIds(true)
    }

    private var visiblePosition = 0

    override fun getItemViewType(position: Int): Int {
        return if (position < items.size) TYPE_ITEM else TYPE_PLACEHOLDER
    }

    override fun getItemCount(): Int {
        return if (items.isNotEmpty()) items.size + PLACEHOLDER_COUNT else 0
    }

    override fun getItemId(position: Int): Long {
        return if (position < items.size) {
            items[position].text.hashCode().toLong()
        } else {
            -1L - (position - items.size)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == TYPE_ITEM) {
            createIndividualHolder(parent)
        } else {
            // Simple placeholder holder using a blank invisible view
            createPlaceholderHolder(parent)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        // Only bind real data to CuratedPhotoHolder; skip placeholders completely
        if (holder is CuratedPhotoHolder && position < items.size) {
            val tile: TileViewModel = items[position]
            holder.bind(
                tile,
                holder.itemView.context,
                this.visiblePosition == position,
                onInvalidPhoto,
            )
        }
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
        payloads: MutableList<Any>,
    ) {
        if (payloads.isEmpty()) {
            super.onBindViewHolder(holder, position, payloads)
        } else {
            val payload = payloads[0]
            if (payload == UPDATE_TITLE && holder is CuratedPhotoHolder && position < items.size) {
                holder.updateTitleVisibility(
                    items[position],
                    holder.itemView.context,
                    this.visiblePosition == position,
                )
            }
        }
    }

    private fun createIndividualHolder(parent: ViewGroup): CuratedPhotoHolder {
        val layoutInflater = LayoutInflater.from(parent.context)
        val view: View = layoutInflater.inflate(R.layout.curated_photo_tile, parent, false)
        return CuratedPhotoHolder(view, curatedPhotosTimeUtil, userEventLogger)
    }

    private fun createPlaceholderHolder(parent: ViewGroup): EmptyViewHolder {
        // Inflate the base tile layout so dimensions match CarouselLayoutManager keylines,
        // but mark the view invisible and non-focusable
        val layoutInflater = LayoutInflater.from(parent.context)
        val view: View = layoutInflater.inflate(R.layout.curated_photo_tile, parent, false)
        view.visibility = View.INVISIBLE
        view.isClickable = false
        view.isFocusable = false
        return EmptyViewHolder(view)
    }

    /** Updates the visible item position in the carousel to show its title. */
    fun setVisiblePosition(position: Int) {
        if (position < 0 || position >= items.size) return
        val previousPosition = this.visiblePosition
        if (previousPosition == position) return
        this.visiblePosition = position

        if (items[position].showTitle) {
            if (previousPosition in items.indices) {
                notifyItemChanged(previousPosition, UPDATE_TITLE)
            }
            notifyItemChanged(position, UPDATE_TITLE)
        }
    }

    private class EmptyViewHolder(view: View) : RecyclerView.ViewHolder(view)


    fun updateItems(newItems: List<TileViewModel>) {
        if (this.items != newItems) {
            this.items = newItems
            notifyDataSetChanged()
        }
    }

    companion object {
        const val UPDATE_TITLE = "update_title"
        private const val TYPE_ITEM = 0
        private const val TYPE_PLACEHOLDER = 1
        // 2 placeholder items at the tail allow the last items to scroll into full focus
        private const val PLACEHOLDER_COUNT = 2
    }
}
