package com.example

import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AppLanguage
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.CapabilitiesScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ZCameraTheme
import com.example.ui.viewmodel.CameraViewModel
import com.example.ui.viewmodel.GalleryViewModel
import com.example.ui.viewmodel.SettingsViewModel
import java.util.Locale

const val ROUTE_CAMERA = "camera"
const val ROUTE_GALLERY = "gallery"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_CAPABILITIES = "capabilities"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZCameraAppRoot(activity = this)
        }
    }
}

@Composable
private fun ZCameraAppRoot(activity: ComponentActivity) {
    val settingsViewModel: SettingsViewModel = viewModel()
    val cameraViewModel: CameraViewModel = viewModel()
    val galleryViewModel: GalleryViewModel = viewModel()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    val isArabic = settings.language == AppLanguage.ARABIC
    val baseContext = LocalContext.current

    val localizedConfig = remember(baseContext, settings.language) {
        val locale = Locale(settings.language.code)
        Locale.setDefault(locale)
        Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }

    val localizedContext = remember(baseContext, localizedConfig) {
        val configResources = baseContext.createConfigurationContext(localizedConfig).resources
        object : ContextWrapper(activity) {
            override fun getResources(): Resources = configResources
        }
    }
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides layoutDirection,
        LocalActivityResultRegistryOwner provides activity,
        LocalOnBackPressedDispatcherOwner provides activity
    ) {
        ZCameraTheme(themeMode = settings.themeMode, isArabic = isArabic) {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = ROUTE_CAMERA) {
                composable(ROUTE_CAMERA) {
                    CameraScreen(
                        viewModel = cameraViewModel,
                        onOpenGallery = {
                            galleryViewModel.refresh()
                            navController.navigate(ROUTE_GALLERY)
                        },
                        onOpenSettings = {
                            navController.navigate(ROUTE_SETTINGS)
                        }
                    )
                }
                composable(ROUTE_GALLERY) {
                    GalleryScreen(
                        viewModel = galleryViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenCapabilities = { navController.navigate(ROUTE_CAPABILITIES) }
                    )
                }
                composable(ROUTE_CAPABILITIES) {
                    CapabilitiesScreen(
                        viewModel = settingsViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
