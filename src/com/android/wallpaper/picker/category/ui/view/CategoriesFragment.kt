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

package com.android.wallpaper.picker.category.ui.view

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.stats.style.StyleEnums
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.commit
import com.android.compose.theme.PlatformTheme
import com.android.wallpaper.R
import com.android.wallpaper.config.BaseFlags
import com.android.wallpaper.model.ImageWallpaperInfo
import com.android.wallpaper.model.Screen
import com.android.wallpaper.module.MultiPanesChecker
import com.android.wallpaper.module.logging.UserEventLogger
import com.android.wallpaper.picker.AppbarFragment
import com.android.wallpaper.picker.MyPhotosStarter
import com.android.wallpaper.picker.category.ui.binder.BannerProvider
import com.android.wallpaper.picker.category.ui.binder.CategoriesBinder
import com.android.wallpaper.picker.category.ui.view.compose.CategoriesScreen
import com.android.wallpaper.picker.category.ui.view.providers.IndividualPickerFactory
import com.android.wallpaper.picker.category.ui.viewmodel.CategoriesViewModel
import com.android.wallpaper.picker.common.preview.data.repository.PersistentWallpaperModelRepository
import com.android.wallpaper.picker.customization.shared.model.CategoryType
import com.android.wallpaper.picker.customization.ui.CustomizationPickerActivity
import com.android.wallpaper.picker.customization.ui.binder.ColorUpdateBinder
import com.android.wallpaper.picker.customization.ui.viewmodel.ColorUpdateViewModel
import com.android.wallpaper.picker.data.WallpaperModel
import com.android.wallpaper.picker.wallpapers.data.repository.CategoryWallpapersRepository
import com.android.wallpaper.picker.wallpapers.ui.view.CategoryWallpapersFragment
import com.android.wallpaper.util.ActivityUtils
import com.android.wallpaper.util.CuratedPhotosTimeUtil
import com.android.wallpaper.util.LaunchSourceUtils.WALLPAPER_LAUNCH_SOURCE
import com.android.wallpaper.util.SizeCalculator
import com.android.wallpaper.util.converter.WallpaperModelFactory
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** This fragment displays the user interface for the categories */
@AndroidEntryPoint(AppbarFragment::class)
class CategoriesFragment : Hilt_CategoriesFragment() {

    @Inject lateinit var individualPickerFactory: IndividualPickerFactory
    @Inject lateinit var persistentWallpaperModelRepository: PersistentWallpaperModelRepository
    @Inject lateinit var multiPanesChecker: MultiPanesChecker
    @Inject lateinit var myPhotosStarterImpl: MyPhotosStarterImpl
    @Inject lateinit var wallpaperModelFactory: WallpaperModelFactory
    @Inject lateinit var colorUpdateViewModel: ColorUpdateViewModel
    @Inject lateinit var bannerProvider: BannerProvider
    @Inject lateinit var curatedPhotosTimeUtil: CuratedPhotosTimeUtil
    @Inject lateinit var userEventLogger: UserEventLogger
    @Inject lateinit var categoryWallpapersRepository: CategoryWallpapersRepository
    private lateinit var photoPickerLauncher: ActivityResultLauncher<Intent>
    private lateinit var extendedWallpaperEffectsLauncher: ActivityResultLauncher<Intent>
    private lateinit var pickMedia: ActivityResultLauncher<PickVisualMediaRequest>
    private var shouldNavigateToExtendedWallpaperEffectsFromPhotoPicker = false

