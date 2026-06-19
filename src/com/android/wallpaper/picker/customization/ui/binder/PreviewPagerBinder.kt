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

import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.android.wallpaper.R
import com.android.wallpaper.picker.customization.ui.view.PreviewPagerViews
import com.android.wallpaper.picker.customization.ui.viewmodel.CustomizationPickerViewModel2
import kotlinx.coroutines.launch

/** Binds the main screen home and lock screen preview MotionLayout. */
object PreviewPagerBinder {

    fun bind(
        previewPagerViews: PreviewPagerViews,
        viewModel: CustomizationPickerViewModel2,
        lifecycleOwner: LifecycleOwner,
    ) {
        val lockPreviewCard = previewPagerViews.lockPreviewCard
        val homePreviewCard = previewPagerViews.homePreviewCard

        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.isPagerInteractable.collect { isInteractable ->
                        previewPagerViews.previewPager.apply {
                            getTransition(R.id.preview_swipe_transition).isEnabled = isInteractable
                            shouldInterceptTouch = isInteractable
                        }
                        lockPreviewCard.isFocusable = isInteractable
                        homePreviewCard.isFocusable = isInteractable

                        if (isInteractable) {
                            // Enforce fixed focus flow using standard nextFocusForwardId:
                            // Home Label -> Lock Preview -> Home Preview
                            previewPagerViews.homePreviewLabelContainer.nextFocusForwardId =
                                lockPreviewCard.id
                            lockPreviewCard.nextFocusForwardId = homePreviewCard.id
                        } else {
                            previewPagerViews.homePreviewLabelContainer.nextFocusForwardId =
                                View.NO_ID
                            lockPreviewCard.nextFocusForwardId = View.NO_ID
                            homePreviewCard.nextFocusForwardId = View.NO_ID
                        }
                    }
                }
            }
        }
    }
}
