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

package com.android.wallpaper.util

import android.app.WallpaperInfo
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.android.wallpaper.module.WallpaperPreferences
import com.android.wallpaper.picker.data.Destination
import com.android.wallpaper.testing.ShadowWallpaperInfo
import com.android.wallpaper.testing.WallpaperInfoUtils
import com.android.wallpaper.testing.WallpaperModelTestUtils
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowWallpaperInfo::class])
class WallpaperAppliedStatusCheckerTest {

    private lateinit var context: Context
    private lateinit var wallpaperManager: WallpaperManager
    private lateinit var wallpaperPreferences: WallpaperPreferences
    private lateinit var wallpaperStatusChecker: WallpaperAppliedStatusChecker

    private lateinit var liveWallpaperInfo1: WallpaperInfo
    private lateinit var liveWallpaperInfo2: WallpaperInfo

    @Before
    fun setUp() {
        val realContext = ApplicationProvider.getApplicationContext<Context>()
        wallpaperManager = mock(WallpaperManager::class.java)

        // Use ContextWrapper to override getSystemService without using Mockito spy
        context =
            object : ContextWrapper(realContext) {
                override fun getSystemService(name: String): Any? {
                    return if (name == Context.WALLPAPER_SERVICE) {
                        wallpaperManager
                    } else {
                        super.getSystemService(name)
                    }
                }
            }

        wallpaperPreferences = mock(WallpaperPreferences::class.java)
        wallpaperStatusChecker = WallpaperAppliedStatusChecker(context, wallpaperPreferences)

        liveWallpaperInfo1 =
            WallpaperInfoUtils.createWallpaperInfo(context, ComponentName("pkg1", "cls1"))
        liveWallpaperInfo2 =
            WallpaperInfoUtils.createWallpaperInfo(context, ComponentName("pkg2", "cls2"))
    }

    @Test
    fun testLiveWallpaper_notApplied() {
        val model =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
                systemWallpaperInfo = liveWallpaperInfo1,
            )

        // Active wallpapers on device are different
        doReturn(liveWallpaperInfo2).`when`(wallpaperManager).getWallpaperInfo(FLAG_SYSTEM)
        doReturn(liveWallpaperInfo2).`when`(wallpaperManager).getWallpaperInfo(FLAG_LOCK)

