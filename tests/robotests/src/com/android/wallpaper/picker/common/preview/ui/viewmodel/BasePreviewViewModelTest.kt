/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.wallpaper.picker.common.preview.ui.viewmodel

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.test.core.app.ActivityScenario
import com.android.wallpaper.model.WallpaperModelsPair
import com.android.wallpaper.module.InjectorProvider
import com.android.wallpaper.picker.common.preview.data.repository.BasePreviewRepository
import com.android.wallpaper.picker.preview.PreviewTestActivity
import com.android.wallpaper.testing.TestInjector
import com.android.wallpaper.testing.TestWallpaperPreferences
import com.android.wallpaper.testing.WallpaperModelTestUtils
import com.android.wallpaper.testing.collectLastValue
import com.android.wallpaper.util.WallpaperConnection
import com.google.common.truth.Truth.assertThat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.components.ActivityComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@HiltAndroidTest
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BasePreviewViewModelTest {
    @get:Rule var hiltRule = HiltAndroidRule(this)

    private lateinit var scenario: ActivityScenario<PreviewTestActivity>
    private lateinit var basePreviewViewModel: BasePreviewViewModel
    private lateinit var staticHomePreviewViewModel: StaticPreviewViewModel
    private lateinit var staticLockPreviewViewModel: StaticPreviewViewModel
    private lateinit var basePreviewRepository: BasePreviewRepository
    private lateinit var basePreviewViewModelFactory: BasePreviewViewModel.Factory

    @Inject @ApplicationContext lateinit var appContext: Context
    @Inject lateinit var testDispatcher: TestDispatcher
    @Inject lateinit var testScope: TestScope
    @Inject lateinit var testInjector: TestInjector
    @Inject lateinit var wallpaperPreferences: TestWallpaperPreferences

    @Before
    fun setUp() {
        hiltRule.inject()

        InjectorProvider.setInjector(testInjector)
        Dispatchers.setMain(testDispatcher)

        val activityInfo =
            ActivityInfo().apply {
                name = PreviewTestActivity::class.java.name
                packageName = appContext.packageName
            }
        shadowOf(appContext.packageManager).addOrUpdateActivity(activityInfo)
        scenario = ActivityScenario.launch(PreviewTestActivity::class.java)
        scenario.onActivity {
            val activityScopeEntryPoint =
                EntryPointAccessors.fromActivity(it, ActivityScopeEntryPoint::class.java)
            basePreviewRepository = activityScopeEntryPoint.basePreviewRepository()
            basePreviewViewModelFactory = activityScopeEntryPoint.basePreviewViewModelFactory()
            basePreviewViewModel = basePreviewViewModelFactory.create(testScope.backgroundScope)
            staticHomePreviewViewModel = basePreviewViewModel.staticHomeWallpaperPreviewViewModel
            staticLockPreviewViewModel = basePreviewViewModel.staticLockWallpaperPreviewViewModel
        }
    }

    @EntryPoint
    @InstallIn(ActivityComponent::class)
    interface ActivityScopeEntryPoint {
        fun basePreviewRepository(): BasePreviewRepository

        fun basePreviewViewModelFactory(): BasePreviewViewModel.Factory
    }

    @Test
    fun wallpaper_setWallpaperModelAndWhichPreview_emitsMatchingValues() {
        testScope.runTest {
            val wallpaperModel =
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId",
                    collectionId = "testCollection",
                )
            val whichPreview = WallpaperConnection.WhichPreview.PREVIEW_CURRENT

            basePreviewRepository.setWallpaperModel(wallpaperModel)
            basePreviewViewModel.setWhichPreview(whichPreview)

            val wallpapersAndWhichPreview =
                collectLastValue(basePreviewViewModel.wallpapersAndWhichPreview)()
            assertThat(wallpapersAndWhichPreview).isNotNull()
            val (actualWallpapers, actualWhichPreview) = wallpapersAndWhichPreview!!
            assertThat(actualWallpapers).isEqualTo(WallpaperModelsPair(wallpaperModel, null))
            assertThat(actualWhichPreview).isEqualTo(whichPreview)
        }
    }

    @Test
    fun testDismissTooltip() {
        testScope.runTest {
            // Reset preference to false (has NOT been shown)
            wallpaperPreferences.setHasHomepagePreviewTooltipBeenShown(false)

            // Create a new VM instance to load fresh preference value since setup already created
            // one
            scenario.onActivity {
                basePreviewViewModel = basePreviewViewModelFactory.create(testScope.backgroundScope)
            }

            // Flow should be false initially
            assertThat(basePreviewViewModel.hasHomepagePreviewTooltipBeenShown.value).isFalse()

            // Dismiss the tooltip
            basePreviewViewModel.dismissTooltip()

            // Advance time to ensure the delayed coroutine completes
            advanceTimeBy(350)

            // Flow and preference should now be true
            assertThat(basePreviewViewModel.hasHomepagePreviewTooltipBeenShown.value).isTrue()
            assertThat(wallpaperPreferences.getHasHomepagePreviewTooltipBeenShown()).isTrue()
        }
    }
}
