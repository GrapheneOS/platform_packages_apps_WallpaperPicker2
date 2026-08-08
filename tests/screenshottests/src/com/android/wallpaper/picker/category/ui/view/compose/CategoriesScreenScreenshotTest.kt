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

package com.android.wallpaper.picker.category.ui.view.compose

import android.graphics.Color
import android.platform.test.annotations.EnableFlags
import android.platform.test.flag.junit.SetFlagsRule
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.android.wallpaper.Flags
import com.android.wallpaper.module.logging.NoOpUserEventLogger
import com.android.wallpaper.picker.category.ui.view.SectionCardinality
import com.android.wallpaper.picker.category.ui.viewmodel.SectionViewModel
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.screenshottests.SolidColorAsset
import com.android.wallpaper.screenshottests.WallpaperPickerGoldenPathManager
import com.android.wallpaper.util.CuratedPhotosTimeUtil
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import platform.test.runner.parameterized.ParameterizedAndroidJunit4
import platform.test.runner.parameterized.Parameters
import platform.test.screenshot.DeviceEmulationSpec
import platform.test.screenshot.Displays
import platform.test.screenshot.utils.compose.createComposeScreenshotTestRule

@HiltAndroidTest
@EnableFlags(Flags.FLAG_ENABLE_FOCUS_RINGS)
@RunWith(ParameterizedAndroidJunit4::class)
class CategoriesScreenScreenshotTest(emulationSpec: DeviceEmulationSpec) {

    @get:Rule(order = 0) var hiltRule = HiltAndroidRule(this)

    private val goldenPathManager = WallpaperPickerGoldenPathManager(emulationSpec)

    @get:Rule(order = 1)
    val screenshotRule =
        createComposeScreenshotTestRule(
            emulationSpec = emulationSpec,
            pathManager = goldenPathManager,
            enforcePerfectPixelMatch = true,
        )

    @get:Rule(order = 2) val setFlagsRule = SetFlagsRule()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun categoriesScreen_loaded() {
        screenshotTest(
            goldenIdentifier = "categoriesScreen_loaded",
            isLoading = false,
            sections = createMockSections(),
        )
    }

    private fun screenshotTest(
        goldenIdentifier: String,
        isLoading: Boolean,
        sections: List<SectionViewModel>,
    ) {
        screenshotRule.screenshotTest(goldenIdentifier = goldenIdentifier, clearFocus = true) {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CategoriesScreen(
                        isLoading = isLoading,
                        sections = sections,
                        isFocusRingsEnabled = true,
                        onSignInBannerDismissed = {},
                        onBackClick = {},
                        bannerProvider = null,
                        curatedPhotosTimeUtil = CuratedPhotosTimeUtil(),
                        userEventLogger = NoOpUserEventLogger(),
                    )
                }
            }
        }
    }

    private fun createMockSections(): List<SectionViewModel> {
        val asset1 = SolidColorAsset(Color.RED)
        val asset2 = SolidColorAsset(Color.BLUE)
        val asset3 = SolidColorAsset(Color.GREEN)
        val asset4 = SolidColorAsset(Color.MAGENTA)
        val asset5 = SolidColorAsset(Color.YELLOW)
        val asset6 = SolidColorAsset(Color.CYAN)
        val asset7 = SolidColorAsset(Color.LTGRAY)
        val asset8 = SolidColorAsset(Color.DKGRAY)
        val asset9 = SolidColorAsset(Color.BLACK)
        val asset10 = SolidColorAsset(Color.DKGRAY) // Asset for Photos

        return listOf(
            // Full width category
            SectionViewModel(
                tileViewModels =
                    listOf(
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset10,
                            text = "My Photos",
                            maxCategoriesInRow = SectionCardinality.Single,
                            onClicked = {},
                        )
                    ),
                columnCount = 3,
                sectionTitle = "Photos",
            ),
            // Featured multi-tile category
            SectionViewModel(
                tileViewModels =
                    listOf(
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset2,
                            text = "Art 1",
                            maxCategoriesInRow = SectionCardinality.Triple,
                            onClicked = {},
                        ),
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset3,
                            text = "Art 2",
                            maxCategoriesInRow = SectionCardinality.Triple,
                            onClicked = {},
                        ),
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset4,
                            text = "Art 3",
                            maxCategoriesInRow = SectionCardinality.Triple,
                            onClicked = {},
                        ),
                    ),
                columnCount = 3,
                sectionTitle = "Creative Wallpapers",
            ),
            // Header for Collection
            SectionViewModel(
                tileViewModels = emptyList(),
                columnCount = 3,
                sectionTitle = "Collection",
            ),
            // 6 separate single-tile sections under Collection
            SectionViewModel(
                tileViewModels =
                    listOf(
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset1,
                            text = "Collection 1",
                            onClicked = {},
                        )
                    ),
                columnCount = 1,
                sectionTitle = null,
            ),
            SectionViewModel(
                tileViewModels =
                    listOf(
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset5,
                            text = "Collection 2",
                            onClicked = {},
                        )
                    ),
                columnCount = 1,
                sectionTitle = null,
            ),
            SectionViewModel(
                tileViewModels =
                    listOf(
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset6,
                            text = "Collection 3",
                            onClicked = {},
                        )
                    ),
                columnCount = 1,
                sectionTitle = null,
            ),
            SectionViewModel(
                tileViewModels =
                    listOf(
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset7,
                            text = "Collection 4",
                            onClicked = {},
                        )
                    ),
                columnCount = 1,
                sectionTitle = null,
            ),
            SectionViewModel(
                tileViewModels =
                    listOf(
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset8,
                            text = "Collection 5",
                            onClicked = {},
                        )
                    ),
                columnCount = 1,
                sectionTitle = null,
            ),
            SectionViewModel(
                tileViewModels =
                    listOf(
                        TileViewModel(
                            defaultDrawable = null,
                            thumbnailAsset = asset9,
                            text = "Collection 6",
                            onClicked = {},
                        )
                    ),
                columnCount = 1,
                sectionTitle = null,
            ),
        )
    }

    companion object {
        @Parameters(name = "{0}")
        @JvmStatic
        fun getTestSpecs(): List<DeviceEmulationSpec> {
            return DeviceEmulationSpec.forDisplays(Displays.Phone, isLandscape = false)
        }
    }
}
