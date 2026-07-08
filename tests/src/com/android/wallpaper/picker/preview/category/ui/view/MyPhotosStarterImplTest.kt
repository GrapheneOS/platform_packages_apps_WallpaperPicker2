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

package com.android.wallpaper.picker.category.ui.view

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.wallpaper.R
import com.android.wallpaper.WallpaperTestActivity
import com.android.wallpaper.module.InjectorProvider
import com.android.wallpaper.picker.MyPhotosStarter.MyPhotosIntentProvider
import com.android.wallpaper.picker.MyPhotosStarter.PermissionChangedListener
import com.android.wallpaper.testing.TestInjector
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class MyPhotosStarterImplTest {
    @get:Rule val hiltRule = HiltAndroidRule(this)

    val stubListener =
        object : PermissionChangedListener {
            override fun onPermissionsGranted() {}

            override fun onPermissionsDenied(dontAskAgain: Boolean) {}
        }
    val mockLauncher = mock<ActivityResultLauncher<Intent>>()

    @Inject lateinit var myPhotosStarter: MyPhotosStarterImpl
    @Inject @ApplicationContext lateinit var context: Context
    @Inject lateinit var testInjector: TestInjector

    @Before
    fun setUp() {
        hiltRule.inject()
        InjectorProvider.setInjector(testInjector)
    }

    @Test
    fun requestCustomPhotoPicker_mainIntentValid_launchesPhotoPicker() {
        val activity = ActivityScenario.launch(WallpaperTestActivity::class.java)
        activity.onActivity { activity ->
            myPhotosStarter.requestCustomPhotoPicker(stubListener, activity, mockLauncher)
        }
    }

    @Test
    fun requestCustomPhotoPicker_mainIntentInvalid_launchesfromBackupIntent() {
        val mainIntent = Intent()
        val fallbackIntent = Intent()
        testInjector.setMyPhotosIntentProvider(
            object : MyPhotosIntentProvider {
                override fun getMyPhotosIntent(): Intent {
                    return mainIntent
                }

                override fun getFallbackIntent(): Intent {
                    return fallbackIntent
                }
            }
        )

        val activity = ActivityScenario.launch(WallpaperTestActivity::class.java)
        activity.onActivity { activity ->
            doThrow(ActivityNotFoundException()).whenever(mockLauncher).launch(eq(mainIntent))
            myPhotosStarter.requestCustomPhotoPicker(stubListener, activity, mockLauncher)
        }
    }

    @Test
    fun requestCustomPhotoPicker_invalidMainIntent_noFallbackIntent_showError() {
        val mainIntent = Intent()
        testInjector.setMyPhotosIntentProvider(
            object : MyPhotosIntentProvider {
                override fun getMyPhotosIntent(): Intent {
                    return mainIntent
                }

                override fun getFallbackIntent(): Intent? {
                    return null
                }
            }
        )
        val activity = ActivityScenario.launch(WallpaperTestActivity::class.java)
        activity.onActivity { activity ->
            doThrow(ActivityNotFoundException()).whenever(mockLauncher).launch(eq(mainIntent))
            myPhotosStarter.requestCustomPhotoPicker(stubListener, activity, mockLauncher)
        }

        onView(withId(com.google.android.material.R.id.snackbar_text))
            .check(matches(withText(R.string.no_photo_picker_app_toast)))
    }

    @Test
    fun requestCustomPhotoPicker_invalidMainIntent_invalidFallbackIntent_showError() {
        val mainIntent = Intent()
        testInjector.setMyPhotosIntentProvider(
            object : MyPhotosIntentProvider {
                override fun getMyPhotosIntent(): Intent {
                    return mainIntent
                }

                override fun getFallbackIntent(): Intent? {
                    return null
                }
            }
        )
        val activity = ActivityScenario.launch(WallpaperTestActivity::class.java)
        activity.onActivity { activity ->
            doThrow(ActivityNotFoundException()).whenever(mockLauncher).launch(any<Intent>())
            myPhotosStarter.requestCustomPhotoPicker(stubListener, activity, mockLauncher)
        }

        onView(withId(com.google.android.material.R.id.snackbar_text))
            .check(matches(withText(R.string.no_photo_picker_app_toast)))
    }
}
