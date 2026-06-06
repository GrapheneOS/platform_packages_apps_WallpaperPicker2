/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.android.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.wallpaper.screenshottests

import androidx.test.platform.app.InstrumentationRegistry
import platform.test.screenshot.DeviceEmulationSpec
import platform.test.screenshot.GoldenPathManager
import platform.test.screenshot.getEmulatedDevicePathConfig

/** A [GoldenPathManager] for WallpaperPicker2 screenshot tests. */
class WallpaperPickerGoldenPathManager(emulationSpec: DeviceEmulationSpec) :
    GoldenPathManager(
        appContext = InstrumentationRegistry.getInstrumentation().context,
        assetsPathRelativeToBuildRoot =
            "packages/apps/WallpaperPicker2/tests/screenshottests/goldens",
        pathConfig = getEmulatedDevicePathConfig(emulationSpec),
    )
