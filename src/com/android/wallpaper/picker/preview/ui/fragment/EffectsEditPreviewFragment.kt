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
package com.android.wallpaper.picker.preview.ui.fragment

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.picker.AppbarFragment
import com.android.wallpaper.picker.customization.ui.CustomizationPickerActivity
import com.android.wallpaper.picker.di.modules.MainDispatcher
import com.android.wallpaper.picker.preview.ui.viewmodel.PreviewActionsViewModel.Companion.EXTRA_KEY_IS_CREATE_NEW
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel
import com.android.wallpaper.util.ExtendedWallpaperEffectsUtils
import com.android.wallpaper.util.wallpaperconnection.LiveWallpaperConnectionUtils
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * An empty Fragment that starts ExtendedWallpaperEffectActivity, which is an external Activity to
 * apply effects to the wallpaper.
 */
@AndroidEntryPoint(AppbarFragment::class)
class EffectsEditPreviewFragment : Hilt_EffectsEditPreviewFragment() {

    @Inject @ApplicationContext lateinit var appContext: Context
    @Inject @MainDispatcher lateinit var mainScope: CoroutineScope
    @Inject lateinit var liveWallpaperConnectionUtils: LiveWallpaperConnectionUtils

    private val wallpaperPreviewViewModel by activityViewModels<WallpaperPreviewViewModel>()

    private var launchExtendedEffectWallpaperJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Disable fragment slide/fade transitions that glitch SurfaceViews
        enterTransition = null
        exitTransition = null
        reenterTransition = null
        returnTransition = null
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val isCreateNew = arguments?.getBoolean(EXTRA_KEY_IS_CREATE_NEW, false) ?: false

        val extendedWallpaperEffectActivityLauncher: ActivityResultLauncher<Intent> =
            ExtendedWallpaperEffectsUtils.registerExtendedWallpaperEffectsActivityLauncher2(
                activity = requireActivity(),
                getApplicationContext = { context?.applicationContext },
                lifecycleOwner = viewLifecycleOwner,
                wallpaperPreviewViewModel = wallpaperPreviewViewModel,
                exitActivityOnCancel = wallpaperPreviewViewModel.launchedForWallpaperEffects,
                liveWallpaperConnectionUtils = liveWallpaperConnectionUtils,
                navigateResultOk = {
                    if (isCreateNew) {
                        // This means EffectsEditPreviewFragment is the initial Fragment in the
                        // WallpaperPreviewActivity. We should navigate forward to
                        // WallpaperPreviewFragment.
                        findNavController()
                            .navigate(
                                R.id.action_effectsEditPreviewFragment_to_wallpaperPreviewFragment
                            )
                    } else {
                        // This means EffectsEditPreviewFragment is navigated from
                        // WallpaperPreviewFragment. We just navigate backward to
                        // WallpaperPreviewFragment.
                        if (!findNavController().popBackStack()) {
                            finishActivity()
                        }
                    }
                },
                navigateResultCancel = {
                    // Navigate backward to WallpaperPreviewFragment, or if
                    // EffectsEditPreviewFragment is the initial Fragment, finish the Activity to go
                    // back to the previous one.
                    if (!findNavController().popBackStack()) {
                        finishActivity()
                    }
                },
            )

        wallpaperPreviewViewModel.wallpaper.value?.let { wallpaper ->
            launchExtendedEffectWallpaperJob = mainScope.launch {
                ExtendedWallpaperEffectsUtils.startExtendedWallpaperEffects2(
                    wallpaper = wallpaper,
                    launcher = extendedWallpaperEffectActivityLauncher,
                    context = appContext,
                    liveWallpaperConnectionUtils = liveWallpaperConnectionUtils,
                    defaultSelectedEffect = wallpaperPreviewViewModel.defaultSelectedEffect,
                )
            }
        }

        return ComposeView(requireContext()).apply {
            // Empty transparent content
            setContent {}
        }
    }

    override fun onDestroyView() {
        launchExtendedEffectWallpaperJob?.cancel()
        launchExtendedEffectWallpaperJob = null
        super.onDestroyView()
    }

    private fun finishActivity() {
        val activity = activity ?: return
        if (shouldNavigateToTask()) {
            // Only navigate to the source task ID when WallpaperPreviewActivity is started as a new
            // task.
            val sourceTaskId = getSourceTaskId(activity)
            if (sourceTaskId != INVALID_TASK_ID) {
                navigateToTask(activity, sourceTaskId)
            }
        } else {
            activity.finish()
        }
    }

    private fun shouldNavigateToTask(): Boolean {
        return BaseFlags.get(appContext).enableMagicFlow() && wallpaperPreviewViewModel.isNewTask
    }

    private fun getSourceTaskId(activity: Activity): Int {
        return activity.intent.getIntExtra(
            CustomizationPickerActivity.CUSTOMIZATION_PICKER_ACTIVITY_TASK_ID,
            INVALID_TASK_ID,
        )
    }

    private fun navigateToTask(activity: Activity, taskId: Int) {
        val activityManager =
            activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val runningTasks = activityManager?.getRunningTasks(2)
        val shouldMoveTaskToFront =
            if (runningTasks != null && runningTasks.size >= 2) {
                // index 0 is current task, index 1 is the task immediately below it
                runningTasks[1].taskId != taskId
            } else {
                true
            }
        if (shouldMoveTaskToFront) {
            activityManager?.moveTaskToFront(taskId, 0)
        }
        activity.finishAndRemoveTask()
    }

    companion object {
        const val INVALID_TASK_ID = -1
    }
}
