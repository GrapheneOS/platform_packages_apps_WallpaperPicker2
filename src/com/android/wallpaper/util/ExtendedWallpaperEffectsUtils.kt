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

package com.android.wallpaper.util

import android.app.Activity.RESULT_OK
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.app.wallpaper.WallpaperDescription
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Point
import android.graphics.Rect
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.WallpaperInfoContract.WALLPAPER_DESCRIPTION_CONTENT_HANDLING
import com.android.wallpaper.module.ExtendedEffectsHelper
import com.android.wallpaper.picker.data.Destination
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.LiveWallpaperModel
import com.android.wallpaper.picker.data.WallpaperModel.StaticWallpaperModel
import com.android.wallpaper.picker.preview.ui.WallpaperPreviewActivity.Companion.DEFAULT_EFFECT_TYPE
import com.android.wallpaper.picker.preview.ui.util.ContentHandlingUtil
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel
import com.android.wallpaper.util.wallpaperconnection.LiveWallpaperConnectionUtils
import com.android.wallpaper.util.wallpaperconnection.WallpaperConnectionUtils
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch

/** This class provides utility methods to facilitate the extended wallpaper effects flow */
object ExtendedWallpaperEffectsUtils {
    const val TAG = "ExtendedWallpaperEffectsUtils"

    /** Parameters of the Intent that starts the editor activity */
    const val PHOTO_URI = "PHOTO_URI"
    const val PHOTO_CROPS = "PHOTO_CROPS"
    const val SOURCE_BITMAP_SCREEN = "SOURCE_BITMAP_SCREEN"

    const val PREVIEW_EFFECTS_RESULT_REGISTRY = "preview_effects_result_registry"
    const val PREVIEW_SETTINGS_RESULT_REGISTRY = "preview_settings_result_registry"

    private lateinit var extendedEffectsHelper: ExtendedEffectsHelper

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface EntryPointInjector {
        fun getExtendedEffectsHelper(): ExtendedEffectsHelper
    }

    private fun getExtendedEffectsHelper(context: Context): ExtendedEffectsHelper {
        if (!this::extendedEffectsHelper.isInitialized) {
            extendedEffectsHelper =
                EntryPoints.get(context, EntryPointInjector::class.java).getExtendedEffectsHelper()
        }
        return extendedEffectsHelper
    }

    fun isExtendedEffectWallpaper(context: Context, component: ComponentName): Boolean {
        return getExtendedEffectsHelper(context).isExtendedEffectWallpaper(component)
    }

    fun registerExtendedWallpaperEffectsActivityLauncher(
        activity: FragmentActivity,
        lifecycleOwner: LifecycleOwner,
        wallpaperPreviewViewModel: WallpaperPreviewViewModel,
        context: Context?,
        exitActivityOnCancel: Boolean = false,
    ): ActivityResultLauncher<Intent> {
        return activity.activityResultRegistry.register(
            PREVIEW_EFFECTS_RESULT_REGISTRY,
            lifecycleOwner,
            object : ActivityResultContract<Intent, Int>() {
                // Locally keep the reference of exitActivityOnCancel, because when the user
                // confirms an effect and navigates back to the preview screen, we no longer have
                // to exit activity when cancelling.
                var exitActivityOnCancel = exitActivityOnCancel

                override fun createIntent(context: Context, input: Intent): Intent {
                    return input
                }

                override fun parseResult(resultCode: Int, intent: Intent?): Int {
                    if (resultCode == RESULT_OK) {
                        this.exitActivityOnCancel = false
                        context?.let { unpackedContext ->
                            val updateModel = { model: LiveWallpaperModel ->
                                wallpaperPreviewViewModel.setShouldUpdateSelectedPreviewTab(true)
                                wallpaperPreviewViewModel.setPreviewWallpaperModel(model)
                            }
                            val description =
                                intent
                                    ?.extras
                                    ?.getParcelable(
                                        WALLPAPER_DESCRIPTION_CONTENT_HANDLING,
                                        WallpaperDescription::class.java,
                                    )

                            if (wallpaperPreviewViewModel.wallpaper.value != null) {
                                ContentHandlingUtil.updatePreview(
                                    context = unpackedContext.applicationContext,
                                    wallpaperModel = wallpaperPreviewViewModel.wallpaper.value!!,
                                    wallpaperDescription = description,
                                    updateModel,
                                )
                            } else {
                                val convertedLiveWallpaperModel: LiveWallpaperModel? =
                                    description?.toLiveWallpaperModel(
                                        unpackedContext.applicationContext
                                    )
                                if (convertedLiveWallpaperModel != null) {
                                    updateModel(convertedLiveWallpaperModel)
                                } else {
                                    Log.e(
                                        TAG,
                                        "Failed to convert description to live wallpaper model",
                                    )
                                }
                            }
                        }
                    } else {
                        if (this.exitActivityOnCancel) activity.finishAfterTransition()
                    }
                    return resultCode
                }
            },
        ) {}
    }

