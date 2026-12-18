package org.ecovision.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds
import org.ecovision.app.data.NotificationHelper
import org.ecovision.app.data.PopupType
import org.ecovision.app.data.SessionManager
import org.ecovision.app.data.SupabaseClient
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.AnimatedInAppPopupBanner
import org.ecovision.app.ui.components.AnimatedNoInternetBanner
import org.ecovision.app.ui.components.EcoFloatingBottomBar
import org.ecovision.app.ui.components.NotificationsScreen
import org.ecovision.app.ui.navigation.Screen
import org.ecovision.app.ui.screens.admin.*
import org.ecovision.app.ui.screens.agent.*
import org.ecovision.app.ui.screens.auth.AuthScreen
import org.ecovision.app.ui.screens.company.*
import org.ecovision.app.ui.screens.maintenance.MaintenanceScreen
import org.ecovision.app.ui.screens.profile.ProfileScreen
import org.ecovision.app.ui.screens.settings.*
import org.ecovision.app.ui.screens.splash.SplashScreen
import org.ecovision.app.ui.screens.subscription.SubscriptionHubScreen
import org.ecovision.app.ui.screens.user.*
import kotlin.math.sqrt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)
        setContent {
            val themeMode by SessionManager.themeMode.collectAsState()
            EcoVisionTheme(themeMode = themeMode) {
                MainAppHost(themeMode = themeMode)
            }
        }
    }
}

