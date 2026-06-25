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

package com.android.wallpaper.picker.customization.ui

import android.annotation.TargetApi
import android.app.ActivityManager
import android.app.ComponentCaller
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentManager
import com.android.customization.picker.clock.ui.view.ClockViewFactory
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.Screen
import com.android.wallpaper.module.DailyLoggingAlarmScheduler
import com.android.wallpaper.module.MultiPanesChecker
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.AppbarFragment
import com.android.wallpaper.picker.category.ui.view.CategoriesFragment
import com.android.wallpaper.picker.category.ui.viewmodel.CategoriesViewModel
import com.android.wallpaper.picker.common.preview.data.repository.PersistentWallpaperModelRepository
import com.android.wallpaper.picker.common.preview.ui.binder.WorkspaceCallbackBinder
import com.android.wallpaper.picker.customization.ui.binder.ColorUpdateBinder
import com.android.wallpaper.picker.customization.ui.binder.ToolbarBinder
import com.android.wallpaper.picker.customization.ui.util.CustomizationOptionViewUtil
import com.android.wallpaper.picker.customization.ui.viewmodel.ColorUpdateViewModel
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationPickerViewModel2.Companion.KEY_DESTINATION
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationPickerViewModel2.Companion.KEY_SHORTCUT_SLOT_ID
import com.android.wallpaper.picker.di.modules.BackgroundDispatcher
import com.android.wallpaper.picker.di.modules.MainDispatcher
import com.android.wallpaper.util.ActivityUtils
import com.android.wallpaper.util.DisplayUtils
import com.android.wallpaper.util.LaunchSourceUtils.WALLPAPER_LAUNCH_SOURCE
import com.android.wallpaper.util.WallpaperAnalysisHelper
import com.android.wallpaper.util.converter.WallpaperModelFactory
import com.android.wallpaper.util.wallpaperconnection.WallpaperConnectionUtils
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

