/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.wallpaper.picker.data

import android.app.wallpaper.WallpaperDescription
import android.content.Context
import com.android.wallpaper.testing.ShadowWallpaperInfo
import com.android.wallpaper.testing.WallpaperInfoUtils.Companion.createWallpaperInfo
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.spy
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@HiltAndroidTest
@Config(shadows = [ShadowWallpaperInfo::class])
@RunWith(RobolectricTestRunner::class)
class LiveWallpaperDataTest {
    @get:Rule(order = 0) var hiltRule = HiltAndroidRule(this)

    @Inject @ApplicationContext lateinit var context: Context

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun equalityIsAlwaysFalse() {
        val groupName = "group"
        val systemWallpaperInfo = createWallpaperInfo(context)
        val isTitleVisible = false
        val isApplied = true
        val isEffectWallpaper = false
        val effectNames = "effects"
        val contextDescription = "contextDescription"
        val description =
            WallpaperDescription.Builder()
                .setId("id_1")
                .setComponent(systemWallpaperInfo.component)
                .build()
        val supportMultipleEngines = false
        val data1 =
            LiveWallpaperData(
                groupName,
                systemWallpaperInfo,
                isTitleVisible,
                isApplied,
                isEffectWallpaper,
                effectNames,
                contextDescription,
                description,
                supportMultipleEngines,
            )
        val data2 =
            LiveWallpaperData(
                groupName,
                systemWallpaperInfo,
                isTitleVisible,
                isApplied,
                isEffectWallpaper,
                effectNames,
                contextDescription,
                description,
                supportMultipleEngines,
            )

        assertThat(data1.description).isEqualTo(data2.description)
        assertThat(data1).isNotEqualTo(data2)
    }

    @Test
    fun settingsActivity_returnsOriginalIfNoOverride() {
        val settingsActivity = "com.bogus.SomeActivity"
        val systemWallpaperInfo = spy(createWallpaperInfo(context = context))
        doReturn(settingsActivity).whenever(systemWallpaperInfo).getSettingsActivity()
        val data =
            LiveWallpaperData(
                groupName = "group",
                systemWallpaperInfo = systemWallpaperInfo,
                isTitleVisible = false,
                isApplied = true,
                isEffectWallpaper = false,
                effectNames = null,
            )

        assertThat(data.settingsActivity).isEqualTo(settingsActivity)
    }

    @Test
    fun settingsActivity_returnsOverrideIfPresent() {
        val settingsActivity = "com.bogus.SomeActivity"
        val overrideActivity = "com.bogus.AnotherActivity"
        val systemWallpaperInfo = spy(createWallpaperInfo(context = context))
        doReturn(settingsActivity).whenever(systemWallpaperInfo).getSettingsActivity()
        val description =
            WallpaperDescription.Builder().setSettingsActivityOverride(overrideActivity).build()
        val data =
            LiveWallpaperData(
                groupName = "group",
                systemWallpaperInfo = systemWallpaperInfo,
                isTitleVisible = false,
                isApplied = true,
                isEffectWallpaper = false,
                effectNames = null,
                description = description,
            )

        assertThat(data.settingsActivity).isEqualTo(overrideActivity)
    }
}
