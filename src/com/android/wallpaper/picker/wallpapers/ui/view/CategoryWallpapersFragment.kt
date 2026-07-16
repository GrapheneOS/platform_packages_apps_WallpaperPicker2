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

package com.android.wallpaper.picker.wallpapers.ui.view

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.android.compose.theme.PlatformTheme
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.WallpaperRotationInitializer.NETWORK_PREFERENCE_WIFI_ONLY
import com.android.wallpaper.module.MultiPanesChecker
import com.android.wallpaper.picker.AppbarFragment
import com.android.wallpaper.picker.customization.ui.CustomizationPickerActivity
import com.android.wallpaper.picker.customization.ui.CustomizationPickerActivity.Companion.CUSTOMIZATION_PICKER_FRAGMENT_TAG
import com.android.wallpaper.picker.customization.ui.CustomizationPickerFragment
import com.android.wallpaper.picker.preview.ui.WallpaperPreviewActivity
import com.android.wallpaper.picker.preview.ui.view.ApplyWallpaperProgressDialog
import com.android.wallpaper.picker.wallpapers.ui.view.compose.LoadingSpinner
import com.android.wallpaper.picker.wallpapers.ui.view.compose.WallpapersScreenContent
import com.android.wallpaper.picker.wallpapers.ui.view.viewmodel.CategoryWallpapersViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** This fragment displays the collection of wallpapers for the selected category */
@AndroidEntryPoint(AppbarFragment::class)
class CategoryWallpapersFragment : Hilt_CategoryWallpapersFragment() {

    private val viewModel: CategoryWallpapersViewModel by viewModels()

    @Inject lateinit var multiPanesChecker: MultiPanesChecker

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setContent {
                val categoryWallpapersContentViewModel by
                    viewModel.categoryWallpapersContentViewModel.collectAsStateWithLifecycle(null)

                val areWallpapersLoading by
                    viewModel.categoryWallpapersIsLoading.collectAsStateWithLifecycle(true)

                val isWallpaperApplying by
                    viewModel.isWallpaperApplying.collectAsStateWithLifecycle(false)

                val isRotationDialogShowing by
                    viewModel.showRotationDialog.collectAsStateWithLifecycle(false)

                val startRotationInProgress by
                    viewModel.isRotationLoading.collectAsStateWithLifecycle(false)

                val networkPreference by
                    viewModel.networkPreference.collectAsStateWithLifecycle(
                        NETWORK_PREFERENCE_WIFI_ONLY
                    )

                val isConnectionObtained by
                    viewModel.isConnectionObtained.collectAsStateWithLifecycle(null)
                // Record the initial network connection state when entering the screen or rotating.
                // We only pop the backstack when the live connection state actually transitions to
                // a new state relative to initialConnectionState.
                var initialConnectionState by rememberSaveable { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(isConnectionObtained) {
                    val currentState = isConnectionObtained
                    if (currentState != null) {
                        if (initialConnectionState == null) {
                            initialConnectionState = currentState
                        } else if (currentState != initialConnectionState) {
                            initialConnectionState = currentState
                            // Pop a single step (`parentFragmentManager.popBackStack()`) when
                            // connection tate changes so we return directly to `CategoriesFragment`
                            // (categories view) right underneath to trigger category refresh or
                            // purge.
                            parentFragmentManager.popBackStack()
                        }
                    }
                }

                val launcher =
                    rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()
                    ) { result ->
                        if (result.resultCode == Activity.RESULT_OK) {
                            popBackStackInclusive()
                        }
                    }

                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(viewModel.navigateToPreview, lifecycleOwner) {
                    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        viewModel.navigateToPreview.collect {
                            val isNewTask = multiPanesChecker.isMultiPanesEnabled(context)
                            val previewIntent =
                                WallpaperPreviewActivity.intentBuilder(context, true)
                                    .refreshCategory(true)
                                    .newTask(isNewTask)
                                    .navigateToExtendedEffects(false)
                                    .wallpaperLaunchSource(viewModel.launchSource)
                                    .build()
                            if (BaseFlags.get(context).enableMagicFlow() && isNewTask) {
                                activity?.taskId?.let {
                                    previewIntent?.putExtra(
                                        CustomizationPickerActivity
                                            .CUSTOMIZATION_PICKER_ACTIVITY_TASK_ID,
                                        it,
                                    )
                                }
                            }
                            launcher.launch(previewIntent)
                        }
                    }
                }

                PlatformTheme {
                    Box(modifier = Modifier.fillMaxSize()) {
                        categoryWallpapersContentViewModel?.let { viewModel ->
                            WallpapersScreenContent(
                                viewModel = viewModel,
                                isRotationDialogShowing = isRotationDialogShowing,
                                networkPreference = networkPreference,
                                isRotationLoading = startRotationInProgress,
                                onPopBackFragmentStack = ::popBackStackInclusive,
                            )
                        }

                        LoadingSpinner(
                            isLoading = areWallpapersLoading,
                            modifier = Modifier.fillMaxSize(),
                        )

                        if (isWallpaperApplying) {
                            Dialog(onDismissRequest = { /* Prevent dismissal */ }) {
                                ApplyWallpaperProgressDialog()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun popBackStackInclusive() {
        val fragmentManager: FragmentManager = parentFragmentManager
        fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        // Ensure the root fragment is CUSTOMIZATION_PICKER_FRAGMENT_TAG
        if (fragmentManager.findFragmentByTag(CUSTOMIZATION_PICKER_FRAGMENT_TAG) == null) {
            fragmentManager
                .beginTransaction()
                .replace(
                    R.id.fragment_container,
                    CustomizationPickerFragment(),
                    CUSTOMIZATION_PICKER_FRAGMENT_TAG,
                )
                .commit()
        }
    }

    companion object {
        fun newInstance(): CategoryWallpapersFragment {
            val fragment = CategoryWallpapersFragment()
            return fragment
        }
    }
}
