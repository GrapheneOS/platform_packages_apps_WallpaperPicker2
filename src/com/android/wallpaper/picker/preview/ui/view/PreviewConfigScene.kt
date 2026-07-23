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
import android.os.PersistableBundle
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.visible
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.MutableSceneTransitionLayoutState
import com.android.compose.theme.LocalAndroidColorScheme
import com.android.wallpaper.R
import com.android.wallpaper.picker.preview.shared.model.PreviewConfigModel.Option
import com.android.wallpaper.picker.preview.shared.model.PreviewConfigModel.OptionGroup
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
    onOptionChosen: (PersistableBundle?) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    val systemBarPadding: PaddingValues = WindowInsets.systemBars.asPaddingValues()
    val colorScheme: ColorScheme = MaterialTheme.colorScheme
    val selectedGroup: OptionGroup? by
        configViewModel.selectedGroup.collectAsStateWithLifecycle(null)
    val selectedOptions: Map<OptionGroup, Option>? by
        configViewModel.selectedOptions.collectAsStateWithLifecycle(null)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(modifier = Modifier.align(Alignment.TopCenter)) {
            Spacer(modifier = Modifier.height(systemBarPadding.calculateTopPadding()))

            PreviewConfigTopToolbar(onCancel = onCancel, onDone = onDone, title = title)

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

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier =
                    Modifier.background(
                            color = colorScheme.surfaceBright,
                            shape = RoundedCornerShape(size = 28.dp),
                        )
                        .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OptionSet(selectedGroup, selectedOptions, configViewModel, onOptionChosen)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier =
                    Modifier.background(
                            color = colorScheme.surfaceBright,
                            shape = RoundedCornerShape(size = 28.dp),
                        )
                        .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GroupSet(configViewModel.options, selectedGroup, configViewModel)
            }

            // Bottom handle bar space to avoid the bottom icon overlapping with the handle bar.
            Spacer(modifier = Modifier.height(systemBarPadding.calculateBottomPadding()))
        }
    }
}

@Composable
fun GroupSet(
    groups: List<OptionGroup>,
    currentGroup: OptionGroup?,
    configViewModel: PreviewConfigViewModel,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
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

    Button(
        modifier = modifier.height(56.dp),
        onClick = { onClick.invoke() },
        colors =
            ButtonDefaults.buttonColors(
                containerColor =
                    if (selected) colorScheme.secondaryContainer else colorScheme.surfaceBright,
                contentColor =
                    if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
            ),
        shape = RoundedCornerShape(percent = 50),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                bitmap = drawable.toBitmap().asImageBitmap(),
                contentDescription = null, // Handled by the button label
                modifier = Modifier.visible(selected),
            )
            Text(text = label)
        }
    }
}

@Composable
fun OptionSet(
    group: OptionGroup?,
    currentOptions: Map<OptionGroup, Option>?,
    configViewModel: PreviewConfigViewModel,
    action: (PersistableBundle?) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top,
    ) {
        val currentOption = currentOptions?.get(group)
        group?.options?.forEach { option ->
            OptionButton(
                option = option,
                selected = option == currentOption,
                onClick = {
                    configViewModel.setSelectedOption(group, option)
                    action(option.contentDiff)
                },
            )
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
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
        Button(
            modifier = modifier.height(56.dp),
            onClick = { onClick.invoke() },
            colors =
                ButtonDefaults.buttonColors(
                    containerColor =
                        if (selected) LocalAndroidColorScheme.current.primaryFixedDim
                        else colorScheme.surfaceContainerHigh,
                    contentColor = colorScheme.primary,
                ),
            shape = RoundedCornerShape(percent = 50),
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
            Image(
                bitmap = option.drawable.toBitmap().asImageBitmap(),
                contentDescription = null, // Handled by the button label
            )
        }
        Text(text = option.label, fontSize = 12.sp, color = colorScheme.onSurfaceVariant)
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
            modifier = Modifier.weight(1f),
            text = title,
            fontSize = 20.sp,
            color = colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Box(modifier = modifier.padding(vertical = 4.dp)) {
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
