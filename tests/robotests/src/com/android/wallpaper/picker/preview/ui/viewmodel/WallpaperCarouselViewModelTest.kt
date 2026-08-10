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

package com.android.wallpaper.picker.preview.ui.viewmodel

import android.content.Context
import android.os.Looper
import com.android.customization.packtheme.domain.interactor.PackThemeInteractor
import com.android.customization.packtheme.ui.viewmodel.PackThemeViewModel
import com.android.wallpaper.config.DirectSetWallpaperUtils
import com.android.wallpaper.module.WallpaperPreferences
import com.android.wallpaper.picker.broadcast.BroadcastDispatcher
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.picker.customization.data.content.PromotionUtil
import com.android.wallpaper.picker.customization.data.content.WallpaperClient
import com.android.wallpaper.picker.customization.data.repository.WallpaperRepository
import com.android.wallpaper.picker.customization.domain.interactor.WallpaperInteractor
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToIntent
import com.android.wallpaper.picker.customization.ui.viewmodel.NavigationEvent.NavigateToPreviewScreen
import com.android.wallpaper.picker.customization.ui.viewmodel.WallpaperCarouselViewModel
import com.android.wallpaper.picker.data.category.CategoryModel
import com.android.wallpaper.picker.data.category.CollectionCategoryData
import com.android.wallpaper.picker.data.category.CommonCategoryData
import com.android.wallpaper.testing.FakeCreativeWallpaperInteractor
import com.android.wallpaper.testing.FakeCuratedPhotosInteractorImpl
import com.android.wallpaper.testing.FakeDirectSetWallpaperUtils
import com.android.wallpaper.testing.FakeOnDeviceWallpapersInteractor
import com.android.wallpaper.testing.ShadowWallpaperInfo
import com.android.wallpaper.testing.WallpaperInfoUtils
import com.android.wallpaper.testing.WallpaperModelTestUtils
import com.android.wallpaper.testing.collectLastValue
import com.android.wallpaper.util.WallpaperAppliedStatusChecker
import com.android.wallpaper.util.wallpaperconnection.HeadlessWallpaperConnector
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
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
class WallpaperCarouselViewModelTest {

    @get:Rule var hiltRule = HiltAndroidRule(this)
    @Inject @ApplicationContext lateinit var context: Context
    @Inject lateinit var testDispatcher: TestDispatcher
    @Inject lateinit var testScope: TestScope
    @Inject lateinit var onDeviceWallpapersInteractor: FakeOnDeviceWallpapersInteractor
    @Inject lateinit var curatedPhotosInteractor: FakeCuratedPhotosInteractorImpl
    @Inject lateinit var creativeCategoryInteractor: FakeCreativeWallpaperInteractor
    @Inject lateinit var wallpaperAppliedStatusChecker: WallpaperAppliedStatusChecker
    @Inject lateinit var wallpaperInteractor: WallpaperInteractor
    @Inject lateinit var directSetWallpaperUtils: DirectSetWallpaperUtils
    @Inject lateinit var wallpaperRepository: WallpaperRepository
    @Inject lateinit var headlessWallpaperConnector: HeadlessWallpaperConnector
    @Inject lateinit var wallpaperClient: WallpaperClient
    @Inject lateinit var wallpaperPreferences: WallpaperPreferences
    @Inject lateinit var broadcastDispatcher: BroadcastDispatcher
    @Inject lateinit var promotionUtil: PromotionUtil
    @Inject lateinit var packThemeInteractor: PackThemeInteractor
    private lateinit var underTest: WallpaperCarouselViewModel
    private lateinit var packThemeViewModel: PackThemeViewModel

