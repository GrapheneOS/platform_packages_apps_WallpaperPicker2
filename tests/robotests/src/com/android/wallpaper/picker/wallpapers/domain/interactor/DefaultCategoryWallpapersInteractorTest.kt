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

package com.android.wallpaper.picker.wallpapers.domain.interactor

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.filters.SmallTest
import com.android.wallpaper.picker.broadcast.BroadcastDispatcher
import com.android.wallpaper.picker.customization.data.repository.WallpaperRepository
import com.android.wallpaper.picker.customization.domain.interactor.WallpaperInteractor
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.LiveWallpaperModel
import com.android.wallpaper.testing.FakeCategoryWallpapersRepository
import com.android.wallpaper.testing.FakeDirectSetWallpaperUtils
import com.android.wallpaper.testing.FakeWallpaperClient
import com.android.wallpaper.testing.ShadowWallpaperInfo
import com.android.wallpaper.testing.TestAsset
import com.android.wallpaper.testing.TestWallpaperPreferences
import com.android.wallpaper.testing.WallpaperModelTestUtils
import com.android.wallpaper.util.wallpaperconnection.HeadlessWallpaperConnector
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@SmallTest
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowWallpaperInfo::class])
class DefaultCategoryWallpapersInteractorTest {

    private lateinit var underTest: DefaultCategoryWallpapersInteractor

    private lateinit var fakeCategoryWallpapersRepository: FakeCategoryWallpapersRepository
    private lateinit var fakeWallpaperClient: FakeWallpaperClient
    private lateinit var testScope: TestScope
    private lateinit var context: Context
    private lateinit var headlessWallpaperConnector: FakeHeadlessWallpaperConnector
    private lateinit var directSetWallpaperUtils: FakeDirectSetWallpaperUtils

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val testDispatcher = StandardTestDispatcher()
        testScope = TestScope(testDispatcher)

        fakeCategoryWallpapersRepository = FakeCategoryWallpapersRepository()
        fakeWallpaperClient = FakeWallpaperClient()

        val wallpaperRepository =
            WallpaperRepository(
                scope = testScope.backgroundScope,
                client = fakeWallpaperClient,
                wallpaperPreferences = TestWallpaperPreferences(),
                backgroundDispatcher = testDispatcher,
                broadcastDispatcher = BroadcastDispatcher(context, Looper.getMainLooper()),
            )

        directSetWallpaperUtils = FakeDirectSetWallpaperUtils()
        headlessWallpaperConnector = FakeHeadlessWallpaperConnector(context)

        val wallpaperInteractor =
            WallpaperInteractor(
                repository = wallpaperRepository,
                directSetWallpaperUtils = directSetWallpaperUtils,
                headlessWallpaperConnector = headlessWallpaperConnector,
                context = context,
            )

