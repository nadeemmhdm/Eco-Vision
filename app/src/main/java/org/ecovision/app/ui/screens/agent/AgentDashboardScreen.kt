package org.ecovision.app.ui.screens.agent

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*

// =========================================================================
// PAGE 1: AGENT HOME DASHBOARD (Real Route: agent_dashboard)
// =========================================================================
@Composable
fun AgentDashboardScreen(
    onNavigateToPickups: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToWallet: () -> Unit = {}
) {
    val profile by SessionManager.currentProfile.collectAsState()
    val agentDetails by SessionManager.agentDetails.collectAsState()
    val unreadNotifCount by SessionManager.unreadNotificationCount.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var isOnDuty by remember { mutableStateOf(true) }
    var availablePickups by remember { mutableStateOf<List<PickupRequest>>(emptyList()) }
    var activePickups by remember { mutableStateOf<List<PickupRequest>>(emptyList()) }
    var godownItems by remember { mutableStateOf<List<GodownInventoryItem>>(emptyList()) }
    var storeOrders by remember { mutableStateOf<List<MarketplaceOrder>>(emptyList()) }
    var popupNotice by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun refresh() {
        scope.launch {
            val zones = agentDetails?.assignedZones ?: listOf("682001", "682030", "676505")
            val dist = profile?.district
            availablePickups = SupabaseClient.getAgentAvailablePickups(zones, dist)
            storeOrders = SupabaseClient.getAgentMarketplaceOrders(profile?.id, dist)
            if (profile != null) {
                activePickups = SupabaseClient.getAgentActivePickups(profile!!.id)
                godownItems = SupabaseClient.getGodownStockForAgent(profile!!.id)
                isOnDuty = SupabaseClient.getAgentDutyStatus(profile!!.id)
            }
        }
    }

    LaunchedEffect(profile?.id, realtimeTick) {
        refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Full-bleed Top Agent Hero Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF064E3B), Color(0xFF047857), Color(0xFF10B981))
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.fullName ?: "Pickup Agent",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Verified Pickup Agent • ${profile?.district ?: "Malappuram"}",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NotificationBellButton(
                            unreadCount = unreadNotifCount,
                            onClick = { SessionManager.openNotificationsInbox() }
                        )
                        Switch(
                            checked = isOnDuty,
                            onCheckedChange = { newDuty ->
                                isOnDuty = newDuty
                                scope.launch {
                                    SupabaseClient.setAgentDutyStatus(profile?.id ?: "agent-rahul", newDuty)
                                    val title = if (newDuty) "Shift Active (ON DUTY)" else "Shift Paused (OFF DUTY)"
                                    val desc = if (newDuty) "You are now visible to households for pickup dispatch." else "You are now hidden from household live tracking."
                                    SessionManager.showPopup(title, desc, if (newDuty) PopupType.SUCCESS else PopupType.WARNING)
                                    popupNotice = title to desc
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = EcoEmerald700,
                                checkedTrackColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = Color.Black.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ASSIGNED VEHICLE", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${agentDetails?.vehicleNumber ?: "Vehicle Pending"} · Eco Green Van",
                                color = LeafCoinGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            text = if (isOnDuty) "ON DUTY" else "OFF DUTY",
                            color = if (isOnDuty) EcoEmerald300 else CoralRed,
                            backgroundColor = Color.Black.copy(alpha = 0.35f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ShiftStatItem(label = "Verified Today", value = "142 kg", color = Color.White)
                    ShiftStatItem(label = "Active Queue", value = "${activePickups.size}", color = LeafCoinGold)
                    ShiftStatItem(label = "Pending Queue", value = "${availablePickups.size + storeOrders.size}", color = Color.White)
                    ShiftStatItem(label = "Rating", value = "★ ${String.format(java.util.Locale.US, "%.1f", agentDetails?.averageRating ?: 5.0)}", color = Color.White)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Agent Pages",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { refresh() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .height(148.dp)
                            .clickable { onNavigateToPickups() }
                    ) {
                        Icon(Icons.Default.LocalShipping, null, tint = EcoEmerald500, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${availablePickups.size + activePickups.size + storeOrders.size} Pickups",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Swipe & confirm household & store requests",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }

                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .height(148.dp)
                            .clickable { onNavigateToHistory() }
                    ) {
                        Icon(Icons.Default.Inventory, null, tint = LeafCoinGold, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${godownItems.size} Godown",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Deposit collected waste & view history",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            item {
                LiquidGlassCard(highlightColor = LeafCoinGold) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            EcoCoinIcon(size = 36.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${profile?.leafCoins ?: 0} Coins Earned",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LeafCoinGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "+20 Coins per Pickup • +15 Coins per Delivery",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onNavigateToWallet,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LeafCoinGold),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AccountBalanceWallet, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Agent Wallet • Redeem Cash & Vouchers", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                }
            }

            if (availablePickups.isNotEmpty() || storeOrders.isNotEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier.clickable { onNavigateToPickups() }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live Requests in ${profile?.district ?: "District"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EcoEmerald500,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${availablePickups.size} waste pickups and ${storeOrders.count { it.assignedAgentId == null }} store orders waiting for acceptance.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = EcoEmerald500)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        EcoButton(
                            text = "Open Pickups Queue",
                            icon = Icons.Default.LocalShipping,
                            onClick = onNavigateToPickups
                        )
                    }
            }
            }
        }
    }

    if (popupNotice != null) {
        EcoPopupDialog(
            title = popupNotice!!.first,
            message = popupNotice!!.second,
            onDismiss = { popupNotice = null }
        )
    }
}

