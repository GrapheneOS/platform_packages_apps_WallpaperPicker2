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

package com.android.wallpaper.picker.preview.ui.viewmodel

import android.app.wallpaper.WallpaperDescription
import android.os.PersistableBundle
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.preview.shared.model.PreviewConfigModel.Option
import com.android.wallpaper.picker.preview.shared.model.PreviewConfigModel.OptionGroup
import kotlinx.coroutines.flow.MutableStateFlow

/** View model for use by [PreviewConfigScene] to present options in the preview/apply flow. */
class PreviewConfigViewModel(
    val options: List<OptionGroup>,
    val label: String?,
    val liveModel: WallpaperModel.LiveWallpaperModel,
    private val getCurrentDescription: () -> WallpaperDescription?,
    private val updateCurrentDescription: (WallpaperDescription) -> Unit,
) {
    val selectedGroup: MutableStateFlow<OptionGroup> = MutableStateFlow(options.first())

    val selectedOptions: MutableStateFlow<Map<OptionGroup, Option>> =
        MutableStateFlow(
            options.associateWith { group ->
                group.options.getOrNull(group.selectedIndex) ?: group.options.first()
            }
        )

    /**
     * Handle selecting one option in a group of options displayed in [PreviewConfigScene], most
     * importantly applying [contentDiff] to the current preview's content bundle and updating the
     * preview engine.
     */
    fun onOptionChosen(contentDiff: PersistableBundle) {
        // Create the updated content bundle
        val currentContent =
            getCurrentDescription()?.content ?: liveModel.liveWallpaperData.description.content
        val newContent = currentContent.apply { putAll(contentDiff) }

        // Create an updated preview config to match the new selections
        val currentConfig = liveModel.liveWallpaperData.description.previewConfig
        val newConfig =
            currentConfig
                ?.optionGroups
                ?.toMutableList() // TODO remove this
                ?.let { groups ->
                    val idx = getSelectedIndices()
                    groups.forEachIndexed { index, group -> group.setSelectedIndex(idx[index]) }
                    currentConfig.toBuilder().setOptionGroups(groups).build()
                }

        // Update the current description with the new content bundle and preview config
        val newDescription =
            liveModel.liveWallpaperData.description
                .toBuilder()
                .setContent(newContent)
                .setPreviewConfig(newConfig)
                .build()
        updateCurrentDescription(newDescription)
    }

    fun setSelectedOption(group: OptionGroup, option: Option) {
        selectedOptions.value = selectedOptions.value.toMutableMap().apply { set(group, option) }
    }

    fun getSelectedIndices(): List<Int> {
        return selectedOptions.value.map { (group, option) -> group.options.indexOf(option) }
    }

    // TODO See if this can be replaced with an equals() override that considers selected indices.
    fun reset() {
        selectedGroup.value = options.first()
        selectedOptions.value = options.associateWith { group ->
            group.options.getOrNull(group.selectedIndex) ?: group.options.first()
        }
    }
}
