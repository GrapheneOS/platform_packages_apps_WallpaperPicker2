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

package com.android.wallpaper.picker.wallpapers.ui.view.compose

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import android.graphics.Rect
import android.platform.test.annotations.EnableFlags
import android.platform.test.flag.junit.SetFlagsRule
import android.widget.ImageView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.test.platform.app.InstrumentationRegistry
import com.android.wallpaper.TestBaseFlags
import com.android.wallpaper.asset.Asset
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.picker.wallpapers.ui.view.viewmodel.CategoryWallpapersContentViewModel
import com.android.wallpaper.picker.wallpapers.ui.view.viewmodel.CategoryWallpapersItemViewModel
import com.android.wallpaper.screenshottests.WallpaperPickerGoldenPathManager
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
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
@EnableFlags(com.android.wallpaper.Flags.FLAG_ENABLE_FOCUS_RINGS)
@RunWith(ParameterizedAndroidJunit4::class)
class WallpapersScreenContentScreenshotTest(emulationSpec: DeviceEmulationSpec) {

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

    @Inject lateinit var baseFlags: BaseFlags

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun wallpapersScreenContent_default() {
        screenshotTest("wallpapersScreenContent_default")
    }

    @Test
    fun wallpapersScreenContent_backButtonFocused() {
        screenshotTest(
            goldenIdentifier = "wallpapersScreenContent_backButtonFocused",
            clearFocus = false,
        ) { composeRule ->
            composeRule.onNodeWithContentDescription("Navigate up").requestFocus()
        }
    }

    @Test
    fun wallpapersScreenContent_slideshowButtonFocused() {
        screenshotTest(
            goldenIdentifier = "wallpapersScreenContent_slideshowButtonFocused",
            clearFocus = false,
        ) { composeRule ->
            composeRule.onNodeWithContentDescription("Slideshow").requestFocus()
        }
    }

    @Test
    fun wallpapersScreenContent_thumbnailCardFocused() {
        screenshotTest(
            goldenIdentifier = "wallpapersScreenContent_thumbnailCardFocused",
            clearFocus = false,
        ) { composeRule ->
            composeRule
                .onAllNodesWithContentDescription("Blue Wallpaper Content")
                .onFirst()
                .requestFocus()
        }
    }

    @Test
    fun wallpapersScreenContent_thumbnailCardHovered() {
        (baseFlags as TestBaseFlags).desktopStreamlineEnabled = true
        screenshotTest(
            goldenIdentifier = "wallpapersScreenContent_thumbnailCardHovered",
            viewModel = createMockViewModel(isBlueWallpaperApplied = true),
        ) { composeRule ->
            composeRule
                .onAllNodesWithContentDescription("Blue Wallpaper Content")
                .onFirst()
                .performMouseInput { enter(center) }
        }
    }

    @Test
    fun wallpapersScreenContent_newUi_withTemplates() {
        screenshotTest(
            goldenIdentifier = "wallpapersScreenContent_newUi_withTemplates",
            viewModel =
                createMockViewModel(
                    isCollapsableSectionUi = true,
                    includeTemplates = true,
                    numWallpapers = 3,
                ),
        )
    }

    @Test
    fun wallpapersScreenContent_oldUi_withTemplates() {
        screenshotTest(
            goldenIdentifier = "wallpapersScreenContent_oldUi_withTemplates",
            viewModel =
                createMockViewModel(
                    isCollapsableSectionUi = false,
                    includeTemplates = true,
                    numWallpapers = 3,
                ),
        )
    }