// =========================================================================
// PAGE 2: AGENT DOORSTEP PICKUPS & STORE ORDERS (Swipe-to-Accept + Confirm Modal)
// =========================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentPickupsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val agentDetails by SessionManager.agentDetails.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var availablePickups by remember { mutableStateOf<List<PickupRequest>>(emptyList()) }
    var activePickups by remember { mutableStateOf<List<PickupRequest>>(emptyList()) }
    var storeOrders by remember { mutableStateOf<List<MarketplaceOrder>>(emptyList()) }
    var scheduleMap by remember { mutableStateOf<Map<String, Pair<String, String>>>(emptyMap()) }
    var pickupToSchedule by remember { mutableStateOf<PickupRequest?>(null) }
    var selectedCalendarDate by remember {
        mutableStateOf(
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        )
    }
    var calendarMonthOffset by remember { mutableIntStateOf(0) }
    var pickupSectionTab by remember { mutableIntStateOf(0) } // 0=Active, 1=Nearby, 2=P2P Store
    var selectedPickupForWeighing by remember { mutableStateOf<PickupRequest?>(null) }
    var actualScaleWeight by remember { mutableStateOf("") }
    var pickupPendingConfirm by remember { mutableStateOf<PickupRequest?>(null) }
    var pickupToInspectImages by remember { mutableStateOf<PickupRequest?>(null) }
    var pickupToReject by remember { mutableStateOf<PickupRequest?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var verifiedImageRequestIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var orderPendingConfirm by remember { mutableStateOf<MarketplaceOrder?>(null) }
    var popupNotice by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun refresh() {
        scope.launch {
            val zones = agentDetails?.assignedZones ?: listOf("682001", "682030", "676505")
            val dist = profile?.district
            availablePickups = SupabaseClient.getAgentAvailablePickups(zones, dist)
            storeOrders = SupabaseClient.getAgentMarketplaceOrders(profile?.id, dist)
            if (profile != null) {
                scheduleMap = SupabaseClient.getPickupSchedulesMap()
                activePickups = SupabaseClient.getAgentActivePickups(profile!!.id).map { p ->
                    val s = scheduleMap[p.id]
                    if (s != null) p.copy(scheduledDate = s.first, scheduledTimeSlot = s.second) else p
            }
            }
        }
    }

    fun dialUser(userId: String?, knownPhone: String?) {
        val direct = knownPhone?.takeIf { it.isNotBlank() }
        if (direct != null) {
            try {
                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$direct")))
            } catch (_: Exception) {}
            return
        }
        val uid = userId?.takeIf { it.isNotBlank() }
        if (uid == null) {
            SessionManager.showPopup("Phone Unavailable", "Customer phone number is not available for this order.", PopupType.WARNING)
            return
        }
        scope.launch {
            val remotePhone = SupabaseClient.findProfileById(uid)?.mobile?.takeIf { it.isNotBlank() }
            if (remotePhone != null) {
                try {
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$remotePhone")))
                } catch (_: Exception) {}
            } else {
                SessionManager.showPopup("Phone Unavailable", "Customer phone number is not recorded yet.", PopupType.WARNING)
            }
        }
    }

    LaunchedEffect(profile?.id, realtimeTick) {
        refresh()
    }

    LaunchedEffect(profile?.id, activePickups.size) {
        val agentId = profile?.id ?: return@LaunchedEffect
        if (activePickups.isNotEmpty()) {
            val coords = DeviceLocationHelper.getLastKnownCoordinates(context)
            if (coords != null) {
                SupabaseClient.updateAgentLiveLocation(agentId, coords.first, coords.second)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EcoTopAppBar(
            title = "Doorstep Pickups",
            subtitle = "${profile?.district ?: "Malappuram"} Zone • Store & Waste",
            onBack = onBack,
            actions = {
                IconButton(onClick = { refresh() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Separate 3-Tab View Switcher (Active Pickups | Nearby Requests | P2P Store Orders)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Active (${activePickups.size})",
                        "Nearby (${availablePickups.size})",
                        "Store (${storeOrders.size})"
                    ).forEachIndexed { idx, label ->
                        FilterChip(
                            selected = pickupSectionTab == idx,
                            onClick = { pickupSectionTab = idx },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Full Monthly Scheduled Pickups Calendar (Current, Next & Future Months)
            if (pickupSectionTab == 0) {
            item {
                val dateFmt = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US) }
                val monthFmt = remember { java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.US) }
                val monthCal = remember(calendarMonthOffset) {
                    java.util.Calendar.getInstance().apply {
                        set(java.util.Calendar.DAY_OF_MONTH, 1)
                        add(java.util.Calendar.MONTH, calendarMonthOffset)
                    }
                }
                val daysInMonth = monthCal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                val firstDayOfWeek = monthCal.get(java.util.Calendar.DAY_OF_WEEK) - 1 // 0=Sun
                val monthDates = remember(calendarMonthOffset) {
                    (1..daysInMonth).map { day ->
                        val c = (monthCal.clone() as java.util.Calendar).apply { set(java.util.Calendar.DAY_OF_MONTH, day) }
                        day to dateFmt.format(c.time)
                    }
                }
                val scheduledForSelected = activePickups.filter { it.scheduledDate == selectedCalendarDate }
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { calendarMonthOffset -= 1 }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Prev Month", modifier = Modifier.size(18.dp))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = monthFmt.format(monthCal.time),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap any date to view or schedule (5:00 AM alert)",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { calendarMonthOffset += 1 }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next Month", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { wd ->
                            Text(
                                text = wd,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val paddedCells: List<Pair<Int, String>?> = List(firstDayOfWeek) { null } + monthDates
                    paddedCells.chunked(7).forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0 until 7) {
                                val cell = week.getOrNull(i)
                                if (cell == null) {
                                    Spacer(modifier = Modifier.weight(1f).height(32.dp))
                                } else {
                                    val (dayNum, ymd) = cell
                                    val isSelected = ymd == selectedCalendarDate
                                    val countOnDay = activePickups.count { it.scheduledDate == ymd }
                                    Surface(
                                        color = when {
                                            isSelected -> EcoEmerald600
                                            countOnDay > 0 -> EcoEmerald600.copy(alpha = 0.2f)
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedCalendarDate = ymd }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$dayNum",
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected || countOnDay > 0) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (scheduledForSelected.isEmpty()) {
                        Text(
                            text = "No pickups scheduled on $selectedCalendarDate.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        scheduledForSelected.forEach { sp ->
                            Text(
                                text = "• ${sp.user?.fullName ?: "Household"} (${sp.scheduledTimeSlot ?: "09:00 AM"}) — ${sp.pickupAddress}",
                                fontSize = 11.sp,
                                color = EcoEmerald500,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            }

            if (pickupSectionTab == 2) {
            // 1A. Upcycled P2P Store Orders
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "P2P Store Orders (${storeOrders.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${profile?.district ?: "Malappuram"} Zone",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }

            if (storeOrders.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No upcycled store orders in ${profile?.district ?: "your district"} right now.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                items(storeOrders, key = { "order_${it.id}" }, contentType = { "store_order" }) { order ->
                    val needsAcceptance = order.status.lowercase() == "placed" && order.assignedAgentId == null
                    val nextStatusPair = when (order.status.lowercase()) {
                        "accepted" -> "picked_up" to "Mark Picked Up"
                        "picked_up" -> "processing" to "Mark Processing"
                        "processing" -> "shipped" to "Mark Shipped"
                        "shipped" -> "completed" to "Mark Completed ✓"
                        else -> null
                    }
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Order #${order.id.take(8).uppercase()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            StatusBadge(
                                text = order.status.replace("_", " ").uppercase(),
                                color = if (order.status == "completed") EcoEmerald500 else if (needsAcceptance) TechBlue else LeafCoinGold
                            )
                        }
                        if (order.itemsSummary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(order.itemsSummary, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("District: ${order.district ?: profile?.district ?: "Local"} • Deliver To: ${order.deliveryAddress}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        Text("Amount: ₹${order.totalAmount.toInt()} (${order.paymentMethod})", color = EcoEmerald500, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                        if (needsAcceptance) {
                            Spacer(modifier = Modifier.height(10.dp))
                            AnimatedSwipeToAcceptButton(
                                text = if (profile?.kycStatus == "verified") "Swipe to Accept Order" else "KYC Required to Accept",
                                thumbColor = if (profile?.kycStatus == "verified") TechBlue else LeafCoinGold,
                                trackColor = (if (profile?.kycStatus == "verified") TechBlue else LeafCoinGold).copy(alpha = 0.14f),
                                onSwiped = {
                                    if (profile?.kycStatus == "verified") {
                                        orderPendingConfirm = order
                                    } else {
                                        SessionManager.showPopup(
                                            "KYC Verification Required",
                                            "Complete Admin KYC verification in Profile & Account before accepting orders.",
                                            PopupType.WARNING
                                        )
                                    }
                                }
                            )
                        } else if (nextStatusPair != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { dialUser(order.userId, null) },
                                    modifier = Modifier.weight(0.9f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Default.Phone, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Call", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                                EcoButton(
                                    text = nextStatusPair.second,
                                    icon = Icons.Default.LocalShipping,
                                    modifier = Modifier.weight(1.5f),
                                    onClick = {
                                        scope.launch {
                                            SupabaseClient.updateMarketplaceOrderStatus(order.id, nextStatusPair.first, profile, agentDetails)
                                            val msg = "Order #${order.id.take(8).uppercase()} is now ${nextStatusPair.first.replace("_", " ").uppercase()}."
                                            SessionManager.notifyEvent(context, "Order Status Updated!", msg, PopupType.SUCCESS, pushNotification = true)
                                            popupNotice = "Order Status Updated!" to msg
                                            refresh()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            }

            if (pickupSectionTab == 0) {
            // 1B. Active Doorstep Waste Pickups
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Active Waste Pickups (${activePickups.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            if (activePickups.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No active waste pickups assigned yet. Swipe to accept a nearby household request below.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                items(activePickups, key = { "active_${it.id}" }, contentType = { "active_pickup" }) { req ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = req.user?.fullName ?: "Household Pickup",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusBadge(text = req.status.replace("_", " ").uppercase(), color = EcoEmerald500)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = "Address: ${req.pickupAddress}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Est. Weight: ${req.totalEstimatedWeight} kg • Est. ₹${req.totalEstimatedAmount.toInt()}",
                                color = LeafCoinGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val q = Uri.encode(req.pickupAddress)
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$q")))
                                    } catch (_: Exception) {}
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.LocationOn, null, tint = TechBlue, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Google Map", color = TechBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!req.scheduledDate.isNullOrBlank()) {
                            Text(
                                text = "Scheduled: ${req.scheduledDate} (${req.scheduledTimeSlot ?: "09:00 AM"})",
                                color = TechBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        // Uiverse.io Pickup Progress Stepper (Assigned -> On the Way -> At Doorstep)
                        val progressKeys = listOf("agent_assigned", "on_the_way", "at_doorstep")
                        val normalizedStatus = if (req.status == "in_transit") "on_the_way" else req.status
                        val activeStepIdx = progressKeys.indexOf(normalizedStatus).let { if (it == -1) 0 else it }
                        val stepperItems = listOf(
                            UiverseStepItem(
                                title = "Pickup Assigned",
                                statusLabel = if (activeStepIdx > 0) "Completed" else "In Progress",
                                timeLabel = "Agent ${profile?.fullName ?: "Assigned"}"
                            ),
                            UiverseStepItem(
                                title = "On the Way",
                                statusLabel = when {
                                    activeStepIdx > 1 -> "Completed"
                                    activeStepIdx == 1 -> "In Progress"
                                    else -> "Pending"
                                },
                                timeLabel = "En route to ${req.pickupAddress.take(28)}"
                            ),
                            UiverseStepItem(
                                title = "At Doorstep",
                                statusLabel = if (activeStepIdx == 2) "In Progress" else "Pending",
                                timeLabel = "Ready for certified scale weighing"
                            )
                        )
                        UiverseProgressStepper(
                            steps = stepperItems,
                            currentStepIndex = activeStepIdx,
                            onSelectStep = { idx ->
                                val targetKey = progressKeys[idx]
                                if (req.status != targetKey) {
                                    scope.launch {
                                        SupabaseClient.updatePickupProgress(req.id, targetKey)
                                        SessionManager.showPopup(
                                            "Progress Updated",
                                            "Pickup status changed to ${stepperItems[idx].title}.",
                                            PopupType.INFO
                                        )
                                        refresh()
                                    }
                                }
                            },
                            onPrevious = {
                                if (activeStepIdx > 0) {
                                    val prevKey = progressKeys[activeStepIdx - 1]
                                    scope.launch {
                                        SupabaseClient.updatePickupProgress(req.id, prevKey)
                                        refresh()
                                    }
                                }
                            },
                            onNext = {
                                if (activeStepIdx < progressKeys.lastIndex) {
                                    val nextKey = progressKeys[activeStepIdx + 1]
                                    scope.launch {
                                        SupabaseClient.updatePickupProgress(req.id, nextKey)
                                        SessionManager.showPopup(
                                            "Progress Updated",
                                            if (nextKey == "at_doorstep") "Citizen notified you are at the doorstep." else "Citizen notified you are on the way.",
                                            PopupType.INFO
                                        )
                                        refresh()
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { dialUser(req.userId, req.user?.mobile) },
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Phone, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call User", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                            if (req.status == "agent_assigned" || req.status == "on_the_way") {
                                val nextStatus = if (req.status == "agent_assigned") "on_the_way" else "at_doorstep"
                                val nextLabel = if (req.status == "agent_assigned") "Start En Route" else "At Doorstep"
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            SupabaseClient.updatePickupProgress(req.id, nextStatus)
                                            SessionManager.showPopup(
                                                "Progress Updated",
                                                if (nextStatus == "at_doorstep") "Citizen notified you are at the doorstep." else "Citizen notified you are on the way.",
                                                PopupType.INFO
                                            )
                                            refresh()
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(nextLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { pickupToSchedule = req },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Schedule Date", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            EcoButton(
                                text = "Weigh & Complete",
                                icon = Icons.Default.Balance,
                                modifier = Modifier.weight(1.3f).height(48.dp),
                                onClick = {
                                    selectedPickupForWeighing = req
                                    actualScaleWeight = "${req.totalEstimatedWeight}"
                                }
                            )
                        }
                    }
                }
            }

            }

            if (pickupSectionTab == 1) {
            // 1C. Nearby Household Requests (Swipe to Accept)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nearby Pickup Requests (${availablePickups.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${profile?.district ?: "Malappuram"} Zone",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }

            if (availablePickups.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "All household pickups in your zone are currently assigned.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                items(availablePickups, key = { "avail_${it.id}" }, contentType = { "available_pickup" }) { req ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Est. ₹${req.totalEstimatedAmount.toInt()}",
                                style = MaterialTheme.typography.titleMedium,
                                color = EcoEmerald500,
                                fontWeight = FontWeight.Bold
                            )
                            StatusBadge(text = "${req.totalEstimatedWeight} kg", color = TechBlue)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (req.user != null) {
                            Text(text = "Citizen: ${req.user.fullName} (${req.user.mobile})", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(text = "Pickup Location: ${req.pickupAddress}", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                        Text(text = "District: ${req.district ?: profile?.district ?: "Local"} • Pincode: ${req.pincode}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)

                        val scanImgs = remember(req.id, req.scannedImages, req.imageUrl) {
                            (req.scannedImages + listOfNotNull(req.imageUrl)).filter { it.isNotBlank() }.distinct()
                        }
                        val isImageVerified = req.id in verifiedImageRequestIds

                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isImageVerified) EcoEmerald500.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pickupToInspectImages = req }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (scanImgs.isNotEmpty()) {
                                    val firstImg = scanImgs.first()
                                    val thumbBmp = remember(firstImg) {
                                        if (firstImg.startsWith("data:image/") && firstImg.contains("base64,")) {
                                            try {
                                                val b = android.util.Base64.decode(firstImg.substringAfter("base64,"), android.util.Base64.DEFAULT)
                                                android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
                                            } catch (_: Exception) { null }
                                        } else null
                                    }
                                    if (thumbBmp != null) {
                                        androidx.compose.foundation.Image(
                                            bitmap = thumbBmp,
                                            contentDescription = "AI Scanned Waste",
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.Black.copy(alpha = 0.2f)),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        AsyncImage(
                                            model = firstImg,
                                            contentDescription = "AI Scanned Waste",
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.Black.copy(alpha = 0.2f)),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(TechBlue.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, null, tint = TechBlue, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (scanImgs.isNotEmpty()) "AI Scanned Waste (${scanImgs.size} photo${if (scanImgs.size > 1) "s" else ""})" else "AI Waste Scan",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isImageVerified) "Verified by you ✓ • Tap to view/download" else "Tap to view, download & verify before accepting",
                                        fontSize = 10.sp,
                                        color = if (isImageVerified) EcoEmerald500 else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.OpenInFull, null, tint = EcoEmerald500, modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnimatedSwipeToAcceptButton(
                                text = when {
                                    profile?.kycStatus != "verified" -> "KYC Required to Accept"
                                    scanImgs.isNotEmpty() && !isImageVerified -> "Verify Scan & Accept Pickup"
                                    else -> "Swipe to Accept Pickup"
                                },
                                thumbColor = if (profile?.kycStatus == "verified") EcoEmerald600 else LeafCoinGold,
                                trackColor = (if (profile?.kycStatus == "verified") EcoEmerald600 else LeafCoinGold).copy(alpha = 0.14f),
                                onSwiped = {
                                    if (profile?.kycStatus != "verified") {
                                        SessionManager.showPopup(
                                            "KYC Verification Required",
                                            "Complete Admin KYC verification in Profile & Account before accepting pickup requests.",
                                            PopupType.WARNING
                                        )
                                    } else if (scanImgs.isNotEmpty() && !isImageVerified) {
                                        pickupToInspectImages = req
                                    } else {
                                        pickupPendingConfirm = req
                                    }
                                }
                            )
                            OutlinedButton(
                                onClick = {
                                    rejectReason = ""
                                    pickupToReject = req
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralRed),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CoralRed.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(42.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Close, null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reject Pickup Request", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
            }
        }
    }

    // Schedule Date Modal for Waste Pickup (with DatePicker, TimePicker & 5:00 AM morning reminder)
    if (pickupToSchedule != null) {
        val targetReq = pickupToSchedule!!
        val dateFmt = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US) }
        val dayChoices = remember {
            (0..5).map { offset ->
                val cal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, offset) }
                dateFmt.format(cal.time)
            }
        }
        var chosenDate by remember(targetReq.id) { mutableStateOf(targetReq.scheduledDate ?: dayChoices.first()) }
        var chosenSlot by remember(targetReq.id) { mutableStateOf(targetReq.scheduledTimeSlot ?: "09:00 AM") }
        var showDatePicker by remember { mutableStateOf(false) }
        var showTimePicker by remember { mutableStateOf(false) }

        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = runCatching {
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.parse(chosenDate)?.time
            }.getOrNull() ?: System.currentTimeMillis()
        )
        val timePickerState = rememberTimePickerState(
            initialHour = 9,
            initialMinute = 0,
            is24Hour = false
        )

        AlertDialog(
            onDismissRequest = { pickupToSchedule = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Schedule Pickup Date & Time", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choose any pickup date and exact time. A 5:00 AM morning reminder will be scheduled for the user.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Date Picker Trigger + Selected Date Display
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp), tint = EcoEmerald500)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Date: $chosenDate (Tap to Pick Date)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    // Quick Date Chips
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        dayChoices.chunked(3).forEach { rowDates ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowDates.forEach { d ->
                                    FilterChip(
                                        selected = chosenDate == d,
                                        onClick = { chosenDate = d },
                                        label = { Text(d.substring(5), fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }

                    // Time Picker Trigger + Selected Time Display
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp), tint = TechBlue)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Time: $chosenSlot (Tap to Pick Time)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    // Quick Time Slot Chips
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("09:00 AM", "02:00 PM", "05:00 PM").forEach { slot ->
                            FilterChip(
                                selected = chosenSlot == slot,
                                onClick = { chosenSlot = slot },
                                label = { Text(slot, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        pickupToSchedule = null
                        scope.launch {
                            SupabaseClient.updatePickupSchedule(targetReq.id, chosenDate, chosenSlot)
                            PickupReminderReceiver.scheduleMorning5AmReminder(
                                context = context,
                                requestId = targetReq.id,
                                scheduledDateYmd = chosenDate,
                                timeSlot = chosenSlot,
                                address = targetReq.pickupAddress
                            )
                            selectedCalendarDate = chosenDate
                            SessionManager.showPopup("Pickup Scheduled ✓", "Scheduled for $chosenDate ($chosenSlot). 5:00 AM reminder set!", PopupType.SUCCESS)
                            refresh()
                        }
                    }
                ) {
                    Text("Save Schedule", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickupToSchedule = null }) { Text("Cancel") }
            }
        )

        if (showDatePicker) {
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val utcFmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
                                timeZone = java.util.TimeZone.getTimeZone("UTC")
                            }
                            chosenDate = utcFmt.format(java.util.Date(millis))
                        }
                        showDatePicker = false
                    }) {
                        Text("OK", fontWeight = FontWeight.Bold, color = EcoEmerald500)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        if (showTimePicker) {
            AlertDialog(
                onDismissRequest = { showTimePicker = false },
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text("Select Pickup Time", fontWeight = FontWeight.Bold) },
                text = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TimePicker(state = timePickerState)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val h24 = timePickerState.hour
                        val min = timePickerState.minute
                        val amPm = if (h24 < 12) "AM" else "PM"
                        val h12 = when {
                            h24 == 0 -> 12
                            h24 > 12 -> h24 - 12
                            else -> h24
                        }
                        chosenSlot = String.format(java.util.Locale.US, "%02d:%02d %s", h12, min, amPm)
                        showTimePicker = false
                    }) {
                        Text("OK", fontWeight = FontWeight.Bold, color = EcoEmerald500)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
                }
            )
        }
    }

    // AI Scanned Waste Image Viewer & Verify Modal
    if (pickupToInspectImages != null) {
        val req = pickupToInspectImages!!
        val imgs = (req.scannedImages + listOfNotNull(req.imageUrl)).filter { it.isNotBlank() }.distinct()
        ScannedWasteImageViewerDialog(
            images = imgs,
            citizenName = req.user?.fullName ?: "Household User",
            pickupSummary = "${req.totalEstimatedWeight} kg • Est. ₹${req.totalEstimatedAmount.toInt()}",
            onDismiss = { pickupToInspectImages = null },
            onVerifyAndAccept = {
                verifiedImageRequestIds = verifiedImageRequestIds + req.id
                pickupToInspectImages = null
                if (profile?.kycStatus == "verified") {
                    pickupPendingConfirm = req
                } else {
                    SessionManager.showPopup(
                        "KYC Verification Required",
                        "Image verified. Complete Admin KYC verification in Profile & Account before accepting.",
                        PopupType.WARNING
                    )
                }
            },
            onReject = {
                pickupToInspectImages = null
                rejectReason = ""
                pickupToReject = req
            }
        )
    }

    // Reject Pickup Request Modal
    if (pickupToReject != null) {
        val req = pickupToReject!!
        val quickReasons = listOf(
            "Unclear / invalid waste photo",
            "Non-recyclable items",
            "Weight estimate mismatch",
            "Outside pickup zone"
        )
        AlertDialog(
            onDismissRequest = { pickupToReject = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = { Icon(Icons.Default.Cancel, null, tint = CoralRed, modifier = Modifier.size(30.dp)) },
            title = { Text("Reject Pickup Request", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Select or enter a reason for rejecting ${req.user?.fullName ?: "this user"}'s pickup request:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    quickReasons.forEach { preset ->
                        Surface(
                            color = if (rejectReason == preset) CoralRed.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (rejectReason == preset) CoralRed else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { rejectReason = preset }
                        ) {
                            Text(
                                text = preset,
                                fontSize = 12.sp,
                                color = if (rejectReason == preset) CoralRed else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (rejectReason == preset) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Custom reason (optional)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed),
                    onClick = {
                        val finalReason = rejectReason.trim().ifBlank { "Waste image/items did not pass agent verification." }
                        pickupToReject = null
                        scope.launch {
                            val agentId = profile?.id ?: return@launch
                            SupabaseClient.rejectPickup(req.id, agentId, finalReason)
                            SessionManager.notifyEvent(
                                context = context,
                                title = "Pickup Request Rejected",
                                message = "Rejected request from ${req.user?.fullName ?: "citizen"}: $finalReason",
                                type = PopupType.WARNING,
                                pushNotification = false
                            )
                            refresh()
                        }
                    }
                ) {
                    Text("Confirm Reject", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickupToReject = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Confirmation Modal for Waste Pickup Accept
    if (pickupPendingConfirm != null) {
        val req = pickupPendingConfirm!!
        AlertDialog(
            onDismissRequest = { pickupPendingConfirm = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(Icons.Default.LocalShipping, null, tint = EcoEmerald500, modifier = Modifier.size(32.dp))
            },
            title = { Text("Confirm Pickup Acceptance", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Accept this household waste pickup request?", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text("Citizen: ${req.user?.fullName ?: "Household User"}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Address: ${req.pickupAddress}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Estimate: ${req.totalEstimatedWeight} kg • ₹${req.totalEstimatedAmount.toInt()}", fontSize = 12.sp, color = EcoEmerald500, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        pickupPendingConfirm = null
                        scope.launch {
                            val agentProf = profile ?: return@launch
                            SupabaseClient.acceptPickup(req.id, agentProf, agentDetails)
                            SessionManager.notifyEvent(
                                context = context,
                                title = "Pickup Accepted!",
                                message = "Assigned to ${agentProf.fullName} (${agentDetails?.vehicleNumber ?: "Verified Van"}).",
                                type = PopupType.SUCCESS,
                                pushNotification = true
                            )
                            popupNotice = "Pickup Accepted!" to "Added to your active pickups list. Citizen can now see your live details."
                            refresh()
                        }
                    }
                ) {
                    Text("Confirm & Accept", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickupPendingConfirm = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Confirmation Modal for Store Order Accept
    if (orderPendingConfirm != null) {
        val order = orderPendingConfirm!!
        AlertDialog(
            onDismissRequest = { orderPendingConfirm = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(Icons.Default.ShoppingBag, null, tint = TechBlue, modifier = Modifier.size(32.dp))
            },
            title = { Text("Confirm Order Acceptance", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Accept Order #${order.id.take(8).uppercase()}?", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    if (order.itemsSummary.isNotBlank()) {
                        Text(order.itemsSummary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Deliver To: ${order.deliveryAddress}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("COD Collect: ₹${order.totalAmount.toInt()}", fontSize = 12.sp, color = EcoEmerald500, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    onClick = {
                        orderPendingConfirm = null
                        scope.launch {
                            val agentProf = profile ?: return@launch
                            SupabaseClient.acceptMarketplaceOrder(order.id, agentProf, agentDetails)
                            val msg = "Accepted Order #${order.id.take(8).uppercase()}! Buyer can now see your live status & details."
                            SessionManager.notifyEvent(context, "Order Accepted ✓", msg, PopupType.SUCCESS, pushNotification = true)
                            popupNotice = "Order Accepted ✓" to msg
                            refresh()
                        }
                    }
                ) {
                    Text("Confirm & Accept", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { orderPendingConfirm = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Spot Scale Weighing & Doorstep Payout Dialog
    if (selectedPickupForWeighing != null) {
        val req = selectedPickupForWeighing!!
        AlertDialog(
            onDismissRequest = { selectedPickupForWeighing = null },
            title = { Text("Doorstep Precision Scale Weighing", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Enter actual weight measured on your certified portable scale:",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = actualScaleWeight,
                        onValueChange = { actualScaleWeight = it },
                        label = { Text("Actual Scale Weight (kg)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val weightDouble = actualScaleWeight.toDoubleOrNull() ?: req.totalEstimatedWeight
                    val calculatedAmount = weightDouble * 18.0
                    Text(
                        text = "Calculated Payout: ₹${String.format(java.util.Locale.US, "%.2f", calculatedAmount)} (Rate: ₹18.00/kg)",
                        color = LeafCoinGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val weight = actualScaleWeight.toDoubleOrNull() ?: req.totalEstimatedWeight
                            val finalAmount = weight * 18.0
                            SupabaseClient.completePickupAndPayCash(req, profile?.id ?: "agent", weight, finalAmount)
                            val msg = "₹${String.format(java.util.Locale.US, "%.2f", finalAmount)} credited to household."
                            SessionManager.notifyEvent(context, "Weighing Complete!", msg, PopupType.SUCCESS, pushNotification = true)
                            popupNotice = "Weighing Complete!" to msg
                            selectedPickupForWeighing = null
                            refresh()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600)
                ) {
                    Text("Confirm Scale & Payout", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPickupForWeighing = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (popupNotice != null) {
        EcoPopupDialog(
            title = popupNotice!!.first,
            message = popupNotice!!.second,
            onDismiss = { popupNotice = null }
        )
    }
}

// =========================================================================
// PAGE 3: AGENT HISTORY & GODOWN ENTRY GATE (Real Route: agent_history)
// =========================================================================
@Composable
fun AgentHistoryScreen(onBack: () -> Unit) {
    val profile by SessionManager.currentProfile.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var godownItems by remember { mutableStateOf<List<GodownInventoryItem>>(emptyList()) }
    var completedPickups by remember { mutableStateOf<List<PickupRequest>>(emptyList()) }
    var popupNotice by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun refresh() {
        scope.launch {
            if (profile != null) {
                godownItems = SupabaseClient.getGodownStockForAgent(profile!!.id)
                completedPickups = SupabaseClient.getAgentCompletedPickups(profile!!.id)
            }
        }
    }

    LaunchedEffect(profile?.id, realtimeTick) {
        refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EcoTopAppBar(
            title = "History & Godown",
            subtitle = "Unload & verify collected batches",
            onBack = onBack,
            actions = {
                IconButton(onClick = { refresh() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Godown Stock", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (completedPickups.isNotEmpty()) {
                item {
                    Text(
                        text = "Completed Doorstep Pickups (${completedPickups.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(completedPickups, key = { "hist_${it.id}" }) { cp ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cp.user?.fullName ?: "Household Pickup", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(cp.pickupAddress, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "Verified: ${cp.actualVerifiedWeight ?: cp.totalEstimatedWeight} kg • Paid ₹${(cp.finalCashAmount ?: cp.totalEstimatedAmount).toInt()}",
                                    fontSize = 12.sp,
                                    color = EcoEmerald500,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            StatusBadge(text = "COMPLETED ✓", color = EcoEmerald500)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Godown Batches (${godownItems.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (godownItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Warehouse,
                        title = "No Godown Batches Yet",
                        subtitle = "Complete doorstep pickups to deposit weighed recyclables into the central godown."
                    )
                }
            } else {
                items(godownItems, key = { it.id }, contentType = { "godown_item" }) { item ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val catTitle = item.categoryId.replace("_", " ").uppercase()
                                Text(text = catTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                Text(text = "Weight: ${item.verifiedWeightKg} kg · Status: ${item.status.uppercase()}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            }

                            if (item.status == "pending_acceptance") {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            SupabaseClient.acceptToGodownStock(item.id)
                                            val msg = "Accepted ${item.verifiedWeightKg} kg into Central Godown!"
                                            SessionManager.showPopup("Deposited to Godown!", msg, PopupType.SUCCESS)
                                            popupNotice = "Deposited to Godown!" to msg
                                            refresh()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Accept Stock", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                StatusBadge(text = "IN GODOWN STOCK", color = EcoEmerald500)
                            }
                        }
                    }
            }
            }
        }
    }

    if (popupNotice != null) {
        EcoPopupDialog(
            title = popupNotice!!.first,
            message = popupNotice!!.second,
            onDismiss = { popupNotice = null }
        )
    }
}

@Composable
private fun ShiftStatItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, maxLines = 1)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
