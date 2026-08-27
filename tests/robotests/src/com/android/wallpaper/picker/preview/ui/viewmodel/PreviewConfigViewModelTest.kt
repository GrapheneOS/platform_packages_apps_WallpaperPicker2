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

package com.android.wallpaper.picker.preview.ui.viewmodel

import android.app.wallpaper.PreviewConfig
import android.app.wallpaper.WallpaperDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.PersistableBundle
import androidx.test.core.app.ApplicationProvider
import com.android.wallpaper.R
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.preview.shared.model.PreviewConfigModel.Option
import com.android.wallpaper.picker.preview.shared.model.PreviewConfigModel.OptionGroup
import com.android.wallpaper.testing.ShadowWallpaperInfo
import com.android.wallpaper.testing.WallpaperInfoUtils
import com.android.wallpaper.testing.WallpaperModelTestUtils
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowWallpaperInfo::class])
class PreviewConfigViewModelTest {

    private lateinit var componentName: ComponentName
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        componentName = ComponentName(context, PreviewConfigViewModelTest::class.java)
    }

    @Test
    fun initialState_firstGroupAndDefaultIndicesSelected() {
        val group1Opt0 = createOption("G1_O0")
        val group1Opt1 = createOption("G1_O1")
        val group1Opt2 = createOption("G1_O2")
        val group1 =
            createOptionGroup(
                "Group 1",
                listOf(group1Opt0, group1Opt1, group1Opt2),
                selectedIndex = 1,
            )

        val group2Opt0 = createOption("G2_O0")
        val group2Opt1 = createOption("G2_O1")
        val group2 = createOptionGroup("Group 2", listOf(group2Opt0, group2Opt1), selectedIndex = 0)

        val liveModel =
            createLiveWallpaperModel(
                WallpaperDescription.Builder()
                    .setComponent(ComponentName("com.test", "TestService"))
                    .build()
            )
        val viewModel =
            PreviewConfigViewModel(
                options = listOf(group1, group2),
                label = "Test Label",
                liveModel = liveModel,
                getCurrentDescription = { null },
                updateCurrentDescription = {},
            )

        assertThat(viewModel.label).isEqualTo("Test Label")
        assertThat(viewModel.options).containsExactly(group1, group2).inOrder()
        assertThat(viewModel.liveModel).isEqualTo(liveModel)
        assertThat(viewModel.selectedGroup.value).isEqualTo(group1)
        assertThat(viewModel.selectedOptions.value[group1]).isEqualTo(group1Opt1)
        assertThat(viewModel.selectedOptions.value[group2]).isEqualTo(group2Opt0)
        assertThat(viewModel.getSelectedIndices()).containsExactly(1, 0).inOrder()
    }

    @Test
    fun initialState_fallbackToFirstOption_whenSelectedIndexInvalid() {
        val group1Opt0 = createOption("G1_O0")
        val group1Opt1 = createOption("G1_O1")
        val group1 =
            createOptionGroup("Group 1", listOf(group1Opt0, group1Opt1), selectedIndex = -1)

        val group2Opt0 = createOption("G2_O0")
        val group2Opt1 = createOption("G2_O1")
        val group2 =
            createOptionGroup("Group 2", listOf(group2Opt0, group2Opt1), selectedIndex = 10)

        val liveModel =
            createLiveWallpaperModel(
                WallpaperDescription.Builder()
                    .setComponent(ComponentName("com.test", "TestService"))
                    .build()
            )
        val viewModel =
            PreviewConfigViewModel(
                options = listOf(group1, group2),
                label = "Test Label",
                liveModel = liveModel,
                getCurrentDescription = { null },
                updateCurrentDescription = {},
            )

        assertThat(viewModel.selectedOptions.value[group1]).isEqualTo(group1Opt0)
        assertThat(viewModel.selectedOptions.value[group2]).isEqualTo(group2Opt0)
        assertThat(viewModel.getSelectedIndices()).containsExactly(0, 0).inOrder()
    }

    @Test
    fun setSelectedOption_updatesSelectedOptionsAndIndices() {
        val group1Opt0 = createOption("G1_O0")
        val group1Opt1 = createOption("G1_O1")
        val group1Opt2 = createOption("G1_O2")
        val group1 =
            createOptionGroup(
                "Group 1",
                listOf(group1Opt0, group1Opt1, group1Opt2),
                selectedIndex = 0,
            )

        val group2Opt0 = createOption("G2_O0")
        val group2Opt1 = createOption("G2_O1")
        val group2 = createOptionGroup("Group 2", listOf(group2Opt0, group2Opt1), selectedIndex = 0)

        val liveModel =
            createLiveWallpaperModel(
                WallpaperDescription.Builder()
                    .setComponent(ComponentName("com.test", "TestService"))
                    .build()
            )
        val viewModel =
            PreviewConfigViewModel(
                options = listOf(group1, group2),
                label = "Test Label",
                liveModel = liveModel,
                getCurrentDescription = { null },
                updateCurrentDescription = {},
            )

        viewModel.setSelectedOption(group1, group1Opt2)

        assertThat(viewModel.selectedOptions.value[group1]).isEqualTo(group1Opt2)
        assertThat(viewModel.selectedOptions.value[group2]).isEqualTo(group2Opt0)
        assertThat(viewModel.getSelectedIndices()).containsExactly(2, 0).inOrder()

        viewModel.setSelectedOption(group2, group2Opt1)

        assertThat(viewModel.selectedOptions.value[group1]).isEqualTo(group1Opt2)
        assertThat(viewModel.selectedOptions.value[group2]).isEqualTo(group2Opt1)
        assertThat(viewModel.getSelectedIndices()).containsExactly(2, 1).inOrder()
    }

    @Test
    fun reset_restoresSelectedGroupAndOptions() {
        val group1Opt0 = createOption("G1_O0")
        val group1Opt1 = createOption("G1_O1")
        val group1Opt2 = createOption("G1_O2")
        val group1 =
            createOptionGroup(
                "Group 1",
                listOf(group1Opt0, group1Opt1, group1Opt2),
                selectedIndex = 1,
            )

        val group2Opt0 = createOption("G2_O0")
        val group2Opt1 = createOption("G2_O1")
        val group2 = createOptionGroup("Group 2", listOf(group2Opt0, group2Opt1), selectedIndex = 0)

        val liveModel =
            createLiveWallpaperModel(
                WallpaperDescription.Builder()
                    .setComponent(ComponentName("com.test", "TestService"))
                    .build()
            )
        val viewModel =
            PreviewConfigViewModel(
                options = listOf(group1, group2),
                label = "Test Label",
                liveModel = liveModel,
                getCurrentDescription = { null },
                updateCurrentDescription = {},
            )

        // Make modifications
        viewModel.selectedGroup.value = group2
        viewModel.setSelectedOption(group1, group1Opt2)
        viewModel.setSelectedOption(group2, group2Opt1)

        assertThat(viewModel.selectedGroup.value).isEqualTo(group2)
        assertThat(viewModel.getSelectedIndices()).containsExactly(2, 1).inOrder()

        // Reset
        viewModel.reset()

        assertThat(viewModel.selectedGroup.value).isEqualTo(group1)
        assertThat(viewModel.selectedOptions.value[group1]).isEqualTo(group1Opt1)
        assertThat(viewModel.selectedOptions.value[group2]).isEqualTo(group2Opt0)
        assertThat(viewModel.getSelectedIndices()).containsExactly(1, 0).inOrder()
    }

    @Test
    fun onOptionChosen_whenPreviewDescriptionIsNull_updatesFromLiveModel() {
        val option1 = createOption("Option 1")
        val option2 = createOption("Option 2")
        val option3 = createOption("Option 3")
        val group1 =
            createOptionGroup("Group 1", listOf(option1, option2, option3), selectedIndex = 0)

        val frameworkOpt1 =
            PreviewConfig.Option.Builder(componentName, context)
                .setLabelId(R.string.wallpaper_app_name)
                .build()
        val frameworkOpt2 =
            PreviewConfig.Option.Builder(componentName, context)
                .setLabelId(R.string.wallpaper_app_name)
                .build()
        val frameworkOpt3 =
            PreviewConfig.Option.Builder(componentName, context)
                .setLabelId(R.string.wallpaper_app_name)
                .build()
        val frameworkGroup =
            PreviewConfig.OptionGroup(
                    frameworkOpt1,
                    listOf(frameworkOpt1, frameworkOpt2, frameworkOpt3),
                )
                .apply { selectedIndex = 0 }
        val frameworkConfig =
            PreviewConfig.Builder().setOptionGroups(listOf(frameworkGroup)).build()

        val initialContent = PersistableBundle().apply { putString("baseKey", "baseVal") }
        val initialDescription =
            WallpaperDescription.Builder()
                .setComponent(ComponentName("com.test", "TestService"))
                .setContent(initialContent)
                .setPreviewConfig(frameworkConfig)
                .build()

        val liveModel = createLiveWallpaperModel(initialDescription)

        var currentDescription: WallpaperDescription? = null
        var updatedDescription: WallpaperDescription? = null

        val viewModel =
            PreviewConfigViewModel(
                options = listOf(group1),
                label = "Test Label",
                liveModel = liveModel,
                getCurrentDescription = { currentDescription },
                updateCurrentDescription = { updatedDescription = it },
            )

        viewModel.setSelectedOption(group1, option3)

        val diff = PersistableBundle().apply { putString("diffKey", "diffVal") }
        viewModel.onOptionChosen(diff)

        assertThat(updatedDescription).isNotNull()
        assertThat(updatedDescription?.content?.getString("baseKey")).isEqualTo("baseVal")
        assertThat(updatedDescription?.content?.getString("diffKey")).isEqualTo("diffVal")
        assertThat(updatedDescription?.previewConfig?.optionGroups?.get(0)?.selectedIndex)
            .isEqualTo(2)
    }

    @Test
    fun onOptionChosen_whenPreviewDescriptionIsNotNull_mergesWithExistingPreviewDescription() {
        val option1 = createOption("Option 1")
        val option2 = createOption("Option 2")
        val group1 = createOptionGroup("Group 1", listOf(option1, option2), selectedIndex = 0)

        val frameworkOpt1 =
            PreviewConfig.Option.Builder(componentName, context)
                .setLabelId(R.string.wallpaper_app_name)
                .build()
        val frameworkOpt2 =
            PreviewConfig.Option.Builder(componentName, context)
                .setLabelId(R.string.wallpaper_app_name)
                .build()
        val frameworkGroup =
            PreviewConfig.OptionGroup(frameworkOpt1, listOf(frameworkOpt1, frameworkOpt2)).apply {
                selectedIndex = 0
            }
        val frameworkConfig =
            PreviewConfig.Builder().setOptionGroups(listOf(frameworkGroup)).build()

        val initialDescription =
            WallpaperDescription.Builder()
                .setComponent(ComponentName("com.test", "TestService"))
                .setContent(PersistableBundle().apply { putString("initialKey", "initialVal") })
                .setPreviewConfig(frameworkConfig)
                .build()

        val liveModel = createLiveWallpaperModel(initialDescription)

        val existingPreviewDescription =
            WallpaperDescription.Builder()
                .setComponent(ComponentName("com.test", "TestService"))
                .setContent(PersistableBundle().apply { putString("prevKey", "prevVal") })
                .setPreviewConfig(frameworkConfig)
                .build()

        var currentDescription: WallpaperDescription? = existingPreviewDescription
        var updatedDescription: WallpaperDescription? = null

        val viewModel =
            PreviewConfigViewModel(
                options = listOf(group1),
                label = "Test Label",
                liveModel = liveModel,
                getCurrentDescription = { currentDescription },
                updateCurrentDescription = { updatedDescription = it },
            )

        viewModel.setSelectedOption(group1, option2)
        val diff = PersistableBundle().apply { putString("diffKey", "diffVal") }
        viewModel.onOptionChosen(diff)

        assertThat(updatedDescription).isNotNull()
        assertThat(updatedDescription?.content?.getString("prevKey")).isEqualTo("prevVal")
        assertThat(updatedDescription?.content?.getString("diffKey")).isEqualTo("diffVal")
        assertThat(updatedDescription?.previewConfig?.optionGroups?.get(0)?.selectedIndex)
            .isEqualTo(1)
    }

    @Test
    fun onOptionChosen_whenPreviewConfigIsNull_handlesNullGracefully() {
        val option1 = createOption("Option 1")
        val group1 = createOptionGroup("Group 1", listOf(option1), selectedIndex = 0)

        val initialDescription =
            WallpaperDescription.Builder()
                .setComponent(ComponentName("com.test", "TestService"))
                .setContent(PersistableBundle().apply { putString("baseKey", "baseVal") })
                .setPreviewConfig(null)
                .build()

        val liveModel = createLiveWallpaperModel(initialDescription)

        var currentDescription: WallpaperDescription? = null
        var updatedDescription: WallpaperDescription? = null

        val viewModel =
            PreviewConfigViewModel(
                options = listOf(group1),
                label = "Test Label",
                liveModel = liveModel,
                getCurrentDescription = { currentDescription },
                updateCurrentDescription = { updatedDescription = it },
            )

        val diff = PersistableBundle().apply { putString("diffKey", "diffVal") }
        viewModel.onOptionChosen(diff)

        assertThat(updatedDescription).isNotNull()
        assertThat(updatedDescription?.content?.getString("baseKey")).isEqualTo("baseVal")
        assertThat(updatedDescription?.content?.getString("diffKey")).isEqualTo("diffVal")
        assertThat(updatedDescription?.previewConfig).isNull()
    }

    private fun createOption(
        label: String = "Option",
        contentDiff: PersistableBundle? = null,
        drawable: Drawable = ColorDrawable(Color.RED),
    ): Option {
        return Option(drawable = drawable, label = label, contentDiff = contentDiff)
    }

    private fun createOptionGroup(
        groupLabel: String = "Group",
        options: List<Option>,
        selectedIndex: Int = 0,
    ): OptionGroup {
        return OptionGroup(
            groupOption = createOption(label = groupLabel),
            options = options,
            selectedIndex = selectedIndex,
        )
    }

    private fun createLiveWallpaperModel(
        description: WallpaperDescription
    ): WallpaperModel.LiveWallpaperModel {
        val wallpaperInfo = WallpaperInfoUtils.createWallpaperInfo(context = context)
        return WallpaperModelTestUtils.getLiveWallpaperModel(
            wallpaperId = "testWallpaperId",
            collectionId = "testCollectionId",
            systemWallpaperInfo = wallpaperInfo,
            description = description,
        )
    }
}
