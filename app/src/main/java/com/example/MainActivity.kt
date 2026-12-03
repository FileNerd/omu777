package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.model.LocationEntry
import com.example.data.model.UiState
import com.example.data.preferences.ThemePreference
import com.example.data.preferences.ThemePreferences
import com.example.data.remote.RoutingService
import com.example.data.repository.AuthRepository
import com.example.data.repository.PahadRepository
import com.example.ui.screens.AdminModerationScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.DashboardProfileScreen
import com.example.ui.screens.HomeDiscoverScreen
import com.example.ui.screens.InteractiveMapScreen
import com.example.ui.screens.LocationDetailScreen
import com.example.ui.screens.SubmitLocationScreen
import com.example.ui.theme.TalesOfPahadTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object RouteDiscover

@Serializable
data object RouteMap

@Serializable
data class RouteSubmit(val editingLocationId: String? = null)

@Serializable
data object RouteCommunity

@Serializable
data object RouteProfile

@Serializable
data class RouteLocationDetail(val locationId: String)

@Serializable
data object RouteAdminConsole

private data class TopLevelNavItem(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_ITEMS = listOf(
    TopLevelNavItem(RouteDiscover, "Discover", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_discover"),
    TopLevelNavItem(RouteMap, "Map", Icons.Filled.Map, Icons.Outlined.Map, "nav_map"),
    TopLevelNavItem(RouteSubmit(), "Submit", Icons.Filled.AddLocationAlt, Icons.Outlined.AddLocationAlt, "nav_submit"),
    TopLevelNavItem(RouteCommunity, "Forum", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_community"),
    TopLevelNavItem(RouteProfile, "Journal", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current.applicationContext
            val themePreferences = remember(context) { ThemePreferences(context) }
            val themePreference by themePreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemePreference.LIGHT)
            val darkTheme = when (themePreference) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            TalesOfPahadTheme(darkTheme = darkTheme) {
                TalesOfPahadRoot(themePreferences = themePreferences)
            }
        }
    }
}

@Composable
private fun TalesOfPahadRoot(themePreferences: ThemePreferences) {
    val authRepository = remember { AuthRepository() }
    val currentUser by authRepository.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(
            authRepository = authRepository,
            onAuthSuccess = { /* authStateFlow switches to authenticated shell */ }
        )
    } else {
        key(user.uid) {
            AuthenticatedPahadShell(
                uid = user.uid,
                displayName = user.displayName,
                authRepository = authRepository,
                themePreferences = themePreferences
            )
        }
    }
}

