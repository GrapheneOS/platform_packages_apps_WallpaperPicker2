/*
 * Copyright (C) 2023 The Android Open Source Project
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
package com.android.wallpaper

import android.content.Context
import com.android.customization.packtheme.domain.interactor.DefaultPackThemeInteractor
import com.android.customization.packtheme.domain.interactor.PackThemeInteractor
import com.android.systemui.shared.customization.data.content.CustomizationProviderClient
import com.android.systemui.shared.customization.data.content.FakeCustomizationProviderClient
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.config.DefaultDirectSetWallpaperUtils
import com.android.wallpaper.config.DirectSetWallpaperUtils
import com.android.wallpaper.effects.EffectsController
import com.android.wallpaper.effects.FakeEffectsController
import com.android.wallpaper.module.DefaultThirdPartyLiveWallpaperModelFactory
import com.android.wallpaper.module.Injector
import com.android.wallpaper.module.PartnerProvider
import com.android.wallpaper.module.ThirdPartyLiveWallpaperModelFactory
import com.android.wallpaper.module.WallpaperPreferences
import com.android.wallpaper.module.logging.TestUserEventLogger
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.modules.WallpaperPicker2AppModule
import com.android.wallpaper.network.Requester
import com.android.wallpaper.picker.category.client.DefaultWallpaperCategoryClient
import com.android.wallpaper.picker.category.domain.interactor.CategoryInteractor
import com.android.wallpaper.picker.category.domain.interactor.CuratedPhotosInteractor
import com.android.wallpaper.picker.category.domain.interactor.OnDeviceWallpapersInteractor
import com.android.wallpaper.picker.category.domain.interactor.ThirdPartyCategoryInteractor
import com.android.wallpaper.picker.category.ui.view.providers.IndividualPickerFactory
import com.android.wallpaper.picker.category.ui.view.providers.implementation.DefaultIndividualPickerFactory
import com.android.wallpaper.picker.category.wrapper.WallpaperCategoryWrapper
import com.android.wallpaper.picker.common.preview.ui.binder.DefaultWorkspaceBinder
import com.android.wallpaper.picker.common.preview.ui.binder.DefaultWorkspaceCallbackBinder
import com.android.wallpaper.picker.common.preview.ui.binder.WorkspaceBinder
import com.android.wallpaper.picker.common.preview.ui.binder.WorkspaceCallbackBinder
import com.android.wallpaper.picker.customization.data.content.DefaultPromotionUtil
import com.android.wallpaper.picker.customization.data.content.PromotionUtil
import com.android.wallpaper.picker.customization.ui.binder.CustomizationOptionsBinder
import com.android.wallpaper.picker.customization.ui.binder.DefaultCustomizationOptionsBinder
import com.android.wallpaper.picker.customization.ui.binder.DefaultPackThemeSuggestedEntryBinder
import com.android.wallpaper.picker.customization.ui.binder.DefaultToolbarBinder
import com.android.wallpaper.picker.customization.ui.binder.PackThemeSuggestedEntryBinder
import com.android.wallpaper.picker.customization.ui.binder.ToolbarBinder
import com.android.wallpaper.picker.customization.ui.util.CustomizationOptionUtil
import com.android.wallpaper.picker.customization.ui.util.DefaultCustomizationOptionUtil
import com.android.wallpaper.picker.preview.ui.binder.ApplyWallpaperOptionsProvider
import com.android.wallpaper.picker.preview.ui.binder.DefaultApplyWallpaperOptionsProvider
import com.android.wallpaper.picker.preview.ui.util.DefaultImageEffectDialogUtil
import com.android.wallpaper.picker.preview.ui.util.ImageEffectDialogUtil
import com.android.wallpaper.picker.wallpapers.data.repository.DefaultRotationInitializerFactory
import com.android.wallpaper.picker.wallpapers.data.repository.RotationInitializerFactory
import com.android.wallpaper.testing.FakeCategoryInteractor
import com.android.wallpaper.testing.FakeCuratedPhotosInteractorImpl
import com.android.wallpaper.testing.FakeDefaultPhotosErrorConvertor
import com.android.wallpaper.testing.FakeDefaultRequester
import com.android.wallpaper.testing.FakeDefaultWallpaperCategoryClient
import com.android.wallpaper.testing.FakeOnDeviceWallpapersInteractor
import com.android.wallpaper.testing.FakeThirdPartyCategoryInteractor
import com.android.wallpaper.testing.FakeWallpaperCategoryWrapper
import com.android.wallpaper.testing.FakeWallpaperModelConversionHelper
import com.android.wallpaper.testing.FakeWallpaperModelFactory
import com.android.wallpaper.testing.TestInjector
import com.android.wallpaper.testing.TestPartnerProvider
import com.android.wallpaper.testing.TestWallpaperPreferences
import com.android.wallpaper.util.DefaultWallpaperAnalysisHelper
import com.android.wallpaper.util.WallpaperAnalysisHelper
import com.android.wallpaper.util.WallpaperModelConversionHelper
import com.android.wallpaper.util.converter.PhotosErrorConvertor
import com.android.wallpaper.util.converter.WallpaperModelFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton
import kotlinx.coroutines.runBlocking

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [WallpaperPicker2AppModule::class],
)
abstract class WallpaperPicker2TestModule {

    @Binds
    @Singleton
    abstract fun bindWallpaperAnalysisHelper(
        impl: DefaultWallpaperAnalysisHelper
    ): WallpaperAnalysisHelper

    @Binds
    @Singleton
    abstract fun bindCustomizationOptionsBinder(
        impl: DefaultCustomizationOptionsBinder
    ): CustomizationOptionsBinder

    @Binds
    @Singleton
    abstract fun bindDefaultWallpaperCategoryClient(
        impl: FakeDefaultWallpaperCategoryClient
    ): DefaultWallpaperCategoryClient

    @Binds
    @Singleton
    abstract fun bindEffectsController(impl: FakeEffectsController): EffectsController

    @Binds
    @Singleton
    abstract fun bindIndividualPickerFactoryFragment(
        impl: DefaultIndividualPickerFactory
    ): IndividualPickerFactory

    @Binds
    @Singleton
    abstract fun bindCategoryInteractor(impl: FakeCategoryInteractor): CategoryInteractor

    @Binds
    @Singleton
    abstract fun bindCuratedPhotosInteractor(
        impl: FakeCuratedPhotosInteractorImpl
    ): CuratedPhotosInteractor

    @Binds
    @Singleton
    abstract fun bindCustomizationOptionUtil(
        impl: DefaultCustomizationOptionUtil
    ): CustomizationOptionUtil

    @Binds
    @Singleton
    abstract fun bindDefaultPhotosErrorConvertor(
        impl: FakeDefaultPhotosErrorConvertor
    ): PhotosErrorConvertor

    @Binds
    @Singleton
    abstract fun bindImageEffectDialogUtil(
        impl: DefaultImageEffectDialogUtil
    ): ImageEffectDialogUtil

    @Binds @Singleton abstract fun bindInjector(impl: TestInjector): Injector

    @Binds
    @Singleton
    abstract fun bindOnDeviceWallpapersInteractor(
        impl: FakeOnDeviceWallpapersInteractor
    ): OnDeviceWallpapersInteractor

    @Binds
    @Singleton
    abstract fun bindPackThemeSuggestedEntryBinder(
        impl: DefaultPackThemeSuggestedEntryBinder
    ): PackThemeSuggestedEntryBinder

    @Binds @Singleton abstract fun bindPartnerProvider(impl: TestPartnerProvider): PartnerProvider

    @Binds @Singleton abstract fun bindRequester(impl: FakeDefaultRequester): Requester

    @Binds
    @Singleton
    abstract fun bindThirdPartyCategoryInteractor(
        impl: FakeThirdPartyCategoryInteractor
    ): ThirdPartyCategoryInteractor

    @Binds @Singleton abstract fun bindToolbarBinder(impl: DefaultToolbarBinder): ToolbarBinder

    @Binds @Singleton abstract fun bindUserEventLogger(impl: TestUserEventLogger): UserEventLogger

    @Binds
    @Singleton
    abstract fun bindWallpaperCategoryWrapper(
        impl: FakeWallpaperCategoryWrapper
    ): WallpaperCategoryWrapper

    @Binds
    @Singleton
    abstract fun bindWallpaperModelFactory(impl: FakeWallpaperModelFactory): WallpaperModelFactory

    @Binds
    @Singleton
    abstract fun bindWallpaperModelConversionHelper(
        impl: FakeWallpaperModelConversionHelper
    ): WallpaperModelConversionHelper

    @Binds
    @Singleton
    abstract fun bindRotationInitializerFactory(
        impl: DefaultRotationInitializerFactory
    ): RotationInitializerFactory

    @Binds
    @Singleton
    abstract fun bindWallpaperPreferences(impl: TestWallpaperPreferences): WallpaperPreferences

    @Binds
    @Singleton
    abstract fun bindDirectSetWallpaperUtils(
        impl: DefaultDirectSetWallpaperUtils
    ): DirectSetWallpaperUtils

    @Binds
    @Singleton
    abstract fun bindWorkspaceBinder(impl: DefaultWorkspaceBinder): WorkspaceBinder

    @Binds
    @Singleton
    abstract fun bindWorkspaceCallbackBinder(
        impl: DefaultWorkspaceCallbackBinder
    ): WorkspaceCallbackBinder

    @Binds
    @Singleton
    abstract fun bindApplyWallpaperOptionsProvider(
        impl: DefaultApplyWallpaperOptionsProvider
    ): ApplyWallpaperOptionsProvider

    @Binds
    @Singleton
    abstract fun bindThirdPartyLiveWallpaperModelFactory(
        impl: DefaultThirdPartyLiveWallpaperModelFactory
    ): ThirdPartyLiveWallpaperModelFactory

    @Binds @Singleton abstract fun bindPromotionUtil(impl: DefaultPromotionUtil): PromotionUtil

    @Binds
    @Singleton
    abstract fun bindPackThemeInteractor(impl: DefaultPackThemeInteractor): PackThemeInteractor

    companion object {

        @Provides
        @Singleton
        fun provideFlags(): BaseFlags {
            return TestBaseFlags()
        }
    }
}

open class TestBaseFlags : BaseFlags() {
    var desktopStreamlineEnabled = false

    override fun shouldShowDesktopUi(context: Context) =
        context.resources.configuration.screenWidthDp >= 600

    override fun getCachedFlags(context: Context): List<CustomizationProviderClient.Flag> {
        // TODO (b/465812777) Properly inject FakeCustomizationProviderClient
        return runBlocking { FakeCustomizationProviderClient().queryFlags() }
    }

    override fun isDesktopStreamlineEnabled() = desktopStreamlineEnabled
}
