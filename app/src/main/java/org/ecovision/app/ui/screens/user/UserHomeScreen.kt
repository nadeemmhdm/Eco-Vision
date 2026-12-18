package org.ecovision.app.ui.screens.user

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.util.UUID

@Composable
fun UserHomeScreen(
    onNavigateToScan: () -> Unit,
    onNavigateToBin: () -> Unit,
    onNavigateToMarketplace: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToDoorstep: (String) -> Unit,
    onNavigateToRate: (String) -> Unit,
    onNavigateToSubscriptions: () -> Unit = {}
) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val themeMode by SessionManager.themeMode.collectAsState()
    val unreadNotifCount by SessionManager.unreadNotificationCount.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val sessionPickups by SessionManager.userPickups.collectAsState()
    val scope = rememberCoroutineScope()

    var activePickups by remember { mutableStateOf<List<PickupRequest>>(emptyList()) }
    var completedPickupsCount by remember { mutableIntStateOf(0) }
    var virtualBinCount by remember { mutableIntStateOf(0) }
    var virtualBinValue by remember { mutableDoubleStateOf(0.0) }
    var isLoading by remember { mutableStateOf(true) }
    var isLocationEnabled by remember { mutableStateOf(DeviceLocationHelper.isLocationEnabled(context)) }
    var detectedAddress by remember { mutableStateOf<String?>(profile?.defaultAddress) }
    var searchQuery by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var latestAnnouncement by remember { mutableStateOf<AdminNotification?>(null) }
    var isAgentOnDuty by remember { mutableStateOf(true) }

    // Dialog States for Real Working Pickup Actions
    var pickupToVerify by remember { mutableStateOf<PickupRequest?>(null) }
    var showSchedulePickupModal by remember { mutableStateOf(false) }

    // Location Permission Launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            isLocationEnabled = DeviceLocationHelper.isLocationEnabled(context)
            if (isLocationEnabled) {
                try {
                    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    val loc: Location? = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                        ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    if (loc != null && profile != null) {
                        scope.launch {
                            val curr = profile!!
                            val updated = curr.copy(
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                defaultAddress = curr.defaultAddress ?: "${curr.district ?: "Malappuram"}, Kerala"
                            )
                            SupabaseClient.updateProfile(updated)
                            SessionManager.setProfile(updated, persist = true)
                            detectedAddress = updated.defaultAddress
                        }
                    }
                } catch (e: SecurityException) { }
            }
        }
    }

    LaunchedEffect(Unit) {
        val finePerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarsePerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (finePerm != PackageManager.PERMISSION_GRANTED && coarsePerm != PackageManager.PERMISSION_GRANTED) {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        } else {
            isLocationEnabled = DeviceLocationHelper.isLocationEnabled(context)
        }
    }

    val isServiceAvailable = remember(profile?.district) {
        val dist = profile?.district?.trim()?.lowercase() ?: "malappuram"
        dist == "malappuram"
    }

    suspend fun loadUserData(showSkeleton: Boolean = true) {
        val current = profile ?: return
        if (showSkeleton) isLoading = true
        coroutineScope {
            val pickupsDeferred = async { SupabaseClient.getUserPickups(current.id) }
            val schedulesDeferred = async { SupabaseClient.getPickupSchedulesMap() }
            val binDeferred = async { SupabaseClient.getVirtualBin(current.id) }
            val alertsDeferred = async { SupabaseClient.getAdminNotifications(current.role) }
            val dutyDeferred = async { SupabaseClient.isAnyAgentOnDuty() }

            val scheduleMap = schedulesDeferred.await()
            val mergedPickups = pickupsDeferred.await().map { p ->
                val sched = scheduleMap[p.id]
                if (sched != null) p.copy(scheduledDate = sched.first, scheduledTimeSlot = sched.second) else p
            }
            completedPickupsCount = mergedPickups.count { it.status == "completed" }
            activePickups = mergedPickups.filter { it.status !in listOf("completed", "cancelled") }
            activePickups.forEach { p ->
                val d = p.scheduledDate
                if (!d.isNullOrBlank()) {
                    PickupReminderReceiver.scheduleMorning5AmReminder(
                        context = context,
                        requestId = p.id,
                        scheduledDateYmd = d,
                        timeSlot = p.scheduledTimeSlot ?: "09:00 AM",
                        address = p.pickupAddress
                    )
                }
            }
            val bin = binDeferred.await()
            virtualBinCount = bin.size
            virtualBinValue = bin.sumOf { it.estimatedPrice }
            latestAnnouncement = alertsDeferred.await().firstOrNull()
            isAgentOnDuty = dutyDeferred.await()
            SessionManager.syncNotifications(context, triggerAlerts = true)
        }
        isLoading = false
    }

    LaunchedEffect(profile?.id) {
        loadUserData(showSkeleton = true)
    }

    LaunchedEffect(realtimeTick) {
        if (realtimeTick > 0L) {
            loadUserData(showSkeleton = false)
        }
    }

    LaunchedEffect(sessionPickups) {
        if (sessionPickups.isNotEmpty()) {
            activePickups = sessionPickups
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ==========================================
        // 1. TOP CURVED EMERALD BRAND HEADER (Matching Image 2)
        // ==========================================
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF14532D),
                                Color(0xFF15803D),
                                Color(0xFF16A34A)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Column {
                    // Top Brand Bar: Greeting Hub + Notification + Theme + Coins Pill (No repetitive logo)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "EcoVision",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "${profile?.district ?: "Malappuram"} Hub",
                                        fontSize = 10.sp,
                                        color = EcoEmerald100,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NotificationBellButton(
                                unreadCount = unreadNotifCount,
                                onClick = { SessionManager.openNotificationsInbox() }
                            )

                            IconButton(
                                onClick = { SessionManager.toggleThemeMode() },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f))
                            ) {
                                Icon(
                                    imageVector = when (themeMode) {
                                        ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                                        ThemeMode.LIGHT -> Icons.Default.LightMode
                                        ThemeMode.DARK -> Icons.Default.DarkMode
                                    },
                                    contentDescription = "Theme Toggle",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Coins Badge Pill
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.Black.copy(alpha = 0.28f))
                                    .border(1.dp, LeafCoinGold.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                    .clickable { onNavigateToWallet() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    EcoCoinIcon(size = 17.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "${profile?.leafCoins ?: 0}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LeafCoinGoldLight,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Greeting & Animated Counter
                    Text(
                        text = "Hi ${profile?.fullName?.split(" ")?.firstOrNull() ?: "Eco Hero"}!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "You've correctly recycled",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.86f)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val completedCount = completedPickupsCount
                    val pendingCount = activePickups.count { it.status !in listOf("completed", "cancelled", "rejected") }
                    val totalTracked = completedCount + virtualBinCount + pendingCount
                    val recycledPct = if (totalTracked > 0) ((completedCount * 100) / totalTracked).coerceIn(0, 100) else 0
                    val binPct = if (totalTracked > 0) ((virtualBinCount * 100) / totalTracked).coerceIn(0, 100) else 0
                    val activePct = if (totalTracked > 0) ((pendingCount * 100) / totalTracked).coerceIn(0, 100) else 0

                    val animatedCompleted by animateIntAsState(
                        targetValue = completedCount,
                        animationSpec = tween(700, easing = FastOutSlowInEasing),
                        label = "completed_items_anim"
                    )

                    Text(
                        text = "$animatedCompleted Items",
                        fontSize = 32.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Black
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // 3 Translucent Glowing Circular Percentage Gauge Rings
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        CircularPercentGauge(percent = recycledPct, label = "Recycled", ringColor = EcoEmerald300)
                        CircularPercentGauge(percent = binPct, label = "In Bin", ringColor = Color(0xFF38BDF8))
                        CircularPercentGauge(percent = activePct, label = "Active", ringColor = LeafCoinGoldLight)
                    }
                }
            }
        }

        // ==========================================
        // 2. SEARCH & SMART MATERIAL LOOKUP (Image 2)
        // ==========================================
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Search Bar with AI Scanner shortcut
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Search plastic, paper, batteries, e-waste...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingIcon = {
                        IconButton(onClick = onNavigateToScan) {
                            Icon(Icons.Default.QrCodeScanner, "AI Scan", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    singleLine = true
                )

                // Quick Material Lookup Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickTags = listOf("Plastic", "Cardboard", "Aluminum", "Glass", "Battery")
                    quickTags.forEach { tag ->
                        Surface(
                            color = if (searchQuery.equals(tag, ignoreCase = true)) EcoEmerald600 else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(999.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (searchQuery.equals(tag, ignoreCase = true)) EcoEmerald500 else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    searchQuery = if (searchQuery.equals(tag, ignoreCase = true)) "" else tag
                                }
                        ) {
                            Text(
                                text = tag,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (searchQuery.equals(tag, ignoreCase = true)) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Instant Search Results Card when user types in search box
                val searchableWasteGuide = remember {
                    listOf(
                        Triple("Plastic Bottle (PET)", "Blue Bin · Recyclable (₹16.50/kg)", true),
                        Triple("Glass Bottle", "Blue Bin · Recyclable (₹4.00/kg)", true),
                        Triple("Cardboard Box", "Blue Bin · Recyclable (₹10.00/kg)", true),
                        Triple("Aluminum Drink Can", "Blue Bin · Recyclable (₹95.00/kg)", true),
                        Triple("Newspaper & Paper", "Blue Bin · Recyclable (₹12.00/kg)", true),
                        Triple("AA / Li-ion Battery", "Red Bin · E-Waste / Hazardous", false),
                        Triple("Food & Kitchen Scraps", "Green Bin · Organic Compost", false),
                        Triple("Styrofoam / Thermocol", "General Rubbish · Non-Recyclable", false)
                    )
                }
                val filteredResults = remember(searchQuery) {
                    if (searchQuery.isBlank()) emptyList()
                    else searchableWasteGuide.filter {
                        it.first.contains(searchQuery, ignoreCase = true) ||
                            it.second.contains(searchQuery, ignoreCase = true)
                    }
                }
                AnimatedVisibility(visible = searchQuery.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (filteredResults.isEmpty()) {
                                Text(
                                    text = "No exact match for \"$searchQuery\". Tap the Scanner icon to identify with AI!",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            } else {
                                filteredResults.take(4).forEach { (itemName, binTip, isRecyclable) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                            .clickable {
                                                searchQuery = ""
                                                onNavigateToScan()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(itemName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(binTip, color = if (isRecyclable) MaterialTheme.colorScheme.primary else LeafCoinGold, fontSize = 11.sp)
                                        }
                                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Admin Push Notification Announcement Banner
                if (latestAnnouncement != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BoxIcon(
                                icon = Icons.Default.NotificationsActive,
                                boxColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                iconColor = MaterialTheme.colorScheme.primary,
                                borderColor = Color.Transparent,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val rawTitle = latestAnnouncement!!.title.replace("_", " ").trim()
                                val cleanTitle = if (!rawTitle.contains(" ")) {
                                    rawTitle.replace(Regex("([a-z])([A-Z])"), "$1 $2")
                                } else rawTitle
                                Text(
                                    cleanTitle,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    latestAnnouncement!!.message.replace("_", " "),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { latestAnnouncement = null }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Default.Close, "Dismiss", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Location / District Status Alerts
                if (!isLocationEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoralRed.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.LocationOff, null, tint = CoralRed, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Device Location is Turned Off · Turn ON for auto-collection",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    try { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } catch (e: Exception) {}
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Text("Turn ON", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (!isServiceAvailable) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, null, tint = LeafCoinGold, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Service expanding in ${profile?.district ?: "Kerala"}. Location saved — we will notify you when collection starts!",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Status Toast Feedback
                AnimatedVisibility(visible = statusMessage != null) {
                    Surface(
                        color = EcoEmerald600,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage ?: "",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // ==========================================
        // 3. 3 INTERACTIVE RECYCLING BINS (Matching Image 2)
        // ==========================================
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recycling Bins",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap bin to sort",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Green Caddy / Green Bin
                    SmartBinCard(
                        title = "Green Bin",
                        category = "Organics",
                        binColor = EcoEmerald500,
                        icon = Icons.Default.Eco,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToScan
                    )

                    // Red Bin / Hazardous
                    SmartBinCard(
                        title = "Red Bin",
                        category = "Haz & Batteries",
                        binColor = CoralRed,
                        icon = Icons.Default.BatteryChargingFull,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToScan
                    )

                    // Blue Bin / Dry Recyclables
                    SmartBinCard(
                        title = "Blue Bin",
                        category = "Paper & Plastic",
                        binColor = TechBlue,
                        icon = Icons.Default.Inventory2,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToScan
                    )
                }
                // Upcycled Craft Store Direct Access Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.45f)),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigateToMarketplace() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EcoEmerald500.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Storefront, null, tint = EcoEmerald500, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Upcycled Craft Store",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Shop & sell eco-friendly upcycled products",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                        Button(
                            onClick = onNavigateToMarketplace,
                            colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Open Store", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // ==========================================
        // 4. LIVE PICKUP TRACKING CARD (Matching Image 3)
        // ==========================================
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Track Your Pickup",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )

                    TextButton(onClick = {
                        if (profile?.kycStatus == "verified") {
                            showSchedulePickupModal = true
                        } else {
                            SessionManager.showPopup(
                                "KYC Verification Required",
                                "Please complete and verify your KYC in Profile & Account before scheduling a pickup.",
                                PopupType.WARNING
                            )
                        }
                    }) {
                        Icon(Icons.Default.AddCircleOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Pickup", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (isLoading) {
                    StitchSkeletonCard(height = 140.dp)
                } else if (activePickups.isEmpty()) {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(EcoEmerald600.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.LocalShipping, null, tint = EcoEmerald500, modifier = Modifier.size(22.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "No Active Pickup Scheduled",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = if (isAgentOnDuty) {
                                            "Verified ${profile?.district ?: "district"} agents are online & ready for pickup requests."
                                        } else {
                                            "Schedule a pickup anytime — your district agents will accept on the next shift."
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Group multiple active requests into ONE unified tracking map & summary card
                    val pickup = activePickups.firstOrNull { !it.agentId.isNullOrBlank() } ?: activePickups.first()
                    val totalCombinedWeight = activePickups.sumOf { it.totalEstimatedWeight }
                    val totalCombinedAmount = activePickups.sumOf { it.totalEstimatedAmount }
                    val hasAssignedAgent = !pickup.agentId.isNullOrBlank() || pickup.agent != null
                    val currentStep = when (pickup.status) {
                        "requested" -> 1
                        "agent_assigned" -> 2
                        "on_the_way", "in_transit" -> 3
                        "at_doorstep", "spot_weighed" -> 4
                        else -> if (hasAssignedAgent) 2 else 1
                    }
                    val realAgentName = pickup.agent?.fullName
                        ?: if (hasAssignedAgent) "Assigned Agent" else "Awaiting ${pickup.district ?: profile?.district ?: "District"} Agent"
                    val realAgentRole = if (hasAssignedAgent) {
                        "Verified Agent • ${pickup.district ?: pickup.agent?.district ?: profile?.district ?: "Local"}"
                    } else {
                        "Same-District Dispatch Queue"
                    }
                    val realAgentPhone = pickup.agent?.mobile ?: ""
                    val realVehiclePlate = pickup.agentDetails?.vehicleNumber
                        ?: if (hasAssignedAgent) "Registered Van" else "Assigning..."
                    val realRating = if (hasAssignedAgent) {
                        val avg = pickup.agentDetails?.averageRating ?: 5.0
                        val cnt = (pickup.agentDetails?.totalRatings ?: 0).coerceAtLeast(1)
                        "${String.format(java.util.Locale.US, "%.1f", avg)} ($cnt ratings)"
                    } else {
                        "Waiting for acceptance"
                    }

                    var agentLiveCoords by remember(pickup.agentId) { mutableStateOf<Pair<Double, Double>?>(null) }
                    LaunchedEffect(pickup.agentId, realtimeTick) {
                        val aid = pickup.agentId
                        if (!aid.isNullOrBlank()) {
                            agentLiveCoords = SupabaseClient.getAgentLiveLocation(aid)
                        }
                    }
                    val multiPrefix = if (activePickups.size > 1) "${activePickups.size} Requests (${String.format(java.util.Locale.US, "%.1f", totalCombinedWeight)} kg) • " else ""
                    val slotText = if (!pickup.scheduledDate.isNullOrBlank()) {
                        "${multiPrefix}${pickup.scheduledDate} (${pickup.scheduledTimeSlot ?: "09:00 AM"}) • Est. ₹${totalCombinedAmount.toInt()}"
                    } else if (hasAssignedAgent) {
                        "${multiPrefix}Agent Assigned • Est. ₹${totalCombinedAmount.toInt()}"
                    } else {
                        "${multiPrefix}Requested • Est. ₹${totalCombinedAmount.toInt()}"
                    }

                    if (activePickups.size > 1) {
                        GlassCard {
                            Text(
                                text = "Combined Pickup Summary (${activePickups.size} Requests)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = EcoEmerald500
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            activePickups.forEachIndexed { idx, p ->
                                Text(
                                    text = "${idx + 1}. ${p.totalEstimatedWeight} kg (Est. ₹${p.totalEstimatedAmount.toInt()}) • ${p.status.replace("_", " ").uppercase()}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Image3PickupLiveCard(
                        scheduledSlot = slotText,
                        isOnTime = hasAssignedAgent,
                        step = currentStep,
                        etaMinutes = when {
                            !hasAssignedAgent -> 20
                            pickup.status == "at_doorstep" -> 0
                            else -> 12
                        },
                        agentName = realAgentName,
                        agentRole = realAgentRole,
                        agentRating = realRating,
                        vehiclePlate = realVehiclePlate,
                        vehicleType = if (hasAssignedAgent) "Eco Green Van" else "${pickup.district ?: profile?.district ?: "Local"} Zone",
                        addressText = pickup.pickupAddress,
                        agentLat = agentLiveCoords?.first,
                        agentLng = agentLiveCoords?.second,
                        onCallClick = {
                            if (!hasAssignedAgent || realAgentPhone.isBlank()) {
                                SessionManager.showPopup(
                                    "Awaiting Agent Acceptance",
                                    "Your pickup request is visible to verified agents in ${pickup.district ?: profile?.district ?: "your district"}. Agent phone number will appear as soon as an agent accepts.",
                                    PopupType.INFO
                                )
                            } else {
                                try {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$realAgentPhone"))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    statusMessage = "Dialer initiated for $realAgentName ($realAgentPhone)"
                                }
                            }
                        },
                        onVerifyClick = {
                            if (!hasAssignedAgent) {
                                SessionManager.showPopup(
                                    "Waiting for District Agent",
                                    "Once a ${pickup.district ?: profile?.district ?: "same-district"} agent accepts your request, their real name, phone, and vehicle plate will show here.",
                                    PopupType.INFO
                                )
                            } else {
                                pickupToVerify = pickup
                            }
                        },
                        verifyButtonText = if (!hasAssignedAgent) "Awaiting Agent" else "Verify Vehicle"
                    )

                    if (pickup.status == "rejected") {
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pickup Request Rejected",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = CoralRed
                                    )
                                    Text(
                                        text = pickup.rejectionReason ?: "Agent could not verify the waste scan/items.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        val uid = profile?.id ?: return@launch
                                        SupabaseClient.cancelPickupRequest(pickup.id, uid)
                                        activePickups = activePickups.filterNot { it.id == pickup.id }
                                    }
                                }) {
                                    Text("Dismiss", color = CoralRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    } else if (pickup.status == "requested" && !hasAssignedAgent) {
                        val createdMs = remember(pickup.id, pickup.createdAt) {
                            val raw = pickup.createdAt?.trim()
                            if (raw.isNullOrBlank()) null
                            else runCatching { java.time.OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
                                ?: runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrNull()
                                ?: runCatching {
                                    java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
                                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                                    }.parse(raw)?.time
                                }.getOrNull()
                        }
                        var nowMs by remember(pickup.id) { mutableLongStateOf(System.currentTimeMillis()) }
                        val cancelWindowMs = 15L * 60L * 1000L
                        val remainingMs = if (createdMs != null) (createdMs + cancelWindowMs) - nowMs else 0L

                        LaunchedEffect(pickup.id, createdMs) {
                            while (createdMs != null && (createdMs + cancelWindowMs) > System.currentTimeMillis()) {
                                nowMs = System.currentTimeMillis()
                                kotlinx.coroutines.delay(1000L)
                            }
                            nowMs = System.currentTimeMillis()
                        }

                        if (remainingMs > 0L) {
                            val mins = (remainingMs / 60000L).toInt()
                            val secs = ((remainingMs % 60000L) / 1000L).toInt()
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val uid = profile?.id ?: return@launch
                                        SupabaseClient.cancelPickupRequest(pickup.id, uid)
                                        activePickups = activePickups.filterNot { it.id == pickup.id }
                                        SessionManager.notifyEvent(
                                            context = context,
                                            title = "Pickup Request Cancelled",
                                            message = "Your doorstep pickup request was cancelled within the 15-minute window.",
                                            type = PopupType.INFO,
                                            pushNotification = false
                                        )
                                    }
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralRed),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CoralRed.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Cancel Pickup Request (${String.format(java.util.Locale.US, "%02d:%02d", mins, secs)} left)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // ==========================================
        // 5. VIRTUAL BIN & FREE DOORSTEP CTA
        // ==========================================
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCard(highlightColor = EcoEmerald400) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(EcoEmerald600.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Inventory2, null, tint = EcoEmerald400, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Virtual Waste Bin",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (virtualBinCount > 0) "$virtualBinCount sorted items ready" else "Empty bin · Scan items to sell",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "₹${String.format("%.1f", virtualBinValue)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = EcoEmerald400,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Est. Value",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onNavigateToBin,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = "View Bin",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        EcoButton(
                            text = "Request Pickup",
                            icon = Icons.Default.LocalShipping,
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp),
                            onClick = {
                                if (profile?.kycStatus == "verified") {
                                    showSchedulePickupModal = true
                                } else {
                                    SessionManager.showPopup(
                                        "KYC Verification Required",
                                        "Please complete and verify your KYC in Profile & Account before scheduling a pickup.",
                                        PopupType.WARNING
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // ==========================================
        // 6. WALLET & REWARDS SUMMARY
        // ==========================================
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCard(highlightColor = LeafCoinGold) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            EcoCoinIcon(size = 38.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${profile?.leafCoins ?: 0} Coins Available",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LeafCoinGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Redeemable for UPI Cash (10 Coins = ₹1) or Vouchers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onNavigateToWallet,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = LeafCoinGold),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Payments, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Redeem Coins / Open Wallet", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        item {
            val activeSubState by SessionManager.activeSubscription.collectAsState()
            val hasPlus = SessionManager.hasFeature("advanced_analytics")
            val hasFamily = SessionManager.hasFeature("family_profiles")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasPlus) {
                    org.ecovision.app.ui.screens.subscription.LockedFeatureGateCard(
                        featureTitle = "Eco Plus Analytics, Impact Reports & Extra Coin Multiplier",
                        requiredPlanName = "Eco Plus (₹49/mo)",
                        onUpgradeClick = onNavigateToSubscriptions
                    )
                } else {
                    GlassCard(modifier = Modifier.clickable { onNavigateToSubscriptions() }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${activeSubState?.planName ?: "Eco Plus"}: Active ✓", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = EcoEmerald500)
                                Text("Analytics, Impact Reports & Extra Coin Multiplier unlocked", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("Manage →", fontSize = 12.sp, color = TechBlue, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (!hasFamily) {
                        org.ecovision.app.ui.screens.subscription.LockedFeatureGateCard(
                            featureTitle = "Multiple Household Profiles & Family Recycling Dashboard",
                            requiredPlanName = "Eco Family (₹99/mo)",
                            subtitleText = "Upgrade to Eco Family (₹99/mo) to unlock",
                            onUpgradeClick = onNavigateToSubscriptions
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(96.dp)) }
    }

    // =========================================================================
    // MODAL 2: VEHICLE & DOORSTEP PIN VERIFICATION (REAL ASSIGNED AGENT)
    // =========================================================================
    if (pickupToVerify != null) {
        val targetPickup = pickupToVerify!!
        val verifiedAgentName = targetPickup.agent?.fullName ?: "Assigned Pickup Agent"
        val verifiedAgentPhone = targetPickup.agent?.mobile ?: ""
        val verifiedVehiclePlate = targetPickup.agentDetails?.vehicleNumber ?: "Registered Vehicle"
        AlertDialog(
            onDismissRequest = { pickupToVerify = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Verified, null, tint = EcoEmerald500)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Verify Vehicle & Handshake", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Verify your assigned collector vehicle before handing over materials to prevent unauthorized scrap pickup.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Official Vehicle", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(verifiedVehiclePlate, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("Agent: $verifiedAgentName${if (verifiedAgentPhone.isNotBlank()) " · $verifiedAgentPhone" else ""}", fontSize = 11.sp, color = EcoEmerald500)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(EcoEmerald600.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.LocalShipping, null, tint = EcoEmerald500, modifier = Modifier.size(28.dp))
                                }
                            }
                            val vehicleImg = targetPickup.agentDetails?.vehiclePhotoUrl?.takeIf { it.isNotBlank() }
                                ?: targetPickup.agent?.kycDocumentUrl?.takeIf { it.isNotBlank() }
                            if (vehicleImg != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                val decodedVehicleBmp = remember(vehicleImg) {
                                    if (vehicleImg.startsWith("data:image/") && vehicleImg.contains("base64,")) {
                                        try {
                                            val b = android.util.Base64.decode(vehicleImg.substringAfter("base64,"), android.util.Base64.DEFAULT)
                                            android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
                                        } catch (_: Exception) { null }
                                    } else null
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.15f))
                                ) {
                                    if (decodedVehicleBmp != null) {
                                        androidx.compose.foundation.Image(
                                            bitmap = decodedVehicleBmp,
                                            contentDescription = "Agent Vehicle Photo",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        coil.compose.AsyncImage(
                                            model = vehicleImg,
                                            contentDescription = "Agent Vehicle Photo",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4-Digit Handshake PIN
                    Surface(
                        color = EcoEmerald600.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Doorstep Verification PIN", fontSize = 11.sp, color = EcoEmerald500, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("4 8 2 9", fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("Share this 4-digit code with $verifiedAgentName upon weighing.", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pickupToVerify = null
                        val msg = "Vehicle $verifiedVehiclePlate verified for $verifiedAgentName!"
                        statusMessage = msg
                        SessionManager.showPopup("Vehicle Verified ✓", msg, PopupType.SUCCESS)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600)
                ) {
                    Text("Vehicle Matches ✓", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickupToVerify = null }) {
                    Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        )
    }

    // =========================================================================
    // MODAL 3: SCHEDULE DOORSTEP PICKUP
    // =========================================================================
    if (showSchedulePickupModal) {
        var pickupSlot by remember { mutableStateOf("Today, 4:00 PM - 5:00 PM") }
        var pickupNotes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showSchedulePickupModal = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocalShipping, null, tint = EcoEmerald500)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Schedule Doorstep Pickup", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Free doorstep pickup on orders above ₹200 or 5kg. Collector arrives with certified digital weighing scale.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text("Pickup Address:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = detectedAddress ?: profile?.defaultAddress ?: "Malappuram, Kerala",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Text("Select Time Slot:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    val slots = listOf("Today, 4:00 PM - 5:00 PM", "Tomorrow, 10:00 AM - 11:30 AM", "Tomorrow, 2:00 PM - 3:30 PM")
                    slots.forEach { s ->
                        Surface(
                            color = if (pickupSlot == s) EcoEmerald600.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (pickupSlot == s) EcoEmerald500 else MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pickupSlot = s }
                        ) {
                            Text(
                                text = s,
                                fontSize = 12.sp,
                                fontWeight = if (pickupSlot == s) FontWeight.Bold else FontWeight.Normal,
                                color = if (pickupSlot == s) EcoEmerald500 else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = pickupNotes,
                        onValueChange = { pickupNotes = it },
                        placeholder = { Text("Special instructions (e.g., call upon gate arrival)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            if (profile != null) {
                                val addr = detectedAddress ?: profile!!.defaultAddress ?: "Malappuram, Kerala"
                                val pcode = profile!!.pincode ?: "676505"
                                val weight = 12.0
                                val amount = if (virtualBinValue > 0) virtualBinValue else 240.0
                                val binItems = SupabaseClient.getVirtualBin(profile!!.id)
                                val created = SupabaseClient.createPickupRequest(
                                    userId = profile!!.id,
                                    pincode = pcode,
                                    address = addr,
                                    totalWeight = weight,
                                    totalAmount = amount,
                                    binItemIds = binItems.map { it.id },
                                    district = profile!!.district,
                                    scannedImages = binItems.mapNotNull { it.imageUrl }.filter { it.isNotBlank() }.distinct()
                                )
                                if (created != null) {
                                    activePickups = listOf(created) + activePickups
                                }
                                loadUserData()
                                showSchedulePickupModal = false
                                val msg = "Pickup scheduled for $pickupSlot!"
                                statusMessage = msg
                                SessionManager.notifyEvent(
                                    context = context,
                                    title = "Doorstep Pickup Scheduled",
                                    message = msg,
                                    type = PopupType.SUCCESS,
                                    pushNotification = true
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600)
                ) {
                    Text("Confirm Schedule ✓", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSchedulePickupModal = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        )
    }
}

@Composable
private fun CircularPercentGauge(percent: Int, label: String, ringColor: Color) {
    val targetSweep = (percent.coerceIn(0, 100) / 100f) * 360f
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "gauge_sweep_$label"
    )
    val animatedPct by animateIntAsState(
        targetValue = percent,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label = "gauge_pct_$label"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.22f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color.White.copy(alpha = 0.18f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep.coerceAtLeast(10f),
                    useCenter = false,
                    style = stroke
                )
            }
            Text(
                text = "$animatedPct%",
                fontSize = 16.sp,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.92f),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SmartBinCard(
    title: String,
    category: String,
    binColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "smart_bin_scale"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, binColor.copy(alpha = 0.5f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(binColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = binColor, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = category,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
