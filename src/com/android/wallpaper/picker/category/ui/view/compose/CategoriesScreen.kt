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

package com.android.wallpaper.picker.category.ui.view.compose

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.graphics.Point
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleDefaults.InsetFocusRingRippleThemeConfiguration
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.android.compose.modifiers.padding
import com.android.compose.modifiers.size
import com.android.compose.ui.graphics.painter.DrawablePainter
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.category.ui.binder.BannerProvider
import com.android.wallpaper.picker.category.ui.view.SectionCardinality
import com.android.wallpaper.picker.category.ui.viewmodel.CategoriesViewModel
import com.android.wallpaper.picker.category.ui.viewmodel.PhotosViewModel
import com.android.wallpaper.picker.category.ui.viewmodel.SectionViewModel
import com.android.wallpaper.picker.category.ui.viewmodel.TileViewModel
import com.android.wallpaper.picker.customization.ui.compose.desktop.WallpaperCarouselDesktop
import com.android.wallpaper.util.CuratedPhotosTimeUtil
import com.android.wallpaper.util.ResourceUtilsKt
import com.android.wallpaper.util.SizeCalculator
import com.bumptech.glide.Glide

private const val TAG = "CategoriesScreen"

const val CATEGORY_GRID_TEST_TAG = "com.google.android.apps.wallpaper:id/category_grid"
const val SECTION_CATEGORY_TEST_TAG = "com.google.android.apps.wallpaper:id/section_category"
const val THUMBNAIL_TEST_TAG = "wp_thumbnail"

private object CategoryGridConfig {
    const val COLUMN_THRESHOLD_DP = 820
    const val COLUMNS_COMPACT = 3
    const val COLUMNS_WIDE = 4
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    bannerProvider: BannerProvider?,
    curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
    userEventLogger: UserEventLogger,
    onNavigate: (CategoriesViewModel.NavigationEvent, (() -> Unit)?) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle(initialValue = true)
    val sections by viewModel.sections.collectAsStateWithLifecycle(initialValue = emptyList())
    val shouldRefreshbyViewModel by
        viewModel.shouldRefreshCategories.collectAsStateWithLifecycle(initialValue = false)
    val isFocusRingsEnabled = remember { BaseFlags.get(context).isFocusRingsEnabled() }

    LaunchedEffect(shouldRefreshbyViewModel) {
        if (shouldRefreshbyViewModel) {
            viewModel.refreshNetworkCategories()
        }
    }

    LaunchedEffect(viewModel.navigationEvents, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.navigationEvents.collect { event ->
                when (event) {
                    is CategoriesViewModel.NavigationEvent.NavigateToPhotosPicker -> {
                        onNavigate(event) { viewModel.updateMyPhotosCategory() }
                    }
                    else -> onNavigate(event, null)
                }
            }
        }
    }

    CategoriesScreen(
        isLoading = isLoading,
        sections = sections,
        isFocusRingsEnabled = isFocusRingsEnabled,
        onSignInBannerDismissed = { viewModel.setBannerDismissed(it) },
        onBackClick = onBackClick,
        bannerProvider = bannerProvider,
        curatedPhotosTimeUtil = curatedPhotosTimeUtil,
        userEventLogger = userEventLogger,
        modifier = modifier,
    )
}