        assertThat(wallpaperStatusChecker.getDestination(model)).isEqualTo(Destination.NOT_APPLIED)
        assertThat(wallpaperStatusChecker.isApplied(model)).isFalse()
    }

    @Test
    fun testLiveWallpaper_appliedToHomeOnly() {
        val model =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
                systemWallpaperInfo = liveWallpaperInfo1,
            )

        // Active home is matching, active lock is different
        doReturn(liveWallpaperInfo1).`when`(wallpaperManager).getWallpaperInfo(FLAG_SYSTEM)
        doReturn(liveWallpaperInfo2).`when`(wallpaperManager).getWallpaperInfo(FLAG_LOCK)

        assertThat(wallpaperStatusChecker.getDestination(model))
            .isEqualTo(Destination.APPLIED_TO_SYSTEM)
        assertThat(wallpaperStatusChecker.isApplied(model)).isTrue()
    }

    @Test
    fun testLiveWallpaper_appliedToLockOnly() {
        val model =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
                systemWallpaperInfo = liveWallpaperInfo1,
            )

        // Active home is different, active lock is matching
        doReturn(liveWallpaperInfo2).`when`(wallpaperManager).getWallpaperInfo(FLAG_SYSTEM)
        doReturn(liveWallpaperInfo1).`when`(wallpaperManager).getWallpaperInfo(FLAG_LOCK)

        assertThat(wallpaperStatusChecker.getDestination(model))
            .isEqualTo(Destination.APPLIED_TO_LOCK)
        assertThat(wallpaperStatusChecker.isApplied(model)).isTrue()
    }

    @Test
    fun testLiveWallpaper_appliedToBoth() {
        val model =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
                systemWallpaperInfo = liveWallpaperInfo1,
            )

        // Active home and lock are matching
        doReturn(liveWallpaperInfo1).`when`(wallpaperManager).getWallpaperInfo(FLAG_SYSTEM)
        doReturn(liveWallpaperInfo1).`when`(wallpaperManager).getWallpaperInfo(FLAG_LOCK)

        assertThat(wallpaperStatusChecker.getDestination(model))
            .isEqualTo(Destination.APPLIED_TO_SYSTEM_LOCK)
        assertThat(wallpaperStatusChecker.isApplied(model)).isTrue()
    }

    @Test
    fun testCreativeLiveWallpaper_notCurrent_notApplied() {
        val creativeWallpaperData =
            com.android.wallpaper.picker.data.CreativeWallpaperData(
                configPreviewUri = null,
                cleanPreviewUri = null,
                deleteUri = null,
                thumbnailUri = null,
                shareUri = null,
                author = "author",
                description = "description",
                contentDescription = null,
                isCurrent = false,
                creativeWallpaperEffectsData = null,
                isNewCreativeWallpaper = false,
            )
        val model =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
                systemWallpaperInfo = liveWallpaperInfo1,
                creativeWallpaperData = creativeWallpaperData,
            )

        // Active home and lock are matching service, but this specific wallpaper is not current
        doReturn(liveWallpaperInfo1).`when`(wallpaperManager).getWallpaperInfo(FLAG_SYSTEM)
        doReturn(liveWallpaperInfo1).`when`(wallpaperManager).getWallpaperInfo(FLAG_LOCK)

        assertThat(wallpaperStatusChecker.getDestination(model)).isEqualTo(Destination.NOT_APPLIED)
        assertThat(wallpaperStatusChecker.isApplied(model)).isFalse()
    }

    @Test
    fun testStaticWallpaper_notApplied() {
        val model =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
            )

        // Preferences have different IDs
        doReturn("id2").`when`(wallpaperPreferences).getHomeWallpaperRemoteId()
        doReturn("id2").`when`(wallpaperPreferences).getLockWallpaperRemoteId()
        doReturn(1).`when`(wallpaperManager).getWallpaperId(FLAG_LOCK) // lock is set

        assertThat(wallpaperStatusChecker.getDestination(model)).isEqualTo(Destination.NOT_APPLIED)
        assertThat(wallpaperStatusChecker.isApplied(model)).isFalse()
    }

    @Test
    fun testStaticWallpaper_appliedToHomeOnly() {
        val model =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
            )

        // Home matches, Lock is different
        doReturn("id1").`when`(wallpaperPreferences).getHomeWallpaperRemoteId()
        doReturn("id2").`when`(wallpaperPreferences).getLockWallpaperRemoteId()
        doReturn(1).`when`(wallpaperManager).getWallpaperId(FLAG_LOCK)

        assertThat(wallpaperStatusChecker.getDestination(model))
            .isEqualTo(Destination.APPLIED_TO_SYSTEM)
        assertThat(wallpaperStatusChecker.isApplied(model)).isTrue()
    }

    @Test
    fun testStaticWallpaper_appliedToLockOnly() {
        val model =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
            )

        // Home is different, Lock matches
        doReturn("id2").`when`(wallpaperPreferences).getHomeWallpaperRemoteId()
        doReturn("id1").`when`(wallpaperPreferences).getLockWallpaperRemoteId()
        doReturn(1).`when`(wallpaperManager).getWallpaperId(FLAG_LOCK)

        assertThat(wallpaperStatusChecker.getDestination(model))
            .isEqualTo(Destination.APPLIED_TO_LOCK)
        assertThat(wallpaperStatusChecker.isApplied(model)).isTrue()
    }

    @Test
    fun testStaticWallpaper_appliedToBoth() {
        val model =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
            )

        // Both match
        doReturn("id1").`when`(wallpaperPreferences).getHomeWallpaperRemoteId()
        doReturn("id1").`when`(wallpaperPreferences).getLockWallpaperRemoteId()
        doReturn(1).`when`(wallpaperManager).getWallpaperId(FLAG_LOCK)

        assertThat(wallpaperStatusChecker.getDestination(model))
            .isEqualTo(Destination.APPLIED_TO_SYSTEM_LOCK)
        assertThat(wallpaperStatusChecker.isApplied(model)).isTrue()
    }

    @Test
    fun testStaticWallpaper_appliedToHomeOnly_lockNotApplied() {
        val model =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "id1",
                collectionId = "col1",
            )

        // Both match in prefs, but Lock wallpaper is not explicitly applied (returns < 0)
        doReturn("id1").`when`(wallpaperPreferences).getHomeWallpaperRemoteId()
        doReturn("id1").`when`(wallpaperPreferences).getLockWallpaperRemoteId()
        doReturn(-1).`when`(wallpaperManager).getWallpaperId(FLAG_LOCK)

        // Should be treated as Home only (Lock falls back)
        assertThat(wallpaperStatusChecker.getDestination(model))
            .isEqualTo(Destination.APPLIED_TO_SYSTEM)
        assertThat(wallpaperStatusChecker.isApplied(model)).isTrue()
    }
}
