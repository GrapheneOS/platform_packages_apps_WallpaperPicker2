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

package com.android.wallpaper.picker.common.dialog.ui.viewbinder

import android.content.Context
import android.os.Looper
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import com.android.wallpaper.picker.common.dialog.ui.viewmodel.DialogViewModel
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DialogViewBinderTest {

    private val context: Context =
        ContextThemeWrapper(
            ApplicationProvider.getApplicationContext(),
            androidx.appcompat.R.style.Theme_AppCompat_Light,
        )

    @Test
    fun show_dialogCanceled_triggersOnCanceled() {
        var canceled = false
        val viewModel = DialogViewModel(onCanceled = { canceled = true })
        val dialog = DialogViewBinder.show(context, viewModel) as AlertDialog

        dialog.cancel()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(canceled).isTrue()
    }

    @Test
    fun show_dialogDismissed_triggersOnDismissed() {
        var dismissed = false
        val viewModel = DialogViewModel(onDismissed = { dismissed = true })
        val dialog = DialogViewBinder.show(context, viewModel) as AlertDialog

        dialog.dismiss()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(dismissed).isTrue()
    }
}