    fun registerExtendedWallpaperEffectsActivityLauncher2(
        activity: FragmentActivity,
        getApplicationContext: () -> Context?,
        lifecycleOwner: LifecycleOwner,
        wallpaperPreviewViewModel: WallpaperPreviewViewModel,
        exitActivityOnCancel: Boolean = false,
        liveWallpaperConnectionUtils: LiveWallpaperConnectionUtils,
        cleanWallpaperPreview: () -> Unit,
    ): ActivityResultLauncher<Intent> {
        return activity.activityResultRegistry.register(
            PREVIEW_EFFECTS_RESULT_REGISTRY,
            lifecycleOwner,
            object : ActivityResultContract<Intent, Int>() {
                // Locally keep the reference of exitActivityOnCancel, because when the user
                // confirms an effect and navigates back to the preview screen, we no longer have
                // to exit activity when cancelling.
                var exitActivityOnCancel = exitActivityOnCancel

                override fun createIntent(context: Context, input: Intent): Intent {
                    return input
                }

                override fun parseResult(resultCode: Int, intent: Intent?): Int {
                    if (resultCode == RESULT_OK) {
                        this.exitActivityOnCancel = false
                        // RESULT_OK means we are updating the preview. We should clean wallpaper
                        // preview since the old wallpaper can no longer show.
                        cleanWallpaperPreview()

                        handleSuccessfulResult(
                            intent,
                            activity,
                            getApplicationContext(),
                            wallpaperPreviewViewModel,
                            liveWallpaperConnectionUtils,
                        )
                    } else {
                        if (this.exitActivityOnCancel) {
                            if (
                                getApplicationContext()?.let { appContext ->
                                    BaseFlags.get(appContext).enableMagicFlow()
                                } == true
                            ) {
                                activity.window.decorView.post {
                                    activity.onBackPressedDispatcher.onBackPressed()
                                }
                            } else {
                                activity.finishAfterTransition()
                            }
                        } else if (
                            wallpaperPreviewViewModel.wallpaper.value is LiveWallpaperModel
                        ) {
                            // clear the preview bindings before reconnecting the live wallpapers
                            cleanWallpaperPreview()
                            wallpaperPreviewViewModel.reEmitWallpaperModel()
                        }
                    }
                    return resultCode
                }
            },
        ) {}
    }

    private fun isExtendedEffectWallpaperModel(model: WallpaperModel?, context: Context): Boolean =
        BaseFlags.get(context).isExtendedWallpaperEnabled() &&
            model is LiveWallpaperModel &&
            model.liveWallpaperData.isEffectWallpaper &&
            isExtendedEffectWallpaper(
                context,
                model.liveWallpaperData.systemWallpaperInfo.component,
            )

    suspend fun startExtendedWallpaperEffects(
        wallpaper: WallpaperModel,
        launcher: ActivityResultLauncher<Intent>,
        context: Context,
        wallpaperConnectionUtils: WallpaperConnectionUtils,
    ) {
        val isExtendedEffect = isExtendedEffectWallpaperModel(wallpaper, context)
        launchExtendedWallpaperEffects(
            context = context,
            wallpaper = wallpaper,
            launcher = launcher,
            isExtendedEffect = isExtendedEffect,
            defaultSelectedEffect = null,
        )
        if (isExtendedEffect) {
            // Disconnect engine if it's live extended effect wallpaper
            wallpaperConnectionUtils.disconnect(
                (wallpaper as LiveWallpaperModel)
                    .liveWallpaperData
                    .systemWallpaperInfo
                    .component
                    .packageName
            )
        }
    }

    suspend fun startExtendedWallpaperEffects2(
        wallpaper: WallpaperModel,
        launcher: ActivityResultLauncher<Intent>,
        context: Context,
        liveWallpaperConnectionUtils: LiveWallpaperConnectionUtils,
        defaultSelectedEffect: String? = null,
    ) {
        val isExtendedEffect = isExtendedEffectWallpaperModel(wallpaper, context)
        launchExtendedWallpaperEffects(
            context = context,
            wallpaper = wallpaper,
            launcher = launcher,
            isExtendedEffect = isExtendedEffect,
            defaultSelectedEffect = defaultSelectedEffect,
        )
        if (isExtendedEffect) {
            // Disconnect engine if it's live extended effect wallpaper
            liveWallpaperConnectionUtils.disconnect(
                (wallpaper as LiveWallpaperModel)
                    .liveWallpaperData
                    .systemWallpaperInfo
                    .component
                    .packageName
            )
        }
    }

