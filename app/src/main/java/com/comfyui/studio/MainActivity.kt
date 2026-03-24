package com.comfyui.studio

import android.app.Application
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.comfyui.studio.data.model.AppTheme
import com.comfyui.studio.ui.components.ConnectionChip
import com.comfyui.studio.ui.screens.*
import com.comfyui.studio.ui.theme.*
import com.comfyui.studio.viewmodel.MainViewModel

class ComfyApp : Application()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ctx   = LocalContext.current
            val vm: MainViewModel = viewModel(factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(ctx) as T
            })
            val s by vm.state.collectAsState()

            // Toast events
            LaunchedEffect(Unit) {
                vm.toasts.collect { msg ->
                    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                }
            }

            ComfyTheme(dark = s.theme == AppTheme.DARK) {
                if (!s.onboardingDone) {
                    OnboardingScreen(vm)
                } else {
                    AppShell(vm)
                }
            }
        }
    }
}

// ── Navigation tabs ───────────────────────────────────────────────────────────
sealed class NavTab(val route: String, val icon: ImageVector, val label: String) {
    object Generate : NavTab("gen",      Icons.Default.AutoFixHigh, "Generate")
    object Gallery  : NavTab("gallery",  Icons.Default.PhotoLibrary, "Gallery")
    object Feed     : NavTab("feed",     Icons.Default.RssFeed,      "Feed")
    object Presets  : NavTab("presets",  Icons.Default.Bookmark,     "Presets")
    object Settings : NavTab("settings", Icons.Default.Settings,      "Settings")
    object Help     : NavTab("help",     Icons.Default.MenuBook,      "Help")
}

val ALL_TABS = listOf(NavTab.Generate, NavTab.Gallery, NavTab.Feed, NavTab.Presets, NavTab.Settings, NavTab.Help)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(vm: MainViewModel) {
    val s   by vm.state.collectAsState()
    val nav = rememberNavController()
    val currentBackStack by nav.currentBackStackEntryAsState()
    val currentRoute = currentBackStack?.destination?.route

    Scaffold(
        containerColor = LocalAppColors.current.Bg,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("comfy", fontWeight = FontWeight.ExtraBold, color = LocalAppColors.current.Br, fontSize = 16.sp)
                        Text("studio", fontWeight = FontWeight.ExtraBold, color = LocalAppColors.current.Ac, fontSize = 16.sp)
                        Spacer(Modifier.width(6.dp))
                        Text("v3.7", fontWeight = FontWeight.Light, color = LocalAppColors.current.Mu, fontSize = 12.sp)
                    }
                },
                actions = {
                    ConnectionChip(s.connected, s.connecting) { vm.ping() }
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { vm.setTheme(if (s.theme == AppTheme.DARK) AppTheme.LIGHT else AppTheme.DARK) }) {
                        Text(if (s.theme == AppTheme.DARK) "🌙" else "☀️", fontSize = 18.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = LocalAppColors.current.S1, scrolledContainerColor = LocalAppColors.current.S1),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = LocalAppColors.current.S1, tonalElevation = 0.dp) {
                ALL_TABS.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected  = selected,
                        onClick   = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true; restoreState = true
                            }
                        },
                        icon      = {
                            BadgedBox(badge = {
                                if (tab is NavTab.Gallery && s.gallery.isNotEmpty()) Badge(containerColor = LocalAppColors.current.Ar) { Text(s.gallery.size.coerceAtMost(99).toString(), fontSize = 8.sp) }
                            }) { Icon(tab.icon, null) }
                        },
                        label     = { Text(tab.label, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp) },
                        colors    = NavigationBarItemDefaults.colors(
                            selectedIconColor       = LocalAppColors.current.Ac, selectedTextColor = LocalAppColors.current.Ac,
                            unselectedIconColor     = LocalAppColors.current.Mu, unselectedTextColor = LocalAppColors.current.Mu,
                            indicatorColor          = LocalAppColors.current.Gac,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding)) {
            // Error banner
            AnimatedVisibility(
                visible = s.errorBannerVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF2A0A10))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.ErrorOutline, null, tint = LocalAppColors.current.Ar, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.errorBanner, style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Ar), modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.dismissError() }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, null, tint = LocalAppColors.current.Ar, modifier = Modifier.size(16.dp))
                    }
                }
            }
            NavHost(nav, startDestination = NavTab.Generate.route, Modifier.weight(1f)) {
                composable(NavTab.Generate.route) { GenerateScreen(vm) }
                composable(NavTab.Gallery.route)  { GalleryScreen(vm) }
                composable(NavTab.Feed.route)     { FeedScreen(vm) }
                composable(NavTab.Presets.route)  { PresetsScreen(vm) }
                composable(NavTab.Settings.route) { SettingsScreen(vm) }
                composable(NavTab.Help.route)     { HelpScreen() }
            }
        }
    }
}