    @Before
    fun setUp() {
        hiltRule.inject()
        Dispatchers.setMain(testDispatcher)

        packThemeViewModel = PackThemeViewModel(context, packThemeInteractor)

        underTest =
            WallpaperCarouselViewModel(
                context = context,
                packThemeViewModel = packThemeViewModel,
                curatedPhotosInteractor = curatedPhotosInteractor,
                creativeCategoryInteractor = creativeCategoryInteractor,
                onDeviceWallpapersInteractor = onDeviceWallpapersInteractor,
                viewModelScope = testScope,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                wallpaperInteractor = wallpaperInteractor,
                directSetWallpaperUtils = directSetWallpaperUtils,
                promotionUtil = promotionUtil,
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun wallpaperCarousel_checkNotEmpty() = runTest {
        val tileViewModels =
            collectLastValue<List<TileViewModel>>(underTest.defaultWallpapersTileVieModels).invoke()
        assertThat(tileViewModels?.size)
            .isEqualTo(FakeOnDeviceWallpapersInteractor.fakeOnDeviceWallpapers.size)
    }

    @Test
    fun wallpaperCarousel_showCuratedPhotosWhenMoreThanMinimum() = runTest {
        curatedPhotosInteractor.setCategory(FakeCuratedPhotosInteractorImpl.threeCuratedPhotos)
        val tileViewModels =
            collectLastValue<List<TileViewModel>>(underTest.wallpaperCarouselItems).invoke()
        assertThat(tileViewModels?.get(0)?.text)
            .isEqualTo(FakeCuratedPhotosInteractorImpl.curatedPhotosTitle)
    }

    @Test
    fun wallpaperCarousel_showCreativesWhenMinimumAndCuratedNonNullLessThanMinimum() = runTest {
        creativeCategoryInteractor.setCreativeCategories(
            FakeCreativeWallpaperInteractor.dataListMinimumOrMore
        )
        curatedPhotosInteractor.setCategory(FakeCuratedPhotosInteractorImpl.twoCuratedPhotos)
        val tileViewModels =
            collectLastValue<List<TileViewModel>>(underTest.wallpaperCarouselItems).invoke()
        assertThat(tileViewModels?.get(0)?.text)
            .isEqualTo(
                FakeCreativeWallpaperInteractor.dataListMinimumOrMore
                    .get(0)
                    .commonCategoryData
                    .title
            )
    }

    @Test
    fun wallpaperCarousel_showDefaultsWhenCuratedAndCreativesLessThanMinimum() = runTest {
        curatedPhotosInteractor.setCategory(FakeCuratedPhotosInteractorImpl.twoCuratedPhotos)
        creativeCategoryInteractor.setCreativeCategories(
            FakeCreativeWallpaperInteractor.dataListLessThanMinimum
        )
        val tileViewModels =
            collectLastValue<List<TileViewModel>>(underTest.wallpaperCarouselItems).invoke()
        assertThat(tileViewModels?.get(0)?.text)
            .isEqualTo(
                FakeOnDeviceWallpapersInteractor.fakeOnDeviceWallpapers
                    .get(0)
                    .commonWallpaperData
                    .title
            )
    }

    @Test
    fun wallpaperCarousel_whenCuratedPhotosAreNull_returnsValidValue() = runTest {
        curatedPhotosInteractor.setCategory(null)
        creativeCategoryInteractor.setCreativeCategories(
            FakeCreativeWallpaperInteractor.dataListMinimumOrMore
        )
        val tileViewModels =
            collectLastValue<List<TileViewModel>>(underTest.wallpaperCarouselItems).invoke()
        assertThat(tileViewModels?.get(0)?.text)
            .isEqualTo(
                FakeCreativeWallpaperInteractor.dataListMinimumOrMore
                    .get(0)
                    .commonCategoryData
                    .title
            )
    }

    @Test
    fun wallpaperCarouselPromotionItems_whenCreativesAtLeastMinimum_returnsPromotionItems() =
        runTest {
            creativeCategoryInteractor.setCreativeCategories(
                FakeCreativeWallpaperInteractor.dataListMinimumOrMore
            )
            val tileViewModels =
                collectLastValue<List<TileViewModel>>(underTest.wallpaperCarouselPromotionItems)
                    .invoke()
            assertThat(tileViewModels).isNotEmpty()
            assertThat(tileViewModels?.get(0)?.text)
                .isEqualTo(
                    FakeCreativeWallpaperInteractor.dataListMinimumOrMore
                        .get(0)
                        .commonCategoryData
                        .title
                )
        }

    @Test
    fun wallpaperCarouselPromotionItems_whenLessThanMinimum_returnsEmptyList() = runTest {
        creativeCategoryInteractor.setCreativeCategories(
            FakeCreativeWallpaperInteractor.dataListLessThanMinimum
        )
        val tileViewModels =
            collectLastValue<List<TileViewModel>>(underTest.wallpaperCarouselPromotionItems)
                .invoke()
        assertThat(tileViewModels).isEmpty()
    }

    @Test
    fun wallpaperCarouselPromotionItems_splitsCreativePromotionTiles_intentTilesFirstAndOtherTilesLast() =
        runTest {
            val testModel =
                WallpaperModelTestUtils.getStaticWallpaperModel(
                    wallpaperId = "workshop_1",
                    collectionId = "workshop",
                )
            val intentCategory =
                CategoryModel(
                    commonCategoryData = CommonCategoryData("Workshop", "workshop_wallpapers", 1),
                    collectionCategoryData =
                        CollectionCategoryData(
                            wallpaperModels = mutableListOf(testModel),
                            thumbAsset = null,
                            featuredThumbnailIndex = 0,
                            isSingleWallpaperCategory = false,
                            showWallpaperSettingsOnOpen = true,
                        ),
                )
            val regularCategory =
                CategoryModel(
                    commonCategoryData = CommonCategoryData("Emoji", "emoji_wallpapers", 2),
                    collectionCategoryData = null,
                )
            val regularCategory2 =
                CategoryModel(
                    commonCategoryData = CommonCategoryData("A.I.", "ai_wallpapers", 3),
                    collectionCategoryData = null,
                )

            creativeCategoryInteractor.setCreativeCategories(
                listOf(regularCategory, intentCategory, regularCategory2)
            )

            val tileViewModels =
                collectLastValue<List<TileViewModel>>(underTest.wallpaperCarouselPromotionItems)
                    .invoke()
            assertThat(tileViewModels).isNotNull()
            // Intent tile comes first
            assertThat(tileViewModels?.first()?.text).isEqualTo("Workshop")
            // Other tiles come last
            assertThat(tileViewModels?.last()?.text).isEqualTo("A.I.")
        }

    @Test
    fun wallpaperCarouselPromotionItems_intentTileClicked_triggersNavigateToIntent() = runTest {
        val testModel =
            WallpaperModelTestUtils.getStaticWallpaperModel(
                wallpaperId = "workshop_1",
                collectionId = "workshop",
            )
        val intentCategory =
            CategoryModel(
                commonCategoryData = CommonCategoryData("Workshop", "workshop_wallpapers", 1),
                collectionCategoryData =
                    CollectionCategoryData(
                        wallpaperModels = mutableListOf(testModel),
                        thumbAsset = null,
                        featuredThumbnailIndex = 0,
                        isSingleWallpaperCategory = false,
                        showWallpaperSettingsOnOpen = true,
                    ),
            )
        val regularCategory =
            CategoryModel(
                commonCategoryData = CommonCategoryData("Emoji", "emoji_wallpapers", 2),
                collectionCategoryData = null,
            )
        val regularCategory2 =
            CategoryModel(
                commonCategoryData = CommonCategoryData("A.I.", "ai_wallpapers", 3),
                collectionCategoryData = null,
            )

        creativeCategoryInteractor.setCreativeCategories(
            listOf(intentCategory, regularCategory, regularCategory2)
        )

        val tileViewModels =
            collectLastValue<List<TileViewModel>>(underTest.wallpaperCarouselPromotionItems)
                .invoke()
        val navigationEvent = collectLastValue(underTest.navigationEvents)

        val intentTile = tileViewModels?.firstOrNull()
        assertThat(intentTile?.text).isEqualTo("Workshop")

        intentTile?.onClicked?.invoke()
        flushAllTasks()

        assertThat(navigationEvent()).isEqualTo(NavigateToIntent(testModel))
    }

    @Test
    fun onWallpaperSelected_directSetEnabled_appliesWallpaperDirectly() = runTest {
        val fakeDirectSet = FakeDirectSetWallpaperUtils().apply { isDirectSetEnabled = true }
        val testWallpaperRepository =
            WallpaperRepository(
                scope = testScope.backgroundScope,
                client = wallpaperClient,
                wallpaperPreferences = wallpaperPreferences,
                backgroundDispatcher = testDispatcher,
                broadcastDispatcher = broadcastDispatcher,
            )
        val testWallpaperInteractor =
            WallpaperInteractor(
                repository = testWallpaperRepository,
                directSetWallpaperUtils = fakeDirectSet,
                headlessWallpaperConnector = headlessWallpaperConnector,
                context = context,
            )
        underTest =
            WallpaperCarouselViewModel(
                context = context,
                packThemeViewModel = packThemeViewModel,
                curatedPhotosInteractor = curatedPhotosInteractor,
                creativeCategoryInteractor = creativeCategoryInteractor,
                onDeviceWallpapersInteractor = onDeviceWallpapersInteractor,
                viewModelScope = testScope,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                wallpaperInteractor = testWallpaperInteractor,
                directSetWallpaperUtils = fakeDirectSet,
                promotionUtil = promotionUtil,
            )
        curatedPhotosInteractor.setCategory(FakeCuratedPhotosInteractorImpl.threeCuratedPhotos)
        val items = collectLastValue(underTest.wallpaperCarouselItems).invoke()
        val firstItem = items?.firstOrNull()
        assertThat(firstItem).isNotNull()

        val applyingStates = mutableListOf<Boolean>()
        val job = launch { underTest.isWallpaperApplying.collect { applyingStates.add(it) } }

        // Trigger click
        firstItem?.onClicked?.invoke()
        flushAllTasks()

        // We expect [false, true, false]
        assertThat(applyingStates).containsExactly(false, true, false).inOrder()

        job.cancel()
    }

    @Test
    fun onWallpaperSelected_liveWallpaper_directSetEnabled_skipsApplyingProgress() = runTest {
        val fakeDirectSet = FakeDirectSetWallpaperUtils().apply { isDirectSetEnabled = true }
        val testWallpaperRepository =
            WallpaperRepository(
                scope = testScope.backgroundScope,
                client = wallpaperClient,
                wallpaperPreferences = wallpaperPreferences,
                backgroundDispatcher = testDispatcher,
                broadcastDispatcher = broadcastDispatcher,
            )
        val testWallpaperInteractor =
            WallpaperInteractor(
                repository = testWallpaperRepository,
                directSetWallpaperUtils = fakeDirectSet,
                headlessWallpaperConnector = headlessWallpaperConnector,
                context = context,
            )
        val componentName =
            android.content.ComponentName(
                WallpaperInfoUtils.STUB_PACKAGE,
                WallpaperInfoUtils.WALLPAPER_CLASS,
            )
        val wallpaperInfo =
            WallpaperInfoUtils.createWallpaperInfo(context, componentName = componentName)
        val liveWallpaperModel =
            WallpaperModelTestUtils.getLiveWallpaperModel(
                wallpaperId = "live_wp_1",
                collectionId = "collection1",
                groupName = "",
                systemWallpaperInfo = wallpaperInfo,
            )
        shadowOf(context.applicationContext as android.app.Application)
            .setComponentNameAndServiceForBindService(componentName, android.os.Binder())
        onDeviceWallpapersInteractor.setDefaultWallpapers(
            listOf(liveWallpaperModel, liveWallpaperModel, liveWallpaperModel)
        )
        curatedPhotosInteractor.setCategory(null)
        creativeCategoryInteractor.setCreativeCategories(emptyList())

        underTest =
            WallpaperCarouselViewModel(
                context = context,
                packThemeViewModel = packThemeViewModel,
                curatedPhotosInteractor = curatedPhotosInteractor,
                creativeCategoryInteractor = creativeCategoryInteractor,
                onDeviceWallpapersInteractor = onDeviceWallpapersInteractor,
                viewModelScope = testScope,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                wallpaperInteractor = testWallpaperInteractor,
                directSetWallpaperUtils = fakeDirectSet,
                promotionUtil = promotionUtil,
            )

        val items = collectLastValue(underTest.wallpaperCarouselItems).invoke()
        val firstItem = items?.firstOrNull()
        assertThat(firstItem).isNotNull()

        val applyingStates = mutableListOf<Boolean>()
        val job = launch { underTest.isWallpaperApplying.collect { applyingStates.add(it) } }

        // Trigger click
        firstItem?.onClicked?.invoke()
        flushAllTasks()

        // For live wallpaper, isWallpaperApplying stays false
        assertThat(applyingStates).containsExactly(false)

        job.cancel()
    }

    @Test
    fun onWallpaperSelected_directSetDisabled_navigatesToPreview() = runTest {
        val fakeDirectSet = FakeDirectSetWallpaperUtils().apply { isDirectSetEnabled = false }
        val testWallpaperRepository =
            WallpaperRepository(
                scope = testScope.backgroundScope,
                client = wallpaperClient,
                wallpaperPreferences = wallpaperPreferences,
                backgroundDispatcher = testDispatcher,
                broadcastDispatcher = broadcastDispatcher,
            )
        val testWallpaperInteractor =
            WallpaperInteractor(
                repository = testWallpaperRepository,
                directSetWallpaperUtils = fakeDirectSet,
                headlessWallpaperConnector = headlessWallpaperConnector,
                context = context,
            )
        underTest =
            WallpaperCarouselViewModel(
                context = context,
                packThemeViewModel = packThemeViewModel,
                curatedPhotosInteractor = curatedPhotosInteractor,
                creativeCategoryInteractor = creativeCategoryInteractor,
                onDeviceWallpapersInteractor = onDeviceWallpapersInteractor,
                viewModelScope = testScope,
                wallpaperAppliedStatusChecker = wallpaperAppliedStatusChecker,
                wallpaperInteractor = testWallpaperInteractor,
                directSetWallpaperUtils = fakeDirectSet,
                promotionUtil = promotionUtil,
            )
        curatedPhotosInteractor.setCategory(FakeCuratedPhotosInteractorImpl.threeCuratedPhotos)
        val items = collectLastValue(underTest.wallpaperCarouselItems).invoke()
        val firstItem = items?.firstOrNull()
        assertThat(firstItem).isNotNull()

        val applyingStates = mutableListOf<Boolean>()
        val job = launch { underTest.isWallpaperApplying.collect { applyingStates.add(it) } }
        val navigationEvent = collectLastValue(underTest.navigationEvents)

        // Trigger click
        firstItem?.onClicked?.invoke()
        flushAllTasks()

        // We expect it to remain false
        assertThat(applyingStates).containsExactly(false)
        // And navigate event should be triggered
        assertThat(navigationEvent()).isInstanceOf(NavigateToPreviewScreen::class.java)

        job.cancel()
    }

    private fun TestScope.flushAllTasks() {
        for (i in 0 until 5) {
            advanceUntilIdle()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