@Composable
private fun AuthenticatedPahadShell(
    uid: String,
    displayName: String?,
    authRepository: AuthRepository,
    themePreferences: ThemePreferences
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val viewModel: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    repository = PahadRepository(appContext),
                    themePreferences = themePreferences,
                    routingService = RoutingService(),
                    currentUserId = uid,
                    initialDisplayName = displayName
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    var isMapFullscreen by remember { mutableStateOf(false) }

    val myLocationsState by viewModel.myLocations.collectAsStateWithLifecycle()
    val approvedState by viewModel.approvedLocations.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isTopLevel = currentDestination?.let { dest ->
        dest.hasRoute<RouteDiscover>() ||
            dest.hasRoute<RouteMap>() ||
            dest.hasRoute<RouteSubmit>() ||
            dest.hasRoute<RouteCommunity>() ||
            dest.hasRoute<RouteProfile>()
    } ?: true

    val onMapScreen = currentDestination?.hasRoute<RouteMap>() == true
    if (onMapScreen && isMapFullscreen) {
        BackHandler { isMapFullscreen = false }
    } else if (!onMapScreen && isMapFullscreen) {
        isMapFullscreen = false
    }

    val showNavigationChrome = isTopLevel && !(onMapScreen && isMapFullscreen)

    fun navigateTopLevel(route: Any) {
        isMapFullscreen = false
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = route !is RouteSubmit
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showNavigationChrome && useRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(modifier = Modifier.weight(0.2f))
                    TOP_LEVEL_ITEMS.forEach { item ->
                        val selected = when (item.route) {
                            is RouteDiscover -> currentDestination?.hasRoute<RouteDiscover>() == true
                            is RouteMap -> currentDestination?.hasRoute<RouteMap>() == true
                            is RouteSubmit -> currentDestination?.hasRoute<RouteSubmit>() == true
                            is RouteCommunity -> currentDestination?.hasRoute<RouteCommunity>() == true
                            is RouteProfile -> currentDestination?.hasRoute<RouteProfile>() == true
                            else -> false
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label, maxLines = 1) },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
                androidx.compose.material3.VerticalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (showNavigationChrome && !useRail) {
                        androidx.compose.foundation.layout.Column {
                            androidx.compose.material3.HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outline
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                TOP_LEVEL_ITEMS.forEach { item ->
                                    val selected = when (item.route) {
                                        is RouteDiscover -> currentDestination?.hasRoute<RouteDiscover>() == true
                                        is RouteMap -> currentDestination?.hasRoute<RouteMap>() == true
                                        is RouteSubmit -> currentDestination?.hasRoute<RouteSubmit>() == true
                                        is RouteCommunity -> currentDestination?.hasRoute<RouteCommunity>() == true
                                        is RouteProfile -> currentDestination?.hasRoute<RouteProfile>() == true
                                        else -> false
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = RouteDiscover
                    ) {
                        composable<RouteDiscover> {
                            HomeDiscoverScreen(
                                viewModel = viewModel,
                                onOpenLocation = { id -> navController.navigate(RouteLocationDetail(id)) },
                                onOpenMap = { navigateTopLevel(RouteMap) },
                                onOpenSubmit = { navigateTopLevel(RouteSubmit()) }
                            )
                        }

                        composable<RouteMap> {
                            InteractiveMapScreen(
                                viewModel = viewModel,
                                isFullscreen = isMapFullscreen,
                                onToggleFullscreen = { isMapFullscreen = !isMapFullscreen },
                                onOpenLocation = { id -> navController.navigate(RouteLocationDetail(id)) }
                            )
                        }

                        composable<RouteSubmit> { entry ->
                            val args = entry.toRoute<RouteSubmit>()
                            val editingLoc: LocationEntry? = remember(args.editingLocationId, myLocationsState, approvedState) {
                                val id = args.editingLocationId ?: return@remember null
                                (myLocationsState as? UiState.Success)?.data?.firstOrNull { it.id == id }
                                    ?: (approvedState as? UiState.Success)?.data?.firstOrNull { it.id == id }
                            }
                            if (args.editingLocationId != null) {
                                BackHandler { navController.popBackStack() }
                            }
                            SubmitLocationScreen(
                                viewModel = viewModel,
                                editingLocation = editingLoc,
                                onSavedOrSubmitted = { navigateTopLevel(RouteProfile) },
                                onCancel = if (args.editingLocationId != null) {
                                    { navController.popBackStack() }
                                } else null
                            )
                        }

                        composable<RouteCommunity> {
                            CommunityScreen(
                                viewModel = viewModel,
                                onOpenLocation = { id -> navController.navigate(RouteLocationDetail(id)) }
                            )
                        }

                        composable<RouteProfile> {
                            DashboardProfileScreen(
                                viewModel = viewModel,
                                onOpenLocation = { id -> navController.navigate(RouteLocationDetail(id)) },
                                onEditLocation = { loc -> navController.navigate(RouteSubmit(editingLocationId = loc.id)) },
                                onOpenSubmit = { navigateTopLevel(RouteSubmit()) },
                                onOpenAdminConsole = { navController.navigate(RouteAdminConsole) },
                                onSignOut = {
                                    scope.launch { authRepository.signOut(context) }
                                }
                            )
                        }

                        composable<RouteLocationDetail> { entry ->
                            val args = entry.toRoute<RouteLocationDetail>()
                            BackHandler { navController.popBackStack() }
                            LocationDetailScreen(
                                locationId = args.locationId,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onNavigateToMap = { navigateTopLevel(RouteMap) }
                            )
                        }

                        composable<RouteAdminConsole> {
                            BackHandler { navController.popBackStack() }
                            AdminModerationScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenLocation = { id -> navController.navigate(RouteLocationDetail(id)) }
                            )
                        }
                    }
                }
            }
        }
    }
}
