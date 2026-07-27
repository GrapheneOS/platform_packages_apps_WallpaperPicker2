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

package com.android.wallpaper.picker.preview.ui.viewmodel

import android.app.WallpaperInfo
import android.app.wallpaper.WallpaperDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.net.Uri
import android.platform.test.annotations.EnableFlags
import androidx.activity.result.ActivityResultLauncher
import androidx.test.core.app.ActivityScenario
import com.android.wallpaper.effects.Effect
import com.android.wallpaper.effects.FakeEffectsController
import com.android.wallpaper.module.InjectorProvider
import com.android.wallpaper.picker.data.CreativeWallpaperData
import com.android.wallpaper.picker.preview.PreviewTestActivity
import com.android.wallpaper.picker.preview.data.repository.CreativeEffectsRepository
import com.android.wallpaper.picker.preview.data.repository.DownloadableWallpaperRepository
import com.android.wallpaper.picker.preview.data.repository.ImageEffectsRepository.EffectStatus
import com.android.wallpaper.picker.preview.data.repository.WallpaperPreviewRepository
import com.android.wallpaper.picker.preview.domain.interactor.PreviewActionsInteractor
import com.android.wallpaper.picker.preview.domain.interactor.WallpaperPreviewInteractor
import com.android.wallpaper.picker.preview.shared.model.ImageEffectsModel
import com.android.wallpaper.picker.preview.ui.util.LiveWallpaperDeleteUtil
import com.android.wallpaper.testing.FakeCategoryWallpapersInteractor
import com.android.wallpaper.testing.FakeCategoryWallpapersRepository
import com.android.wallpaper.testing.FakeExtendedEffectsHelper
import com.android.wallpaper.testing.FakeImageEffectsRepository
import com.android.wallpaper.testing.FakeLiveWallpaperDownloader
import com.android.wallpaper.testing.ShadowWallpaperInfo
import com.android.wallpaper.testing.TestInjector
import com.android.wallpaper.testing.TestPackageStatusNotifier
import com.android.wallpaper.testing.TestWallpaperPreferences
import com.android.wallpaper.testing.WallpaperModelTestUtils
import com.android.wallpaper.testing.collectLastValue
import com.android.wallpaper.util.wallpaperconnection.LiveWallpaperConnectionUtils
import com.android.wallpaper.util.wallpaperconnection.WallpaperConnectionUtils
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
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@HiltAndroidTest
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowWallpaperInfo::class])
class PreviewActionsViewModelTest {

    @get:Rule val hiltRule = HiltAndroidRule(this)

    private lateinit var wallpaperPreviewRepository: WallpaperPreviewRepository
    private lateinit var underTest: PreviewActionsViewModel
    private lateinit var scenario: ActivityScenario<PreviewTestActivity>
    private lateinit var activityResultLauncher: ActivityResultLauncher<Intent>

    @Inject lateinit var testDispatcher: TestDispatcher
    @Inject lateinit var wallpaperPreferences: TestWallpaperPreferences
    @Inject lateinit var imageEffectsRepository: FakeImageEffectsRepository
    @Inject @ApplicationContext lateinit var appContext: Context
    @Inject lateinit var liveWallpaperDownloader: FakeLiveWallpaperDownloader
    @Inject lateinit var liveWallpaperDeleteUtil: LiveWallpaperDeleteUtil
    @Inject lateinit var testInjector: TestInjector
    @Inject lateinit var packageStatusNotifier: TestPackageStatusNotifier
    @Inject lateinit var categoryWallpapersInteractor: FakeCategoryWallpapersInteractor
    @Inject lateinit var categoryWallpapersRepository: FakeCategoryWallpapersRepository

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
        Shadows.shadowOf(appContext.packageManager).addOrUpdateActivity(activityInfo)

