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

@file:OptIn(InternalComposeTracingApi::class)

package com.android.wallpaper.picker.compose

import android.os.SystemProperties
import android.util.Log
import androidx.compose.runtime.InternalComposeTracingApi
import com.android.compose.tracing.CompositionSlicesTracing
import com.android.compose.tracing.RecompositionCauseTracing
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ComposeTracingStartable"

/**
 * When wallpaper picker boots it checks this sysprop. If enabled, it also enables compose tracing
 * (verbose).
 *
 * ```
 * adb shell setprop persist.debug.enable_verbose_compose_tracing_in_picker_on_startup true
 * ```
 */
private const val ENABLE_COMPOSE_TRACING_ON_STARTUP =
    "persist.debug.enable_verbose_compose_tracing_in_picker_on_startup"

@Singleton
class ComposeTracingStartable
@Inject
constructor(private val recompositionCauseTracing: RecompositionCauseTracing) {

    fun start() {
        if (isInitiallyEnabled()) {
            Log.i(TAG, "Enabling Compose tracing on startup")
            CompositionSlicesTracing.enable()
            recompositionCauseTracing.enable()
        }
    }

    private fun isInitiallyEnabled(): Boolean {
        return SystemProperties.getBoolean(ENABLE_COMPOSE_TRACING_ON_STARTUP, false)
    }
}
