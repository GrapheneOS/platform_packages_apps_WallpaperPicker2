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

package com.android.wallpaper.picker.preview.shared.model

import android.app.wallpaper.PreviewConfig
import android.app.wallpaper.WallpaperDescription
import android.content.Context
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.PersistableBundle
import android.util.Log
import androidx.core.content.res.ResourcesCompat

private const val TAG = "PreviewConfigModel"

/** UI-friendly version of [PreviewConfig] with resources resolved. */
data class PreviewConfigModel(
    val effects: Option?,
    val option: Option?,
    val options: List<OptionGroup>,
) {
    data class Option(
        val drawable: Drawable,
        val label: String,
        val contentDiff: PersistableBundle?,
    )

    data class OptionGroup(
        val groupOption: Option,
        val options: List<Option>,
        val selectedIndex: Int,
    )
}

fun WallpaperDescription.toPreviewConfigModel(context: Context): PreviewConfigModel? {
    val config = previewConfig ?: return null
    val component = component ?: return null
    val res = context.packageManager.getResourcesForApplication(component.packageName)
    return PreviewConfigModel(
        effects = toConfigOption(res, context, config.effectsButton),
        option = toConfigOption(res, context, config.optionsButton),
        options =
            config.optionGroups.mapNotNull { group -> toConfigOptionGroup(res, context, group) },
    )
}

private fun toConfigOption(
    res: Resources,
    context: Context,
    option: PreviewConfig.Option?,
): PreviewConfigModel.Option? {
    option ?: return null
    val drawable = ResourcesCompat.getDrawable(res, option.iconId, context.theme)
    if (drawable == null) {
        Log.e(TAG, "Cannot find requested drawable")
        return null
    }
    val label =
        try {
            res.getString(option.labelId)
        } catch (e: Resources.NotFoundException) {
            Log.e(TAG, "Cannot find requested label")
            return null
        }
    return PreviewConfigModel.Option(
        drawable = drawable,
        label = label,
        contentDiff = option.content,
    )
}

private fun toConfigOptionGroup(
    res: Resources,
    context: Context,
    group: PreviewConfig.OptionGroup,
): PreviewConfigModel.OptionGroup? {
    return toConfigOption(res, context, group.groupOption)?.let { groupOption ->
        PreviewConfigModel.OptionGroup(
            groupOption = groupOption,
            options = group.options.mapNotNull { option -> toConfigOption(res, context, option) },
            selectedIndex = group.getSelectedIndex(),
        )
    }
}
