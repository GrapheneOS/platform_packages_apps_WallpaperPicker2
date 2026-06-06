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
import com.android.wallpaper.R
import com.android.wallpaper.picker.broadcast.BroadcastDispatcher
import com.android.wallpaper.picker.customization.data.repository.WallpaperRepository
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination
import com.android.wallpaper.testing.FakeCategoryWallpapersRepository
import com.android.wallpaper.testing.FakeWallpaperClient
import com.android.wallpaper.testing.TestAsset
import com.android.wallpaper.testing.TestWallpaperPreferences
import com.android.wallpaper.testing.WallpaperModelTestUtils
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
import org.robolectric.shadows.ShadowToast

@OptIn(ExperimentalCoroutinesApi::class)
@SmallTest
@RunWith(RobolectricTestRunner::class)
class DefaultCategoryWallpapersInteractorTest {

    private lateinit var underTest: DefaultCategoryWallpapersInteractor

    private lateinit var fakeCategoryWallpapersRepository: FakeCategoryWallpapersRepository
    private lateinit var fakeWallpaperClient: FakeWallpaperClient
    private lateinit var testScope: TestScope
    private lateinit var context: Context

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

        underTest =
            DefaultCategoryWallpapersInteractor(
                categoryWallpapersRepository = fakeCategoryWallpapersRepository,
                wallpaperRepository = wallpaperRepository,
                context = context,
            )
    }

    @Test
    fun setWallpaperDirectly_staticWallpaper_success() =
        testScope.runTest {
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
            // Verify Toast notification was shown
            assertThat(ShadowToast.getTextOfLatestToast())
                .isEqualTo(context.getString(R.string.wallpaper_set_successfully_message))
        }

    @Test
    fun setWallpaperDirectly_staticWallpaper_failure_corruptAsset() =
        testScope.runTest {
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
            // Verify error Toast notification was shown
            assertThat(ShadowToast.getTextOfLatestToast())
                .isEqualTo(context.getString(R.string.set_wallpaper_error_message))
        }
}
