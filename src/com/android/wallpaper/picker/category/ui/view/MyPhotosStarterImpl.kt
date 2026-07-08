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

package com.android.wallpaper.picker.category.ui.view

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import com.android.wallpaper.R
import com.android.wallpaper.module.InjectorProvider
import com.android.wallpaper.picker.MyPhotosStarter
import com.android.wallpaper.picker.MyPhotosStarter.PermissionChangedListener
import com.google.android.material.snackbar.Snackbar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * This class handles all the operations related to photo picker and MyPhotos tile in the category
 * page.
 */
@Singleton
class MyPhotosStarterImpl @Inject constructor() : MyPhotosStarter {

    override fun requestCustomPhotoPicker(
        listener: PermissionChangedListener,
        activity: Activity,
        photoPickerLauncher: ActivityResultLauncher<Intent>,
    ) {
        showCustomPhotoPicker(activity, photoPickerLauncher)
    }

    private fun showCustomPhotoPicker(
        activity: Activity,
        photoPickerLauncher: ActivityResultLauncher<Intent>,
    ) {
        val injector = InjectorProvider.getInjector()
        try {
            val intent: Intent = injector.getMyPhotosIntentProvider().getMyPhotosIntent()
            photoPickerLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            injector.getMyPhotosIntentProvider().fallbackIntent.let { fallback ->
                if (fallback != null) {
                    showWallpaperPicker(activity, photoPickerLauncher, fallback)
                } else {
                    Log.e(
                        TAG,
                        "Couldn't launch photo picker with main intent and no fallback is " +
                            "available",
                        e,
                    )
                    showError(activity)
                }
            }
        }
    }

    private fun showWallpaperPicker(
        activity: Activity,
        photoPickerLauncher: ActivityResultLauncher<Intent>,
        fallback: Intent,
    ) {
        Log.i(TAG, "Couldn't launch photo picker with main intent, trying with fallback")
        try {
            photoPickerLauncher.launch(fallback)
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, "Couldn't launch photo picker with fallback intent", e)
            showError(activity)
        }
    }

    private fun showError(activity: Activity) {
        val view = activity.window.decorView.rootView
        val msg = activity.getString(R.string.no_photo_picker_app_toast)
        Snackbar.make(view, msg, Snackbar.LENGTH_SHORT).show()
    }

    /**
     * This method is not implemented on purpose since the other method that allows specifying a
     * custom activity is already implemented which achieves the main purpose of requesting the
     * photo picker. This method is only added for backward compatibility purposes so we can
     * continue to use the same interface as earlier.
     */
    override fun requestCustomPhotoPicker(listener: PermissionChangedListener?) {
        TODO("Not yet implemented")
    }

    companion object {
        private const val TAG = "WallpaperPickerDelegate2"
    }
}