@Composable
fun CategoriesScreen(
    isLoading: Boolean,
    sections: List<SectionViewModel>,
    isFocusRingsEnabled: Boolean,
    onSignInBannerDismissed: (Boolean) -> Unit,
    onBackClick: () -> Unit,
    bannerProvider: BannerProvider?,
    curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
    userEventLogger: UserEventLogger,
    modifier: Modifier = Modifier,
) {
    Log.d(TAG, "CategoriesScreen: isLoading=$isLoading, sectionsSize=${sections.size}")
    val content =
        @Composable {
            val systemBarsInsets = WindowInsets.systemBars.asPaddingValues()
            val statusBarsInsets = WindowInsets.statusBars.asPaddingValues()
            Column(
                modifier =
                    modifier
                        .fillMaxSize()
                        .padding(top = statusBarsInsets.calculateTopPadding())
                        .semantics { testTagsAsResourceId = true }
            ) {
                CategoriesTopToolbar(
                    title = stringResource(R.string.wallpaper_title),
                    onBackClick = onBackClick,
                )
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isLoading) {
                        Log.d(TAG, "CategoriesScreen: showing CircularProgressIndicator")
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    } else {
                        val spanCount = rememberColumnCount()
                        val edgeSpace = dimensionResource(R.dimen.category_grid_edge_space)

                        val systemBarsInsets = WindowInsets.systemBars.asPaddingValues()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(spanCount),
                            modifier = Modifier.fillMaxSize().testTag(CATEGORY_GRID_TEST_TAG),
                            contentPadding =
                                PaddingValues(
                                    start = edgeSpace,
                                    end = edgeSpace,
                                    top = dimensionResource(R.dimen.category_grid_padding_top),
                                    bottom = 16.dp + systemBarsInsets.calculateBottomPadding(),
                                ),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(
                                items = sections,
                                span = { section ->
                                    GridItemSpan(if (section.columnCount > 1) maxLineSpan else 1)
                                },
                            ) { section ->
                                Log.d(
                                    TAG,
                                    "CategoriesScreen: rendering section ${section.sectionTitle} type ${section.javaClass.simpleName}",
                                )
                                when (section) {
                                    is PhotosViewModel -> {
                                        PhotosSection(
                                            section = section,
                                            bannerProvider = bannerProvider,
                                            curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                                            userEventLogger = userEventLogger,
                                            onSignInBannerDismissed = onSignInBannerDismissed,
                                        )
                                    }
                                    else -> {
                                        CategorySection(section = section, spanCount = spanCount)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    if (isFocusRingsEnabled) {
        CompositionLocalProvider(
            LocalRippleThemeConfiguration provides InsetFocusRingRippleThemeConfiguration,
            content = content,
        )
    } else {
        content()
    }
}

@Composable
fun CategorySection(section: SectionViewModel, spanCount: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val isDesktop = remember {
        BaseFlags.get(context).isDesktopStreamlineEnabled() &&
            BaseFlags.get(context).shouldShowDesktopUi(context)
    }

    Column(modifier = modifier.fillMaxWidth().testTag(SECTION_CATEGORY_TEST_TAG)) {
        if (section.sectionTitle != null) {
            Text(
                text = section.sectionTitle!!,
                fontSize = 16.sp,
                fontWeight = FontWeight.W500,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
            )
        }

        if (section.tileViewModels.isNotEmpty()) {
            if (section.columnCount > 1) {
                // Featured multi-tile section (like Creative Wallpapers)
                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(
                            dimensionResource(R.dimen.creative_category_individual_item_view_space)
                        ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    section.tileViewModels.forEach { tile ->
                        val activity = LocalActivity.current
                        val configuration = LocalConfiguration.current
                        val tileSize =
                            remember(
                                activity,
                                configuration.screenWidthDp,
                                section.tileViewModels.size,
                                tile.maxCategoriesInRow,
                            ) {
                                activity?.let {
                                    val size =
                                        SizeCalculator.getFeaturedCategoryTileSize(
                                            it,
                                            SizeCalculator.getActivityWindowWidthPx(it),
                                        )
                                    if (
                                        section.tileViewModels.size == 1 &&
                                            tile.maxCategoriesInRow == SectionCardinality.Single
                                    ) {
                                        size
                                    } else {
                                        Point(size.x, size.y / 2)
                                    }
                                } ?: Point(380, 190)
                            }
                        CategoryTile(
                            tile = tile,
                            tileSize = tileSize,
                            isFeatured = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                // Individual category section (1 tile, spans 1 in outer grid)
                // In XML, this was a separate section with 1 tile.
                // Since it spans 1, the outer Grid will lay it out.
                // We just render the single tile here.
                val tile = section.tileViewModels.first()
                val activity = LocalActivity.current
                val configuration = LocalConfiguration.current
                val tileSize =
                    remember(activity, configuration.screenWidthDp, spanCount) {
                        activity?.let {
                            calculateCategoryTileSize(
                                context = it,
                                windowWidthPx = SizeCalculator.getActivityWindowWidthPx(it),
                                columnCount = spanCount,
                            )
                        } ?: Point(190, 190)
                    }
                CategoryTile(tile = tile, tileSize = tileSize, isFeatured = false)
            }
        }
    }
}

@Composable
fun CategoryTile(
    tile: TileViewModel,
    tileSize: Point,
    isFeatured: Boolean,
    modifier: Modifier = Modifier,
) {
    val sizeDp = tileSize.toDpSize()
    val shape =
        if (isFeatured) {
            RoundedCornerShape(dimensionResource(id = R.dimen.grid_item_all_radius))
        } else {
            RoundedCornerShape(dimensionResource(id = R.dimen.grid_item_all_radius_small))
        }

    val interactionSource = remember { MutableInteractionSource() }
    val rippleIndication =
        remember(shape) { ripple(focusRingShape = shape, enableFocusIndication = true) }

    Column(
        modifier =
            modifier.testTag(THUMBNAIL_TEST_TAG).clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = tile.onClicked != null,
                role = Role.Button,
            ) {
                tile.onClicked?.invoke()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier =
                (if (isFeatured) {
                        Modifier.fillMaxWidth().height(sizeDp.height)
                    } else {
                        Modifier.size(sizeDp)
                    })
                    .clip(shape)
                    .indication(
                        interactionSource = interactionSource,
                        indication = rippleIndication,
                    )
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            shape = shape,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                TileImageView(tile = tile, modifier = Modifier.fillMaxSize())

                tile.overlayIcon?.let {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        contentAlignment = Alignment.BottomEnd,
                    ) {
                        Image(
                            painter = DrawablePainter(drawable = tile.overlayIcon),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        }
        if (tile.showTitle) {
            Spacer(
                modifier =
                    Modifier.height(
                        dimensionResource(id = R.dimen.grid_item_category_label_padding_top)
                    )
            )
            Text(
                text = tile.text,
                modifier =
                    if (isFeatured) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier.width(sizeDp.width)
                    },
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 14.sp,
                fontWeight = FontWeight.W500,
            )
        }
    }
}

@Composable
fun TileImageView(tile: TileViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AndroidView(
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams =
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        },
        update = { imageView ->
            val placeHolderColor =
                ResourceUtilsKt.getColorAttr(context, android.R.attr.colorSecondary)
                    ?: context.getColor(
                        com.android.systemui.dynamiccolors.R.color.materialColorSecondary
                    )

            val currentAssetTag = tile.thumbnailAsset to tile.defaultDrawable
            if (imageView.tag != currentAssetTag) {
                imageView.tag = currentAssetTag

                // Clear previous Glide requests and reset drawable to prevent recycled transition
                // issues during fast scrolling
                Glide.with(context).clear(imageView)
                imageView.setImageDrawable(placeHolderColor.toDrawable())

                tile.thumbnailAsset?.let { asset ->
                    asset.loadDrawable(context, imageView, placeHolderColor)
                }
                    ?: run {
                        tile.defaultDrawable?.let { defaultDrawable ->
                            Glide.with(context).load(defaultDrawable).into(imageView)
                        }
                            ?: run {
                                imageView.setBackgroundColor(
                                    context.getColor(R.color.myphoto_background_color)
                                )
                            }
                    }
            }
        },
        onRelease = { imageView -> Glide.with(context.applicationContext).clear(imageView) },
        modifier = modifier,
    )
}

@Composable
fun PhotosSection(
    section: PhotosViewModel,
    bannerProvider: BannerProvider?,
    curatedPhotosTimeUtil: CuratedPhotosTimeUtil,
    userEventLogger: UserEventLogger,
    onSignInBannerDismissed: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDesktop = remember {
        BaseFlags.get(context).isDesktopStreamlineEnabled() &&
            BaseFlags.get(context).shouldShowDesktopUi(context)
    }

    Column(modifier = modifier.fillMaxWidth().testTag(SECTION_CATEGORY_TEST_TAG)) {
        if (section.isSuggestedPhotoCarouselVisible) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (section.sectionTitle != null) {
                    Text(
                        text = section.sectionTitle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.W500,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = { section.onSectionClicked?.invoke() },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    shape = RoundedCornerShape(100), // Pill shape
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.photo_library_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.more_photos))
                }
            }
        }

        // Sign-in banner
        if (
            section.status == com.android.wallpaper.picker.data.PhotosErrorData.UNAUTHENTICATED &&
                !section.isDismissed
        ) {
            SignInBannerCompose(
                bannerProvider = bannerProvider,
                pendingIntent = section.pendingIntent,
                onDismiss = { onSignInBannerDismissed(true) },
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }

        if (!section.isSuggestedPhotoCarouselVisible) {
            // "Choose a photo" button centered
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(
                    onClick = { section.onSectionClicked?.invoke() },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    shape = RoundedCornerShape(100), // Pill shape
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.photo_library_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.choose_a_photo))
                }
            }
        } else {
            // Suggested photos carousel
            if (isDesktop) {
                WallpaperCarouselDesktop(
                    items = section.tileViewModels,
                    curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                    userEventLogger = userEventLogger,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                // Mobile Carousel using LazyRow
                LazyRow(
                    horizontalArrangement =
                        Arrangement.spacedBy(
                            dimensionResource(R.dimen.curated_photo_horizontal_margin)
                        ),
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(dimensionResource(R.dimen.curated_photo_height)),
                ) {
                    itemsIndexed(section.tileViewModels) { index, tile ->
                        // Standard curated photo size
                        val sizeDp =
                            DpSize(
                                width = dimensionResource(R.dimen.curated_photo_tile_width),
                                height = dimensionResource(R.dimen.curated_photo_height),
                            )
                        Card(
                            onClick = { tile.onClicked?.invoke() },
                            modifier = Modifier.size(sizeDp),
                            shape =
                                RoundedCornerShape(
                                    dimensionResource(R.dimen.grid_item_all_radius_small)
                                ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                TileImageView(tile = tile, modifier = Modifier.fillMaxSize())

                                if (index == 0 && tile.showTitle) {
                                    // Gradient overlay at the bottom
                                    Box(
                                        modifier =
                                            Modifier.fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors =
                                                            listOf(
                                                                Color.Transparent,
                                                                Color.Black.copy(alpha = 0.5f),
                                                            )
                                                    )
                                                )
                                    )
                                    Text(
                                        text = tile.text,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier =
                                            Modifier.align(Alignment.BottomStart)
                                                .padding(start = 14.dp, bottom = 14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SignInBannerCompose(
    bannerProvider: BannerProvider?,
    pendingIntent: PendingIntent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val provider = bannerProvider ?: return

    AndroidView<View>(
        factory = { ctx -> provider.getSignInBanner() ?: View(ctx) },
        update = { view ->
            val dismissButton = provider.getDismissButton(view)
            val signInButton = provider.getSignInButton(view)

            dismissButton?.setOnClickListener { onDismiss() }

            signInButton?.setOnClickListener {
                try {
                    val options = ActivityOptions.makeBasic()
                    options.setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                    )
                    pendingIntent?.send(view.context, 0, null, null, null, null, options.toBundle())
                } catch (e: PendingIntent.CanceledException) {
                    Log.e(TAG, "PendingIntent was canceled: $e")
                }
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun Point.toDpSize(): DpSize {
    val density = LocalDensity.current
    val widthInDp = with(density) { this@toDpSize.x.toDp() }
    val heightInDp = with(density) { this@toDpSize.y.toDp() }
    return DpSize(width = widthInDp, height = heightInDp)
}

@Composable
fun rememberColumnCount(): Int {
    val configuration = LocalConfiguration.current
    val windowWidthDp = configuration.screenWidthDp
    val context = LocalContext.current
    val isDesktop = remember {
        BaseFlags.get(context).isDesktopStreamlineEnabled() &&
            BaseFlags.get(context).shouldShowDesktopUi(context)
    }

    return remember(windowWidthDp, isDesktop) {
        if (isDesktop) {
            if (windowWidthDp < CategoryGridConfig.COLUMN_THRESHOLD_DP) {
                CategoryGridConfig.COLUMNS_COMPACT
            } else {
                CategoryGridConfig.COLUMNS_WIDE
            }
        } else {
            context.resources.getInteger(R.integer.category_span_count)
        }
    }
}

@Composable
fun CategoriesTopToolbar(title: String, onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Box(modifier = Modifier.padding(vertical = 4.dp).padding(end = 16.dp)) {
            androidx.compose.material3.IconButton(
                modifier = Modifier.size(40.dp),
                onClick = onBackClick,
                colors =
                    androidx.compose.material3.IconButtonDefaults.iconButtonColors()
                        .copy(containerColor = colorScheme.surfaceContainerHighest),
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
    }
}

private fun calculateCategoryTileSize(
    context: Context,
    windowWidthPx: Int,
    columnCount: Int,
): Point {
    val res = context.resources
    val gridPaddingPx = res.getDimensionPixelSize(R.dimen.grid_item_category_padding_horizontal)
    val gridEdgeSpacePx = res.getDimensionPixelSize(R.dimen.category_grid_edge_space)

    val availableWidthPx = windowWidthPx - gridPaddingPx * 2 * columnCount - gridEdgeSpacePx * 2
    val widthPx = Math.round(availableWidthPx.toFloat() / columnCount)
    return Point(widthPx, widthPx)
}
