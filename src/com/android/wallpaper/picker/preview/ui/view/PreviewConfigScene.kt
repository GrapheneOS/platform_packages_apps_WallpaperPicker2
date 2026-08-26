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

package com.android.wallpaper.picker.preview.ui.view

import android.graphics.drawable.Drawable
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.MutableSceneTransitionLayoutState
import com.android.wallpaper.R
import com.android.wallpaper.picker.preview.shared.model.PreviewConfigModel.Option
import com.android.wallpaper.picker.preview.shared.model.PreviewConfigModel.OptionGroup
import com.android.wallpaper.picker.preview.ui.fragment.WallpaperPreviewFragment.Elements
import com.android.wallpaper.picker.preview.ui.view.previewpager.FoldablePreviewPager
import com.android.wallpaper.picker.preview.ui.view.previewpager.SinglePreviewPager
import com.android.wallpaper.picker.preview.ui.viewmodel.PreviewConfigViewModel
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel
import com.android.wallpaper.picker.preview.ui.viewmodel.WallpaperPreviewViewModel.DisplaySizes
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

/** Interface component for choosing wallpaper options during the preview/apply flow. */
@Composable
fun ContentScope.PreviewConfigScene(
    title: String,
    isFoldable: Boolean,
    previewViewModel: WallpaperPreviewViewModel,
    sceneState: MutableSceneTransitionLayoutState,
    pagerState: PagerState,
    lockScreenPreview: SurfaceView,
    lockScreenUnfoldedPreview: SurfaceView?,
    homeScreenPreview: SurfaceView,
    homeScreenUnfoldedPreview: SurfaceView?,
    displaySizes: DisplaySizes,
    configViewModel: PreviewConfigViewModel,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    val systemBarPadding: PaddingValues = WindowInsets.systemBars.asPaddingValues()
    val selectedGroup: OptionGroup? by
        configViewModel.selectedGroup.collectAsStateWithLifecycle(null)
    val selectedOptions: Map<OptionGroup, Option>? by
        configViewModel.selectedOptions.collectAsStateWithLifecycle(null)

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(systemBarPadding.calculateTopPadding()))

        PreviewConfigTopToolbar(
            onCancel = onCancel,
            onDone = onDone,
            title = title,
            modifier = Modifier.element(Elements.PreviewConfigTopToolbar),
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (isFoldable) {
            FoldablePreviewPager(
                viewModel = previewViewModel,
                sceneState = sceneState,
                pagerState = pagerState,
                lockScreenPreview = lockScreenPreview,
                lockScreenUnfoldedPreview = checkNotNull(lockScreenUnfoldedPreview),
                homeScreenPreview = homeScreenPreview,
                homeScreenUnfoldedPreview = checkNotNull(homeScreenUnfoldedPreview),
                enableNavToFullPreview = true,
                pagerCheckBoxViewModel = null,
                displaySizes = displaySizes,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        } else {
            SinglePreviewPager(
                viewModel = previewViewModel,
                sceneState = sceneState,
                pagerState = pagerState,
                lockScreenPreview = lockScreenPreview,
                homeScreenPreview = homeScreenPreview,
                displaySizes = displaySizes,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(modifier = Modifier.element(Elements.BottomFloatingSheetContainer)) {
            Column(
                modifier =
                    Modifier.element(Elements.PreviewConfigFloatingSheet)
                        .fillMaxWidth()
                        .padding(horizontal = 17.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Top),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OptionSet(selectedGroup, selectedOptions, configViewModel)

                GroupSet(configViewModel.options, selectedGroup, configViewModel)
            }
        }

        // Bottom handle bar space to avoid the bottom icon overlapping with the handle bar.
        Spacer(modifier = Modifier.height(systemBarPadding.calculateBottomPadding()))
    }
}

@Composable
fun GroupSet(
    groups: List<OptionGroup>,
    currentGroup: OptionGroup?,
    configViewModel: PreviewConfigViewModel,
) {
    Row(
        modifier =
            Modifier.wrapContentWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceBright,
                    shape = RoundedCornerShape(size = 360.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        groups.forEach { group ->
            GroupButton(
                drawable = group.groupOption.drawable,
                label = group.groupOption.label,
                selected = group == currentGroup,
                onClick = { configViewModel.selectedGroup.value = group },
            )
        }
    }
}

@Composable
private fun GroupButton(
    drawable: Drawable,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme: ColorScheme = MaterialTheme.colorScheme
    val buttonShape = RoundedCornerShape(size = 360.dp)
    val buttonColor = if (selected) colorScheme.secondaryContainer else colorScheme.surfaceBright
    val interactionSource = remember { MutableInteractionSource() }
    val indication = ripple(focusRingShape = buttonShape, enablePressIndication = false)

    Box(
        modifier =
            modifier
                .height(48.dp)
                .padding(vertical = 4.dp) // outer padding
                .clip(buttonShape)
                .background(buttonColor)
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    interactionSource = interactionSource,
                    indication = indication,
                    role = Role.Tab,
                )
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = 16.dp, vertical = 10.dp), // inner padding
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            if (selected) {
                Image(
                    bitmap = drawable.toBitmap().asImageBitmap(),
                    contentDescription = null, // Handled by the button label
                    colorFilter = ColorFilter.tint(colorScheme.onSecondaryContainer),
                )
            }
            Text(
                text = label,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colorScheme.onSecondaryContainer,
                fontWeight = FontWeight(if (selected) 600 else 500),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun OptionSet(
    group: OptionGroup?,
    currentOptions: Map<OptionGroup, Option>?,
    configViewModel: PreviewConfigViewModel,
) {
    Column(
        modifier =
            Modifier.background(
                    color = MaterialTheme.colorScheme.surfaceBright,
                    shape = RoundedCornerShape(size = 28.dp),
                )
                .padding(all = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            val currentOption = currentOptions?.get(group)
            group?.options?.forEach { option ->
                OptionButton(
                    option = option,
                    selected = option == currentOption,
                    onClick = {
                        configViewModel.setSelectedOption(group, option)
                        option.contentDiff?.let { configViewModel.onOptionChosen(it) }
                    },
                )
            }
        }
    }
}

@Composable
private fun OptionButton(
    option: Option,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme: ColorScheme = MaterialTheme.colorScheme
    val buttonShape = RoundedCornerShape(size = if (selected) 24.dp else 360.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val indication = ripple(focusRingShape = buttonShape, enablePressIndication = false)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .width(64.dp)
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.RadioButton,
                )
                .semantics(mergeDescendants = true) {},
    ) {
        val iconColor = if (selected) colorScheme.onPrimaryFixed else colorScheme.onSurfaceVariant
        val buttonColor =
            if (selected) colorScheme.primaryFixedDim else colorScheme.surfaceContainerHigh
        Box(
            modifier =
                Modifier.height(64.dp)
                    .fillMaxWidth()
                    .clip(buttonShape)
                    .background(buttonColor)
                    .indication(interactionSource, indication),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                bitmap = option.drawable.toBitmap().asImageBitmap(),
                contentDescription = null, // Handled by the button label
                tint = iconColor,
            )
        }
        Text(
            text = option.label,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight(if (selected) 600 else 500),
            color = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PreviewConfigTopToolbar(
    title: String,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme

    // Add onCancel() to existing back behavior per stackoverflow.com/q/69151521
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    var backPressHandled by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    BackHandler(enabled = !backPressHandled) {
        backPressHandled = true
        coroutineScope.launch {
            awaitFrame()
            onCancel()
            backDispatcher?.onBackPressed()
            backPressHandled = false
        }
    }

    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Box(modifier = Modifier.padding(vertical = 4.dp).padding(end = 16.dp)) {
            IconButton(
                modifier = Modifier.size(40.dp),
                onClick = { backDispatcher?.onBackPressed() },
                colors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = colorScheme.surfaceContainerHighest
                    ),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_nav_back_24dp),
                    contentDescription = stringResource(R.string.bottom_action_bar_back),
                    tint = colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            modifier =
                Modifier.weight(1f).semantics {
                    paneTitle = title
                    heading()
                },
            text = title,
            fontSize = 20.sp,
            color = colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Box(modifier = Modifier.padding(vertical = 4.dp)) {
            IconButton(
                modifier = Modifier.width(52.dp).height(40.dp),
                onClick = {
                    onDone()
                    backDispatcher?.onBackPressed()
                },
                colors =
                    IconButtonDefaults.iconButtonColors()
                        .copy(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                shape = RoundedCornerShape(percent = 50),
            ) {
                Icon(
                    modifier = Modifier.size(24.dp),
                    imageVector = ImageVector.vectorResource(R.drawable.ic_check_wallpaper),
                    contentDescription =
                        stringResource(R.string.full_preview_check_button_description),
                )
            }
        }
    }
}