        scenario = ActivityScenario.launch(PreviewTestActivity::class.java)
        scenario.onActivity {
            setEverything(it)
            activityResultLauncher = it.activityResultLauncher
        }
    }

    @EntryPoint
    @InstallIn(ActivityComponent::class)
    interface ActivityScopeEntryPoint {
        fun interactor(): WallpaperPreviewInteractor

        fun wallpaperConnectionUtils(): WallpaperConnectionUtils

        fun liveWallpaperConnectionUtils(): LiveWallpaperConnectionUtils
    }

    private fun setEverything(activity: PreviewTestActivity) {
        val activityScopeEntryPoint =
            EntryPointAccessors.fromActivity(activity, ActivityScopeEntryPoint::class.java)

        val wallpaperConnectionUtilsLazy: dagger.Lazy<WallpaperConnectionUtils> = dagger.Lazy {
            activityScopeEntryPoint.wallpaperConnectionUtils()
        }
        val liveWallpaperConnectionUtilsLazy: dagger.Lazy<LiveWallpaperConnectionUtils> =
            dagger.Lazy {
                activityScopeEntryPoint.liveWallpaperConnectionUtils()
            }

        wallpaperPreviewRepository = WallpaperPreviewRepository(wallpaperPreferences)
        underTest =
            PreviewActionsViewModel(
                previewActionsInteractor =
                    PreviewActionsInteractor(
                        wallpaperPreviewRepository,
                        imageEffectsRepository,
                        CreativeEffectsRepository(appContext, testDispatcher),
                        DownloadableWallpaperRepository(
                            context = appContext,
                            liveWallpaperDownloader = liveWallpaperDownloader,
                            categoryWallpapersRepository = categoryWallpapersRepository,
                        ),
                    ),
                wallpaperConnectionUtils = wallpaperConnectionUtilsLazy,
                liveWallpaperConnectionUtils = liveWallpaperConnectionUtilsLazy,
                wallpaperPreferences = wallpaperPreferences,
                packageStatusNotifier = packageStatusNotifier,
                wallpaperPreviewInteractor = activityScopeEntryPoint.interactor(),
                categoryWallpapersInteractor = categoryWallpapersInteractor,
                liveWallpaperDeleteUtil = liveWallpaperDeleteUtil,
                extendedEffectsHelper = FakeExtendedEffectsHelper(),
                context = appContext,
                mainScope = TestScope(testDispatcher),
            )
    }

    @Test
    fun informationClicked_preparesInformationFloatingSheet() = runTest {
        val model = WallpaperModelTestUtils.getStaticWallpaperModel("testId", "testCollection")
        wallpaperPreviewRepository.setWallpaperModel(model)

        // Simulate click of info button
        collectLastValue(underTest.onInformationClicked)()?.invoke()

        val preview = collectLastValue(underTest.previewFloatingSheetViewModel)()
        assertThat(preview?.informationFloatingSheetViewModel).isNotNull()
    }

    @Test
    fun isInformationVisible_checksIfInformationButtonIsVisible() = runTest {
        val model = WallpaperModelTestUtils.getStaticWallpaperModel("testId", "testCollection")
        wallpaperPreviewRepository.setWallpaperModel(model)

        val isInformationButtonVisible = collectLastValue(underTest.isInformationVisible)
        assertThat(isInformationButtonVisible()).isTrue()
    }

    @Test
    fun isInformationVisible_invisibleWhenHideInformationSheetIsTrue() = runTest {
        val model = WallpaperModelTestUtils.getStaticWallpaperModel("testId", "testCollection")
        wallpaperPreviewRepository.setWallpaperModel(model)
        underTest.hideInformationFloatingSheet.value = true

        val isInformationButtonVisible = collectLastValue(underTest.isInformationVisible)
        assertThat(isInformationButtonVisible()).isFalse()
    }

    @Test
    fun isInformationVisible_invisibleWhenActionUrlNull() = runTest {
        val model = WallpaperModelTestUtils.getStaticWallpaperModel("testId", "testCollection")
        wallpaperPreviewRepository.setWallpaperModel(model)

        val isInformationButtonVisible = collectLastValue(underTest.isInformationVisible)

        wallpaperPreviewRepository.setWallpaperModel(
            WallpaperModelTestUtils.getStaticWallpaperModel(
                "testId",
                "testCollection",
                actionUrl = null,
            )
        )
        assertThat(isInformationButtonVisible()).isFalse()
    }

    @Test
    @EnableFlags(com.android.systemui.shared.Flags.FLAG_EXTENDED_WALLPAPER_EFFECTS)
    fun isInformationVisible_invisibleWhenValidUri() = runTest {
        val model = WallpaperModelTestUtils.getStaticWallpaperModel("testId", "testCollection")
        wallpaperPreviewRepository.setWallpaperModel(model)

        val isInformationButtonVisible = collectLastValue(underTest.isInformationVisible)

        wallpaperPreviewRepository.setWallpaperModel(
            WallpaperModelTestUtils.getStaticWallpaperModel(
                "testId",
                "testCollection",
                imageWallpaperUri = Uri.parse("test"),
            )
        )
        assertThat(isInformationButtonVisible()).isFalse()
    }

    @Test
    fun isInformationChecked_checksIfInformationButtonIsChecked() = runTest {
        val model = WallpaperModelTestUtils.getStaticWallpaperModel("testId", "testCollection")
        wallpaperPreviewRepository.setWallpaperModel(model)

        val isInformationButtonChecked = collectLastValue(underTest.isInformationChecked)
        assertThat(isInformationButtonChecked()).isFalse()

        collectLastValue(underTest.onInformationClicked)()?.invoke()

        assertThat(isInformationButtonChecked()).isTrue()
    }

    @Test
    fun imageEffectSet_preparesImageEffectFloatingSheet() = runTest {
        val model = WallpaperModelTestUtils.getStaticWallpaperModel("testId", "testCollection")
        wallpaperPreviewRepository.setWallpaperModel(model)
        val effect =
            Effect(id = 1, title = "test effect", type = FakeEffectsController.Effect.FAKE_EFFECT)
        imageEffectsRepository.wallpaperEffect.value = effect
        val imageEffectsModel = ImageEffectsModel(status = EffectStatus.EFFECT_READY)
        imageEffectsRepository.imageEffectsModel.value = imageEffectsModel

        // Simulate click of effects button
        collectLastValue(underTest.onEffectsClicked)()?.invoke(activityResultLauncher)

        val preview = collectLastValue(underTest.previewFloatingSheetViewModel)()
        assertThat(preview?.imageEffectFloatingSheetViewModel).isNotNull()
    }

    @Test
    fun isDownloadVisible_preparesDownloadableWallpaperData() = runTest {
        val isDownloadVisible = collectLastValue(underTest.isDownloadVisible)

        liveWallpaperDownloader.initiateDownloadableServiceByPass()

        assertThat(isDownloadVisible()).isTrue()
    }

    @Test
    fun isDownloadButtonEnabled_trueWhenDownloading() = runTest {
        val isDownloadButtonEnabled = collectLastValue(underTest.isDownloadButtonEnabled)

        liveWallpaperDownloader.initiateDownloadableServiceByPass()

        assertThat(isDownloadButtonEnabled()).isTrue()
    }

    @Test
    fun isDeleteVisible_whenWallpaperCanBeDeleted() = runTest {
        val resolveInfo =
            ResolveInfo().apply {
                serviceInfo = ServiceInfo()
                serviceInfo.packageName = "com.google.android.apps.wallpaper.nexus"
                serviceInfo.splitName = "wallpaper_cities_ny"
                serviceInfo.name = "NewYorkWallpaper"
                serviceInfo.flags = PackageManager.GET_META_DATA
            }
        val wallpaperInfo = WallpaperInfo(appContext, resolveInfo)
        val liveWallpaperModel =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "testWallpaperId",
                collectionId = "testCollection",
                systemWallpaperInfo = wallpaperInfo,
                isApplied = false,
                creativeWallpaperData =
                    CreativeWallpaperData(
                        configPreviewUri = null,
                        cleanPreviewUri = null,
                        deleteUri = Uri.parse("https://www.deleteme.com"),
                        thumbnailUri = null,
                        shareUri = null,
                        author = "fake",
                        description = "fake",
                        contentDescription = null,
                        isCurrent = false,
                        creativeWallpaperEffectsData = null,
                        isNewCreativeWallpaper = false,
                    ),
            )
        wallpaperPreviewRepository.setWallpaperModel(liveWallpaperModel)

        val isDeleteVisible = collectLastValue(underTest.isDeleteVisible)
        assertThat(isDeleteVisible()).isTrue()
    }

    @Test
    fun editButtonNotShown_whenNoSettingsActivity() = runTest {
        val packageName = "com.google.android.apps.wallpaper.nexus"
        val resolveInfo =
            ResolveInfo().apply {
                serviceInfo = ServiceInfo()
                serviceInfo.packageName = packageName
                serviceInfo.splitName = "wallpaper_cities_ny"
                serviceInfo.name = "NewYorkWallpaper"
                serviceInfo.flags = PackageManager.GET_META_DATA
            }
        val wallpaperInfo = WallpaperInfo(appContext, resolveInfo)

        val liveWallpaperModel =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "testWallpaperId",
                collectionId = "testCollection",
                systemWallpaperInfo = wallpaperInfo,
                isApplied = false,
            )
        wallpaperPreviewRepository.setWallpaperModel(liveWallpaperModel)

        val isEditVisible = collectLastValue(underTest.isEditVisible)

        assertThat(isEditVisible()).isFalse()
    }

    @Test
    fun editButtonShown_whenHasSettingsActivity() = runTest {
        val packageName = "com.google.android.apps.wallpaper.nexus"
        val resolveInfo =
            ResolveInfo().apply {
                serviceInfo = ServiceInfo()
                serviceInfo.packageName = packageName
                serviceInfo.splitName = "wallpaper_cities_ny"
                serviceInfo.name = "NewYorkWallpaper"
                serviceInfo.flags = PackageManager.GET_META_DATA
            }
        val wallpaperInfo = WallpaperInfo(appContext, resolveInfo)
        val settingsActivity = "com.myapp.settings"
        registerIntent(packageName, settingsActivity)
        val description =
            WallpaperDescription.Builder()
                .setComponent(wallpaperInfo.component)
                .setSettingsActivityOverride(settingsActivity)
                .build()
        val liveWallpaperModel =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "testWallpaperId",
                collectionId = "testCollection",
                systemWallpaperInfo = wallpaperInfo,
                isApplied = false,
                description = description,
            )
        wallpaperPreviewRepository.setWallpaperModel(liveWallpaperModel)

        val isEditVisible = collectLastValue(underTest.isEditVisible)

        assertThat(isEditVisible()).isTrue()
    }

    private fun registerIntent(packageName: String, className: String) {
        val intent = Intent().apply { component = ComponentName(packageName, className) }
        val activityInfo =
            ActivityInfo().apply {
                this.packageName = packageName
                name = className
                applicationInfo = ApplicationInfo().apply { this.packageName = packageName }
            }
        val settingsActivityResolveInfo =
            ResolveInfo().apply {
                this.activityInfo = activityInfo
                isDefault = true
            }
        shadowOf(appContext.packageManager)
            .addResolveInfoForIntent(intent, settingsActivityResolveInfo)
    }
}
