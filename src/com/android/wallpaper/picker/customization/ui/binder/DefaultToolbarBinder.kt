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

import android.content.res.ColorStateList
import android.widget.Toolbar
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.android.wallpaper.R
import com.android.wallpaper.picker.customization.ui.viewmodel.ColorUpdateViewModel
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationOptionsViewModel
import com.google.android.material.button.MaterialButton
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.launch

@Singleton
class DefaultToolbarBinder @Inject constructor() : ToolbarBinder {

    override fun bind(
        toolbarContainer: ConstraintLayout,
        viewModel: CustomizationOptionsViewModel,
        colorUpdateViewModel: ColorUpdateViewModel,
        lifecycleOwner: LifecycleOwner,
        onNavBack: () -> Unit,
    ) {
        val toolbar: Toolbar = toolbarContainer.requireViewById(R.id.toolbar)
        val navButton: MaterialButton = toolbarContainer.requireViewById(R.id.nav_button)

        navButton.setOnClickListener { onNavBack.invoke() }

        ColorUpdateBinder.bind(
            setColor = { color -> toolbar.setTitleTextColor(color) },
            color = colorUpdateViewModel.colorOnSurface,
            shouldAnimate = { true },
            lifecycleOwner = lifecycleOwner,
        )

        ColorUpdateBinder.bind(
            setColor = { color -> navButton.backgroundTintList = ColorStateList.valueOf(color) },
            color = colorUpdateViewModel.colorSurfaceContainerHighest,
            shouldAnimate = { true },
            lifecycleOwner = lifecycleOwner,
        )

        ColorUpdateBinder.bind(
            setColor = { color -> navButton.iconTint = ColorStateList.valueOf(color) },
            color = colorUpdateViewModel.colorOnSurfaceVariant,
            shouldAnimate = { true },
            lifecycleOwner = lifecycleOwner,
        )

        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.selectedOption.collect {
                        navButton.apply {
                            if (it == null) {
                                setIconResource(R.drawable.ic_arrow_back_24dp)
                                contentDescription =
                                    context.getString(R.string.bottom_action_bar_back)
                            } else {
                                navButton.setIconResource(R.drawable.ic_close_24dp)
                                contentDescription = context.getString(R.string.close)
                            }
                        }
                    }
                }
            }
        }
    }
}
