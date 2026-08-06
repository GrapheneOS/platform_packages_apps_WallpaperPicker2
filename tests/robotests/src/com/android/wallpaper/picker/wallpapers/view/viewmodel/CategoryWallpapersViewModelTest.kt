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

package com.android.wallpaper.picker.wallpapers.view.viewmodel

import android.app.WallpaperInfo
import android.app.WallpaperManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.net.Uri
import android.platform.test.flag.junit.SetFlagsRule
import android.stats.style.StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW
import androidx.activity.viewModels
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ActivityScenario
import com.android.systemui.shared.customization.data.content.CustomizationProviderClient
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.module.InjectorProvider
import com.android.wallpaper.module.WallpaperPreferences
import com.android.wallpaper.picker.common.preview.data.repository.PersistentWallpaperModelRepository
import com.android.wallpaper.picker.customization.data.repository.WallpaperRepository
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination
import com.android.wallpaper.picker.data.CreativeWallpaperData
import com.android.wallpaper.picker.network.domain.NetworkStatusInteractor
import com.android.wallpaper.picker.preview.PreviewTestActivity
import com.android.wallpaper.picker.wallpapers.ui.view.viewmodel.CategoryWallpapersItemViewModel
import com.android.wallpaper.picker.wallpapers.ui.view.viewmodel.CategoryWallpapersViewModel
import com.android.wallpaper.testing.FakeCategoryWallpapersInteractor
import com.android.wallpaper.testing.FakeDirectSetWallpaperUtils
import com.android.wallpaper.testing.ShadowWallpaperInfo
import com.android.wallpaper.testing.TestInjector
import com.android.wallpaper.testing.WallpaperModelTestUtils
import com.android.wallpaper.testing.collectLastValue
import com.android.wallpaper.util.WallpaperAppliedStatusChecker
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@HiltAndroidTest
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowWallpaperInfo::class])
class CategoryWallpapersViewModelTest {
    @get:Rule(order = 0) var hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1) val setFlagsRule = SetFlagsRule()

    private lateinit var scenario: ActivityScenario<PreviewTestActivity>
    private lateinit var categoryWallpapersViewModel: CategoryWallpapersViewModel

    @Inject lateinit var testDispatcher: TestDispatcher
    @Inject @ApplicationContext lateinit var appContext: Context

    @Inject lateinit var testInjector: TestInjector

    @Inject lateinit var fakeCategoryWallpapersInteractor: FakeCategoryWallpapersInteractor
    @Inject lateinit var persistentWallpaperModelRepository: PersistentWallpaperModelRepository
    @Inject lateinit var wallpaperManager: WallpaperManager
    @Inject lateinit var wallpaperPreferences: WallpaperPreferences
    @Inject lateinit var wallpaperAppliedStatusChecker: WallpaperAppliedStatusChecker
    @Inject lateinit var wallpaperRepository: WallpaperRepository
    @Inject lateinit var networkStatusInteractor: NetworkStatusInteractor

    private val fakeDirectSetWallpaperUtils =
        FakeDirectSetWallpaperUtils().apply { isDirectSetEnabled = true }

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
        scenario.onActivity { setEverything(it) }
    }

    private fun setEverything(activity: PreviewTestActivity) {
        categoryWallpapersViewModel = activity.viewModels<CategoryWallpapersViewModel>().value
    }

    @Test
    fun sections_verifyNumberOfSectionsOfPlainWallpapersWithoutLabels() = runTest {
        val sections =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)()
        assertThat(sections?.wallpaperItems?.size).isEqualTo(1)
        val thumbnails =
            (sections?.wallpaperItems?.first()
                    as CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)
                .thumbnails
        assertThat(thumbnails.size).isEqualTo(24)
    }

    @Test
    fun sections_verifyNumberOfSectionsOfTemplateWallpapersWithPrimaryLabel() = runTest {
        val resolveInfo =
            ResolveInfo().apply {
                serviceInfo = ServiceInfo()
                serviceInfo.packageName = "com.google.android.apps.wallpaper.nexus"
                serviceInfo.splitName = "wallpaper_cities_ny"
                serviceInfo.name = "NewYorkWallpaper"
                serviceInfo.flags = PackageManager.GET_META_DATA
            }
        val creativeWallpaperData =
            CreativeWallpaperData(
                configPreviewUri = null,
                cleanPreviewUri = null,
                deleteUri = Uri.parse("https://www.hello.com"),
                thumbnailUri = null,
                shareUri = null,
                author = "fake",
                description = "fake",
                contentDescription = null,
                isCurrent = false,
                creativeWallpaperEffectsData = null,
                isNewCreativeWallpaper = true,
            )

        val wallpaperInfo = WallpaperInfo(appContext, resolveInfo)

        fakeCategoryWallpapersInteractor.setWallpapers(
            listOf(
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testWallpaperId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "hello",
                    creativeWallpaperData = creativeWallpaperData,
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testWallpaperId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "hello",
                    creativeWallpaperData = creativeWallpaperData,
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testWallpaperId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "hello",
                    creativeWallpaperData = creativeWallpaperData,
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testWallpaperId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "hello",
                    creativeWallpaperData = creativeWallpaperData,
                ),
            )
        )

        val sections =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)()
        assertThat(sections?.wallpaperItems?.size).isEqualTo(2)

        // verify there is a primary header
        assertThat(
                (sections?.wallpaperItems?.get(0)
                        as? CategoryWallpapersItemViewModel.PrimaryHeaderViewModelCategory)
                    ?.title
            )
            .isEqualTo("hello")

        // verify that there are 4 template thumbnails
        assertThat(
                (sections?.wallpaperItems?.get(1)
                        as? CategoryWallpapersItemViewModel.TemplateThumbnailsViewModelCategory)
                    ?.thumbnailAssets
                    ?.size
            )
            .isEqualTo(4)
    }

    @Test
    fun sections_verifyMixOfPlainAndTemplateThumbnailsWithNoSecondaryLabel() = runTest {
        val resolveInfo =
            ResolveInfo().apply {
                serviceInfo = ServiceInfo()
                serviceInfo.packageName = "com.google.android.apps.wallpaper.nexus"
                serviceInfo.splitName = "wallpaper_cities_ny"
                serviceInfo.name = "NewYorkWallpaper"
                serviceInfo.flags = PackageManager.GET_META_DATA
            }
        val creativeWallpaperData =
            CreativeWallpaperData(
                configPreviewUri = null,
                cleanPreviewUri = null,
                deleteUri = Uri.parse("https://www.hello.com"),
                thumbnailUri = null,
                shareUri = null,
                author = "fake",
                description = "fake",
                contentDescription = null,
                isCurrent = false,
                creativeWallpaperEffectsData = null,
                isNewCreativeWallpaper = true,
            )

        val wallpaperInfo = WallpaperInfo(appContext, resolveInfo)

        fakeCategoryWallpapersInteractor.setWallpapers(
            listOf(
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testId1",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "hello",
                    creativeWallpaperData = creativeWallpaperData,
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testId2",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "hello",
                    creativeWallpaperData = creativeWallpaperData,
                ),
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId3",
                    collectionId = "testCollection1",
                    title = "static wp 1",
                ),
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId4",
                    collectionId = "testCollection2",
                    title = "static wp 2",
                ),
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId5",
                    collectionId = "testCollection3",
                    title = "static wp 3",
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testId6",
                    collectionId = "testCollection",
                    title = "live walpaper no group 1",
                    groupName = "",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testId7",
                    collectionId = "testCollection",
                    title = "live walpaper no group 2",
                    groupName = "",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                ),
            )
        )

        val sections =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)()
        assertThat(sections?.wallpaperItems?.size).isEqualTo(3)

        // verify there is a primary header
        assertThat(
                (sections?.wallpaperItems?.get(0)
                        as? CategoryWallpapersItemViewModel.PrimaryHeaderViewModelCategory)
                    ?.title
            )
            .isEqualTo("hello")

        // verify that there are 2 template thumbnails
        assertThat(
                (sections?.wallpaperItems?.get(1)
                        as? CategoryWallpapersItemViewModel.TemplateThumbnailsViewModelCategory)
                    ?.thumbnailAssets
                    ?.size
            )
            .isEqualTo(2)

        // verify 5 ungrouped plain thumbnails
        assertThat(
                (sections?.wallpaperItems?.get(2)
                        as CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)
                    .thumbnails
                    .size
            )
            .isEqualTo(5)
    }

    @Test
    fun sections_verifyOnClickAction() = runTest {
        fakeCategoryWallpapersInteractor.setWallpapers(
            listOf(
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId3",
                    collectionId = "testCollection1",
                    title = "static wp 1",
                ),
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId4",
                    collectionId = "testCollection2",
                    title = "static wp 2",
                ),
            )
        )

        val categories =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)()
                ?.wallpaperItems
        assertThat(categories).isNotNull()
        assertThat(categories).hasSize(1)

        val category =
            categories?.get(0) as? CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory
        val thumbnail = category?.thumbnails?.get(1)
        val onClick = thumbnail?.onClick

        assertThat(onClick).isNotNull()
        val navigateToPreview = collectLastValue(categoryWallpapersViewModel.navigateToPreview)
        onClick?.invoke()

        val clickedModel = navigateToPreview()
        assertThat(clickedModel).isNotNull()
        assertThat(clickedModel?.commonWallpaperData?.title).isEqualTo("static wp 2")

        val selectedWallpaperModel = persistentWallpaperModelRepository.wallpaperModel.value
        assertThat(selectedWallpaperModel?.commonWallpaperData?.title).isEqualTo("static wp 2")
    }

    @Test
    fun sections_verifyTitle() = runTest {
        val screenViewModel =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)()
        // One list of plain thumbnails 24 wallpapers long.
        assertThat(screenViewModel?.wallpaperItems?.size).isEqualTo(1)
        val thumbnails =
            (screenViewModel?.wallpaperItems?.first()
                    as CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)
                .thumbnails
        assertThat(thumbnails.size).isEqualTo(24)
        assertThat(screenViewModel?.title).isEqualTo("sample title")
    }

    @Test
    fun sections_verifyThatPlainThumbnailsAreResizeable() = runTest {
        fakeCategoryWallpapersInteractor.setWallpapers(
            listOf(
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId3",
                    collectionId = "testCollection1",
                    title = "static wp 1",
                ),
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId4",
                    collectionId = "testCollection2",
                    title = "static wp 2",
                ),
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId5",
                    collectionId = "testCollection3",
                    title = "static wp 3",
                ),
            )
        )

        val sections =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)()
        assertThat(sections?.wallpaperItems?.size).isEqualTo(1)

        val thumbnailsCategory =
            (sections?.wallpaperItems?.first()
                as CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)

        // verify that thumbnails are resizeable
        assertThat(thumbnailsCategory.areTilesLarge).isTrue()
        assertThat(thumbnailsCategory.thumbnails.size).isEqualTo(3)
    }

    @Test
    fun sections_verifyPlainThumbnailsNotResizeableOnDesktop() = runTest {
        val testBaseFlags = TestBaseFlags()
        testBaseFlags.shouldShowDesktopUiValue = true

        val testViewModel =
            CategoryWallpapersViewModel(
                categoryWallpapersInteractor = fakeCategoryWallpapersInteractor,
                persistentWallpaperModelRepository = persistentWallpaperModelRepository,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                baseFlags = testBaseFlags,
                directSetWallpaperUtils = fakeDirectSetWallpaperUtils,
                networkStatusInteractor = networkStatusInteractor,
                savedStateHandle = SavedStateHandle(),
                context = appContext,
            )

        fakeCategoryWallpapersInteractor.setWallpapers(
            listOf(
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId3",
                    collectionId = "testCollection1",
                    title = "static wp 1",
                ),
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId4",
                    collectionId = "testCollection2",
                    title = "static wp 2",
                ),
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "testId5",
                    collectionId = "testCollection3",
                    title = "static wp 3",
                ),
            )
        )

        val sections = collectLastValue(testViewModel.categoryWallpapersContentViewModel)()
        assertThat(sections?.wallpaperItems?.size).isEqualTo(1)

        val thumbnailsCategory =
            (sections?.wallpaperItems?.first()
                as CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)

        // verify that thumbnails are not resizeable on desktop UI
        assertThat(thumbnailsCategory.areTilesLarge).isFalse()
        assertThat(thumbnailsCategory.thumbnails.size).isEqualTo(3)
    }

    @Test
    fun sections_verifyMixOfTemplateAndNonTemplateCreativesWallpapers() = runTest {
        val resolveInfo =
            ResolveInfo().apply {
                serviceInfo = ServiceInfo()
                serviceInfo.packageName = "com.google.android.apps.wallpaper.nexus"
                serviceInfo.splitName = "wallpaper_cities_ny"
                serviceInfo.name = "NewYorkWallpaper"
                serviceInfo.flags = PackageManager.GET_META_DATA
            }
        val creativeWallpaperDataTemplate =
            CreativeWallpaperData(
                configPreviewUri = null,
                cleanPreviewUri = null,
                deleteUri = Uri.parse("https://www.hello.com"),
                thumbnailUri = null,
                shareUri = null,
                author = "fake",
                description = "fake",
                contentDescription = null,
                isCurrent = false,
                creativeWallpaperEffectsData = null,
                isNewCreativeWallpaper = true,
            )

        val creativeWallpaperDataStandard =
            CreativeWallpaperData(
                configPreviewUri = null,
                cleanPreviewUri = null,
                deleteUri = Uri.parse("https://www.hello.com"),
                thumbnailUri = null,
                shareUri = null,
                author = "fake",
                description = "fake",
                contentDescription = null,
                isCurrent = false,
                creativeWallpaperEffectsData = null,
                isNewCreativeWallpaper = false,
            )

        val wallpaperInfo = WallpaperInfo(appContext, resolveInfo)

        fakeCategoryWallpapersInteractor.setWallpapers(
            listOf(
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testWallpaperId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "templates",
                    creativeWallpaperData = creativeWallpaperDataTemplate,
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testWallpaperId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "templates",
                    creativeWallpaperData = creativeWallpaperDataTemplate,
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testWallpaperId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "standard",
                    creativeWallpaperData = creativeWallpaperDataStandard,
                ),
                WallpaperModelTestUtils.getLiveWallpaperModel(
                    wallpaperId = "testWallpaperId",
                    collectionId = "testCollection",
                    systemWallpaperInfo = wallpaperInfo,
                    isApplied = false,
                    groupName = "standard",
                    creativeWallpaperData = creativeWallpaperDataStandard,
                ),
            )
        )

        val sections =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)()
        assertThat(sections?.wallpaperItems?.size).isEqualTo(4)

        // verify there is a primary header
        assertThat(
                (sections?.wallpaperItems?.get(0)
                        as? CategoryWallpapersItemViewModel.PrimaryHeaderViewModelCategory)
                    ?.title
            )
            .isEqualTo("templates")

        // verify that there are 2 template thumbnails
        assertThat(
                (sections?.wallpaperItems?.get(1)
                        as? CategoryWallpapersItemViewModel.TemplateThumbnailsViewModelCategory)
                    ?.thumbnailAssets
                    ?.size
            )
            .isEqualTo(2)

        // verify there is a secondary header
        assertThat(
                (sections?.wallpaperItems?.get(2)
                        as? CategoryWallpapersItemViewModel.SecondaryHeaderViewModelCategory)
                    ?.title
            )
            .isEqualTo("standard")

        // verify that there are 2 standard thumbnails
        assertThat(
                (sections?.wallpaperItems?.get(3)
                        as? CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)
                    ?.thumbnails
                    ?.size
            )
            .isEqualTo(2)
    }

    @Test
    fun sections_staticWallpaperApplied_isAppliedTrue() = runTest {
        // Set a static wallpaper in the interactor
        val model =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "applied_id",
                collectionId = "testCollection",
            )
        fakeCategoryWallpapersInteractor.setWallpapers(listOf(model))

        // Set the matching ID in preferences
        wallpaperPreferences.setHomeWallpaperRemoteId("applied_id")

        val sections =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)()
        val thumbnails =
            (sections?.wallpaperItems?.first()
                    as CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)
                .thumbnails

        assertThat(thumbnails.first().isApplied).isTrue()
    }

    @Test
    fun sections_staticWallpaperApplied_isAppliedUpdatesImmediately() = runTest {
        // 1. Set up a wallpaper in the interactor (initially not applied)
        // Use an ID that exists in FakeWallpaperClient.INITIAL_RECENT_WALLPAPERS (e.g., "one")
        // so that setRecentWallpaper actually changes the selected wallpaper ID and triggers flow.
        val model =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "one",
                collectionId = "testCollection",
            )
        fakeCategoryWallpapersInteractor.setWallpapers(listOf(model))

        // 2. Collect the flow
        val contentViewModelFlow =
            collectLastValue(categoryWallpapersViewModel.categoryWallpapersContentViewModel)

        // Verify initially NOT applied
        var sections = contentViewModelFlow()
        var thumbnails =
            (sections?.wallpaperItems?.first()
                    as CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)
                .thumbnails
        assertThat(thumbnails.first().isApplied).isFalse()

        // 3. Trigger wallpaper change.
        // Update preferences so status checker will return true
        wallpaperPreferences.setHomeWallpaperRemoteId("one")

        // Trigger repository update to force flow re-emission.
        // This will sort "one" to the top of recents, changing selectedWallpaperId from "zero" to
        // "one".
        wallpaperRepository.setRecentWallpaper(
            SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
            WallpaperDestination.HOME,
            "one",
        )
        advanceUntilIdle()

        // 4. Verify VM content updated and shows it is applied
        sections = contentViewModelFlow()
        thumbnails =
            (sections?.wallpaperItems?.first()
                    as CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory)
                .thumbnails
        assertThat(thumbnails.first().isApplied).isTrue()
    }

    @Test
    fun setWallpaperDirectly_staticWallpaper_success() = runTest {
        // 1. Enable desktop streamline flags
        val testBaseFlags = TestBaseFlags()
        testBaseFlags.isDesktopStreamlineEnabledValue = true
        testBaseFlags.shouldShowDesktopUiValue = true

        // Manually construct VM to bypass Hilt's duplicate bindings for BaseFlags
        val testViewModel =
            CategoryWallpapersViewModel(
                categoryWallpapersInteractor = fakeCategoryWallpapersInteractor,
                persistentWallpaperModelRepository = persistentWallpaperModelRepository,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                baseFlags = testBaseFlags,
                directSetWallpaperUtils = fakeDirectSetWallpaperUtils,
                networkStatusInteractor = networkStatusInteractor,
                savedStateHandle = SavedStateHandle(),
                context = appContext,
            )

        // 2. Set up fake wallpapers in interactor
        val staticWallpaperModel =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "testStaticId",
                collectionId = "testCollection",
                title = "static wp test",
            )
        fakeCategoryWallpapersInteractor.setWallpapers(listOf(staticWallpaperModel))

        // 3. Collect category item viewmodels to find click handler
        val navigateToPreview = collectLastValue(testViewModel.navigateToPreview)
        val categories =
            collectLastValue(testViewModel.categoryWallpapersContentViewModel)()?.wallpaperItems
        assertThat(categories).isNotNull()
        val category =
            categories?.get(0) as? CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory
        val thumbnail = category?.thumbnails?.get(0)
        val onClick = thumbnail?.onClick
        assertThat(onClick).isNotNull()

        // 4. Click the thumbnail
        val applyingStates = mutableListOf<Boolean>()
        val job = launch { testViewModel.isWallpaperApplying.collect { applyingStates.add(it) } }
        onClick?.invoke()
        advanceUntilIdle()

        assertWithMessage("Wallpaper model set in repository")
            .that(persistentWallpaperModelRepository.wallpaperModel.value)
            .isEqualTo(staticWallpaperModel)

        // 5. Verify direct-set was triggered on the interactor
        assertWithMessage("Direct set wallpaper on interactor")
            .that(fakeCategoryWallpapersInteractor.lastDirectSetWallpaper)
            .isEqualTo(staticWallpaperModel)

        // 6. Verify the phone preview flow was NOT triggered
        assertWithMessage("Navigate to preview event").that(navigateToPreview()).isNull()

        // Verify applying states
        assertThat(applyingStates).containsExactly(false, true, false).inOrder()
        job.cancel()
    }

    @Test
    fun setWallpaperDirectly_staticWallpaper_alreadyApplied_navigatesToPreview() = runTest {
        // 1. Enable desktop streamline flags
        val testBaseFlags = TestBaseFlags()
        testBaseFlags.isDesktopStreamlineEnabledValue = true
        testBaseFlags.shouldShowDesktopUiValue = true

        // Manually construct VM to bypass Hilt's duplicate bindings for BaseFlags
        val testViewModel =
            CategoryWallpapersViewModel(
                categoryWallpapersInteractor = fakeCategoryWallpapersInteractor,
                persistentWallpaperModelRepository = persistentWallpaperModelRepository,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                baseFlags = testBaseFlags,
                directSetWallpaperUtils = fakeDirectSetWallpaperUtils,
                networkStatusInteractor = networkStatusInteractor,
                savedStateHandle = SavedStateHandle(),
                context = appContext,
            )

        // 2. Set up fake wallpapers in interactor
        val staticWallpaperModel =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "testStaticId",
                collectionId = "testCollection",
                title = "static wp test",
            )
        fakeCategoryWallpapersInteractor.setWallpapers(listOf(staticWallpaperModel))

        // Set the wallpaper as applied in preferences
        wallpaperPreferences.setHomeWallpaperRemoteId("testStaticId")

        // 3. Collect category item viewmodels to find click handler
        val navigateToPreview = collectLastValue(testViewModel.navigateToPreview)
        val categories =
            collectLastValue(testViewModel.categoryWallpapersContentViewModel)()?.wallpaperItems
        assertThat(categories).isNotNull()
        val category =
            categories?.get(0) as? CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory
        val thumbnail = category?.thumbnails?.get(0)
        val onClick = thumbnail?.onClick
        assertThat(onClick).isNotNull()

        // 4. Click the thumbnail
        onClick?.invoke()
        advanceUntilIdle()

        assertWithMessage("Wallpaper model set in repository")
            .that(persistentWallpaperModelRepository.wallpaperModel.value)
            .isEqualTo(staticWallpaperModel)

        // 5. Verify direct-set was NOT triggered on the interactor
        assertWithMessage("Direct set wallpaper on interactor")
            .that(fakeCategoryWallpapersInteractor.lastDirectSetWallpaper)
            .isNull()

        // 6. Verify the preview flow WAS triggered
        assertWithMessage("Navigate to preview event")
            .that(navigateToPreview())
            .isEqualTo(staticWallpaperModel)
    }

    @Test
    fun setWallpaperDirectly_liveWallpaper_allowedPackage_success() = runTest {
        // 1. Enable desktop streamline flags and direct set
        val testBaseFlags = TestBaseFlags()
        testBaseFlags.isDesktopStreamlineEnabledValue = true
        testBaseFlags.shouldShowDesktopUiValue = true
        fakeDirectSetWallpaperUtils.isDirectSetEnabled = true
        fakeDirectSetWallpaperUtils.nonDirectSetPackage = "com.test.blocked.package"

        // Manually construct VM
        val testViewModel =
            CategoryWallpapersViewModel(
                categoryWallpapersInteractor = fakeCategoryWallpapersInteractor,
                persistentWallpaperModelRepository = persistentWallpaperModelRepository,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                baseFlags = testBaseFlags,
                directSetWallpaperUtils = fakeDirectSetWallpaperUtils,
                networkStatusInteractor = networkStatusInteractor,
                savedStateHandle = SavedStateHandle(),
                context = appContext,
            )

        // 2. Set up fake live wallpaper in interactor (allowed package)
        val allowedComponentName =
            android.content.ComponentName("com.test.allowed.package", "TestClass")
        val wallpaperInfo =
            com.android.wallpaper.testing.WallpaperInfoUtils.createWallpaperInfo(
                appContext,
                allowedComponentName,
            )
        val liveWallpaperModel =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "testLiveId",
                collectionId = "testCollection",
                groupName = "",
                systemWallpaperInfo = wallpaperInfo,
            )
        fakeCategoryWallpapersInteractor.setWallpapers(listOf(liveWallpaperModel))

        // 3. Collect and find click handler
        val navigateToPreview = collectLastValue(testViewModel.navigateToPreview)
        val categories =
            collectLastValue(testViewModel.categoryWallpapersContentViewModel)()?.wallpaperItems
        assertThat(categories).isNotNull()
        val category =
            categories?.get(0) as? CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory
        val thumbnail = category?.thumbnails?.get(0)
        val onClick = thumbnail?.onClick
        assertThat(onClick).isNotNull()

        // 4. Click the thumbnail
        onClick?.invoke()
        advanceUntilIdle()

        // 5. Verify direct-set was triggered on the interactor
        assertWithMessage("Direct set wallpaper on interactor")
            .that(fakeCategoryWallpapersInteractor.lastDirectSetWallpaper)
            .isEqualTo(liveWallpaperModel)

        // 6. Verify the preview flow was NOT triggered
        assertWithMessage("Navigate to preview event").that(navigateToPreview()).isNull()

        // 7. Verify isWallpaperApplying was not set for live wallpaper
        assertWithMessage("isWallpaperApplying should be false for live wallpaper")
            .that(testViewModel.isWallpaperApplying.value)
            .isFalse()
    }

    @Test
    fun setWallpaperDirectly_liveWallpaper_blockedPackage_navigatesToPreview() = runTest {
        // 1. Enable desktop streamline flags and direct set
        val testBaseFlags = TestBaseFlags()
        testBaseFlags.isDesktopStreamlineEnabledValue = true
        testBaseFlags.shouldShowDesktopUiValue = true
        fakeDirectSetWallpaperUtils.isDirectSetEnabled = true
        fakeDirectSetWallpaperUtils.nonDirectSetPackage = "com.test.blocked.package"

        // Manually construct VM
        val testViewModel =
            CategoryWallpapersViewModel(
                categoryWallpapersInteractor = fakeCategoryWallpapersInteractor,
                persistentWallpaperModelRepository = persistentWallpaperModelRepository,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                baseFlags = testBaseFlags,
                directSetWallpaperUtils = fakeDirectSetWallpaperUtils,
                networkStatusInteractor = networkStatusInteractor,
                savedStateHandle = SavedStateHandle(),
                context = appContext,
            )

        // 2. Set up fake live wallpaper in interactor (blocked package)
        val blockedComponentName =
            android.content.ComponentName("com.test.blocked.package", "TestClass")
        val wallpaperInfo =
            com.android.wallpaper.testing.WallpaperInfoUtils.createWallpaperInfo(
                appContext,
                blockedComponentName,
            )
        val liveWallpaperModel =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "testLiveId",
                collectionId = "testCollection",
                groupName = "",
                systemWallpaperInfo = wallpaperInfo,
            )
        fakeCategoryWallpapersInteractor.setWallpapers(listOf(liveWallpaperModel))

        // 3. Collect and find click handler
        val navigateToPreview = collectLastValue(testViewModel.navigateToPreview)
        val categories =
            collectLastValue(testViewModel.categoryWallpapersContentViewModel)()?.wallpaperItems
        assertThat(categories).isNotNull()
        val category =
            categories?.get(0) as? CategoryWallpapersItemViewModel.PlainThumbnailsViewModelCategory
        val thumbnail = category?.thumbnails?.get(0)
        val onClick = thumbnail?.onClick
        assertThat(onClick).isNotNull()

        // 4. Click the thumbnail
        onClick?.invoke()
        advanceUntilIdle()

        // 5. Verify direct-set was NOT triggered on the interactor
        assertWithMessage("Direct set wallpaper on interactor")
            .that(fakeCategoryWallpapersInteractor.lastDirectSetWallpaper)
            .isNull()

        // 6. Verify the preview flow WAS triggered
        assertWithMessage("Navigate to preview event")
            .that(navigateToPreview())
            .isEqualTo(liveWallpaperModel)
    }

    class TestBaseFlags : BaseFlags() {
        var isDesktopStreamlineEnabledValue = true
        var shouldShowDesktopUiValue = true
        var isCollabsableSectionInAiEnabledValue = false

        override fun isDesktopStreamlineEnabled() = isDesktopStreamlineEnabledValue

        override fun shouldShowDesktopUi(context: Context) = shouldShowDesktopUiValue

        override fun isCollabsableSectionInAiEnabled() = isCollabsableSectionInAiEnabledValue

        override fun getCachedFlags(context: Context): List<CustomizationProviderClient.Flag> {
            return emptyList()
        }
    }
}