    private fun launchExtendedWallpaperEffects(
        context: Context,
        wallpaper: WallpaperModel,
        launcher: ActivityResultLauncher<Intent>,
        isExtendedEffect: Boolean,
        defaultSelectedEffect: String? = null,
    ) {
        val extendedWallpaperIntent = getExtendedEffectsHelper(context).getExtendedEffectIntent()
        val extendedWallpaperPackageName = extendedWallpaperIntent.component?.packageName ?: ""
        defaultSelectedEffect?.let { extendedWallpaperIntent.putExtra(DEFAULT_EFFECT_TYPE, it) }
        if (isExtendedEffect) {
            // Extended effect wallpaper, launch with description
            extendedWallpaperIntent.putExtra(
                WALLPAPER_DESCRIPTION_CONTENT_HANDLING,
                (wallpaper as LiveWallpaperModel).liveWallpaperData.description,
            )
        } else {
            Log.d(TAG, "destination: ${wallpaper.commonWallpaperData.destination}")
            when (wallpaper.commonWallpaperData.destination) {
                Destination.NOT_APPLIED -> {
                    wallpaper as StaticWallpaperModel
                    wallpaper.imageWallpaperData?.uri?.let { photoUri ->
                        Log.d(TAG, "Using photoUri: $photoUri")
                        context.grantUriPermission(
                            extendedWallpaperPackageName,
                            photoUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                        extendedWallpaperIntent.putExtra(PHOTO_URI, photoUri)
                        val parcelableMap =
                            HashMap<Point, Rect>(
                                wallpaper.staticWallpaperData.cropHints ?: emptyMap()
                            )
                        extendedWallpaperIntent.putExtra(PHOTO_CROPS, parcelableMap)
                    }
                }

                Destination.APPLIED_TO_SYSTEM,
                Destination.APPLIED_TO_SYSTEM_LOCK -> {
                    Log.d(TAG, "Using home screen bitmap")
                    extendedWallpaperIntent.putExtra(SOURCE_BITMAP_SCREEN, FLAG_SYSTEM)
                }

                Destination.APPLIED_TO_LOCK -> {
                    Log.d(TAG, "Using lock screen bitmap")
                    extendedWallpaperIntent.putExtra(SOURCE_BITMAP_SCREEN, FLAG_LOCK)
                }
            }
        }
        try {
            launcher.launch(extendedWallpaperIntent)
        } catch (ex: ActivityNotFoundException) {
            Log.e(TAG, "Extended Wallpaper Activity is not available", ex)
        }
    }

    fun registerIntentLauncher(
        activity: FragmentActivity,
        lifecycleOwner: LifecycleOwner,
        context: Context,
        wallpaperPreviewViewModel: WallpaperPreviewViewModel,
        liveWallpaperConnectionUtils: LiveWallpaperConnectionUtils,
        exitActivityOnCancel: Boolean,
    ): ActivityResultLauncher<Intent> {
        var exitActivityOnCancel = exitActivityOnCancel
        return activity.activityResultRegistry.register(
            key = PREVIEW_SETTINGS_RESULT_REGISTRY,
            lifecycleOwner = lifecycleOwner,
            contract =
                object : ActivityResultContract<Intent, Int>() {
                    override fun createIntent(context: Context, input: Intent): Intent {
                        return input
                    }

                    override fun parseResult(resultCode: Int, intent: Intent?): Int {
                        if (resultCode == RESULT_OK) {
                            exitActivityOnCancel = false
                            handleSuccessfulResult(
                                intent,
                                activity,
                                context,
                                wallpaperPreviewViewModel,
                                liveWallpaperConnectionUtils,
                            )
                        } else {
                            if (exitActivityOnCancel) activity.finishAfterTransition()
                        }
                        return resultCode
                    }
                },
        ) {}
    }

    fun launchIntent(
        intent: Intent,
        wallpaperPreviewViewModel: WallpaperPreviewViewModel,
        launcher: ActivityResultLauncher<Intent>,
    ) {
        (wallpaperPreviewViewModel.wallpaper.value as? LiveWallpaperModel)
            ?.liveWallpaperData
            ?.description
            ?.let { intent.putExtra(WALLPAPER_DESCRIPTION_CONTENT_HANDLING, it) }
        try {
            launcher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, "Requested activity not found: $intent", e)
        }
    }

    private fun handleSuccessfulResult(
        intent: Intent?,
        activity: FragmentActivity,
        context: Context?,
        wallpaperPreviewViewModel: WallpaperPreviewViewModel,
        liveWallpaperConnectionUtils: LiveWallpaperConnectionUtils,
    ) {
        context?.let { appContext ->
            val updateModel = { model: LiveWallpaperModel ->
                activity.lifecycleScope.launch {
                    liveWallpaperConnectionUtils.disconnect(
                        model.liveWallpaperData.systemWallpaperInfo.packageName
                    )
                    wallpaperPreviewViewModel.setShouldUpdateSelectedPreviewTab(true)
                    wallpaperPreviewViewModel.setPreviewWallpaperModel(model)
                }
                Unit
            }
            val description =
                intent
                    ?.extras
                    ?.getParcelable(
                        WALLPAPER_DESCRIPTION_CONTENT_HANDLING,
                        WallpaperDescription::class.java,
                    )

            if (wallpaperPreviewViewModel.wallpaper.value != null) {
                ContentHandlingUtil.updatePreview(
                    context = appContext,
                    wallpaperModel = wallpaperPreviewViewModel.wallpaper.value!!,
                    wallpaperDescription = description,
                    updateModel,
                )
            } else {
                val convertedLiveWallpaperModel: LiveWallpaperModel? =
                    description?.toLiveWallpaperModel(appContext)
                if (convertedLiveWallpaperModel != null) {
                    updateModel(convertedLiveWallpaperModel)
                } else {
                    Log.e(TAG, "Failed to convert description to live wallpaper model")
                }
            }
        }
    }
}
