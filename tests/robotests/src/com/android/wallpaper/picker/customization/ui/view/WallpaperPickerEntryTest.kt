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

package com.android.wallpaper.picker.customization.ui.view

import android.content.Context
import android.platform.test.annotations.DisableFlags
import android.platform.test.annotations.EnableFlags
import android.platform.test.flag.junit.SetFlagsRule
import android.view.View
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.view.isVisible
import com.android.wallpaper.Flags
import com.android.wallpaper.R
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
class WallpaperPickerEntryTest {

    @get:Rule(order = 0) var hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1) val setFlagsRule = SetFlagsRule()

    @Inject @ApplicationContext lateinit var context: Context

    private lateinit var themedContext: Context

    @Before
    fun setUp() {
        hiltRule.inject()
        themedContext = ContextThemeWrapper(context, R.style.WallpaperTheme)
    }

    @Test
    @Config(qualifiers = "w800dp")
    @EnableFlags(Flags.FLAG_ENABLE_PICKER_MAIN_SCREEN_PROMO_CAROUSEL)
    fun init_desktop_promoUi_hidesMoreWallpapersButtonAndInitializesTitle() {
        val view = WallpaperPickerEntry(themedContext)

        assertThat(view.findViewById<View>(R.id.more_wallpapers_button)?.isVisible).isFalse()
        assertThat(view.moreWallpapersButton).isNull()
        assertThat(view.suggestedPhotosText).isNotNull()
        assertThat(view.wallpaperCarouselDesktop).isNotNull()
        assertThat(view.wallpaperCarousel).isNull()
        assertThat(view.collapsedButton.text).isEqualTo(context.getString(R.string.wallpapers))
    }

    @Test
    @Config(qualifiers = "w800dp")
    @DisableFlags(Flags.FLAG_ENABLE_PICKER_MAIN_SCREEN_PROMO_CAROUSEL)
    fun init_desktop_nonPromoUi_showsMoreWallpapersButtonAndInitializesTitle() {
        val view = WallpaperPickerEntry(themedContext)

        assertThat(view.moreWallpapersButton).isNotNull()
        assertThat(view.moreWallpapersButton?.isVisible).isTrue()
        assertThat(view.suggestedPhotosText).isNotNull()
        assertThat(view.wallpaperCarouselDesktop).isNotNull()
        assertThat(view.wallpaperCarousel).isNull()
        assertThat(view.collapsedButton.text).isEqualTo(context.getString(R.string.wallpapers))
    }

    @Test
    @Config(qualifiers = "w360dp")
    @EnableFlags(Flags.FLAG_ENABLE_PICKER_MAIN_SCREEN_PROMO_CAROUSEL)
    fun init_mobile_promoUi_inflatesPromoLayout() {
        val view = WallpaperPickerEntry(themedContext)

        assertThat(view.moreWallpapersButton).isNull()
        assertThat(view.suggestedPhotosText).isNull()
        assertThat(view.wallpaperCarousel).isNotNull()
        assertThat(view.wallpaperCarouselDesktop).isNull()
        assertThat(view.collapsedButton.text).isEqualTo(context.getString(R.string.featured))
    }

    @Test
    @Config(qualifiers = "w360dp")
    @DisableFlags(Flags.FLAG_ENABLE_PICKER_MAIN_SCREEN_PROMO_CAROUSEL)
    fun init_mobile_nonPromoUi_inflatesStandardLayout() {
        val view = WallpaperPickerEntry(themedContext)

        assertThat(view.moreWallpapersButton).isNotNull()
        assertThat(view.moreWallpapersButton?.isVisible).isTrue()
        assertThat(view.suggestedPhotosText).isNotNull()
        assertThat(view.wallpaperCarousel).isNotNull()
        assertThat(view.wallpaperCarouselDesktop).isNull()
        assertThat(view.collapsedButton.text).isEqualTo(context.getString(R.string.wallpapers))
    }
}
