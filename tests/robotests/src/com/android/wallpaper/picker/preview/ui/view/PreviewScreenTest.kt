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

package com.android.wallpaper.picker.preview.ui.view

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.android.wallpaper.R
import com.android.wallpaper.model.Screen
import com.android.wallpaper.model.wallpaper.DeviceDisplayType
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel.PreviewTarget
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PreviewScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun getPreviewDescription_lockScreenSingle_returnsCorrectDescription() {
        var description = ""
        composeTestRule.setContent {
            description =
                getPreviewDescription(
                    previewTarget = PreviewTarget(Screen.LOCK_SCREEN, DeviceDisplayType.SINGLE)
                )
        }

        assertThat(description)
            .isEqualTo(context.getString(R.string.lock_wallpaper_preview_card_content_description))
    }

    @Test
    fun getPreviewDescription_homeScreenSingle_returnsCorrectDescription() {
        var description = ""
        composeTestRule.setContent {
            description =
                getPreviewDescription(
                    previewTarget = PreviewTarget(Screen.HOME_SCREEN, DeviceDisplayType.SINGLE)
                )
        }

        assertThat(description)
            .isEqualTo(context.getString(R.string.home_wallpaper_preview_card_content_description))
    }

    @Test
    fun getPreviewDescription_lockScreenFolded_returnsCorrectDescription() {
        var description = ""
        composeTestRule.setContent {
            description =
                getPreviewDescription(
                    previewTarget = PreviewTarget(Screen.LOCK_SCREEN, DeviceDisplayType.FOLDED)
                )
        }

        assertThat(description)
            .isEqualTo(
                context.getString(
                    R.string.wallpaper_preview_card_content_description_non_editable,
                    context.getString(R.string.lock_screen_message),
                    context.getString(R.string.folded_device_state_description),
                )
            )
    }

    @Test
    fun getPreviewDescription_homeScreenFolded_returnsCorrectDescription() {
        var description = ""
        composeTestRule.setContent {
            description =
                getPreviewDescription(
                    previewTarget = PreviewTarget(Screen.HOME_SCREEN, DeviceDisplayType.FOLDED)
                )
        }

        assertThat(description)
            .isEqualTo(
                context.getString(
                    R.string.wallpaper_preview_card_content_description_non_editable,
                    context.getString(R.string.home_screen_message),
                    context.getString(R.string.folded_device_state_description),
                )
            )
    }

    @Test
    fun getPreviewDescription_lockScreenUnfolded_returnsCorrectDescription() {
        var description = ""
        composeTestRule.setContent {
            description =
                getPreviewDescription(
                    previewTarget = PreviewTarget(Screen.LOCK_SCREEN, DeviceDisplayType.UNFOLDED)
                )
        }

        assertThat(description)
            .isEqualTo(
                context.getString(
                    R.string.wallpaper_preview_card_content_description_non_editable,
                    context.getString(R.string.lock_screen_message),
                    context.getString(R.string.unfolded_device_state_description),
                )
            )
    }

    @Test
    fun getPreviewDescription_homeScreenUnfolded_returnsCorrectDescription() {
        var description = ""
        composeTestRule.setContent {
            description =
                getPreviewDescription(
                    previewTarget = PreviewTarget(Screen.HOME_SCREEN, DeviceDisplayType.UNFOLDED)
                )
        }

        assertThat(description)
            .isEqualTo(
                context.getString(
                    R.string.wallpaper_preview_card_content_description_non_editable,
                    context.getString(R.string.home_screen_message),
                    context.getString(R.string.unfolded_device_state_description),
                )
            )
    }
}
