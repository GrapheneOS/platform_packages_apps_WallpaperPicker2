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

package com.android.wallpaper.picker.customization.data.content

import android.graphics.drawable.Drawable
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultPromotionUtil @Inject constructor() : PromotionUtil {

    override fun getPromotionTileViewModelList(): List<TileViewModel> {
        return emptyList()
    }

    override fun getPackThemePromotionTile(onTileClicked: () -> Unit): TileViewModel? {
        return null
    }

    override fun getIntentCreativePromotionTileDrawable(): Drawable? {
        return null
    }
}
