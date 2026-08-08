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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.android.wallpaper.module.logging.NoOpUserEventLogger
import com.android.wallpaper.picker.category.ui.view.SectionCardinality
import com.android.wallpaper.picker.category.ui.viewmodel.PhotosViewModel
import com.android.wallpaper.picker.category.ui.viewmodel.SectionViewModel
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.util.CuratedPhotosTimeUtil
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
class CategoriesScreenTest {

    @get:Rule(order = 0) var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1) val composeTestRule = createComposeRule()

    @Test
    fun loadedState_displaysSectionsAndTiles() {
        val sections =
            listOf(
                SectionViewModel(
                    tileViewModels =
                        listOf(
                            TileViewModel(
                                defaultDrawable = null,
                                thumbnailAsset = null,
                                text = "Art Tile",
                                maxCategoriesInRow = SectionCardinality.Single,
                            )
                        ),
                    columnCount = 1,
                    sectionTitle = "Creative Wallpapers",
                )
            )

        setContentAndWait(isLoading = false, sections = sections)

        composeTestRule.onNodeWithText("Creative Wallpapers").assertIsDisplayed()
        composeTestRule.onNodeWithText("Art Tile").assertIsDisplayed()
    }

    @Test
    fun loadedState_testTagsAreAppliedCorrectly() {
        val sections =
            listOf(
                SectionViewModel(
                    tileViewModels =
                        listOf(
                            TileViewModel(
                                defaultDrawable = null,
                                thumbnailAsset = null,
                                text = "Art Tile",
                                maxCategoriesInRow = SectionCardinality.Single,
                            )
                        ),
                    columnCount = 1,
                    sectionTitle = "Creative Wallpapers",
                )
            )

        setContentAndWait(isLoading = false, sections = sections)

        composeTestRule
            .onNodeWithTag(CATEGORY_GRID_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithTag(SECTION_CATEGORY_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithTag(THUMBNAIL_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun clickTile_invokesCallback() {
        var clicked = false
        val sections =
            listOf(
                SectionViewModel(
                    tileViewModels =
                        listOf(
                            TileViewModel(
                                defaultDrawable = null,
                                thumbnailAsset = null,
                                text = "Art 1",
                                maxCategoriesInRow = SectionCardinality.Single,
                                onClicked = { clicked = true },
                            )
                        ),
                    columnCount = 1,
                    sectionTitle = "Creative Wallpapers",
                )
            )

        setContentAndWait(isLoading = false, sections = sections)

        composeTestRule.onNodeWithTag(THUMBNAIL_TEST_TAG).performClick()

        assertThat(clicked).isTrue()
    }

    @Test
    fun photosSection_carouselVisible_displaysTitleAndMorePhotosButton() {
        var clicked = false
        val sections =
            listOf(
                PhotosViewModel(
                    isDismissed = false,
                    isSuggestedPhotoCarouselVisible = true,
                    pendingIntent = null,
                    tileViewModels =
                        listOf(
                            TileViewModel(
                                defaultDrawable = null,
                                thumbnailAsset = null,
                                text = "Photo 1",
                                maxCategoriesInRow = SectionCardinality.Single,
                            )
                        ),
                    columnCount = 1,
                    sectionTitle = "Suggested photos",
                    onSectionClicked = { clicked = true },
                )
            )

        setContentAndWait(isLoading = false, sections = sections)

        composeTestRule.onNodeWithText("Suggested photos").assertIsDisplayed()
        composeTestRule.onNodeWithText("More Photos").assertIsDisplayed()

        composeTestRule.onNodeWithText("More Photos").performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun photosSection_carouselHidden_displaysChooseAPhotoButton() {
        var clicked = false
        val sections =
            listOf(
                PhotosViewModel(
                    isDismissed = false,
                    isSuggestedPhotoCarouselVisible = false,
                    pendingIntent = null,
                    tileViewModels = emptyList(),
                    columnCount = 1,
                    sectionTitle = "Suggested photos",
                    onSectionClicked = { clicked = true },
                )
            )

        setContentAndWait(isLoading = false, sections = sections)

        composeTestRule.onNodeWithText("Choose a photo").assertIsDisplayed()

        composeTestRule.onNodeWithText("Choose a photo").performClick()
        assertThat(clicked).isTrue()
    }

    private fun setContentAndWait(isLoading: Boolean, sections: List<SectionViewModel>) {
        composeTestRule.setContent {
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
}