    private fun screenshotTest(
        goldenIdentifier: String,
        viewModel: CategoryWallpapersContentViewModel = createMockViewModel(),
        clearFocus: Boolean = true,
        focusAction: ((composeRule: ComposeContentTestRule) -> Unit)? = null,
    ) {
        screenshotRule.screenshotTest(
            goldenIdentifier = goldenIdentifier,
            clearFocus = clearFocus,
            beforeScreenshot = {
                InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
                focusAction?.invoke(screenshotRule.composeRule)
            },
        ) {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    WallpapersScreenContent(
                        viewModel = viewModel,
                        isRotationDialogShowing = false,
                        isRotationLoading = false,
                        networkPreference = 0,
                        onPopBackFragmentStack = {},
                    )
                }
            }
        }
    }

    private fun createMockViewModel(
        isBlueWallpaperApplied: Boolean = false,
        isCollapsableSectionUi: Boolean = false,
        includeTemplates: Boolean = false,
        numWallpapers: Int = 6,
    ): CategoryWallpapersContentViewModel {
        val blueAsset = SolidColorAsset(Color.BLUE)
        val redAsset = SolidColorAsset(Color.RED)
        val greenAsset = SolidColorAsset(Color.GREEN)
        val yellowAsset = SolidColorAsset(Color.YELLOW)
        val magentaAsset = SolidColorAsset(Color.MAGENTA)
        val cyanAsset = SolidColorAsset(Color.CYAN)

        val mockThumbnailBlue =
            CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                thumbnailAsset = blueAsset,
                title = "Blue Wallpaper",
                contentDescription = "Blue Wallpaper Content",
                isApplied = isBlueWallpaperApplied,
            )
        val mockThumbnailRed =
            CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                thumbnailAsset = redAsset,
                title = "Red Wallpaper",
                contentDescription = "Red Wallpaper Content",
            )
        val mockThumbnailGreen =
            CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                thumbnailAsset = greenAsset,
                title = "Green Wallpaper",
                contentDescription = "Green Wallpaper Content",
            )
        val mockThumbnailYellow =
            CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                thumbnailAsset = yellowAsset,
                title = "Yellow Wallpaper",
                contentDescription = "Yellow Wallpaper Content",
            )
        val mockThumbnailMagenta =
            CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                thumbnailAsset = magentaAsset,
                title = "Magenta Wallpaper",
                contentDescription = "Magenta Wallpaper Content",
            )
        val mockThumbnailCyan =
            CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                thumbnailAsset = cyanAsset,
                title = "Cyan Wallpaper",
                contentDescription = "Cyan Wallpaper Content",
            )

        val allThumbnails =
            listOf(
                mockThumbnailBlue,
                mockThumbnailRed,
                mockThumbnailGreen,
                mockThumbnailYellow,
                mockThumbnailMagenta,
                mockThumbnailCyan,
            )
        val mockPlainSection =
            CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory(
                thumbnails = allThumbnails.take(numWallpapers),
                areTilesLarge = false,
            )

        val wallpaperItems = buildList {
            if (includeTemplates) {
                val templatesList =
                    listOf(
                        CategoryWallpapersItemViewModel.PrimaryHeaderViewModelCategory("Templates"),
                        CategoryWallpapersItemViewModel.TemplateThumbnailsViewModelCategory(
                            listOf(
                                CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                                    thumbnailAsset = SolidColorAsset(Color.BLACK),
                                    title = "Template 1",
                                    contentDescription = "Template 1 Content",
                                ),
                                CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                                    thumbnailAsset = SolidColorAsset(Color.GRAY),
                                    title = "Template 2",
                                    contentDescription = "Template 2 Content",
                                ),
                                CategoryWallpapersItemViewModel.ThumbnailsViewModelCategory(
                                    thumbnailAsset = SolidColorAsset(Color.LTGRAY),
                                    title = "Template 3",
                                    contentDescription = "Template 3 Content",
                                ),
                            )
                        ),
                    )

                val plainSectionList =
                    listOf(
                        CategoryWallpapersItemViewModel.SecondaryHeaderViewModelCategory(
                            "My Wallpapers"
                        ),
                        mockPlainSection,
                    )

                if (isCollapsableSectionUi) {
                    addAll(plainSectionList)
                    addAll(templatesList)
                } else {
                    addAll(templatesList)
                    addAll(plainSectionList)
                }
            } else {
                add(CategoryWallpapersItemViewModel.PrimaryHeaderViewModelCategory("Header Title"))
                add(mockPlainSection)
            }
        }

        return CategoryWallpapersContentViewModel(
            rotationEnabled = true,
            title = "Nature Wallpapers",
            wallpaperItems = wallpaperItems,
            isCollapsableSectionUi = isCollapsableSectionUi,
        )
    }

    private class SolidColorAsset(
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

    companion object {
        @Parameters(name = "{0}")
        @JvmStatic
        fun getTestSpecs(): List<DeviceEmulationSpec> {
            return DeviceEmulationSpec.forDisplays(Displays.Phone, isLandscape = false) +
                DeviceEmulationSpec.forDisplays(Displays.Desktop, isLandscape = true)
        }
    }
}
