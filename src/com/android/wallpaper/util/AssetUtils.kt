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

package com.android.wallpaper.util

import android.graphics.Bitmap
import android.graphics.Point
import com.android.wallpaper.asset.Asset
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Decodes raw dimensions of the [Asset] asynchronously on a worker thread and returns the [Point]
 * result via coroutine suspension.
 */
suspend fun Asset.decodeRawDimensions(): Point? =
    suspendCancellableCoroutine { k: CancellableContinuation<Point?> ->
        val callback =
            Asset.DimensionsReceiver {
                if (k.isActive) {
                    k.resume(it)
                }
            }
        decodeRawDimensions(null, callback)
    }

/**
 * Decodes a bitmap scaled to the matching [dimensions] asynchronously on a worker thread and
 * returns the decoded [Bitmap] result via coroutine suspension.
 */
suspend fun Asset.decodeBitmap(dimensions: Point): Bitmap? =
    suspendCancellableCoroutine { k: CancellableContinuation<Bitmap?> ->
        val callback =
            Asset.BitmapReceiver {
                if (k.isActive) {
                    k.resume(it)
                }
            }
        decodeBitmap(dimensions.x, dimensions.y, /* hardwareBitmapAllowed= */ false, callback)
    }
