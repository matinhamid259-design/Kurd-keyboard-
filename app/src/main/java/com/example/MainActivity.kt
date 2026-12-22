package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.KeyboardViewModel
import com.example.ui.screens.MediaHubScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.TryAndFontsScreen
import com.example.ui.theme.KurdKeyboardTheme

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    SETUP("Setup", Icons.Filled.Keyboard, Icons.Outlined.Keyboard, "nav_setup"),
    MEDIA("Emoji", Icons.Filled.EmojiEmotions, Icons.Outlined.EmojiEmotions, "nav_media"),
    FONTS("Fonts", Icons.Filled.FontDownload, Icons.Outlined.FontDownload, "nav_fonts"),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
    PRIVACY("Privacy", Icons.Filled.PrivacyTip, Icons.Outlined.PrivacyTip, "nav_privacy")
}

class MainActivity : ComponentActivity() {

    private val viewModel: KeyboardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialTab = when (intent?.getStringExtra("start_tab")) {
            "gif", "settings" -> AppTab.SETTINGS
            "media", "emoji", "sticker" -> AppTab.MEDIA
            "fonts" -> AppTab.FONTS
            "privacy" -> AppTab.PRIVACY
            else -> AppTab.SETUP
        }

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val clipboardItems by viewModel.clipboardItems.collectAsStateWithLifecycle()
            val imeEnabled by viewModel.imeEnabled.collectAsStateWithLifecycle()
            val imeSelected by viewModel.imeSelected.collectAsStateWithLifecycle()

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshImeStatus()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            var currentTab by rememberSaveable { mutableStateOf(initialTab) }

            BackHandler(enabled = currentTab != AppTab.SETUP) {
                currentTab = AppTab.SETUP
            }

            KurdKeyboardTheme(keyboardTheme = settings.theme) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = tab == currentTab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            modifier = Modifier.testTag(tab.tag),
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon
                                                    else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = tab == currentTab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            modifier = Modifier.testTag(tab.tag),
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon
                                                    else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label, maxLines = 1) }
                                        )
                                    }
                                }
                            }

                            TabContent(
                                tab = currentTab,
                                settings = settings,
                                clipboardItems = clipboardItems,
                                imeEnabled = imeEnabled,
                                imeSelected = imeSelected,
                                viewModel = viewModel,
                                onNavigateSettings = { currentTab = AppTab.SETTINGS },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    tab: AppTab,
    settings: com.example.data.KeyboardSettings,
    clipboardItems: List<com.example.data.local.ClipboardEntity>,
    imeEnabled: Boolean,
    imeSelected: Boolean,
    viewModel: KeyboardViewModel,
    onNavigateSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (tab) {
        AppTab.SETUP -> SetupScreen(
            settings = settings,
            imeEnabled = imeEnabled,
            imeSelected = imeSelected,
            onRefreshStatus = viewModel::refreshImeStatus,
            onSetTheme = viewModel::setTheme,
            onSetLanguage = viewModel::setActiveLanguage,
            onSelectFont = viewModel::setSelectedFontId,
            onOpenGifSettings = onNavigateSettings,
            modifier = modifier
        )
        AppTab.MEDIA -> MediaHubScreen(
            settings = settings,
            onOpenGifSettings = onNavigateSettings,
            modifier = modifier
        )
        AppTab.FONTS -> TryAndFontsScreen(
            settings = settings,
            onSelectFont = viewModel::setSelectedFontId,
            modifier = modifier
        )
        AppTab.SETTINGS -> SettingsScreen(
            settings = settings,
            clipboardItems = clipboardItems,
            viewModel = viewModel,
            modifier = modifier
        )
        AppTab.PRIVACY -> PrivacyScreen(modifier = modifier)
    }
}