    // TODO: this may need to be scoped to fragment if the architecture changes
    private val categoriesViewModel by activityViewModels<CategoriesViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        photoPickerLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode != Activity.RESULT_OK) {
                    return@registerForActivityResult
                }

                val data: Intent? = result.data
                val imageUri: Uri = data?.data ?: return@registerForActivityResult
                val imageWallpaperInfo = ImageWallpaperInfo(imageUri)
                val context = context ?: return@registerForActivityResult
                val wallpaperModel =
                    wallpaperModelFactory.getWallpaperModel(context, imageWallpaperInfo)
                startPreviewActivity(
                    wallpaperModel = wallpaperModel,
                    isCreativeCategories = false,
                    shouldNavigateToExtendedWallpaperEffects = false,
                    setWallpaperEntryPoint = StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
                )
            }

        extendedWallpaperEffectsLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (
                    result.resultCode != Activity.RESULT_OK ||
                        result.data?.data == null ||
                        context == null
                ) {
                    return@registerForActivityResult
                }

                val wallpaperModel =
                    extractWallpaperModelFromResult(result.data!!, requireContext())
                startPreviewActivity(
                    wallpaperModel = wallpaperModel,
                    isCreativeCategories = false,
                    shouldNavigateToExtendedWallpaperEffects = true,
                    setWallpaperEntryPoint = StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
                )
            }

        pickMedia =
            registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                if (uri == null) {
                    return@registerForActivityResult
                }
                val imageWallpaperInfo = ImageWallpaperInfo(uri)
                val context = context ?: return@registerForActivityResult
                val wallpaperModel =
                    wallpaperModelFactory.getWallpaperModel(context, imageWallpaperInfo)
                startPreviewActivity(
                    wallpaperModel = wallpaperModel,
                    isCreativeCategories = false,
                    shouldNavigateToExtendedWallpaperEffects =
                        shouldNavigateToExtendedWallpaperEffectsFromPhotoPicker,
                    setWallpaperEntryPoint = StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
                )
            }
    }

    private fun extractWallpaperModelFromResult(result: Intent, context: Context): WallpaperModel {
        val imageUri = result.data
        val imageWallpaperInfo = ImageWallpaperInfo(imageUri)
        return wallpaperModelFactory.getWallpaperModel(context, imageWallpaperInfo)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val isComposeEnabled = BaseFlags.get(requireContext()).isRefactorCategoriesScreenEnabled()
        if (!isComposeEnabled) {
            val view =
                inflater.inflate(
                    R.layout.categories_fragment2,
                    container,
                    /* attachToRoot= */ false,
                )
            setUpToolbar(view)
            setTitle(getText(R.string.wallpaper_title))

            val categoriesHeaderImage: ImageView? = view.findViewById(R.id.categories_header_image)
            categoriesHeaderImage?.let { it.isVisible = false }

            ColorUpdateBinder.bind(
                setColor = { _ ->
                    val contentParent = view.requireViewById<ViewGroup>(R.id.content_parent)
                    val appBarLayout = contentParent.requireViewById<AppBarLayout>(R.id.app_bar)
                    contentParent.removeView(appBarLayout)
                    layoutInflater.inflate(R.layout.section_header_content2, contentParent, true)
                    setUpToolbar(view)
                    setTitle(getText(R.string.wallpaper_title))
                    contentParent.requestApplyInsets()
                },
                color = colorUpdateViewModel.colorSurfaceContainer,
                shouldAnimate = { false },
                lifecycleOwner = viewLifecycleOwner,
            )

            CategoriesBinder.bind(
                categoriesPage = view.requireViewById(R.id.content_parent),
                viewModel = categoriesViewModel,
                windowWidth = SizeCalculator.getActivityWindowWidthPx(this.activity),
                colorUpdateViewModel = colorUpdateViewModel,
                shouldAnimateColor = { false },
                curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                userEventLogger = userEventLogger,
                bannerProvider = bannerProvider,
                lifecycleOwner = viewLifecycleOwner,
                navigationHandler = ::handleNavigation,
            )
            return view
        } else {
            val context = requireContext()
            return ComposeView(context).apply {
                id = R.id.category_grid
                layoutParams =
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                setViewCompositionStrategy(
                    ViewCompositionStrategy.DisposeOnLifecycleDestroyed(viewLifecycleOwner)
                )
                setContent {
                    PlatformTheme {
                        CategoriesScreen(
                            viewModel = categoriesViewModel,
                            bannerProvider = bannerProvider,
                            curatedPhotosTimeUtil = curatedPhotosTimeUtil,
                            userEventLogger = userEventLogger,
                            onNavigate = ::handleNavigation,
                            onBackClick = {
                                requireActivity().onBackPressedDispatcher.onBackPressed()
                            },
                        )
                    }
                }
            }
        }
    }

    private fun handleNavigation(
        navigationEvent: CategoriesViewModel.NavigationEvent,
        callback: (() -> Unit)?,
    ) {
        when (navigationEvent) {
            is CategoriesViewModel.NavigationEvent.NavigateToWallpaperCollection -> {
                if (BaseFlags.get(requireContext()).isWallpapersFragmentEnabled()) {
                    categoryWallpapersRepository.setSelectedCategory(
                        category = navigationEvent.categoryModel
                    )
                    switchFragment(CategoryWallpapersFragment())
                } else {
                    val screen: Screen? =
                        arguments?.getSerializable(DESTINATION_SCREEN, Screen::class.java)

                    switchFragment(
                        individualPickerFactory.getIndividualPickerInstance(
                            navigationEvent.categoryModel.commonCategoryData.collectionId,
                            navigationEvent.categoryType,
                            screen,
                        )
                    )
                }
            }

            is CategoriesViewModel.NavigationEvent.NavigateToPhotosPicker -> {
                startPhotoPicker(shouldNavigateToExtendedWallpaperEffects = false, callback)
            }

            is CategoriesViewModel.NavigationEvent.NavigateToThirdParty -> {
                startThirdPartyCategoryActivity(
                    requireActivity(),
                    SHOW_CATEGORY_REQUEST_CODE,
                    navigationEvent.resolveInfo,
                )
            }

            is CategoriesViewModel.NavigationEvent.NavigateToPreviewScreen -> {
                startPreviewActivity(
                    wallpaperModel = navigationEvent.wallpaperModel,
                    isCreativeCategories =
                        navigationEvent.categoryType == CategoryType.CreativeCategories,
                    shouldNavigateToExtendedWallpaperEffects = false,
                    setWallpaperEntryPoint = navigationEvent.entryPoint,
                )
            }

            is CategoriesViewModel.NavigationEvent.NavigateToExtendedWallpaperEffects -> {
                startPhotoPicker(shouldNavigateToExtendedWallpaperEffects = true, callback)
            }

            is CategoriesViewModel.NavigationEvent.NavigateToIntent -> {
                startIntent(navigationEvent.wallpaperModel)
            }
        }
    }

    private fun startPreviewActivity(
        wallpaperModel: WallpaperModel,
        isCreativeCategories: Boolean,
        shouldNavigateToExtendedWallpaperEffects: Boolean,
        @UserEventLogger.SetWallpaperEntryPoint setWallpaperEntryPoint: Int,
        showWallpaperSettingsOnLaunch: Boolean = false,
    ) {
        val screen = arguments?.getSerializable(DESTINATION_SCREEN, Screen::class.java)
        val isDestinationHome = screen?.let { it == Screen.HOME_SCREEN } ?: true
        persistentWallpaperModelRepository.setWallpaperModel(wallpaperModel)
        // TODO (b/432260350): Provide correct request code
        ActivityUtils.startWallpaperPreviewActivity(
            activity = requireActivity(),
            isCreativeCategories = isCreativeCategories,
            shouldNavigateToExtendedWallpaperEffects = shouldNavigateToExtendedWallpaperEffects,
            isViewAsHome = isDestinationHome,
            requestCode = CustomizationPickerActivity.VIEW_ONLY_PREVIEW_WALLPAPER_REQUEST_CODE,
            isMultiPanesEnabled = multiPanesChecker.isMultiPanesEnabled(requireContext()),
            setWallpaperEntryPoint = setWallpaperEntryPoint,
            wallpaperLaunchSource = arguments?.getString(WALLPAPER_LAUNCH_SOURCE) ?: "",
            showWallpaperSettingsOnLaunch = showWallpaperSettingsOnLaunch,
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.let { WindowCompat.setDecorFitsSystemWindows(it.window, false) }

        if (!BaseFlags.get(requireContext()).isRefactorCategoriesScreenEnabled()) {
            val categoryGrid: View = view.requireViewById(R.id.category_grid)
            // Apply the window insets as padding to the RecyclerView
            // This ensures the RecyclerView content can scroll above the navigation bar
            ViewCompat.setOnApplyWindowInsetsListener(categoryGrid) { v, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

                // Get current padding, and add the bottom system bar inset to it
                val bottomPadding = systemBars.bottom

                // Apply padding to the RecyclerView
                v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, bottomPadding)
                insets
            }
        }
    }

    private fun startIntent(wallpaperModel: WallpaperModel) {
        startPreviewActivity(
            wallpaperModel = wallpaperModel,
            isCreativeCategories = false,
            shouldNavigateToExtendedWallpaperEffects = false,
            setWallpaperEntryPoint = StyleEnums.SET_WALLPAPER_ENTRY_POINT_WALLPAPER_PREVIEW,
            showWallpaperSettingsOnLaunch = true,
        )
    }

    private fun startPhotoPicker(
        shouldNavigateToExtendedWallpaperEffects: Boolean,
        callback: (() -> Unit)?,
    ) {
        if (BaseFlags.get(requireContext()).isEnableAndroidPhotoPicker()) {
            shouldNavigateToExtendedWallpaperEffectsFromPhotoPicker =
                shouldNavigateToExtendedWallpaperEffects
            pickMedia.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } else {
            // make call to permission handler to grab photos and pass callback
            myPhotosStarterImpl.requestCustomPhotoPicker(
                object : MyPhotosStarter.PermissionChangedListener {
                    override fun onPermissionsGranted() {
                        callback?.invoke()
                    }

                    override fun onPermissionsDenied(dontAskAgain: Boolean) {
                        if (dontAskAgain) {
                            showPermissionSnackbar()
                        }
                    }
                },
                requireActivity(),
                if (shouldNavigateToExtendedWallpaperEffects) extendedWallpaperEffectsLauncher
                else photoPickerLauncher,
            )
        }
    }

    private fun showPermissionSnackbar() {
        val snackbar =
            Snackbar.make(
                requireView(),
                R.string.settings_snackbar_description,
                Snackbar.LENGTH_LONG,
            )
        val layout = snackbar.view as Snackbar.SnackbarLayout
        val textView =
            layout.findViewById<View>(com.google.android.material.R.id.snackbar_text) as TextView
        layout.setBackgroundResource(R.drawable.snackbar_background)

        textView.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                com.android.systemui.dynamiccolors.R.color.materialColorOnPrimary,
            )
        )
        snackbar.setActionTextColor(
            ContextCompat.getColor(
                requireContext(),
                com.android.systemui.dynamiccolors.R.color.materialColorSurfaceContainer,
            )
        )
        snackbar.setAction(requireContext().getString(R.string.settings_snackbar_enable)) {
            startSettings(SETTINGS_APP_INFO_REQUEST_CODE)
        }
        snackbar.show()
    }

    private fun startSettings(resultCode: Int) {
        val activity = activity ?: return
        val appInfoIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        val uri = Uri.fromParts("package", activity.packageName, /* fragment= */ null)
        appInfoIntent.setData(uri)
        startActivityForResult(appInfoIntent, resultCode)
    }

    private fun startThirdPartyCategoryActivity(
        srcActivity: Activity,
        requestCode: Int,
        resolveInfo: ResolveInfo,
    ) {
        val itemComponentName =
            ComponentName(resolveInfo.activityInfo.packageName, resolveInfo.activityInfo.name)
        val launchIntent = Intent(Intent.ACTION_SET_WALLPAPER)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        launchIntent.component = itemComponentName
        ActivityUtils.startActivityForResultSafely(srcActivity, launchIntent, requestCode)
    }

    private fun switchFragment(fragment: Fragment) {
        parentFragmentManager
            .beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .addToBackStack(null)
            .commit()
        parentFragmentManager.executePendingTransactions()
    }

    companion object {
        const val TAG = "CategoriesFragment"
        const val SHOW_CATEGORY_REQUEST_CODE = 0
        const val SETTINGS_APP_INFO_REQUEST_CODE = 1
        const val READ_IMAGE_PERMISSION: String = Manifest.permission.READ_MEDIA_IMAGES

        private const val DESTINATION_SCREEN = "destination_screen"

        fun newInstance(
            destinationScreen: Screen,
            wallpaperLaunchSource: String,
        ): CategoriesFragment {
            return CategoriesFragment().apply {
                arguments =
                    Bundle().apply {
                        putSerializable(DESTINATION_SCREEN, destinationScreen)
                        putString(WALLPAPER_LAUNCH_SOURCE, wallpaperLaunchSource)
                    }
            }
        }
    }
}