        underTest =
            DefaultCategoryWallpapersInteractor(
                categoryWallpapersRepository = fakeCategoryWallpapersRepository,
                wallpaperRepository = wallpaperRepository,
                wallpaperInteractor = wallpaperInteractor,
            )
    }

    @Test
    fun setWallpaperDirectly_staticWallpaper_success() =
        testScope.runTest {
            directSetWallpaperUtils.isDirectSetEnabled = true
            val staticWallpaperModel =
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testStaticId",
                    collectionId = "testCollection",
                )

            var result: Boolean? = null
            val job = launch { result = underTest.setWallpaperDirectly(staticWallpaperModel) }

            // Let the coroutine execute up to the first suspend point: decodeRawDimensions
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()

            // Let the coroutine execute up to the second suspend point: decodeBitmap
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()

            // Let the coroutine finish executing
            runCurrent()

            assertThat(job.isCompleted).isTrue()
            assertThat(result).isTrue()
            // Verify wallpaper was set on the client
            assertThat(fakeWallpaperClient.wallpapersSet[WallpaperDestination.BOTH])
                .isEqualTo(staticWallpaperModel)
            // Verify repository cache was invalidated and refreshed
            assertThat(fakeCategoryWallpapersRepository.invalidateCacheFunctionCallCount)
                .isEqualTo(1)
            assertThat(fakeCategoryWallpapersRepository.refreshWallpapersFunctionCallCount)
                .isEqualTo(1)
        }

    @Test
    fun setWallpaperDirectly_staticWallpaper_failure_corruptAsset() =
        testScope.runTest {
            directSetWallpaperUtils.isDirectSetEnabled = true
            // Create a corrupt asset that fails decoding
            val corruptAsset = TestAsset(0, /* isCorrupt= */ true)
            val corruptWallpaperModel =
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testStaticId",
                    collectionId = "testCollection",
                    asset = corruptAsset,
                )

            var result: Boolean? = null
            val job = launch { result = underTest.setWallpaperDirectly(corruptWallpaperModel) }

            // Let the coroutine execute up to the first suspend point: decodeRawDimensions
            // Decodes raw dimensions which immediately returns null (corrupt!) and triggers the
            // error branch
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()

            // Let the coroutine finish executing the failure branch
            runCurrent()

            assertThat(job.isCompleted).isTrue()
            assertThat(result).isFalse()
            // Verify wallpaper was NOT set
            assertThat(fakeWallpaperClient.wallpapersSet[WallpaperDestination.BOTH]).isNull()
            // Verify repository cache was NOT refreshed
            assertThat(fakeCategoryWallpapersRepository.invalidateCacheFunctionCallCount)
                .isEqualTo(0)
            assertThat(fakeCategoryWallpapersRepository.refreshWallpapersFunctionCallCount)
                .isEqualTo(0)
        }

    @Test
    fun setWallpaperDirectly_liveWallpaper_desktopStreamlineDisabled_returnsFalse() =
        testScope.runTest {
            directSetWallpaperUtils.isDirectSetEnabled = false
            val wallpaperInfo =
                com.android.wallpaper.testing.WallpaperInfoUtils.createWallpaperInfo(context)
            val liveWallpaperModel =
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testLiveId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                )

            val result = underTest.setWallpaperDirectly(liveWallpaperModel)

            assertThat(result).isFalse()
        }

    @Test
    fun setWallpaperDirectly_liveWallpaper_desktopStreamlineEnabled_success() =
        testScope.runTest {
            directSetWallpaperUtils.isDirectSetEnabled = true
            val wallpaperInfo =
                com.android.wallpaper.testing.WallpaperInfoUtils.createWallpaperInfo(context)
            val liveWallpaperModel =
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testLiveId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                )
            val dummyDescription =
                android.app.wallpaper.WallpaperDescription.Builder()
                    .setComponent(wallpaperInfo.component)
                    .build()
            headlessWallpaperConnector.dummyDescription = dummyDescription

            val result = underTest.setWallpaperDirectly(liveWallpaperModel)

            assertThat(result).isTrue()
            assertThat(headlessWallpaperConnector.lastModel).isEqualTo(liveWallpaperModel)
            assertThat(headlessWallpaperConnector.lastDestination)
                .isEqualTo(WallpaperDestination.BOTH)

            assertThat(fakeWallpaperClient.wallpapersSet[WallpaperDestination.BOTH])
                .isInstanceOf(WallpaperModel.LiveWallpaperModel::class.java)
            val setWallpaper =
                fakeWallpaperClient.wallpapersSet[WallpaperDestination.BOTH]
                    as WallpaperModel.LiveWallpaperModel
            assertThat(setWallpaper.liveWallpaperData.description).isEqualTo(dummyDescription)

            assertThat(fakeCategoryWallpapersRepository.invalidateCacheFunctionCallCount)
                .isEqualTo(1)
            assertThat(fakeCategoryWallpapersRepository.refreshWallpapersFunctionCallCount)
                .isEqualTo(1)
        }

    @Test
    fun setWallpaperDirectly_liveWallpaper_headlessFailure_returnsFalse() =
        testScope.runTest {
            directSetWallpaperUtils.isDirectSetEnabled = true
            val wallpaperInfo =
                com.android.wallpaper.testing.WallpaperInfoUtils.createWallpaperInfo(context)
            val liveWallpaperModel =
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testLiveId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                )
            headlessWallpaperConnector.dummyDescription = null

            val result = underTest.setWallpaperDirectly(liveWallpaperModel)

            assertThat(result).isFalse()
            assertThat(fakeWallpaperClient.wallpapersSet[WallpaperDestination.BOTH]).isNull()
        }

    @Test
    fun setWallpaperDirectly_nonDirectSetPackage_returnsFalse() =
        testScope.runTest {
            directSetWallpaperUtils.isDirectSetEnabled = true
            directSetWallpaperUtils.nonDirectSetPackage = "com.test.non_direct_set.package"

            val nonDirectSetComponentName =
                android.content.ComponentName("com.test.non_direct_set.package", "TestClass")
            val wallpaperInfo =
                com.android.wallpaper.testing.WallpaperInfoUtils.createWallpaperInfo(
                    context,
                    nonDirectSetComponentName,
                )
            val liveWallpaperModel =
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testLiveId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                )

            val result = underTest.setWallpaperDirectly(liveWallpaperModel)

            assertThat(result).isFalse()
            assertThat(fakeWallpaperClient.wallpapersSet[WallpaperDestination.BOTH]).isNull()
        }

    private class FakeHeadlessWallpaperConnector(context: Context) :
        HeadlessWallpaperConnector(context) {
        var dummyDescription: android.app.wallpaper.WallpaperDescription? = null
        var lastModel: LiveWallpaperModel? = null
        var lastDestination: WallpaperDestination? = null

        override suspend fun applyWallpaper(
            wallpaperModel: LiveWallpaperModel,
            destination: WallpaperDestination,
        ): android.app.wallpaper.WallpaperDescription? {
            lastModel = wallpaperModel
            lastDestination = destination
            return dummyDescription
        }
    }
}
