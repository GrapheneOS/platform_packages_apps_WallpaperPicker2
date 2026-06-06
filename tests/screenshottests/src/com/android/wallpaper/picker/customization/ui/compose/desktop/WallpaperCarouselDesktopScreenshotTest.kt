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

package com.android.wallpaper.picker.customization.ui.compose.desktop

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.android.wallpaper.module.logging.NoOpUserEventLogger
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.screenshottests.WallpaperPickerGoldenPathManager
import com.android.wallpaper.util.CuratedPhotosTimeUtil
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import platform.test.runner.parameterized.ParameterizedAndroidJunit4
import platform.test.runner.parameterized.Parameters
import platform.test.screenshot.DeviceEmulationSpec
import platform.test.screenshot.Displays
import platform.test.screenshot.utils.compose.createComposeScreenshotTestRule

@RunWith(ParameterizedAndroidJunit4::class)
class WallpaperCarouselDesktopScreenshotTest(emulationSpec: DeviceEmulationSpec) {

    private val goldenPathManager = WallpaperPickerGoldenPathManager(emulationSpec)

    @get:Rule
    val screenshotRule =
        createComposeScreenshotTestRule(
            emulationSpec = emulationSpec,
            pathManager = goldenPathManager,
            enforcePerfectPixelMatch = false,
        )

    private val userEventLogger = NoOpUserEventLogger()
    private val curatedPhotosTimeUtil = CuratedPhotosTimeUtil()

    @Test
    fun standardCarousel_fullWidth() {
        screenshotTest("wallpaperCarouselDesktop_fullWidth") {
            val items = createMockItems(6)

            MaterialTheme {
                Surface(modifier = Modifier.padding(16.dp)) {
                    WallpaperCarouselDesktop(
                        items = items,
                        curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                        userEventLogger = userEventLogger,
                        isFocusRingsEnabled = true,
                    )
                }
            }
        }
    }

    @Test
    fun standardCarousel_fiveItems_fitsMax() {
        // 416dp is the threshold for 5 items (80*5 + 4*4)
        screenshotTest("wallpaperCarouselDesktop_450dp") {
            val items = createMockItems(10)

            MaterialTheme {
                Surface(modifier = Modifier.padding(16.dp)) {
                    Box(modifier = Modifier.width(450.dp)) {
                        WallpaperCarouselDesktop(
                            items = items,
                            curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                            userEventLogger = userEventLogger,
                            isFocusRingsEnabled = true,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun standardCarousel_threeItems_thresholdNotMet() {
        // Less than 416dp should show 3 items
        screenshotTest("wallpaperCarouselDesktop_300dp") {
            val items = createMockItems(10)

            MaterialTheme {
                Surface(modifier = Modifier.padding(16.dp)) {
                    Box(modifier = Modifier.width(300.dp)) {
                        WallpaperCarouselDesktop(
                            items = items,
                            curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                            userEventLogger = userEventLogger,
                            isFocusRingsEnabled = true,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun standardCarousel_specialWidths_veryNarrow() {
        // Less than 248dp (80*3 + 4*2) should trigger special widths for 3 items
        screenshotTest("wallpaperCarouselDesktop_200dp") {
            val items = createMockItems(10)

            MaterialTheme {
                Surface(modifier = Modifier.padding(16.dp)) {
                    Box(modifier = Modifier.width(200.dp)) {
                        WallpaperCarouselDesktop(
                            items = items,
                            curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                            userEventLogger = userEventLogger,
                            isFocusRingsEnabled = true,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun singleItem() {
        screenshotTest("wallpaperCarouselDesktop_singleItem") {
            val items = createMockItems(1)

            MaterialTheme {
                Surface(modifier = Modifier.padding(16.dp)) {
                    WallpaperCarouselDesktop(
                        items = items,
                        curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                        userEventLogger = userEventLogger,
                        isFocusRingsEnabled = true,
                    )
                }
            }
        }
    }

    @Test
    fun appliedWallpaperCheckmark() {
        screenshotTest("wallpaperCarouselDesktop_appliedCheckmark") {
            val items = createMockItems(6).toMutableList()
            items[1] =
                createMockTileViewModel("Wallpaper 2", ColorDrawable(Color.GREEN), isApplied = true)

            MaterialTheme {
                Surface(modifier = Modifier.padding(16.dp)) {
                    WallpaperCarouselDesktop(
                        items = items,
                        curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                        userEventLogger = userEventLogger,
                        isFocusRingsEnabled = true,
                    )
                }
            }
        }
    }

    private fun screenshotTest(goldenIdentifier: String, content: @Composable () -> Unit) {
        screenshotRule.screenshotTest(
            goldenIdentifier = goldenIdentifier,
            beforeScreenshot = {
                InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
                screenshotRule.composeRule
                    .onNodeWithContentDescription("Wallpaper 1")
                    .requestFocus()
            },
            content = content,
        )
    }

    private fun createMockItems(count: Int): List<TileViewModel> {
        val colors =
            listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW, Color.CYAN, Color.MAGENTA)
        return (1..count).map { i ->
            createMockTileViewModel("Wallpaper $i", ColorDrawable(colors[(i - 1) % colors.size]))
        }
    }

    private fun createMockTileViewModel(
        contentDescription: String,
        drawable: Drawable? = null,
        isApplied: Boolean = false,
    ): TileViewModel {
        return TileViewModel(
            defaultDrawable = drawable,
            thumbnailAsset = null,
            text = contentDescription,
            contentDescription = contentDescription,
            isApplied = isApplied,
            onClicked = {},
        )
    }

    companion object {
        @Parameters(name = "{0}")
        @JvmStatic
        fun getTestSpecs(): List<DeviceEmulationSpec> {
            return DeviceEmulationSpec.forDisplays(Displays.Desktop, isLandscape = true)
        }
    }
}
