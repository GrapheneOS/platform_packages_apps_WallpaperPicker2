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

package com.android.wallpaper.picker.customization.ui.view

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.ui.platform.ComposeView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags

/**
 * The wallpaper entry on the main screen. This view needs to be in a [ConstraintLayout].
 *
 * This view is used to display the wallpaper option in the customization screen. It has a collapsed
 * state and an expanded state. The collapsed state shows a button that allows the user to select a
 * wallpaper. The expanded state shows a carousel of wallpapers that are related to the selected
 * wallpaper.
 */
class WallpaperPickerEntry
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {

    enum class State {
        COLLAPSING,
        COLLAPSED,
        EXPANDING,
        EXPANDED,
    }

    val collapsedButton: TextView
    val moreWallpapersButton: TextView
    val suggestedPhotosText: TextView
    val wallpaperCarousel: RecyclerView?
    val wallpaperCarouselDesktop: ComposeView?

    private val backgroundLayout: FrameLayout
    val background: GradientDrawable
    private val expandedContainer: ConstraintLayout

    private val defaultCornerRadius: Float
    private val expandedBackgroundTopCornerRadius: Float

    private var expandedWidth = 0
    var expandedHeight = 0
    private var collapsedWidth = 0
    var collapsedHeight = 0
    private var progress = 1f
    private var animator: ValueAnimator? = null
    private var state: State = State.EXPANDED
    private var expandable: Boolean = true

    init {
        val shouldShowDesktopUi = BaseFlags.get(context).shouldShowDesktopUi(context)
        val isPromoUi = BaseFlags.get(context).isPromoUi()
        val layoutResource =
            if (shouldShowDesktopUi) {
                R.layout.wallpaper_picker_entry_desktop
            } else {
                R.layout.wallpaper_picker_entry
            }
        inflate(context, layoutResource, this)

        collapsedButton =
            requireViewById(R.id.customization_option_entry_wallpaper_collapsed_button)
        moreWallpapersButton = requireViewById(R.id.more_wallpapers_button)
        suggestedPhotosText = requireViewById(R.id.wallpaper_picker_entry_title)
        wallpaperCarousel =
            if (!shouldShowDesktopUi) requireViewById(R.id.wallpaper_carousel) else null
        wallpaperCarouselDesktop =
            if (shouldShowDesktopUi) requireViewById(R.id.wallpaper_carousel_desktop) else null
        backgroundLayout = requireViewById(R.id.wallpaper_picker_entry_background)
        background = backgroundLayout.background as GradientDrawable
        expandedContainer = requireViewById(R.id.wallpaper_picker_entry_expanded_container)

        if (isPromoUi) {
            collapsedButton.text = context.getString(R.string.featured)
            val icDrawable =
                AppCompatResources.getDrawable(context, R.drawable.ic_palette_filled_24px)
            collapsedButton.setCompoundDrawablesWithIntrinsicBounds(
                icDrawable, // Start
                null, // Top
                null, // End
                null, // Bottom
            )
            moreWallpapersButton.isVisible = false
            suggestedPhotosText.isVisible = false
            val largeVerticalPadding =
                resources.getDimensionPixelSize(
                    R.dimen.customization_option_entry_vertical_padding_large
                )
            expandedContainer.setPadding(
                expandedContainer.paddingLeft,
                expandedContainer.paddingTop,
                expandedContainer.paddingRight,
                largeVerticalPadding,
            )
        }

        defaultCornerRadius =
            resources
                .getDimensionPixelSize(R.dimen.customization_option_entry_corner_radius_large)
                .toFloat()
        expandedBackgroundTopCornerRadius =
            resources
                .getDimensionPixelSize(R.dimen.wallpaper_picker_entry_background_top_corner_radius)
                .toFloat()

        clipChildren = false
        clipToPadding = false

        // For desktop UI, the wallpaper entry does not expand and collapse when scrolling. It is
        // either initially expanded if there are carousel items or collapsed if no items.
        if (!shouldShowDesktopUi) {
            post {
                // Make fixed width and height of the container, so it does not shrink with parent.
                expandedContainer.layoutParams =
                    LayoutParams(expandedContainer.width, expandedContainer.height).apply {
                        gravity = Gravity.CENTER
                    }
            }
        }

        // Use a ViewTreeObserver to get dimensions after the first layout pass
        viewTreeObserver.addOnGlobalLayoutListener(
            object : ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    // Ensure we only run this once
                    viewTreeObserver.removeOnGlobalLayoutListener(this)

                    // Capture the fully expanded dimensions (default state)
                    expandedWidth = width
                    expandedHeight = height

                    // Calculate collapsed dimensions based on the button size
                    collapsedWidth =
                        collapsedButton.width +
                            resources.getDimensionPixelSize(
                                R.dimen.customization_option_container_horizontal_padding
                            ) * 4
                    collapsedHeight = collapsedButton.height
                }
            }
        )
    }

    override fun dispatchDraw(canvas: Canvas) {
        val clipPath = Path()

        clipPath.addRoundRect(
            paddingStart.toFloat(),
            0f,
            paddingStart.toFloat() + backgroundLayout.width.toFloat(),
            backgroundLayout.height.toFloat(),
            background.cornerRadii ?: FloatArray(8),
            Path.Direction.CW,
        )
        canvas.clipPath(clipPath)

        super.dispatchDraw(canvas)
    }

    /**
     * Set progress of the [WallpaperPickerEntry]
     *
     * @param progress 1.0 means fully expanded and 0.0 means fully collapsed
     */
    private fun setProgress(progress: Float) {
        this.progress = progress
        collapsedButton.alpha = 1 - progress
        collapsedButton.isInvisible = progress == 1f
        expandedContainer.alpha = progress
        expandedContainer.isInvisible = progress == 0f
        val radii = background.cornerRadii ?: FloatArray(8)
        val topCornerRadius =
            defaultCornerRadius +
                (expandedBackgroundTopCornerRadius - defaultCornerRadius) * progress
        radii[0] = topCornerRadius
        radii[1] = topCornerRadius
        radii[2] = topCornerRadius
        radii[3] = topCornerRadius
        radii[4] = defaultCornerRadius
        radii[5] = defaultCornerRadius
        radii[6] = defaultCornerRadius
        radii[7] = defaultCornerRadius
        background.cornerRadii = radii

        layoutParams =
            (layoutParams as ConstraintLayout.LayoutParams).apply {
                width = (collapsedWidth + (expandedWidth - collapsedWidth) * progress).toInt()
                height = (collapsedHeight + (expandedHeight - collapsedHeight) * progress).toInt()
            }
    }

    /**
     * @param expandable When false, we should collapse the entry and never allow it to expand. When
     *   true, we will expand it if it's collapsed.
     */
    fun setExpandable(expandable: Boolean) {
        this.expandable = expandable
        if (expandable) {
            if (state == State.COLLAPSED) {
                expand()
            }
        } else {
            state = State.COLLAPSED
            setProgress(0f)
        }
    }

    /** Animate the entry to expand. */
    fun expand() {
        if (!expandable) {
            return
        }
        if (wallpaperCarousel?.adapter?.itemCount == 0) return

        if (state == State.EXPANDED || state == State.EXPANDING) {
            return
        }
        animator?.cancel()
        state = State.EXPANDING
        animator =
            ValueAnimator.ofFloat(progress, PROGRESS_EXPANDED).apply {
                duration = ANIMATION_DURATION
                addUpdateListener { animation -> setProgress(animation.animatedValue as Float) }
                addListener(
                    object : Animator.AnimatorListener {
                        override fun onAnimationStart(animation: Animator) {
                            state = State.EXPANDING
                        }

                        override fun onAnimationEnd(animation: Animator) {
                            state = State.EXPANDED
                        }

                        override fun onAnimationCancel(animation: Animator) {
                            state = State.EXPANDED
                        }

                        override fun onAnimationRepeat(animation: Animator) {
                            // Do nothing intended
                        }
                    }
                )
            }
        animator?.start()
    }

    /** Animate the entry to collapse. */
    fun collapse() {
        if (state == State.COLLAPSED || state == State.COLLAPSING) {
            return
        }
        animator?.cancel()
        state = State.COLLAPSING
        animator =
            ValueAnimator.ofFloat(progress, PROGRESS_COLLAPSED).apply {
                duration = ANIMATION_DURATION
                addUpdateListener { animation -> setProgress(animation.animatedValue as Float) }
                addListener(
                    object : Animator.AnimatorListener {
                        override fun onAnimationStart(animation: Animator) {
                            state = State.COLLAPSING
                        }

                        override fun onAnimationEnd(animation: Animator) {
                            state = State.COLLAPSED
                        }

                        override fun onAnimationCancel(animation: Animator) {
                            state = State.COLLAPSED
                        }

                        override fun onAnimationRepeat(animation: Animator) {
                            // Do nothing intended
                        }
                    }
                )
            }
        animator?.start()
    }

    companion object {
        private const val PROGRESS_COLLAPSED = 0F
        private const val PROGRESS_EXPANDED = 1F
        private const val ANIMATION_DURATION = 300L
    }
}
