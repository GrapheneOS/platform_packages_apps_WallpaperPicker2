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

package com.android.wallpaper.picker.customization.data.content

import androidx.test.filters.SmallTest
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@SmallTest
@RunWith(RobolectricTestRunner::class)
class DefaultPromotionUtilTest {

    private lateinit var underTest: DefaultPromotionUtil

    @Before
    fun setUp() {
        underTest = DefaultPromotionUtil()
    }

    @Test
    fun getPromotionTileViewModelList_returnsEmptyList() {
        val result = underTest.getPromotionTileViewModelList()

        assertThat(result).isEmpty()
    }

    @Test
    fun getPackThemePromotionTile_returnsNull() {
        val result = underTest.getPackThemePromotionTile {}

        assertThat(result).isNull()
    }
}
