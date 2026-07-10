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

package com.android.wallpaper.picker.customization.ui.binder

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.activity.result.ActivityResultLauncher
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.android.customization.picker.clock.ui.view.ClockViewFactory
import com.android.customization.picker.icon.ui.util.IconStyleViewUtil
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.Screen
import com.android.wallpaper.picker.customization.ui.binder.CustomizationOptionsBinder.CustomizationOptionsBinding
import com.android.wallpaper.picker.customization.ui.util.CustomizationOptionUtil.CustomizationOption
import com.android.wallpaper.picker.customization.ui.util.DefaultCustomizationOptionUtil
import com.android.wallpaper.picker.customization.ui.viewmodel.ColorUpdateViewModel
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationOptionsData
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationOptionsViewModel
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationPickerViewModel2
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.launch

@Singleton
class DefaultCustomizationOptionsBinder @Inject constructor() : CustomizationOptionsBinder {

    override fun bind(
        customizationOptionsData: CustomizationOptionsData,
        view: View,
        lockScreenCustomizationOptionEntries: List<Pair<CustomizationOption, View>>,
        homeScreenCustomizationOptionEntries: List<Pair<CustomizationOption, View>>,
        customizationOptionFloatingSheetViewMap: Map<CustomizationOption, View>?,
        viewModel: CustomizationPickerViewModel2,
        colorUpdateViewModel: ColorUpdateViewModel,
        lifecycleOwner: LifecycleOwner,
        navigateToWallpaperCategoriesScreen: (screen: Screen) -> Unit,
        navigateToMoreLockScreenSettingsActivity: () -> Unit,
        navigateToColorContrastSettingsActivity: () -> Unit,
        navigateToLockScreenNotificationsSettingsActivity: () -> Unit,
        navigateToPackThemeActivity: (Intent) -> Unit,
        navigateToScreenSaverSettingsActivity: () -> Unit,
        iconStyleViewUtil: IconStyleViewUtil,
        clockEditorlauncher: ActivityResultLauncher<Intent>?,
        quickAffordancePickerLauncher: ActivityResultLauncher<Intent>?,
    ): CustomizationOptionsBinding {
        val isPromoUi = BaseFlags.get(view.context).isPromoUi()
        if (isPromoUi) {
            val optionLockWallpapers: View =
                lockScreenCustomizationOptionEntries
                    .first {
                        it.first ==
                            DefaultCustomizationOptionUtil.DefaultLockCustomizationOption.WALLPAPERS
                    }
                    .second
            optionLockWallpapers.setOnClickListener {
                navigateToWallpaperCategoriesScreen.invoke(Screen.LOCK_SCREEN)
            }
            val optionHomeWallpapers: View =
                homeScreenCustomizationOptionEntries
                    .first {
                        it.first ==
                            DefaultCustomizationOptionUtil.DefaultHomeCustomizationOption.WALLPAPERS
                    }
                    .second
            optionHomeWallpapers.setOnClickListener {
                navigateToWallpaperCategoriesScreen.invoke(Screen.HOME_SCREEN)
            }
        }
        return object : CustomizationOptionsBinding {
            override fun onDestroy() {
                // Do nothing intended
            }
        }
    }

    override fun bindClockPreview(
        context: Context,
        rootView: View,
        clockHostView: View,
        clockFaceClickDelegateView: View,
        viewModel: CustomizationPickerViewModel2,
        colorUpdateViewModel: ColorUpdateViewModel,
        lifecycleOwner: LifecycleOwner,
        clockViewFactory: ClockViewFactory,
    ) {
        // Do nothing intended
    }

    override fun bindDiscardChangesDialog(
        customizationOptionsViewModel: CustomizationOptionsViewModel,
        lifecycleOwner: LifecycleOwner,
        activity: Activity,
    ) {
        var discardChangesDialog: AlertDialog? = null

        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                customizationOptionsViewModel.discardChangesDialogViewModel.collect { viewModel ->
                    if (viewModel != null) {
                        val (onDismiss, onKeepEditing, onDiscard) = viewModel
                        val dialog =
                            discardChangesDialog
                                ?: AlertDialog.Builder(activity)
                                    .setMessage(R.string.discard_changes_dialog_message)
                                    .setOnDismissListener { onDismiss.invoke() }
                                    .setPositiveButton(
                                        R.string.discard_changes_dialog_button_keep_editing
                                    ) { _, _ ->
                                        onKeepEditing.invoke()
                                    }
                                    .setNegativeButton(
                                        R.string.discard_changes_dialog_button_discard
                                    ) { _, _ ->
                                        onDiscard.invoke()
                                    }
                                    .create()
                                    .also { discardChangesDialog = it }
                        dialog.show()
                    } else {
                        discardChangesDialog?.dismiss()
                        discardChangesDialog = null
                    }
                }
            }
        }
    }
}
