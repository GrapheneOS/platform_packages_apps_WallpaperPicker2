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

package com.android.wallpaper.screenshottests

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.Rect
import android.widget.ImageView
import com.android.wallpaper.asset.Asset

class SolidColorAsset(
    private val color: Int,
    private val width: Int = 100,
    private val height: Int = 100,
) : Asset() {
    private val bitmap: Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    override fun decodeBitmap(
        targetWidth: Int,
        targetHeight: Int,
        hardwareBitmapAllowed: Boolean,
        receiver: BitmapReceiver,
    ) {
        receiver.onBitmapDecoded(bitmap)
    }

    override fun decodeBitmap(receiver: BitmapReceiver) {
        receiver.onBitmapDecoded(bitmap)
    }

    override fun decodeBitmapRegion(
        rect: Rect,
        targetWidth: Int,
        targetHeight: Int,
        shouldAdjustForRtl: Boolean,
        receiver: BitmapReceiver,
    ) {
        receiver.onBitmapDecoded(bitmap)
    }

    override fun decodeRawDimensions(activity: Activity?, receiver: DimensionsReceiver) {
        receiver.onDimensionsDecoded(Point(width, height))
    }

    override fun supportsTiling(): Boolean = false

    override fun loadDrawable(context: Context, imageView: ImageView, placeholderColor: Int) {
        imageView.setImageBitmap(bitmap)
    }

    override fun loadDrawableWithTransition(
        context: Context,
        imageView: ImageView,
        transitionDurationMillis: Int,
        drawableLoadedListener: DrawableLoadedListener?,
        placeholderColor: Int,
        permissionErrorListener: PermissionErrorListener?,
    ) {
        imageView.setImageBitmap(bitmap)
        drawableLoadedListener?.onDrawableLoaded()
    }
}