@AndroidEntryPoint(AppCompatActivity::class)
class CustomizationPickerActivity :
    Hilt_CustomizationPickerActivity(), AppbarFragment.AppbarFragmentHost {

    interface ActivityEnterAnimationCallback {
        /**
         * The callback is called when Fragment's parent Activity is the first time created and the
         * enter animation is completed.
         */
        fun onEnterAnimationCompleteAfterActivityCreated()
    }

    @Inject lateinit var multiPanesChecker: MultiPanesChecker
    @Inject lateinit var customizationOptionViewUtil: CustomizationOptionViewUtil
    @Inject lateinit var workspaceCallbackBinder: WorkspaceCallbackBinder
    @Inject lateinit var toolbarBinder: ToolbarBinder
    @Inject lateinit var wallpaperModelFactory: WallpaperModelFactory
    @Inject lateinit var persistentWallpaperModelRepository: PersistentWallpaperModelRepository
    @Inject lateinit var displayUtils: DisplayUtils
    @Inject @BackgroundDispatcher lateinit var backgroundScope: CoroutineScope
    @Inject @MainDispatcher lateinit var mainScope: CoroutineScope
    @Inject lateinit var wallpaperConnectionUtils: WallpaperConnectionUtils
    @Inject lateinit var colorUpdateViewModel: ColorUpdateViewModel
    @Inject lateinit var clockViewFactory: ClockViewFactory
    @Inject lateinit var logger: UserEventLogger
    @Inject lateinit var wallpaperAnalysisHelper: Lazy<WallpaperAnalysisHelper>

    private var configuration: Configuration? = null
    private val categoriesViewModel: CategoriesViewModel by viewModels()
    private var isInitialCreation = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enforcePortraitForHandheldAndFoldedDisplay()

        if (
            BaseFlags.get(applicationContext).isAiClocksEnabled() &&
                BaseFlags.get(applicationContext).isAiClocksSuggestion()
        ) {
            // Start wallpaper analysis on app startup.
            wallpaperAnalysisHelper.get().analyzeWallpaperOnStartup(applicationContext)
        }

        DailyLoggingAlarmScheduler.setAlarm(applicationContext)

        if (intent != null) {
            logger.logAppLaunched(intent)
        }

        if (savedInstanceState != null) {
            // Activity is being restored, not initial creation
            isInitialCreation = false
        }

        if (
            multiPanesChecker.isMultiPanesEnabled(this) &&
                !ActivityUtils.isLaunchedFromSettingsTrampoline(intent) &&
                !ActivityUtils.isLaunchedFromSettingsRelated(intent)
        ) {
            // If the device supports multi panes, we check if the activity is launched by settings.
            // If not, we need to start an intent to have settings launch the customization
            // activity. In case it is a two-pane situation and the activity should be embedded in
            // the settings app, instead of in the full screen.
            multiPanesChecker.getMultiPanesIntent(intent)?.let { multiPanesIntent ->
                ActivityUtils.startActivityForResultSafely(
                    activity = this,
                    intent = multiPanesIntent,
                    requestCode = 0,
                )
            }
                ?: Log.w(
                    CUSTOMIZATION_PICKER_FRAGMENT_TAG,
                    "multiPanesIntent was null, not starting multi-pane activity.",
                )
            finish()
            return
        }
        categoriesViewModel.initialize()
        configuration = Configuration(resources.configuration)
        colorUpdateViewModel.updateDarkModeAndColors()
        colorUpdateViewModel.setPreviewEnabled(!displayUtils.isLargeScreenOrUnfoldedDisplay(this))

        setContentView(R.layout.activity_cusomization_picker2)
        WindowCompat.setDecorFitsSystemWindows(window, ActivityUtils.isSUWMode(this))

        ColorUpdateBinder.bind(
            setColor = { color ->
                requireViewById<FrameLayout>(R.id.fragment_container).setBackgroundColor(color)
                // Updates the app header's color.
                setTaskDescription(
                    ActivityManager.TaskDescription.Builder().setBackgroundColor(color).build()
                )
            },
            color = colorUpdateViewModel.colorSurfaceContainer,
            shouldAnimate = {
                supportFragmentManager.findFragmentById(R.id.fragment_container) is
                    CustomizationPickerFragment
            },
            lifecycleOwner = this,
        )

        val fragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        if (fragment == null) {
            val destination = intent.extras?.getString(KEY_DESTINATION)
            val isDesktopStreamlineEnabled =
                BaseFlags.get(baseContext).isDesktopStreamlineEnabled() &&
                    BaseFlags.get(baseContext).shouldShowDesktopUi(baseContext)
            val wallpaperLaunchSource = intent.extras?.getString(WALLPAPER_LAUNCH_SOURCE) ?: ""
            val args =
                Bundle().apply {
                    putString(KEY_SHORTCUT_SLOT_ID, intent.extras?.getString(KEY_SHORTCUT_SLOT_ID))
                    putString(WALLPAPER_LAUNCH_SOURCE, wallpaperLaunchSource)
                }

            if (isDesktopStreamlineEnabled && destination == DESTINATION_WALLPAPER_CATEGORIES) {
                // Direct Routing for Desktop: Route to wallpaper categories but pre-populate the
                // backstack with the main Home screen so that pressing 'Back' takes them Home
                // instead of closing the activity.
                val homeFragment = CustomizationPickerFragment().apply { arguments = args }
                val categoriesFragment =
                    CategoriesFragment.newInstance(Screen.HOME_SCREEN, wallpaperLaunchSource)

                supportFragmentManager
                    .beginTransaction()
                    .add(R.id.fragment_container, homeFragment, CUSTOMIZATION_PICKER_FRAGMENT_TAG)
                    .commit()

                supportFragmentManager
                    .beginTransaction()
                    .replace(R.id.fragment_container, categoriesFragment)
                    .addToBackStack(null)
                    .commit()
            } else {
                // Standard Routing: Load the main Home screen (passing down the destination if one
                // was specified)
                args.putString(KEY_DESTINATION, destination)
                val homeFragment = CustomizationPickerFragment().apply { arguments = args }

                supportFragmentManager
                    .beginTransaction()
                    .add(R.id.fragment_container, homeFragment, CUSTOMIZATION_PICKER_FRAGMENT_TAG)
                    .commit()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        categoriesViewModel.refreshCuratedPhotos()
    }

    override fun onEnterAnimationComplete() {
        super.onEnterAnimationComplete()
        if (isInitialCreation) {
            val fragment =
                supportFragmentManager.findFragmentById(R.id.fragment_container)
                    as? CustomizationPickerFragment
            fragment?.onEnterAnimationCompleteAfterActivityCreated()

            if (intent?.getBooleanExtra(SHOW_WALLPAPER_APPLIED_TOAST, false) == true) {
                applicationContext?.let {
                    Toast.makeText(
                            it,
                            R.string.wallpaper_set_successfully_message,
                            Toast.LENGTH_SHORT,
                        )
                        .show()
                }
                // Clear the extra so it doesn't fire again if the activity is re-entered
                intent.removeExtra(SHOW_WALLPAPER_APPLIED_TOAST)
            }

            isInitialCreation = false
        }
    }

    override fun onUpArrowPressed() {
        onBackPressedDispatcher.onBackPressed()
    }

    override fun isUpArrowSupported(): Boolean {
        return BaseFlags.get(baseContext).shouldShowDesktopUi(baseContext) ||
            !ActivityUtils.isSUWMode(baseContext)
    }

    @TargetApi(36)
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        configuration?.let {
            val diff: Int = it.diff(newConfig)

            val isAssetsPathsChange = diff and ActivityInfo.CONFIG_ASSETS_PATHS != 0
            val isUiModeChange = diff and ActivityInfo.CONFIG_UI_MODE != 0
            val isScreenSizeChange = diff and ActivityInfo.CONFIG_SCREEN_SIZE != 0

            if (isUiModeChange) {
                colorUpdateViewModel.updateDarkModeAndColors()
            } else if (isAssetsPathsChange) {
                colorUpdateViewModel.updateColors()
            } else if (isScreenSizeChange) {
                val fragment =
                    supportFragmentManager.findFragmentByTag(CUSTOMIZATION_PICKER_FRAGMENT_TAG)
                if (fragment is CustomizationPickerFragment && fragment.isAdded) {
                    // Manually trigger CustomizationPickerFragment2 recreation to refresh the UI.
                    // Since this Activity handles configuration changes manually, the Fragment's
                    // view hierarchy isn't automatically destroyed. We must force a remove/add
                    // cycle to trigger onCreateView, ensuring the wallpaper preview and other
                    // UI elements recalculate their dimensions for the new screen size.
                    val savedState = supportFragmentManager.saveFragmentInstanceState(fragment)
                    supportFragmentManager.beginTransaction().remove(fragment).commitNow()
                    val newFragment =
                        CustomizationPickerFragment().apply { setInitialSavedState(savedState) }
                    supportFragmentManager
                        .beginTransaction()
                        .add(
                            R.id.fragment_container,
                            newFragment,
                            CUSTOMIZATION_PICKER_FRAGMENT_TAG,
                        )
                        .commitNow()
                    colorUpdateViewModel.setPreviewEnabled(
                        !displayUtils.isLargeScreenOrUnfoldedDisplay(this)
                    )
                }
            }
        }
        configuration?.setTo(newConfig)
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
        caller: ComponentCaller,
    ) {
        super.onActivityResult(requestCode, resultCode, data, caller)
        if (
            resultCode == RESULT_OK &&
                (requestCode == PREVIEW_WALLPAPER_REQUEST_CODE ||
                    requestCode == VIEW_ONLY_PREVIEW_WALLPAPER_REQUEST_CODE ||
                    requestCode == PREVIEW_LIVE_WALLPAPER_REQUEST_CODE)
        ) {
            // Navigate back to the root fragment (CustomizationPickerFragment2)
            val fragmentManager: FragmentManager = supportFragmentManager
            // Pop all the fragments until the root fragment
            fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
            // Ensure the root fragment is CUSTOMIZATION_PICKER_FRAGMENT_TAG
            if (fragmentManager.findFragmentByTag(CUSTOMIZATION_PICKER_FRAGMENT_TAG) == null) {
                fragmentManager
                    .beginTransaction()
                    .replace(
                        R.id.fragment_container, // containerViewId
                        CustomizationPickerFragment(), // fragment
                        CUSTOMIZATION_PICKER_FRAGMENT_TAG, // tag
                    )
                    .commit()
            }
        }
    }

    private fun enforcePortraitForHandheldAndFoldedDisplay() {
        val wantedOrientation =
            if (displayUtils.isLargeScreenOrUnfoldedDisplay(this))
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (requestedOrientation != wantedOrientation) {
            requestedOrientation = wantedOrientation
        }
    }

    companion object {
        const val DESTINATION_WALLPAPER_CATEGORIES = "wallpaper_categories"
        const val CUSTOMIZATION_PICKER_FRAGMENT_TAG = "customization_picker_fragment"
        const val SHOW_WALLPAPER_APPLIED_TOAST = "show_wallpaper_applied_toast"
        const val PREVIEW_LIVE_WALLPAPER_REQUEST_CODE = 4
        const val VIEW_ONLY_PREVIEW_WALLPAPER_REQUEST_CODE = 2
        const val PREVIEW_WALLPAPER_REQUEST_CODE = 1
        const val CUSTOMIZATION_PICKER_ACTIVITY_TASK_ID = "customization_picker_activity_task_id"
    }
}
