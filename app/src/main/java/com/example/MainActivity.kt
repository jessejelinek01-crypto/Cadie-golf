package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GolfCourse
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.GolfCourse
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.GolferProfile
import com.example.data.UserPreferencesRepository
import com.example.ui.GolferSettingsSheet
import com.example.ui.hud.HudScreen
import com.example.ui.hud.HudViewModel
import com.example.ui.livecoach.LiveCoachScreen
import com.example.ui.livecoach.LiveCoachViewModel
import com.example.ui.mybag.MyBagScreen
import com.example.ui.mybag.MyBagViewModel
import com.example.ui.swinglab.SwingLabScreen
import com.example.ui.swinglab.SwingLabViewModel
import com.example.ui.theme.CaddieLabTheme
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElevatedBlack
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfacePanel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object SwingLabRoute

@Serializable
data object LiveCoachRoute

@Serializable
data object MyBagRoute

@Serializable
data object HudRoute

private data class BottomTabItem<T : Any>(
    val route: T,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge pure dark bars for outdoor/glasses legibility
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK)
        )

        setContent {
            CaddieLabTheme {
                CaddieLabApp()
            }
        }
    }
}

@Composable
fun CaddieLabApp() {
    val context = LocalContext.current
    val prefs = remember { UserPreferencesRepository(context) }
    val profile by prefs.golferProfile.collectAsStateWithLifecycle(initialValue = GolferProfile())
    val scope = rememberCoroutineScope()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val isHudActive = currentDestination?.hasRoute<HudRoute>() == true
    var showSettings by remember { mutableStateOf(false) }

    val swingLabVm: SwingLabViewModel = viewModel()
    val liveCoachVm: LiveCoachViewModel = viewModel()
    val myBagVm: MyBagViewModel = viewModel()
    val hudVm: HudViewModel = viewModel()

    val tabs = remember {
        listOf(
            BottomTabItem(
                route = SwingLabRoute,
                label = "Swing Lab",
                selectedIcon = Icons.Filled.Videocam,
                unselectedIcon = Icons.Outlined.Videocam,
                testTag = "tab_swing_lab"
            ),
            BottomTabItem(
                route = LiveCoachRoute,
                label = "Live Coach",
                selectedIcon = Icons.Filled.RecordVoiceOver,
                unselectedIcon = Icons.Outlined.RecordVoiceOver,
                testTag = "tab_live_coach"
            ),
            BottomTabItem(
                route = MyBagRoute,
                label = "My Bag",
                selectedIcon = Icons.Filled.GolfCourse,
                unselectedIcon = Icons.Outlined.GolfCourse,
                testTag = "tab_my_bag"
            ),
            BottomTabItem(
                route = HudRoute,
                label = "HUD Mode",
                selectedIcon = Icons.Filled.Speed,
                unselectedIcon = Icons.Outlined.Speed,
                testTag = "tab_hud_mode"
            )
        )
    }

    val navigateToTab: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = PureBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (!isHudActive) {
                    CaddieTopHeader(
                        profile = profile,
                        onOpenSettings = { showSettings = true }
                    )
                } else {
                    // Minimal HUD status bar spacer + discreet settings trigger
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HUD • SMART GLASSES DISPLAY",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonGreen
                        )
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_settings_hud_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Golfer Profile & Settings",
                                tint = MutedSilver
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ElevatedBlack,
                        contentColor = CrispWhite,
                        tonalElevation = 0.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PureBlack,
                                    selectedTextColor = NeonGreen,
                                    indicatorColor = NeonGreen,
                                    unselectedIconColor = MutedSilver,
                                    unselectedTextColor = MutedSilver
                                ),
                                modifier = Modifier.testTag(tab.testTag)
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
                        containerColor = ElevatedBlack,
                        contentColor = CrispWhite,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PureBlack,
                                    selectedTextColor = NeonGreen,
                                    indicatorColor = NeonGreen,
                                    unselectedIconColor = MutedSilver,
                                    unselectedTextColor = MutedSilver
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = SwingLabRoute,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<SwingLabRoute> {
                            SwingLabScreen(viewModel = swingLabVm)
                        }
                        composable<LiveCoachRoute> {
                            LiveCoachScreen(viewModel = liveCoachVm)
                        }
                        composable<MyBagRoute> {
                            MyBagScreen(viewModel = myBagVm)
                        }
                        composable<HudRoute> {
                            HudScreen(viewModel = hudVm)
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        GolferSettingsSheet(
            profile = profile,
            onDismiss = { showSettings = false },
            onHandednessChange = { side -> scope.launch { prefs.setHandedness(side) } },
            onHeightChange = { inches -> scope.launch { prefs.setHeightInches(inches) } },
            onSkillLevelChange = { skill -> scope.launch { prefs.setSkillLevel(skill) } },
            onActiveCueSave = { cue ->
                scope.launch {
                    prefs.setActiveSwingCue(cue)
                    showSettings = false
                }
            }
        )
    }
}

@Composable
private fun CaddieTopHeader(
    profile: GolferProfile,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureBlack)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "CADDIELAB",
                style = MaterialTheme.typography.headlineMedium,
                color = CrispWhite
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = NeonGreenDim,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, NeonGreen)
            ) {
                Text(
                    text = profile.handedness.shortCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonGreen,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Surface(
            onClick = onOpenSettings,
            color = SurfacePanel,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, SurfaceBorder),
            modifier = Modifier.testTag("open_settings_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Golfer Profile & Settings",
                    tint = NeonGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = profile.skillLevel.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispWhite
                )
            }
        }
    }
}
