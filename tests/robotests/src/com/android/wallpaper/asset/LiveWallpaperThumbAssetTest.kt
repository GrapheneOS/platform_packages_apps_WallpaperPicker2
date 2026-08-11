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

package com.android.wallpaper.asset

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.android.wallpaper.module.InjectorProvider
import com.android.wallpaper.testing.ShadowWallpaperInfo
import com.android.wallpaper.testing.TestInjector
import com.android.wallpaper.testing.WallpaperInfoUtils
import com.google.common.truth.Truth.assertThat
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
@Config(shadows = [ShadowWallpaperInfo::class])
class LiveWallpaperThumbAssetTest {

    @get:Rule var hiltRule = HiltAndroidRule(this)

    @Inject lateinit var testInjector: TestInjector

    private lateinit var context: Context

    @Before
    fun setUp() {
        hiltRule.inject()
        InjectorProvider.setInjector(testInjector)
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun equals_sameWallpaperInfoAndUri_returnsTrue() {
        val componentName = ComponentName("com.test.package", "TestService")
        val wallpaperInfo1 = WallpaperInfoUtils.createWallpaperInfo(context, componentName)
        val wallpaperInfo2 = WallpaperInfoUtils.createWallpaperInfo(context, componentName)
        val uri = Uri.parse("content://com.test.package/thumb/1")

        val asset1 = LiveWallpaperThumbAsset(context, wallpaperInfo1, uri)
        val asset2 = LiveWallpaperThumbAsset(context, wallpaperInfo2, uri)

        assertThat(asset1).isEqualTo(asset2)
        assertThat(asset1.hashCode()).isEqualTo(asset2.hashCode())
    }

    @Test
    fun equals_sameWallpaperInfoNullUri_returnsTrue() {
        val componentName = ComponentName("com.test.package", "TestService")
        val wallpaperInfo1 = WallpaperInfoUtils.createWallpaperInfo(context, componentName)
        val wallpaperInfo2 = WallpaperInfoUtils.createWallpaperInfo(context, componentName)

        val asset1 = LiveWallpaperThumbAsset(context, wallpaperInfo1)
        val asset2 = LiveWallpaperThumbAsset(context, wallpaperInfo2)

        assertThat(asset1).isEqualTo(asset2)
        assertThat(asset1.hashCode()).isEqualTo(asset2.hashCode())
    }

    @Test
    fun equals_reflexive_returnsTrue() {
        val componentName = ComponentName("com.test.package", "TestService")
        val wallpaperInfo = WallpaperInfoUtils.createWallpaperInfo(context, componentName)
        val asset = LiveWallpaperThumbAsset(context, wallpaperInfo)

        assertThat(asset).isEqualTo(asset)
    }

    @Test
    fun equals_differentUri_returnsFalse() {
        val componentName = ComponentName("com.test.package", "TestService")
        val wallpaperInfo1 = WallpaperInfoUtils.createWallpaperInfo(context, componentName)
        val wallpaperInfo2 = WallpaperInfoUtils.createWallpaperInfo(context, componentName)

        val asset1 =
            LiveWallpaperThumbAsset(
                context,
                wallpaperInfo1,
                Uri.parse("content://com.test.package/thumb/1"),
            )
        val asset2 =
            LiveWallpaperThumbAsset(
                context,
                wallpaperInfo2,
                Uri.parse("content://com.test.package/thumb/2"),
            )

        assertThat(asset1).isNotEqualTo(asset2)
        assertThat(asset1.hashCode()).isNotEqualTo(asset2.hashCode())
    }

    @Test
    fun equals_differentPackage_returnsFalse() {
        val componentName1 = ComponentName("com.test.package1", "TestService")
        val componentName2 = ComponentName("com.test.package2", "TestService")
        val wallpaperInfo1 = WallpaperInfoUtils.createWallpaperInfo(context, componentName1)
        val wallpaperInfo2 = WallpaperInfoUtils.createWallpaperInfo(context, componentName2)

        val asset1 = LiveWallpaperThumbAsset(context, wallpaperInfo1)
        val asset2 = LiveWallpaperThumbAsset(context, wallpaperInfo2)

        assertThat(asset1).isNotEqualTo(asset2)
        assertThat(asset1.hashCode()).isNotEqualTo(asset2.hashCode())
    }

    @Test
    fun equals_differentService_returnsFalse() {
        val componentName1 = ComponentName("com.test.package", "TestService1")
        val componentName2 = ComponentName("com.test.package", "TestService2")
        val wallpaperInfo1 = WallpaperInfoUtils.createWallpaperInfo(context, componentName1)
        val wallpaperInfo2 = WallpaperInfoUtils.createWallpaperInfo(context, componentName2)

        val asset1 = LiveWallpaperThumbAsset(context, wallpaperInfo1)
        val asset2 = LiveWallpaperThumbAsset(context, wallpaperInfo2)

        assertThat(asset1).isNotEqualTo(asset2)
        assertThat(asset1.hashCode()).isNotEqualTo(asset2.hashCode())
    }

    @Test
    fun equals_differentTypeOrNull_returnsFalse() {
        val componentName = ComponentName("com.test.package", "TestService")
        val wallpaperInfo = WallpaperInfoUtils.createWallpaperInfo(context, componentName)
        val asset = LiveWallpaperThumbAsset(context, wallpaperInfo)

        assertThat(asset.equals(null)).isFalse()
        assertThat(asset.equals("string")).isFalse()
    }
}