@Composable
fun MainAppHost(themeMode: ThemeMode = ThemeMode.SYSTEM) {
    val context = LocalContext.current
    val view = LocalView.current
    val isSystemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val navController = rememberNavController()
    val initialProfile = remember { SessionManager.restoreCachedSession() }
    val profile by SessionManager.currentProfile.collectAsState()
    val isInitialized by SessionManager.isInitialized.collectAsState()
    val isMaintenanceBlocked by SessionManager.maintenanceBlocked.collectAsState()
    val popupMessage by SessionManager.popupMessage.collectAsState()
    val notifications by SessionManager.notifications.collectAsState()
    val showNotificationsInbox by SessionManager.showNotificationsInbox.collectAsState()
    val wasAccountBlockedLogout by SessionManager.wasAccountBlockedLogout.collectAsState()
    val planActivatedPopup by SessionManager.planActivatedPopup.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(showNotificationsInbox) {
        if (showNotificationsInbox) {
            SessionManager.closeNotificationsInbox()
            if (navController.currentDestination?.route != Screen.Notifications.route) {
                navController.navigate(Screen.Notifications.route)
            }
        }
    }

    LaunchedEffect(wasAccountBlockedLogout) {
        if (wasAccountBlockedLogout) {
            navController.navigate(Screen.Auth.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Shake-to-Report App Issue (active for signed-in accounts only)
    var showShakeReportDialog by remember { mutableStateOf(false) }
    var shakeCategory by remember { mutableStateOf("UI / Bug") }
    var shakeDescription by remember { mutableStateOf("") }
    var isSubmittingReport by remember { mutableStateOf(false) }

    DisposableEffect(profile?.id) {
        if (profile == null) {
            onDispose {}
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            var lastShakeMs = 0L
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val gForce = sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH
                    val now = System.currentTimeMillis()
                    if (gForce > 2.45 && (now - lastShakeMs) > 2500L && !showShakeReportDialog) {
                        lastShakeMs = now
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
                            } else {
                                @Suppress("DEPRECATION")
                                val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    vib?.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
                                } else {
                                    @Suppress("DEPRECATION")
                                    vib?.vibrate(180)
                                }
                            }
                        } catch (_: Exception) {}
                        showShakeReportDialog = true
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            if (accel != null) {
                sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!SessionManager.isInitialized.value) {
            SessionManager.init()
        }
    }

    val currentBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStack?.destination?.route

    val initialDestination = remember(initialProfile) {
        when (initialProfile?.role) {
            "agent" -> Screen.AgentDashboard.route
            "company" -> Screen.CompanyDashboard.route
            "admin" -> Screen.AdminDashboard.route
            null -> Screen.Auth.route
            else -> Screen.UserHome.route
        }
    }

    LaunchedEffect(isInitialized, profile) {
        if (isInitialized && profile == null && currentRoute != null && currentRoute != Screen.Auth.route) {
            navController.navigate(Screen.Auth.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val roleHomeRoute = when (profile?.role) {
        "agent" -> Screen.AgentDashboard.route
        "company" -> Screen.CompanyDashboard.route
        "admin" -> Screen.AdminDashboard.route
        else -> Screen.UserHome.route
    }

    val shouldHandleBack = showNotificationsInbox ||
        (currentRoute != null && currentRoute !in listOf(Screen.Splash.route, Screen.Auth.route, roleHomeRoute))

    BackHandler(enabled = shouldHandleBack) {
        when {
            showNotificationsInbox -> SessionManager.closeNotificationsInbox()
            !navController.popBackStack() -> {
                navController.navigate(roleHomeRoute) {
                    popUpTo(roleHomeRoute) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    val isHeroStatusBarRoute = currentRoute in listOf(
        Screen.Splash.route,
        Screen.Auth.route,
        Screen.UserHome.route,
        Screen.AgentDashboard.route,
        Screen.CompanyDashboard.route,
        Screen.AdminDashboard.route
    )

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = if (isHeroStatusBarRoute) false else !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    var hasRequestedNotifPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            SessionManager.showPopup(
                title = "Push Notifications Enabled",
                message = "You will receive live pickup alerts, Coin rewards, and EcoVision updates.",
                type = PopupType.SUCCESS
            )
        }
    }

    // Fast independent 3-second Maintenance Mode & account-block watcher
    LaunchedEffect(Unit) {
        while (true) {
            SessionManager.syncMaintenanceStatus()
            delay(3.seconds)
        }
    }

    // 4-second real-time sync loop for Pickups, Orders, Bargains & Push Notifications
    LaunchedEffect(Unit) {
        while (true) {
            SessionManager.syncRealtimeState(context)
            delay(4.seconds)
        }
    }

    var allowAdminAuthDuringMaintenance by remember { mutableStateOf(false) }

    // Request Android 13+ notification permission once user signs in + immediate state sync
    LaunchedEffect(profile?.id) {
        if (profile != null) {
            allowAdminAuthDuringMaintenance = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !NotificationHelper.hasNotificationPermission(context) &&
                !hasRequestedNotifPermission
            ) {
                hasRequestedNotifPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            SupabaseClient.retryUnsyncedProfiles()
            SessionManager.syncRealtimeState(context)
        }
    }

    if (isMaintenanceBlocked && profile?.role != "admin" && !(profile == null && allowAdminAuthDuringMaintenance)) {
        Box(modifier = Modifier.fillMaxSize()) {
            MaintenanceScreen(
                onRecovery = {
                    scope.launch {
                        SessionManager.syncRealtimeState(context)
                        SessionManager.refreshProfile()
                    }
                },
                onAdminSignIn = {
                    allowAdminAuthDuringMaintenance = true
                    navController.navigate(Screen.Auth.route) {
                        launchSingleTop = true
                    }
                }
            )
            AnimatedInAppPopupBanner(
                popup = popupMessage,
                onDismiss = { SessionManager.dismissPopup() },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
        return
    }

    val isNavBarVisible = currentRoute in listOf(
        Screen.UserHome.route,
        Screen.Marketplace.route,
        Screen.VirtualBin.route,
        Screen.LeafCoins.route,
        Screen.Settings.route,
        "wallet",
        "leaf_coins",
        Screen.AgentDashboard.route,
        Screen.AgentPickups.route,
        Screen.AgentHistory.route,
        Screen.CompanyDashboard.route,
        Screen.CompanyOrders.route,
        Screen.CompanyEsg.route,
        Screen.AdminDashboard.route,
        Screen.AdminUsers.route,
        Screen.AdminVouchers.route,
        Screen.AdminPayouts.route,
        Screen.AdminAlertsSystem.route
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                AnimatedNoInternetBanner()
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = isNavBarVisible,
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(280, easing = FastOutSlowInEasing)
                    ) + fadeIn(tween(220)),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    ) + fadeOut(tween(180))
                ) {
                    EcoFloatingBottomBar(
                        currentRoute = currentRoute,
                        role = profile?.role,
                        onNavigate = { targetRoute ->
                            if (targetRoute == roleHomeRoute) {
                                val popped = navController.popBackStack(roleHomeRoute, inclusive = false)
                                if (!popped) {
                                    navController.navigate(roleHomeRoute) {
                                        popUpTo(0) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            } else if (currentRoute != targetRoute) {
                                navController.navigate(targetRoute) {
                                    popUpTo(roleHomeRoute) {
                                        saveState = true
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        onCenterScanClick = {
                            if (currentRoute != Screen.AiScan.route) {
                                navController.navigate(Screen.AiScan.route)
                            }
                        }
                    )
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Screen.Splash.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp),
                    enterTransition = {
                        fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(
                                initialOffsetX = { it / 16 },
                                animationSpec = tween(260, easing = FastOutSlowInEasing)
                            )
                    },
                    exitTransition = {
                        fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing))
                    },
                    popEnterTransition = {
                        fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(
                                initialOffsetX = { -it / 16 },
                                animationSpec = tween(260, easing = FastOutSlowInEasing)
                            )
                    },
                    popExitTransition = {
                        fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(
                                targetOffsetX = { it / 16 },
                                animationSpec = tween(200, easing = FastOutSlowInEasing)
                            )
                    }
                ) {
                    composable(Screen.Splash.route) {
                        SplashScreen(
                            onNavigateToAuth = {
                                navController.navigate(Screen.Auth.route) {
                                    popUpTo(Screen.Splash.route) { inclusive = true }
                                }
                            },
                            onNavigateToHome = { userProfile ->
                                val targetRoute = when (userProfile.role) {
                                    "agent" -> Screen.AgentDashboard.route
                                    "company" -> Screen.CompanyDashboard.route
                                    "admin" -> Screen.AdminDashboard.route
                                    else -> Screen.UserHome.route
                                }
                                navController.navigate(targetRoute) {
                                    popUpTo(Screen.Splash.route) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Screen.Auth.route) {
                        AuthScreen(
                            onAuthSuccess = { authenticatedProfile ->
                                val targetRoute = when (authenticatedProfile.role) {
                                    "agent" -> Screen.AgentDashboard.route
                                    "company" -> Screen.CompanyDashboard.route
                                    "admin" -> Screen.AdminDashboard.route
                                    else -> Screen.UserHome.route
                                }
                                navController.navigate(targetRoute) {
                                    popUpTo(Screen.Auth.route) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Screen.UserHome.route) {
                        LaunchedEffect(profile) {
                            val r = profile?.role
                            if (r == "admin") {
                                navController.navigate(Screen.AdminDashboard.route) {
                                    popUpTo(Screen.UserHome.route) { inclusive = true }
                                }
                            } else if (r == "agent") {
                                navController.navigate(Screen.AgentDashboard.route) {
                                    popUpTo(Screen.UserHome.route) { inclusive = true }
                                }
                            } else if (r == "company") {
                                navController.navigate(Screen.CompanyDashboard.route) {
                                    popUpTo(Screen.UserHome.route) { inclusive = true }
                                }
                            }
                        }
                        UserHomeScreen(
                            onNavigateToScan = { navController.navigate(Screen.AiScan.route) },
                            onNavigateToBin = { navController.navigate(Screen.VirtualBin.route) },
                            onNavigateToMarketplace = { navController.navigate(Screen.Marketplace.route) },
                            onNavigateToWallet = { navController.navigate(Screen.LeafCoins.route) },
                            onNavigateToDoorstep = { id -> navController.navigate(Screen.DoorstepVerification.createRoute(id)) },
                            onNavigateToRate = { id -> navController.navigate(Screen.RateAgent.createRoute(id)) },
                            onNavigateToSubscriptions = { navController.navigate(Screen.UserSubscriptions.route) }
                        )
                    }
                    composable(Screen.AiScan.route) {
                        AiScanScreen(
                            onAddedToBin = { navController.navigate(Screen.VirtualBin.route) },
                            onNavigateToMarketplace = { navController.navigate(Screen.Marketplace.route) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.VirtualBin.route) {
                        VirtualBinScreen(
                            onPickupRequested = { navController.navigate(Screen.UserHome.route) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // Upcycled Store Real Pages
                    composable(Screen.Marketplace.route) {
                        MarketplaceScreen(
                            onBack = { navController.popBackStack() },
                            onNavigateToOrders = { navController.navigate(Screen.MyOrders.route) },
                            onNavigateToProductDetail = { pid -> navController.navigate(Screen.ProductDetail.createRoute(pid)) },
                            onNavigateToCheckout = { navController.navigate(Screen.StoreCheckout.route) },
                            onNavigateToMyProducts = { navController.navigate(Screen.MyUpcycleProducts.route) },
                            onNavigateToAddProduct = { navController.navigate(Screen.AddEditUpcycleProduct.createRoute(null)) },
                            onNavigateToBargains = { navController.navigate(Screen.StoreBargains.route) }
                        )
                    }
                    composable(
                        route = Screen.ProductDetail.route,
                        arguments = listOf(navArgument("productId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val pid = backStackEntry.arguments?.getString("productId") ?: ""
                        ProductDetailScreen(
                            productId = pid,
                            onBack = { navController.popBackStack() },
                            onNavigateToCheckout = { navController.navigate(Screen.StoreCheckout.route) },
                            onNavigateToBargains = { navController.navigate(Screen.StoreBargains.route) },
                            onNavigateToEditProduct = { editId -> navController.navigate(Screen.AddEditUpcycleProduct.createRoute(editId)) }
                        )
                    }
                    composable(Screen.StoreCheckout.route) {
                        StoreCheckoutScreen(
                            onBack = { navController.popBackStack() },
                            onOrderPlaced = {
                                navController.navigate(Screen.MyOrders.route) {
                                    popUpTo(Screen.Marketplace.route) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable(Screen.MyUpcycleProducts.route) {
                        MyUpcycleProductsScreen(
                            onBack = { navController.popBackStack() },
                            onAddProduct = { navController.navigate(Screen.AddEditUpcycleProduct.createRoute(null)) },
                            onEditProduct = { pid -> navController.navigate(Screen.AddEditUpcycleProduct.createRoute(pid)) },
                            onViewProduct = { pid -> navController.navigate(Screen.ProductDetail.createRoute(pid)) }
                        )
                    }
                    composable(
                        route = Screen.AddEditUpcycleProduct.route,
                        arguments = listOf(
                            navArgument("productId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { backStackEntry ->
                        val pid = backStackEntry.arguments?.getString("productId")
                        AddEditUpcycleProductScreen(
                            productId = pid,
                            onBack = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.StoreBargains.route) {
                        StoreBargainsScreen(
                            onBack = { navController.popBackStack() },
                            onNavigateToCheckout = { navController.navigate(Screen.StoreCheckout.route) },
                            onNavigateToProduct = { pid -> navController.navigate(Screen.ProductDetail.createRoute(pid)) }
                        )
                    }

                    composable(Screen.LeafCoins.route) {
                        LeafCoinWalletScreen(onBack = { navController.popBackStack() })
                    }
                    composable("leaf_coins") {
                        LeafCoinWalletScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.DoorstepVerification.route) { backStackEntry ->
                        val id = backStackEntry.arguments?.getString("requestId") ?: ""
                        DoorstepVerificationScreen(
                            requestId = id,
                            onComplete = { navController.navigate(Screen.RateAgent.createRoute(id)) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.RateAgent.route) { backStackEntry ->
                        val id = backStackEntry.arguments?.getString("requestId") ?: ""
                        RateAgentScreen(
                            requestId = id,
                            onSubmitted = { navController.navigate(Screen.UserHome.route) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // Agent Real Pages
                    composable(Screen.AgentDashboard.route) {
                        LaunchedEffect(profile) {
                            if (profile != null && profile?.role != "agent") {
                                val route = when (profile?.role) {
                                    "admin" -> Screen.AdminDashboard.route
                                    "company" -> Screen.CompanyDashboard.route
                                    else -> Screen.UserHome.route
                                }
                                navController.navigate(route) {
                                    popUpTo(Screen.AgentDashboard.route) { inclusive = true }
                                }
                            }
                        }
                        AgentDashboardScreen(
                            onNavigateToPickups = { navController.navigate(Screen.AgentPickups.route) },
                            onNavigateToHistory = { navController.navigate(Screen.AgentHistory.route) },
                            onNavigateToWallet = { navController.navigate(Screen.LeafCoins.route) }
                        )
                    }
                    composable(Screen.AgentPickups.route) {
                        AgentPickupsScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.AgentHistory.route) {
                        AgentHistoryScreen(onBack = { navController.popBackStack() })
                    }

                    // Company Real Pages
                    composable(Screen.CompanyDashboard.route) {
                        LaunchedEffect(profile) {
                            if (profile != null && profile?.role != "company") {
                                val route = when (profile?.role) {
                                    "admin" -> Screen.AdminDashboard.route
                                    "agent" -> Screen.AgentDashboard.route
                                    else -> Screen.UserHome.route
                                }
                                navController.navigate(route) {
                                    popUpTo(Screen.CompanyDashboard.route) { inclusive = true }
                                }
                            }
                        }
                        CompanyDashboardScreen(
                            onNavigateToOrders = { navController.navigate(Screen.CompanyOrders.route) },
                            onNavigateToEsg = { navController.navigate(Screen.CompanyEsg.route) },
                            onNavigateToSubscriptions = { navController.navigate(Screen.CompanySubscriptions.route) }
                        )
                    }
                    composable(Screen.CompanyOrders.route) {
                        CompanyOrdersScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.CompanyEsg.route) {
                        CompanyEsgScreen(onBack = { navController.popBackStack() })
                    }

                    // Admin Real Pages
                    composable(Screen.AdminDashboard.route) {
                        LaunchedEffect(profile) {
                            if (profile != null && profile?.role != "admin") {
                                val route = when (profile?.role) {
                                    "agent" -> Screen.AgentDashboard.route
                                    "company" -> Screen.CompanyDashboard.route
                                    else -> Screen.UserHome.route
                                }
                                navController.navigate(route) {
                                    popUpTo(Screen.AdminDashboard.route) { inclusive = true }
                                }
                            }
                        }
                        AdminDashboardScreen(
                            onNavigateToUsers = { navController.navigate(Screen.AdminUsers.route) },
                            onNavigateToVouchers = { navController.navigate(Screen.AdminVouchers.route) },
                            onNavigateToPayouts = { navController.navigate(Screen.AdminPayouts.route) },
                            onNavigateToAlertsSystem = { navController.navigate(Screen.AdminAlertsSystem.route) },
                            onNavigateToSubscriptions = { navController.navigate(Screen.AdminSubscriptions.route) },
                            onNavigateToIssueReports = { navController.navigate(Screen.AdminIssueReports.route) }
                        )
                    }
                    composable(Screen.AdminUsers.route) {
                        AdminUsersScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.AdminVouchers.route) {
                        AdminVouchersScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.AdminPayouts.route) {
                        AdminPayoutsScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.AdminAlertsSystem.route) {
                        AdminAlertsSystemScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.AdminSubscriptions.route) {
                        AdminSubscriptionsScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.AdminIssueReports.route) {
                        AdminIssueReportsScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.UserSubscriptions.route) {
                        SubscriptionHubScreen(
                            roleMode = "user",
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.CompanySubscriptions.route) {
                        SubscriptionHubScreen(
                            roleMode = "company",
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.Settings.route) {
                        SettingsScreen(
                            onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                            onNavigateToMyOrders = { navController.navigate(Screen.MyOrders.route) },
                            onNavigateToSecurity = { navController.navigate(Screen.Security.route) },
                            onNavigateToAbout = { navController.navigate(Screen.About.route) },
                            onNavigateToTerms = { navController.navigate(Screen.Terms.route) },
                            onNavigateToPrivacy = { navController.navigate(Screen.PrivacyPolicy.route) },
                            onNavigateToFaq = { navController.navigate(Screen.Faq.route) },
                            onLogout = {
                                navController.navigate(Screen.Auth.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        )
                    }
                    composable(Screen.MyOrders.route) {
                        MyOrdersScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.Security.route) {
                        SecurityScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.Notifications.route) {
                        NotificationsScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.About.route) {
                        AboutScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.Terms.route) {
                        TermsScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.PrivacyPolicy.route) {
                        PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Screen.Faq.route) {
                        FaqScreen(onBack = { navController.popBackStack() })
                    }

                    composable(Screen.Profile.route) {
                        ProfileScreen(
                            onLogout = {
                                navController.navigate(Screen.Auth.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() },
                            onNavigateToWallet = { navController.navigate(Screen.LeafCoins.route) }
                        )
                    }
                }
            }
        }

        // Global Top-Floating Animated Popup Banner Overlay
        AnimatedInAppPopupBanner(
            popup = popupMessage,
            onDismiss = { SessionManager.dismissPopup() },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (planActivatedPopup != null) {
            val activePlanPop = planActivatedPopup!!
            AlertDialog(
                onDismissRequest = { SessionManager.dismissPlanActivatedPopup() },
                containerColor = MaterialTheme.colorScheme.surface,
                icon = { Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = EcoEmerald500, modifier = Modifier.size(36.dp)) },
                title = { Text("Your Plan Is Active!", fontWeight = FontWeight.Bold, color = EcoEmerald500) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Your subscription has been successfully activated. Enjoy your premium features!",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Active Plan: ${activePlanPop.planName}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = LeafCoinGold
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { SessionManager.dismissPlanActivatedPopup() },
                        colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600)
                    ) {
                        Text("Awesome!", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        if (wasAccountBlockedLogout) {
            AlertDialog(
                onDismissRequest = { SessionManager.clearBlockedLogoutFlag() },
                containerColor = MaterialTheme.colorScheme.surface,
                icon = { Icon(Icons.Default.Block, contentDescription = null, tint = CoralRed, modifier = Modifier.size(34.dp)) },
                title = { Text("Account Blocked", fontWeight = FontWeight.Bold, color = CoralRed) },
                text = {
                    Text(
                        "Your EcoVision account has been blocked by Admin, so you have been automatically signed out.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { SessionManager.clearBlockedLogoutFlag() },
                        colors = ButtonDefaults.buttonColors(containerColor = CoralRed)
                    ) {
                        Text("OK", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        if (showShakeReportDialog && profile != null) {
            @OptIn(ExperimentalMaterial3Api::class)
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
            @OptIn(ExperimentalMaterial3Api::class)
            ModalBottomSheet(
                onDismissRequest = { showShakeReportDialog = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Report App Issue", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Drag up for full screen • Sent to Admin with your account details.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UI / Bug", "Pickup", "Payment").forEach { cat ->
                            FilterChip(
                                selected = shakeCategory == cat,
                                onClick = { shakeCategory = cat },
                                label = { Text(cat, fontSize = 12.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = shakeDescription,
                        onValueChange = { shakeDescription = it },
                        label = { Text("What went wrong? *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showShakeReportDialog = false },
                            modifier = Modifier.weight(1f),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            enabled = !isSubmittingReport && shakeDescription.isNotBlank(),
                            modifier = Modifier.weight(1.4f),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                            onClick = {
                                val user = profile ?: return@Button
                                scope.launch {
                                    isSubmittingReport = true
                                    SupabaseClient.submitIssueReport(
                                        org.ecovision.app.data.AppIssueReport(
                                            id = java.util.UUID.randomUUID().toString(),
                                            userId = user.id,
                                            userName = user.fullName,
                                            userUsername = user.username,
                                            userMobile = user.mobile,
                                            userRole = user.role,
                                            userDistrict = user.district,
                                            userKycStatus = user.kycStatus,
                                            category = shakeCategory,
                                            description = shakeDescription.trim(),
                                            route = currentRoute ?: ""
                                        )
                                    )
                                    isSubmittingReport = false
                                    shakeDescription = ""
                                    showShakeReportDialog = false
                                    SessionManager.showPopup("Issue Reported ✓", "Sent to Admin with your account details.", PopupType.SUCCESS)
                                }
                            }
                        ) {
                            Text(if (isSubmittingReport) "Sending..." else "Submit Report", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

data class BottomNavItem(
    val label: String,
    val route: String,
    val icon: ImageVector
)
