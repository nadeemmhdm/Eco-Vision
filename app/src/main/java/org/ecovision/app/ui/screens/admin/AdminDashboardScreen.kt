package org.ecovision.app.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.util.UUID

// =========================================================================
// PAGE 1: ADMIN HOME & KYC VERIFICATION DESK
// =========================================================================
@Composable
fun AdminDashboardScreen(
    onNavigateToUsers: () -> Unit = {},
    onNavigateToVouchers: () -> Unit = {},
    onNavigateToPayouts: () -> Unit = {},
    onNavigateToAlertsSystem: () -> Unit = {},
    onNavigateToSubscriptions: () -> Unit = {},
    onNavigateToIssueReports: () -> Unit = {}
) {
    val settings by SessionManager.platformSettings.collectAsState()
    val currentAdmin by SessionManager.currentProfile.collectAsState()
    val unreadNotifCount by SessionManager.unreadNotificationCount.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var profiles by remember { mutableStateOf<List<Profile>>(emptyList()) }
    var vouchers by remember { mutableStateOf<List<EcoVoucher>>(emptyList()) }
    var cashRedemptions by remember { mutableStateOf<List<CashRedemption>>(emptyList()) }
    var voucherRedemptions by remember { mutableStateOf<List<VoucherRedemption>>(emptyList()) }
    var pendingBulkOrders by remember { mutableStateOf<List<BulkOrder>>(emptyList()) }
    var allPickups by remember { mutableStateOf<List<PickupRequest>>(emptyList()) }
    var allOrders by remember { mutableStateOf<List<MarketplaceOrder>>(emptyList()) }
    var selectedAgentForProfile by remember { mutableStateOf<Profile?>(null) }
    var selectedAgentDetailsForProfile by remember { mutableStateOf<AgentDetails?>(null) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var monthlyRewardCredited by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }

    var kycSearchQuery by remember { mutableStateOf("") }
    var kycFilter by remember { mutableStateOf("pending") }

    var proofProfileToView by remember { mutableStateOf<Profile?>(null) }
    var showRejectKycDialog by remember { mutableStateOf(false) }
    var userToReject by remember { mutableStateOf<Profile?>(null) }
    var selectedRejectionReason by remember { mutableStateOf("Proof image is blurry or low quality") }
    var customRejectionReason by remember { mutableStateOf("") }

    fun refresh(showLoader: Boolean = true) {
        scope.launch {
            if (showLoader) isRefreshing = true
            coroutineScope {
                val pDef = async { SupabaseClient.getAllProfiles() }
                val vDef = async { SupabaseClient.getVouchers() }
                val cDef = async { SupabaseClient.getCashRedemptions() }
                val vrDef = async { SupabaseClient.getVoucherRedemptions() }
                val boDef = async { SupabaseClient.getAllBulkOrders() }
                val pkDef = async { SupabaseClient.getAllPickupsForAdmin() }
                val moDef = async { SupabaseClient.getAllMarketplaceOrders() }
                profiles = pDef.await()
                vouchers = vDef.await()
                cashRedemptions = cDef.await()
                voucherRedemptions = vrDef.await()
                pendingBulkOrders = boDef.await().filter { it.status == "pending_admin" }
                allPickups = pkDef.await()
                allOrders = moDef.await()
            }
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { refresh(showLoader = true) }
    LaunchedEffect(realtimeTick) {
        if (realtimeTick > 0L) refresh(showLoader = false)
    }

    val pendingKycProfiles = profiles.filter {
        it.kycStatus != "verified" &&
            (!it.kycDocumentNumber.isNullOrBlank() || !it.kycDocumentUrl.isNullOrBlank())
    }
    val pendingCashCount = cashRedemptions.count { it.status == "waitlist" || it.status == "pending" }
    val pendingVoucherCount = voucherRedemptions.count { it.status == "waitlist" || it.status == "pending" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Super Admin Hero Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF0F172A), Color(0xFF064E3B), Color(0xFF047857))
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
                            text = "Super Admin Hub",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "KYC Governance, Users & System Control",
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NotificationBellButton(
                            unreadCount = unreadNotifCount,
                            onClick = { SessionManager.openNotificationsInbox() }
                        )
                        IconButton(
                            onClick = { refresh(showLoader = true) },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Admin Data",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        StatusBadge(
                            text = if (settings.maintenanceMode) "MAINTENANCE" else "LIVE",
                            color = if (settings.maintenanceMode) CoralRed else EcoEmerald300,
                            backgroundColor = Color.Black.copy(alpha = 0.35f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminHeroKpiTile(
                        label = "PENDING KYC",
                        value = "${pendingKycProfiles.size}",
                        valueColor = LeafCoinGold,
                        isHighlighted = true,
                        modifier = Modifier.weight(1f),
                        onClick = {}
                    )
                    AdminHeroKpiTile(
                        label = "TOTAL USERS",
                        value = "${profiles.size}",
                        valueColor = Color.White,
                        isHighlighted = false,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToUsers
                    )
                    AdminHeroKpiTile(
                        label = "CASH QUEUE",
                        value = "$pendingCashCount",
                        valueColor = EcoEmerald300,
                        isHighlighted = false,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToPayouts
                    )
                    AdminHeroKpiTile(
                        label = "VOUCHERS",
                        value = "$pendingVoucherCount",
                        valueColor = Color(0xFF93C5FD),
                        isHighlighted = false,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToVouchers
                    )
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
            // Real-Page Navigation Quick Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Admin Console Pages",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminPageShortcutCard(
                            title = "Subscriptions",
                            subtitle = "Plans, Pricing & Promos",
                            icon = Icons.Default.WorkspacePremium,
                            accent = LeafCoinGold,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToSubscriptions
                        )
                        AdminPageShortcutCard(
                            title = "Issue Reports",
                            subtitle = "Shake Bug Reports",
                            icon = Icons.Default.BugReport,
                            accent = CoralRed,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToIssueReports
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminPageShortcutCard(
                            title = "Users & Passwords",
                            subtitle = "${profiles.size} accounts",
                            icon = Icons.Default.People,
                            accent = TechBlue,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToUsers
                        )
                        AdminPageShortcutCard(
                            title = "Vouchers & Store",
                            subtitle = "${vouchers.size} cards · $pendingVoucherCount queue",
                            icon = Icons.Default.CardGiftcard,
                            accent = LeafCoinGold,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToVouchers
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminPageShortcutCard(
                            title = "Cash Payouts",
                            subtitle = "$pendingCashCount UPI pending",
                            icon = Icons.Default.Payments,
                            accent = EcoEmerald500,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToPayouts
                        )
                        AdminPageShortcutCard(
                            title = "Alerts & System",
                            subtitle = if (settings.maintenanceMode) "Maintenance ON" else "Maintenance OFF",
                            icon = Icons.Default.Tune,
                            accent = if (settings.maintenanceMode) CoralRed else Color(0xFFA855F7),
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToAlertsSystem
                        )
                    }
                }
            }

            if (statusMessage != null) {
                item {
                    Surface(
                        color = EcoEmerald600.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = statusMessage!!,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { statusMessage = null }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            if (isRefreshing) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = EcoEmerald500
                    )
                }
            }

            // Monthly Agent Leaderboard & Agent Profile Viewer (+1,000 Coins Month-End Auto-Reward)
            item {
                val monthCal = remember(monthOffset) {
                    java.util.Calendar.getInstance().apply { add(java.util.Calendar.MONTH, monthOffset) }
                }
                val selectedMonthKey = remember(monthOffset) {
                    java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(monthCal.time)
                }
                val selectedMonthLabel = remember(monthOffset) {
                    java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.US).format(monthCal.time)
                }
                val nowCal = remember { java.util.Calendar.getInstance() }
                val isMonthEndOrPast = monthOffset < 0 ||
                    nowCal.get(java.util.Calendar.DAY_OF_MONTH) == nowCal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)

                val agentProfiles = profiles.filter { it.role == "agent" }
                val rankedAgents = remember(agentProfiles, allPickups, allOrders, selectedMonthKey) {
                    agentProfiles.map { ag ->
                        val pickupCount = allPickups.count { p ->
                            p.agentId == ag.id &&
                                p.status in listOf("agent_assigned", "on_the_way", "in_transit", "at_doorstep", "spot_weighed", "completed") &&
                                (p.assignedAt?.startsWith(selectedMonthKey) == true ||
                                    p.completedAt?.startsWith(selectedMonthKey) == true ||
                                    p.createdAt?.startsWith(selectedMonthKey) == true)
                        }
                        val deliveryCount = allOrders.count { o ->
                            o.assignedAgentId == ag.id &&
                                o.status !in listOf("cancelled", "pending") &&
                                o.createdAt?.startsWith(selectedMonthKey) == true
                        }
                        Triple(ag, pickupCount, deliveryCount)
                    }.sortedByDescending { it.second + it.third }
                }
                val topAgent = rankedAgents.firstOrNull()

                LaunchedEffect(selectedMonthKey, topAgent?.first?.id, isMonthEndOrPast, rankedAgents.size) {
                    monthlyRewardCredited = SupabaseClient.isMonthlyAgentRewardCredited(selectedMonthKey)
                    if (!monthlyRewardCredited && isMonthEndOrPast && topAgent != null && (topAgent.second + topAgent.third) > 0) {
                        val awarded = SupabaseClient.awardMonthlyTopAgentIfEligible(
                            monthKey = selectedMonthKey,
                            topAgentId = topAgent.first.id,
                            topAgentName = topAgent.first.fullName,
                            totalAccepted = topAgent.second + topAgent.third
                        )
                        if (awarded) {
                            monthlyRewardCredited = true
                            SessionManager.showPopup(
                                "Month-End 1,000 Coins Awarded ✓",
                                "${topAgent.first.fullName} led $selectedMonthLabel with ${topAgent.second + topAgent.third} pickups/deliveries and received 1,000 Coins!",
                                PopupType.SUCCESS
                            )
                        }
                    }
                }

                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Monthly Agent Leaderboard", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("$selectedMonthLabel • Top agent gets 1,000 Coins at month end", fontSize = 11.sp, color = LeafCoinGold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { monthOffset -= 1 },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) { Text("Prev", fontSize = 11.sp) }
                            if (monthOffset < 0) {
                                OutlinedButton(
                                    onClick = { monthOffset += 1 },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) { Text("Next", fontSize = 11.sp) }
                            }
                        }
                    }

                    if (monthlyRewardCredited && topAgent != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusBadge(text = "1,000 COINS CREDITED TO ${topAgent.first.fullName.uppercase()} ✓", color = EcoEmerald500)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (rankedAgents.isEmpty()) {
                        Text("No agent accounts registered yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rankedAgents.forEachIndexed { idx, (ag, pCount, dCount) ->
                                val total = pCount + dCount
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (idx == 0 && total > 0) LeafCoinGold.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedAgentForProfile = ag
                                            scope.launch {
                                                selectedAgentDetailsForProfile = SupabaseClient.getAgentDetails(ag.id, forceRefresh = true)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Surface(
                                                color = if (idx == 0) LeafCoinGold else EcoEmerald600.copy(alpha = 0.16f),
                                                shape = CircleShape,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "#${idx + 1}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (idx == 0) Color.Black else EcoEmerald500
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(ag.fullName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                                Text(
                                                    text = "${ag.district ?: "Local"} • ${ag.leafCoins} Coins • $pCount Pickups + $dCount Deliveries",
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("$total", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = EcoEmerald500)
                                            Text("View Profile", fontSize = 10.sp, color = TechBlue, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (pendingBulkOrders.isNotEmpty()) {
                item {
                    Text(
                        text = "Pending Company Godown Orders (${pendingBulkOrders.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(pendingBulkOrders, key = { "bo_${it.id}" }) { ord ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ord.categoryId.replace("_", " ").uppercase()} • ${String.format(java.util.Locale.US, "%.1f", ord.totalWeightKg)} kg",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Manifest #${ord.manifestNumber} • ₹${ord.totalAmount.toInt()}",
                                    fontSize = 11.sp,
                                    color = LeafCoinGold
                                )
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        SupabaseClient.adminAcceptBulkOrder(ord)
                                        SessionManager.showPopup("Order Accepted ✓", "Godown stock decreased by ${ord.totalWeightKg} kg.", PopupType.SUCCESS)
                                        refresh(showLoader = false)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Accept ✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Identity Verification Desk (KYC)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "Identity Verification Desk",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${pendingKycProfiles.size} accounts awaiting approval. Review proof and approve instantly.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = kycSearchQuery,
                        onValueChange = { kycSearchQuery = it },
                        placeholder = { Text("Search name, username, mobile, or district...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        trailingIcon = {
                            if (kycSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { kycSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val kycOptions = listOf(
                            "pending" to "Needs Approval (${pendingKycProfiles.size})",
                            "verified" to "Approved (${profiles.count { it.kycStatus == "verified" }})",
                            "all" to "All (${profiles.size})"
                        )
                        for ((k, label) in kycOptions) {
                            val isSel = kycFilter == k
                            Surface(
                                color = if (isSel) EcoEmerald600 else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSel) EcoEmerald500 else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.clickable { kycFilter = k }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            val baseKycList = when (kycFilter) {
                "pending" -> pendingKycProfiles
                "verified" -> profiles.filter { it.kycStatus == "verified" }
                else -> profiles
            }
            val targetKycList = if (kycSearchQuery.isBlank()) baseKycList else {
                baseKycList.filter {
                    it.fullName.contains(kycSearchQuery, ignoreCase = true) ||
                        (it.username?.contains(kycSearchQuery, ignoreCase = true) == true) ||
                        it.mobile.contains(kycSearchQuery, ignoreCase = true) ||
                        (it.district?.contains(kycSearchQuery, ignoreCase = true) == true)
                }
            }

            if (targetKycList.isEmpty()) {
                item {
                    LiquidGlassCard {
                        Text(
                            text = if (kycSearchQuery.isNotBlank()) "No KYC profiles match \"$kycSearchQuery\"." else "All verification requests have been processed!",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            } else {
                items(targetKycList, key = { it.id }) { p ->
                    LiquidGlassCard(
                        highlightColor = if (p.kycStatus == "verified") EcoEmerald500 else LeafCoinGold
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(EcoEmerald600.copy(alpha = 0.16f))
                                        .border(1.dp, EcoEmerald500, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = p.fullName.take(1).uppercase(),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = p.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${p.username ?: p.mobile.takeLast(4)} • ${p.mobile}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                StatusBadge(text = p.role.uppercase(), color = TechBlue)
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusBadge(
                                    text = p.kycStatus.uppercase(),
                                    color = when (p.kycStatus) {
                                        "verified" -> EcoEmerald600
                                        "rejected" -> CoralRed
                                        else -> LeafCoinGold
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ID: ${p.kycDocumentType?.uppercase() ?: "GOVERNMENT ID"} • ${p.kycDocumentNumber ?: "DOC-SUBMITTED"}",
                                        color = TechBlue,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "District: ${p.district ?: "Malappuram"}, Kerala",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { proofProfileToView = p },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("View Proof", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        SupabaseClient.updateUserStatus(p.id, "verified")
                                        val msg = "Approved & Verified KYC for ${p.fullName}"
                                        statusMessage = msg
                                        SessionManager.notifyEvent(context, "KYC Approved ✓", msg, PopupType.SUCCESS, pushNotification = true)
                                        refresh(showLoader = false)
                                    }
                                },
                                modifier = Modifier.weight(1.3f).height(42.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (p.kycStatus == "verified") "Re-Approve ✓" else "Accept ✓",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Button(
                                onClick = {
                                    userToReject = p
                                    selectedRejectionReason = "Proof image is blurry or low quality"
                                    customRejectionReason = ""
                                    showRejectKycDialog = true
                                },
                                modifier = Modifier.weight(1f).height(42.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CoralRed.copy(alpha = 0.14f)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Cancel, null, tint = CoralRed, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reject", color = CoralRed, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }

                            if (p.id != currentAdmin?.id && p.role != "admin") {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val next = if (p.accountStatus == "blocked") "active" else "blocked"
                                            SupabaseClient.updateUserStatus(p.id, next)
                                            statusMessage = if (next == "blocked") "Blocked account for ${p.fullName}." else "Unblocked ${p.fullName}."
                                            refresh(showLoader = false)
                                        }
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    BoxIcon(
                                        icon = Icons.Default.Block,
                                        contentDescription = "Toggle Block",
                                        boxColor = CoralRed.copy(alpha = 0.15f),
                                        iconColor = CoralRed,
                                        borderColor = CoralRed.copy(alpha = 0.35f),
                                        size = 36.dp,
                                        iconSize = 18.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (proofProfileToView != null) {
        val target = proofProfileToView!!
        ProofViewerDialog(
            profile = target,
            onDismiss = { proofProfileToView = null },
            onApprove = {
                scope.launch {
                    SupabaseClient.updateUserStatus(target.id, "verified")
                    statusMessage = "Successfully Verified KYC for ${target.fullName}!"
                    proofProfileToView = null
                    refresh(showLoader = false)
                }
            },
            onReject = {
                userToReject = target
                selectedRejectionReason = "Proof image is blurry or low quality"
                customRejectionReason = ""
                proofProfileToView = null
                showRejectKycDialog = true
            }
        )
    }

    if (showRejectKycDialog && userToReject != null) {
        val u = userToReject!!
        val presetReasons = listOf(
            "Proof image is blurry or low quality",
            "Document name does not match profile",
            "Upload real proper official proof",
            "Expired identification document",
            "Vehicle registration plate mismatch"
        )

        AlertDialog(
            onDismissRequest = { showRejectKycDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, tint = CoralRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reject Verification for ${u.fullName}", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column {
                    Text(text = "Specify rejection reason (user sees this in Profile to reapply):", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    presetReasons.forEach { reason ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedRejectionReason = reason }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = selectedRejectionReason == reason,
                                onClick = { selectedRejectionReason = reason },
                                colors = RadioButtonDefaults.colors(selectedColor = CoralRed)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(reason, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customRejectionReason,
                        onValueChange = { customRejectionReason = it },
                        label = { Text("Or Type Custom Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed),
                    onClick = {
                        val finalReason = if (customRejectionReason.isNotBlank()) customRejectionReason else selectedRejectionReason
                        scope.launch {
                            SupabaseClient.updateUserStatus(u.id, "rejected", finalReason)
                            val msg = "Rejected KYC for ${u.fullName}: $finalReason"
                            statusMessage = msg
                            SessionManager.showPopup("KYC Rejected", msg, PopupType.WARNING)
                            showRejectKycDialog = false
                            refresh(showLoader = false)
                        }
                    }
                ) {
                    Text("Confirm Rejection", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRejectKycDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (selectedAgentForProfile != null) {
        val ag = selectedAgentForProfile!!
        val det = selectedAgentDetailsForProfile
        val totalPickups = allPickups.count { it.agentId == ag.id }
        val totalDeliveries = allOrders.count { it.assignedAgentId == ag.id }
        AlertDialog(
            onDismissRequest = { selectedAgentForProfile = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Agent Profile: ${ag.fullName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Mobile: ${ag.mobile}", fontSize = 12.sp)
                    Text("District: ${ag.district ?: "Malappuram"}", fontSize = 12.sp)
                    Text("KYC Status: ${ag.kycStatus.uppercase()}", fontSize = 12.sp, color = if (ag.kycStatus == "verified") EcoEmerald500 else LeafCoinGold, fontWeight = FontWeight.Bold)
                    Text("Vehicle: ${det?.vehicleNumber ?: "Pending"}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Rating: ★ ${String.format(java.util.Locale.US, "%.1f", det?.averageRating ?: 5.0)}", fontSize = 12.sp)
                    Text("Eco Coins Balance: ${ag.leafCoins} Coins", fontSize = 12.sp, color = LeafCoinGold, fontWeight = FontWeight.Bold)
                    Text("Total Pickups: $totalPickups • Total Deliveries: $totalDeliveries", fontSize = 12.sp, color = EcoEmerald500, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAgentForProfile = null }) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

// =========================================================================
// PAGE 2: USERS & PASSWORDS GOVERNANCE SCREEN
// =========================================================================
@Composable
fun AdminUsersScreen(onBack: () -> Unit) {
    val currentAdmin by SessionManager.currentProfile.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var profiles by remember { mutableStateOf<List<Profile>>(emptyList()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var userSearchQuery by remember { mutableStateOf("") }
    var userFilter by remember { mutableStateOf("all") }

    var userToDeleteConfirm by remember { mutableStateOf<Profile?>(null) }
    var showAddUserDialog by remember { mutableStateOf(false) }
    var addUserFullName by remember { mutableStateOf("") }
    var addUserUsername by remember { mutableStateOf("") }
    var addUserMobile by remember { mutableStateOf("") }
    var addUserEmail by remember { mutableStateOf("") }
    var addUserPassword by remember { mutableStateOf("") }
    var addUserShowPass by remember { mutableStateOf(false) }
    var addUserRole by remember { mutableStateOf("user") }
    var addUserDistrict by remember { mutableStateOf("Malappuram") }
    var addUserAutoVerify by remember { mutableStateOf(true) }
    var addUserError by remember { mutableStateOf<String?>(null) }
    var addUserDistrictExpanded by remember { mutableStateOf(false) }

    var userForPasswordChange by remember { mutableStateOf<Profile?>(null) }
    var changePassInput by remember { mutableStateOf("") }
    var changePassVisible by remember { mutableStateOf(false) }
    var userForRoleManage by remember { mutableStateOf<Profile?>(null) }
    var userForSubManage by remember { mutableStateOf<Profile?>(null) }
    var allSubs by remember { mutableStateOf<List<ActiveSubscription>>(emptyList()) }
    var allPlans by remember { mutableStateOf<List<SubscriptionPlan>>(emptyList()) }

    fun refresh(showLoader: Boolean = true) {
        scope.launch {
            if (showLoader) isRefreshing = true
            profiles = SupabaseClient.getAllProfiles()
            allSubs = SupabaseClient.getAllSubscriptions()
            allPlans = SupabaseClient.getSubscriptionPlans()
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { refresh(showLoader = true) }
    LaunchedEffect(realtimeTick) {
        if (realtimeTick > 0L) refresh(showLoader = false)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Users & Passwords",
                subtitle = "${profiles.size} registered accounts",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { refresh(showLoader = true) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = EcoEmerald500, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            addUserFullName = ""
                            addUserUsername = ""
                            addUserMobile = ""
                            addUserEmail = ""
                            addUserPassword = ""
                            addUserRole = "user"
                            addUserDistrict = "Malappuram"
                            addUserAutoVerify = true
                            addUserError = null
                            showAddUserDialog = true
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add User", tint = EcoEmerald500, modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clipToBounds()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isRefreshing) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = EcoEmerald500
                    )
                }
            }

            if (statusMessage != null) {
                item {
                    Surface(
                        color = EcoEmerald600.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(statusMessage!!, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { statusMessage = null }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Account Governance",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Create users, reset passwords, or block accounts.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                addUserFullName = ""
                                addUserUsername = ""
                                addUserMobile = ""
                                addUserEmail = ""
                                addUserPassword = ""
                                addUserRole = "user"
                                addUserDistrict = "Malappuram"
                                addUserAutoVerify = true
                                addUserError = null
                                showAddUserDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Add User", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedTextField(
                        value = userSearchQuery,
                        onValueChange = { userSearchQuery = it },
                        placeholder = { Text("Search users by name, @username, or mobile...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        trailingIcon = {
                            if (userSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { userSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val roles = listOf(
                            "all" to "All (${profiles.size})",
                            "user" to "Citizens (${profiles.count { it.role == "user" }})",
                            "agent" to "Agents (${profiles.count { it.role == "agent" }})",
                            "company" to "Companies (${profiles.count { it.role == "company" }})",
                            "admin" to "Admins (${profiles.count { it.role == "admin" }})"
                        )
                        items(roles) { (rKey, rLabel) ->
                            val isSel = userFilter == rKey
                            Surface(
                                color = if (isSel) TechBlue else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (isSel) TechBlue else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.clickable { userFilter = rKey }
                            ) {
                                Text(
                                    text = rLabel,
                                    fontSize = 11.sp,
                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            val roleFiltered = if (userFilter == "all") profiles else profiles.filter { it.role == userFilter }
            val targetUsers = if (userSearchQuery.isBlank()) roleFiltered else {
                roleFiltered.filter {
                    it.fullName.contains(userSearchQuery, ignoreCase = true) ||
                        (it.username?.contains(userSearchQuery, ignoreCase = true) == true) ||
                        it.mobile.contains(userSearchQuery, ignoreCase = true)
                }
            }

            if (targetUsers.isEmpty()) {
                item {
                    LiquidGlassCard {
                        Text(
                            text = "No accounts found matching your filter.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(targetUsers, key = { it.id }) { p ->
                    val isSelf = p.id == currentAdmin?.id
                    LiquidGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = p.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isSelf) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        StatusBadge(text = "YOU", color = TechBlue)
                                    }
                                }
                                Text(
                                    text = "@${p.username ?: "-"} • ${p.mobile} • ${p.role.uppercase()} • ${p.district ?: "Malappuram"}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                            StatusBadge(
                                text = p.accountStatus.uppercase(),
                                color = if (p.accountStatus == "blocked" || p.accountStatus == "banned") CoralRed else EcoEmerald600
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    changePassInput = ""
                                    changePassVisible = false
                                    userForPasswordChange = p
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TechBlue.copy(alpha = 0.14f)),
                                modifier = Modifier.weight(1.2f).height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Key, null, tint = TechBlue, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Password", color = TechBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }

                            if (!isSelf) {
                                Button(
                                    onClick = {
                                        val nextStatus = if (p.accountStatus == "blocked") "active" else "blocked"
                                        scope.launch {
                                            SupabaseClient.updateUserStatus(p.id, nextStatus)
                                            val msg = "Updated status for ${p.fullName} to ${nextStatus.uppercase()}"
                                            statusMessage = msg
                                            SessionManager.showPopup(
                                                if (nextStatus == "blocked") "Account Blocked" else "Account Unblocked",
                                                msg,
                                                if (nextStatus == "blocked") PopupType.WARNING else PopupType.SUCCESS
                                            )
                                            refresh(showLoader = false)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (p.accountStatus == "blocked") EcoEmerald600.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (p.accountStatus == "blocked") "Unblock" else "Block",
                                        color = if (p.accountStatus == "blocked") EcoEmerald600 else CoralRed,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                Button(
                                    onClick = { userToDeleteConfirm = p },
                                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed.copy(alpha = 0.14f)),
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text("Delete", color = CoralRed, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        val userSub = allSubs.firstOrNull { it.subscriberId == p.id }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { userForRoleManage = p },
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("Role: ${p.role.uppercase()}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { userForSubManage = p },
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Plan: ${userSub?.planName ?: "Free"}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (userSub != null && userSub.status == "active") EcoEmerald500 else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (userForRoleManage != null) {
        val target = userForRoleManage!!
        var pickedRole by remember(target.id) { mutableStateOf(target.role) }
        AlertDialog(
            onDismissRequest = { userForRoleManage = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Manage Role: ${target.fullName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("user", "agent", "company", "admin").forEach { r ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { pickedRole = r }
                        ) {
                            RadioButton(selected = pickedRole == r, onClick = { pickedRole = r })
                            Text(r.uppercase(), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        userForRoleManage = null
                        scope.launch {
                            SupabaseClient.updateUserRole(target.id, pickedRole)
                            SessionManager.showPopup("Role Updated ✓", "${target.fullName} is now ${pickedRole.uppercase()}.", PopupType.SUCCESS)
                            refresh(showLoader = false)
                        }
                    }
                ) { Text("Save Role", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { userForRoleManage = null }) { Text("Cancel") } }
        )
    }

    if (userForSubManage != null) {
        val target = userForSubManage!!
        val currentSub = allSubs.firstOrNull { it.subscriberId == target.id }
        var selectedSubRole by remember(target.id) {
            mutableStateOf(if (target.role == "company") "company" else "user")
        }
        val rolePlans = remember(allPlans, selectedSubRole) {
            allPlans.filter { it.targetRole == selectedSubRole }
        }
        var pickedPlanId by remember(target.id, selectedSubRole) {
            mutableStateOf(
                currentSub?.planId?.takeIf { id -> rolePlans.any { it.id == id } }
                    ?: rolePlans.firstOrNull()?.id
                    ?: if (selectedSubRole == "company") "buyer_starter" else "eco_free"
            )
        }
        AlertDialog(
            onDismissRequest = { userForSubManage = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Subscription: ${target.fullName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current: ${currentSub?.planName ?: "Free"} (${currentSub?.status ?: "active"})", fontSize = 12.sp, color = EcoEmerald500)
                    Text("Select Plan Role (User / Company Only)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("user" to "User Plans", "company" to "Company Plans").forEach { (roleKey, label) ->
                            FilterChip(
                                selected = selectedSubRole == roleKey,
                                onClick = { selectedSubRole = roleKey },
                                label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }
                    rolePlans.forEach { pl ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { pickedPlanId = pl.id }
                        ) {
                            RadioButton(selected = pickedPlanId == pl.id, onClick = { pickedPlanId = pl.id })
                            Text("${pl.name} (₹${pl.monthlyPriceInr.toInt()}/mo)", fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        val pl = rolePlans.find { it.id == pickedPlanId }
                        val roleKey = selectedSubRole
                        userForSubManage = null
                        scope.launch {
                            SupabaseClient.activateSubscription(
                                ActiveSubscription(
                                    id = UUID.randomUUID().toString(),
                                    subscriberId = target.id,
                                    subscriberRole = roleKey,
                                    planId = pickedPlanId,
                                    planName = pl?.name ?: pickedPlanId,
                                    billingCycle = "promotional",
                                    status = "active",
                                    isPromotional = true
                                )
                            )
                            SessionManager.showPopup("Subscription Updated ✓", "${target.fullName} set to ${pl?.name ?: pickedPlanId} (${roleKey.uppercase()}).", PopupType.SUCCESS)
                            refresh(showLoader = false)
                        }
                    }
                ) { Text("Assign Plan", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { userForSubManage = null }) { Text("Cancel") } }
        )
    }

    if (userToDeleteConfirm != null) {
        val target = userToDeleteConfirm!!
        AlertDialog(
            onDismissRequest = { userToDeleteConfirm = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, tint = CoralRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Account?", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Text(
                    text = "Permanently delete ${target.fullName} (@${target.username ?: target.mobile})? This action cannot be undone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed),
                    onClick = {
                        userToDeleteConfirm = null
                        scope.launch {
                            SupabaseClient.deleteProfile(target.id)
                            val msg = "Deleted account for ${target.fullName}."
                            statusMessage = msg
                            SessionManager.showPopup("Account Deleted", msg, PopupType.INFO)
                            refresh(showLoader = false)
                        }
                    }
                ) {
                    Text("Delete Permanently", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDeleteConfirm = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showAddUserDialog) {
        val clean10 = addUserMobile.filter { it.isDigit() }.let { d ->
            if (d.length == 12 && d.startsWith("91")) d.drop(2) else d
        }
        val canCreateUser = addUserFullName.isNotBlank() &&
            addUserUsername.trim().length >= 3 &&
            clean10.length == 10 &&
            addUserPassword.length >= 6

        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = EcoEmerald500)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add New User Account", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = addUserFullName,
                        onValueChange = { addUserFullName = it; addUserError = null },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addUserUsername,
                        onValueChange = { addUserUsername = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }; addUserError = null },
                        label = { Text("Username * (min 3 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addUserMobile,
                        onValueChange = { addUserMobile = it.filter { ch -> ch.isDigit() || ch == '+' }.take(13); addUserError = null },
                        label = { Text("10-Digit Mobile *") },
                        placeholder = { Text("e.g. 9876543210") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addUserEmail,
                        onValueChange = { addUserEmail = it.trim(); addUserError = null },
                        label = { Text("Email (Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addUserPassword,
                        onValueChange = { addUserPassword = it; addUserError = null },
                        label = { Text("Initial Password * (min 6 chars)") },
                        visualTransformation = if (addUserShowPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { addUserShowPass = !addUserShowPass }) {
                                Icon(
                                    imageVector = if (addUserShowPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle Password"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Account Role", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("user" to "Citizen", "agent" to "Agent", "company" to "Company", "admin" to "Admin").forEach { (rCode, rName) ->
                            val selected = addUserRole == rCode
                            Surface(
                                color = if (selected) EcoEmerald600 else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { addUserRole = rCode }
                            ) {
                                Text(
                                    text = rName,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 7.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = addUserDistrict,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("District") },
                            trailingIcon = {
                                IconButton(onClick = { addUserDistrictExpanded = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Select District")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { addUserDistrictExpanded = true }
                        )
                        DropdownMenu(
                            expanded = addUserDistrictExpanded,
                            onDismissRequest = { addUserDistrictExpanded = false }
                        ) {
                            KeralaDistricts.forEach { dist ->
                                DropdownMenuItem(
                                    text = { Text(dist) },
                                    onClick = {
                                        addUserDistrict = dist
                                        addUserDistrictExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pre-verify KYC", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        Switch(
                            checked = addUserAutoVerify,
                            onCheckedChange = { addUserAutoVerify = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EcoEmerald600)
                        )
                    }

                    if (addUserError != null) {
                        Text(addUserError!!, color = CoralRed, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = canCreateUser,
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        scope.launch {
                            val uname = addUserUsername.trim()
                            val formattedMob = "+91$clean10"
                            val dupU = SupabaseClient.findProfileByUsername(uname)
                            val dupM = SupabaseClient.findProfileByMobile(formattedMob)
                            if (dupU != null) {
                                addUserError = "Username @$uname already exists."
                                return@launch
                            }
                            if (dupM != null) {
                                addUserError = "Mobile $formattedMob is already registered."
                                return@launch
                            }

                            val newId = UUID.randomUUID().toString()
                            val newProfile = Profile(
                                id = newId,
                                username = uname,
                                mobile = formattedMob,
                                fullName = addUserFullName.trim(),
                                email = addUserEmail.trim().ifBlank { null },
                                passwordHash = addUserPassword,
                                role = addUserRole,
                                kycStatus = if (addUserAutoVerify) "verified" else "pending",
                                district = addUserDistrict,
                                defaultAddress = "$addUserDistrict, Kerala",
                                pincode = if (addUserDistrict == "Malappuram") "676505" else "682001",
                                referralCode = "ECO-" + (1000..9999).random(),
                                leafCoins = 50
                            )
                            val agentDet = if (addUserRole == "agent") {
                                AgentDetails(
                                    agentId = newId,
                                    vehicleNumber = "KL-10-ECO-${(1000..9999).random()}",
                                    assignedZones = listOf("676505", "682001", "682030"),
                                    allowedDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat"),
                                    averageRating = 5.0,
                                    totalRatings = 1,
                                    isAvailable = true
                                )
                            } else null
                            val compDet = if (addUserRole == "company") {
                                CompanyDetails(
                                    companyId = newId,
                                    companyName = addUserFullName.trim(),
                                    gstNumber = "ADMIN-ADDED"
                                )
                            } else null

                            SupabaseClient.createProfile(newProfile, agentDet, compDet)
                            showAddUserDialog = false
                            val msg = "Created ${newProfile.role.uppercase()} account for ${newProfile.fullName} (@$uname)."
                            statusMessage = msg
                            SessionManager.showPopup("User Added ✓", msg, PopupType.SUCCESS)
                            refresh(showLoader = false)
                        }
                    }
                ) {
                    Text("Create User", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUserDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (userForPasswordChange != null) {
        val target = userForPasswordChange!!
        AlertDialog(
            onDismissRequest = { userForPasswordChange = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = TechBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Change Password", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.fullName} (@${target.username ?: target.mobile})",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Enter a new password (minimum 6 characters) for this user account.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = changePassInput,
                        onValueChange = { changePassInput = it },
                        label = { Text("New Password *") },
                        visualTransformation = if (changePassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { changePassVisible = !changePassVisible }) {
                                Icon(
                                    imageVector = if (changePassVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle Password"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (changePassInput.isNotEmpty() && changePassInput.length < 6) {
                        Text("Minimum 6 characters required", color = CoralRed, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = changePassInput.length >= 6,
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        val newPass = changePassInput
                        userForPasswordChange = null
                        scope.launch {
                            SupabaseClient.updateUserPassword(target.id, newPass)
                            val msg = "Password updated for ${target.fullName} (@${target.username ?: target.mobile})."
                            statusMessage = msg
                            SessionManager.showPopup("Password Changed ✓", msg, PopupType.SUCCESS)
                            refresh(showLoader = false)
                        }
                    }
                ) {
                    Text("Update Password", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { userForPasswordChange = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

// =========================================================================
// PAGE 3: VOUCHER STUDIO & REDEMPTIONS SCREEN
// =========================================================================
@Composable
fun AdminVouchersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var vouchers by remember { mutableStateOf<List<EcoVoucher>>(emptyList()) }
    var voucherRedemptions by remember { mutableStateOf<List<VoucherRedemption>>(emptyList()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var showCreateVoucherDialog by remember { mutableStateOf(false) }
    var editingVoucher by remember { mutableStateOf<EcoVoucher?>(null) }
    var voucherToDelete by remember { mutableStateOf<EcoVoucher?>(null) }
    var vTitle by remember { mutableStateOf("") }
    var vBrand by remember { mutableStateOf("") }
    var vDesc by remember { mutableStateOf("") }
    var vImageUrl by remember { mutableStateOf("https://images.unsplash.com/photo-1542838132-92c53300491e?w=400") }
    var vCoinCost by remember { mutableStateOf("100") }
    var isUploadingVoucherImg by remember { mutableStateOf(false) }

    val voucherGalleryLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            isUploadingVoucherImg = true
            scope.launch {
                val uploaded = SupabaseClient.uploadProofImage(context, uri.toString(), folder = "vouchers")
                if (!uploaded.isNullOrBlank()) vImageUrl = uploaded
                isUploadingVoucherImg = false
            }
        }
    }

    val voucherCameraLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            isUploadingVoucherImg = true
            scope.launch {
                val uploaded = SupabaseClient.uploadBitmapImage(bmp, folder = "vouchers")
                if (!uploaded.isNullOrBlank()) vImageUrl = uploaded
                isUploadingVoucherImg = false
            }
        }
    }

    var showFulfillVoucherDialog by remember { mutableStateOf(false) }
    var voucherToFulfill by remember { mutableStateOf<VoucherRedemption?>(null) }
    var fulfillVoucherCodeInput by remember { mutableStateOf("") }
    var fulfillVoucherNotesInput by remember { mutableStateOf("") }

    fun refresh(showLoader: Boolean = true) {
        scope.launch {
            if (showLoader) isRefreshing = true
            vouchers = SupabaseClient.getVouchers()
            voucherRedemptions = SupabaseClient.getVoucherRedemptions()
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { refresh(showLoader = true) }
    LaunchedEffect(realtimeTick) {
        if (realtimeTick > 0L) refresh(showLoader = false)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Vouchers & Store",
                subtitle = "${vouchers.size} partner cards",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { refresh(showLoader = true) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = EcoEmerald500, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { showCreateVoucherDialog = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = "New Voucher", tint = EcoEmerald500, modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clipToBounds()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isRefreshing) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = EcoEmerald500
                    )
                }
            }

            if (statusMessage != null) {
                item {
                    Surface(
                        color = EcoEmerald600.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(statusMessage!!, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { statusMessage = null }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Voucher Studio & Card Vault",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap any card below to preview the 3D flippable card.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showCreateVoucherDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Voucher", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (vouchers.isEmpty()) {
                item {
                    LiquidGlassCard {
                        Text(
                            text = "No active vouchers. Tap '+ New Voucher' to create your first partner voucher.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(vouchers, key = { it.id }) { v ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        FlippableVoucherCard(
                            voucher = v,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    editingVoucher = v
                                    vTitle = v.title
                                    vBrand = v.brandName
                                    vDesc = v.description ?: ""
                                    vImageUrl = v.imageUrl ?: ""
                                    vCoinCost = v.coinCost.toString()
                                    showCreateVoucherDialog = true
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit Voucher", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { voucherToDelete = v },
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                            ) {
                                Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Delete", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, maxLines = 1)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "User Voucher Redemptions Waiting List",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Review user voucher claims, enter digital code & push to user wallet",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (voucherRedemptions.isEmpty()) {
                item {
                    LiquidGlassCard {
                        Text(
                            text = "No voucher redemption requests in waiting list.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(voucherRedemptions, key = { it.id }) { red ->
                    val isPending = red.status == "waitlist" || red.status == "pending"
                    LiquidGlassCard(
                        highlightColor = if (isPending) LeafCoinGold else EcoEmerald500
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${red.voucherTitle} • ${red.brandName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "User: ${red.userName ?: "Eco User"} (${red.userEmail ?: "No email recorded"})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TechBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Paid: ${red.coinCost} Coins (Worth ₹${red.coinCost / 10})",
                                    color = LeafCoinGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (red.voucherDetails != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Issued Code: ${red.voucherDetails}",
                                        color = EcoEmerald600,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            StatusBadge(
                                text = if (isPending) "WAITING LIST" else "FULFILLED ✓",
                                color = if (isPending) LeafCoinGold else EcoEmerald600
                            )
                        }

                        if (isPending) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(vertical = 8.dp),
                                onClick = {
                                    voucherToFulfill = red
                                    fulfillVoucherCodeInput = "ECO-${red.brandName.take(3).uppercase()}-${(1000..9999).random()}"
                                    fulfillVoucherNotesInput = "Valid on partner store checkout. Expires in 6 months."
                                    showFulfillVoucherDialog = true
                                }
                            ) {
                                Icon(Icons.Default.Send, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Issue Code & Push to User Wallet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateVoucherDialog) {
        val costInt = vCoinCost.toIntOrNull() ?: 0
        val calculatedDiscount = costInt / 10.0
        AlertDialog(
            onDismissRequest = { showCreateVoucherDialog = false; editingVoucher = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(if (editingVoucher != null) "Edit Voucher" else "Publish Partner Voucher for Wallet", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = vTitle,
                        onValueChange = { vTitle = it },
                        label = { Text("Voucher Title *") },
                        placeholder = { Text("e.g. ₹50 Off Zero-Waste Groceries") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = vBrand,
                        onValueChange = { vBrand = it },
                        label = { Text("Brand / Partner Name *") },
                        placeholder = { Text("e.g. GreenBasket") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = vImageUrl,
                        onValueChange = { vImageUrl = it },
                        label = { Text("Voucher Image URL (or Upload / Take Photo)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { voucherGalleryLauncher.launch("image/*") },
                            enabled = !isUploadingVoucherImg,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isUploadingVoucherImg) "..." else "Upload", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { voucherCameraLauncher.launch(null) },
                            enabled = !isUploadingVoucherImg,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Camera", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                val clip = cm?.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                if (!clip.isNullOrBlank()) vImageUrl = clip
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paste", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    OutlinedTextField(
                        value = vDesc,
                        onValueChange = { vDesc = it },
                        label = { Text("Description & Terms") },
                        placeholder = { Text("Valid on organic groceries...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = vCoinCost,
                        onValueChange = { vCoinCost = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Voucher Coins Price *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Text(
                        text = "Exchange Rate: 10 Coins = ₹1.00 (Worth ₹${String.format(java.util.Locale.US, "%.0f", calculatedDiscount)})",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = vTitle.isNotBlank() && costInt > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        val titleCopy = vTitle.trim()
                        val brandCopy = vBrand.trim().ifBlank { "EcoPartner" }
                        val descCopy = vDesc.trim().ifBlank { "Valid on zero-waste partner items." }
                        val imgCopy = vImageUrl.trim().ifBlank { "https://images.unsplash.com/photo-1542838132-92c53300491e?w=400" }
                        val existing = editingVoucher
                        showCreateVoucherDialog = false
                        editingVoucher = null
                        vTitle = ""
                        vBrand = ""
                        vDesc = ""
                        vImageUrl = "https://images.unsplash.com/photo-1542838132-92c53300491e?w=400"
                        vCoinCost = "100"
                        scope.launch {
                            val newVoucher = (existing ?: EcoVoucher(id = UUID.randomUUID().toString(), title = titleCopy)).copy(
                                title = titleCopy,
                                brandName = brandCopy,
                                description = descCopy,
                                imageUrl = imgCopy,
                                coinCost = costInt,
                                discountValue = costInt / 10.0,
                                isActive = true
                            )
                            val synced = if (existing != null) SupabaseClient.updateVoucher(newVoucher) else SupabaseClient.createVoucher(newVoucher)
                            refresh(showLoader = false)
                            if (synced) {
                                val msg = if (existing != null) "Voucher '${newVoucher.title}' updated for all users!" else "Voucher '${newVoucher.title}' published to user wallets!"
                                statusMessage = msg
                                SessionManager.showPopup(if (existing != null) "Voucher Updated ✓" else "Voucher Published ✓", msg, PopupType.SUCCESS)
                            } else {
                                val msg = "Saved on this device only. Cloud sync failed, so users cannot see it yet. Check internet/Supabase tables and retry."
                                statusMessage = msg
                                SessionManager.showPopup("Sync Failed", msg, PopupType.ERROR)
                            }
                        }
                    }
                ) {
                    Text(if (editingVoucher != null) "Save Changes" else "Publish Voucher", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateVoucherDialog = false; editingVoucher = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    voucherToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { voucherToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete voucher?", fontWeight = FontWeight.Bold) },
            text = { Text("'${target.title}' will be removed from all user wallets.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        voucherToDelete = null
                        scope.launch {
                            SupabaseClient.deleteVoucher(target)
                            refresh(showLoader = false)
                            SessionManager.showPopup("Voucher Deleted", "'${target.title}' removed.", PopupType.SUCCESS)
                        }
                    }
                ) { Text("Delete", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { voucherToDelete = null }) { Text("Cancel") } }
        )
    }

    if (showFulfillVoucherDialog && voucherToFulfill != null) {
        val req = voucherToFulfill!!
        AlertDialog(
            onDismissRequest = {
                showFulfillVoucherDialog = false
                voucherToFulfill = null
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Issue & Push Voucher Code", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(text = "User: ${req.userName ?: "Eco User"} (${req.userEmail ?: "No email"})", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(text = "Requested: ${req.voucherTitle} (${req.brandName})", color = LeafCoinGold, fontSize = 12.sp)
                    Text(text = "Coins Paid: ${req.coinCost} Coins (Worth ₹${req.coinCost / 10})", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = fulfillVoucherCodeInput,
                        onValueChange = { fulfillVoucherCodeInput = it },
                        label = { Text("Voucher Code / Claim PIN *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = fulfillVoucherNotesInput,
                        onValueChange = { fulfillVoucherNotesInput = it },
                        label = { Text("Redemption Instructions / Expiry") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = fulfillVoucherCodeInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        val fullDetails = if (fulfillVoucherNotesInput.isNotBlank()) {
                            "${fulfillVoucherCodeInput.trim()} | ${fulfillVoucherNotesInput.trim()}"
                        } else {
                            fulfillVoucherCodeInput.trim()
                        }
                        scope.launch {
                            SupabaseClient.fulfillVoucherRedemption(req.id, fullDetails)
                            val msg = "Voucher code issued and pushed to ${req.userName ?: "user"}!"
                            statusMessage = msg
                            SessionManager.notifyEvent(context, "Voucher Issued ✓", msg, PopupType.SUCCESS, pushNotification = true)
                            refresh(showLoader = false)
                            showFulfillVoucherDialog = false
                            voucherToFulfill = null
                        }
                    }
                ) {
                    Text("Submit & Push to User", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showFulfillVoucherDialog = false
                    voucherToFulfill = null
                }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

// =========================================================================
// PAGE 4: CASH REDEEMS & UPI SETTLEMENT SCREEN
// =========================================================================
@Composable
fun AdminPayoutsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var cashRedemptions by remember { mutableStateOf<List<CashRedemption>>(emptyList()) }
    var cashFilter by remember { mutableStateOf("all") }
    var isRefreshing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun refresh(showLoader: Boolean = true) {
        scope.launch {
            if (showLoader) isRefreshing = true
            cashRedemptions = SupabaseClient.getCashRedemptions()
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { refresh(showLoader = true) }
    LaunchedEffect(realtimeTick) {
        if (realtimeTick > 0L) refresh(showLoader = false)
    }

    val pendingCashCount = cashRedemptions.count { it.status == "waitlist" || it.status == "pending" }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Cash Payouts",
                subtitle = "$pendingCashCount UPI settlements pending",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { refresh(showLoader = true) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = EcoEmerald500, modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clipToBounds()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isRefreshing) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = EcoEmerald500
                    )
                }
            }

            if (statusMessage != null) {
                item {
                    Surface(
                        color = EcoEmerald600.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(statusMessage!!, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { statusMessage = null }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "Coin-to-Cash UPI Settlement Desk",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Verify user UPI IDs and approve direct wallet cash payouts (10 Coins = ₹1).",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "all" to "All (${cashRedemptions.size})",
                            "waitlist" to "Waitlist ($pendingCashCount)",
                            "completed" to "Settled (${cashRedemptions.count { it.status == "completed" }})"
                        ).forEach { (key, label) ->
                            val selected = cashFilter == key
                            Surface(
                                color = if (selected) EcoEmerald600 else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selected) EcoEmerald500 else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.clickable { cashFilter = key }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            val filteredCash = when (cashFilter) {
                "waitlist" -> cashRedemptions.filter { it.status != "completed" }
                "completed" -> cashRedemptions.filter { it.status == "completed" }
                else -> cashRedemptions
            }

            if (filteredCash.isEmpty()) {
                item {
                    LiquidGlassCard {
                        Text(
                            text = "No cash redemption requests in this view.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(filteredCash, key = { it.id }) { red ->
                    val isPending = red.status != "completed"
                    LiquidGlassCard(
                        highlightColor = if (isPending) LeafCoinGold else EcoEmerald500
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "₹${red.cashAmount.toInt()} • ${red.holderName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "UPI ID: ${red.upiId} • ${red.coinsAmount} Coins",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TechBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            StatusBadge(
                                text = if (red.status == "completed") "SETTLED ✓" else "WAITLIST",
                                color = if (red.status == "completed") EcoEmerald600 else LeafCoinGold
                            )
                        }

                        if (isPending) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(vertical = 8.dp),
                                onClick = {
                                    scope.launch {
                                        SupabaseClient.updateCashRedemptionStatus(red.id, "completed")
                                        val msg = "Settlement completed for ${red.holderName} (UPI: ${red.upiId})!"
                                        statusMessage = msg
                                        SessionManager.notifyEvent(context, "UPI Payout Settled ✓", msg, PopupType.SUCCESS, pushNotification = true)
                                        refresh(showLoader = false)
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify UPI & Mark Settled ✓", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// PAGE 5: ALERTS, MAINTENANCE MODE & SYSTEM SETTINGS SCREEN
// =========================================================================
@Composable
fun AdminAlertsSystemScreen(onBack: () -> Unit) {
    val settings by SessionManager.platformSettings.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var slabs by remember { mutableStateOf<List<WeightPricingSlab>>(emptyList()) }
    var vehicleChangeRequests by remember { mutableStateOf<List<VehicleChangeRequest>>(emptyList()) }
    var adminNotifications by remember { mutableStateOf<List<AdminNotification>>(emptyList()) }

    var notifTitle by remember { mutableStateOf("") }
    var notifMessage by remember { mutableStateOf("") }
    var notifTargetRole by remember { mutableStateOf("all") }

    var isMaintenanceMode by remember { mutableStateOf(settings.maintenanceMode) }
    var downtimeNotice by remember { mutableStateOf(settings.maintenanceNotice) }
    LaunchedEffect(settings.maintenanceMode, settings.maintenanceNotice) {
        isMaintenanceMode = settings.maintenanceMode
        downtimeNotice = settings.maintenanceNotice
    }

    var systemSubMode by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var slabToEdit by remember { mutableStateOf<WeightPricingSlab?>(null) }
    var slabRateInput by remember { mutableStateOf("") }

    var notifToEdit by remember { mutableStateOf<AdminNotification?>(null) }
    var editNotifTitle by remember { mutableStateOf("") }
    var editNotifMessage by remember { mutableStateOf("") }
    var editNotifRole by remember { mutableStateOf("all") }
    var notifToDelete by remember { mutableStateOf<AdminNotification?>(null) }

    fun refresh(showLoader: Boolean = true) {
        scope.launch {
            if (showLoader) isRefreshing = true
            slabs = SupabaseClient.getPricingSlabs()
            vehicleChangeRequests = SupabaseClient.getVehicleChangeRequests()
            adminNotifications = SupabaseClient.getAdminNotifications("admin")
            val latestSettings = SupabaseClient.getPlatformSettings()
            if (latestSettings != null) {
                SessionManager.updateSettings(latestSettings)
            }
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { refresh(showLoader = true) }
    LaunchedEffect(realtimeTick) {
        if (realtimeTick > 0L) refresh(showLoader = false)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Alerts & System",
                subtitle = if (isMaintenanceMode) "Maintenance Mode ACTIVE" else "Platform LIVE",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { refresh(showLoader = true) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = EcoEmerald500, modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clipToBounds()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isRefreshing) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = EcoEmerald500
                    )
                }
            }

            if (statusMessage != null) {
                item {
                    Surface(
                        color = EcoEmerald600.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(statusMessage!!, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { statusMessage = null }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // Always-accessible Maintenance Mode Switch Card
            item {
                LiquidGlassCard(highlightColor = if (isMaintenanceMode) CoralRed else EcoEmerald500) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Construction,
                                    contentDescription = null,
                                    tint = if (isMaintenanceMode) CoralRed else EcoEmerald500,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Maintenance Mode Switch",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "When ON, all non-admin users are redirected to the Maintenance Screen in real time.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isMaintenanceMode,
                            onCheckedChange = { chk ->
                                isMaintenanceMode = chk
                                scope.launch {
                                    val updated = settings.copy(
                                        maintenanceMode = chk,
                                        maintenanceRoles = emptyList(),
                                        maintenanceNotice = downtimeNotice.trim().ifBlank { "EcoVision platform maintenance in progress." }
                                    )
                                    val ok = SupabaseClient.updatePlatformSettings(updated)
                                    SessionManager.updateSettings(updated)
                                    val msg = if (ok) {
                                        if (chk) "Maintenance mode enabled for all non-admin devices!" else "Platform reopened to all users!"
                                    } else {
                                        "Updated locally, check network for remote sync."
                                    }
                                    statusMessage = msg
                                    SessionManager.showPopup("Maintenance Status", msg, if (chk) PopupType.WARNING else PopupType.SUCCESS)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CoralRed)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = downtimeNotice,
                        onValueChange = { downtimeNotice = it },
                        label = { Text("Maintenance Banner Notice") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val updated = settings.copy(
                                    maintenanceMode = isMaintenanceMode,
                                    maintenanceRoles = emptyList(),
                                    maintenanceNotice = downtimeNotice.trim().ifBlank { "EcoVision platform maintenance in progress." }
                                )
                                SupabaseClient.updatePlatformSettings(updated)
                                SessionManager.updateSettings(updated)
                                statusMessage = "Maintenance notice saved!"
                                SessionManager.showPopup("Notice Saved", "Maintenance notice updated for user screens.", PopupType.SUCCESS)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Notice", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Compact tool selector
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val subTabs = listOf(
                        "Push Alerts" to Icons.Default.NotificationsActive,
                        "Fleet Requests" to Icons.Default.LocalShipping,
                        "Pricing Slabs" to Icons.Default.Payments
                    )
                    subTabs.forEachIndexed { idx, (label, icon) ->
                        val isSel = systemSubMode == idx
                        Surface(
                            color = if (isSel) TechBlue else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSel) TechBlue else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { systemSubMode = idx }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = label,
                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (systemSubMode == 0) {
                item {
                    SectionHeaderRow(
                        title = "Push Notification Studio",
                        subtitle = "Send, edit, or delete real-time alerts across devices"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LiquidGlassCard {
                        OutlinedTextField(
                            value = notifTitle,
                            onValueChange = { notifTitle = it },
                            label = { Text("Notification Title *") },
                            placeholder = { Text("e.g. Double Coins Weekend!") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = notifMessage,
                            onValueChange = { notifMessage = it },
                            label = { Text("Message Body *") },
                            placeholder = { Text("Recycle dry plastic & cardboard today to earn 2x Coins!") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Target Audience", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("all" to "All", "user" to "Citizens", "agent" to "Agents", "company" to "Buyers").forEach { (roleCode, label) ->
                                val selected = notifTargetRole == roleCode
                                Surface(
                                    color = if (selected) EcoEmerald600 else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { notifTargetRole = roleCode }
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(vertical = 7.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        EcoButton(
                            text = "Send Push Notification",
                            icon = Icons.Default.NotificationsActive,
                            enabled = notifTitle.isNotBlank() && notifMessage.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    val newNotif = AdminNotification(
                                        id = UUID.randomUUID().toString(),
                                        title = notifTitle.trim(),
                                        message = notifMessage.trim(),
                                        targetRole = notifTargetRole,
                                        createdAt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
                                    )
                                    SupabaseClient.sendAdminNotification(newNotif)
                                    NotificationHelper.markSeen(context, listOf(newNotif.id))
                                    SessionManager.notifyEvent(
                                        context = context,
                                        title = newNotif.title,
                                        message = newNotif.message,
                                        type = PopupType.INFO,
                                        pushNotification = true,
                                        channelId = NotificationHelper.CHANNEL_ALERTS
                                    )
                                    SessionManager.syncNotifications(context, triggerAlerts = false)
                                    statusMessage = "Push notification broadcast to ${notifTargetRole.uppercase()}!"
                                    notifTitle = ""
                                    notifMessage = ""
                                    refresh(showLoader = false)
                                }
                            }
                        )
                    }
                }

                item {
                    SectionHeaderRow(
                        title = "Published Push Notifications (${adminNotifications.size})",
                        subtitle = "Edit wording/audience or delete outdated alerts"
                    )
                }

                if (adminNotifications.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.NotificationsNone,
                            title = "No Broadcast Alerts Yet",
                            subtitle = "Use the form above to send your first push notification to citizens, agents, or buyers."
                        )
                    }
                } else {
                    items(adminNotifications, key = { it.id }) { n ->
                        LiquidGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = n.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StatusBadge(
                                            text = when (n.targetRole.lowercase()) {
                                                "user" -> "CITIZENS"
                                                "agent" -> "AGENTS"
                                                "company" -> "BUYERS"
                                                else -> "ALL USERS"
                                            },
                                            color = TechBlue
                                        )
                                        if (!n.createdAt.isNullOrBlank()) {
                                            Text(
                                                text = n.createdAt.take(16).replace("T", " "),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = {
                                            editNotifTitle = n.title
                                            editNotifMessage = n.message
                                            editNotifRole = n.targetRole
                                            notifToEdit = n
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Notification", tint = TechBlue, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { notifToDelete = n },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Notification", tint = CoralRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = n.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }

            if (systemSubMode == 1) {
                item {
                    SectionHeaderRow(
                        title = "Agent Vehicle Change Requests",
                        subtitle = "Inspect new vehicle plate and photo; photo is purged upon approval."
                    )
                }

                if (vehicleChangeRequests.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.LocalShipping,
                            title = "No Vehicle Requests",
                            subtitle = "Pending pickup agent vehicle registration changes will appear here."
                        )
                    }
                } else {
                    items(vehicleChangeRequests, key = { it.id }) { req ->
                        LiquidGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(text = "New Vehicle: ${req.newVehicleNumber}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                    Text(text = "Previous: ${req.oldVehicleNumber ?: "Not recorded"}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                }
                                StatusBadge(
                                    text = req.status.uppercase(),
                                    color = when (req.status) {
                                        "approved" -> EcoEmerald600
                                        "rejected" -> CoralRed
                                        else -> LeafCoinGold
                                    }
                                )
                            }
                            if (req.vehiclePhotoUrl != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                AsyncImage(
                                    model = req.vehiclePhotoUrl,
                                    contentDescription = "Vehicle Photo",
                                    modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            if (req.status == "pending") {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp),
                                        onClick = {
                                            scope.launch {
                                                SupabaseClient.reviewVehicleChangeRequest(req.id, req.agentId, req.newVehicleNumber, "approved")
                                                statusMessage = "Approved vehicle change to ${req.newVehicleNumber}!"
                                                refresh(showLoader = false)
                                            }
                                        }
                                    ) {
                                        Text("Approve ✓", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                    Button(
                                        colors = ButtonDefaults.buttonColors(containerColor = CoralRed.copy(alpha = 0.14f)),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp),
                                        onClick = {
                                            scope.launch {
                                                SupabaseClient.reviewVehicleChangeRequest(req.id, req.agentId, req.newVehicleNumber, "rejected", "Details mismatch")
                                                statusMessage = "Rejected vehicle change."
                                                refresh(showLoader = false)
                                            }
                                        }
                                    ) {
                                        Text("Reject", color = CoralRed, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (systemSubMode == 2) {
                item {
                    SectionHeaderRow(
                        title = "Dynamic Pricing Slabs Engine",
                        subtitle = "Tap Edit to adjust per-kg pickup payout slabs."
                    )
                }

                if (slabs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Payments,
                            title = "No Pricing Slabs Loaded",
                            subtitle = "Dynamic material weight tiers will appear here once synced."
                        )
                    }
                } else {
                    items(slabs, key = { it.id }) { slab ->
                        LiquidGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${slab.categoryId.replace("_", " ").uppercase()} • ${slab.tierName}",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Range: ${slab.minKg} kg to ${slab.maxKg ?: "∞"} kg",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "₹${slab.ratePerKg}/kg",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    IconButton(
                                        onClick = {
                                            slabToEdit = slab
                                            slabRateInput = slab.ratePerKg.toString()
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Rate", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (slabToEdit != null) {
        val slab = slabToEdit!!
        val parsedRate = slabRateInput.toDoubleOrNull()
        AlertDialog(
            onDismissRequest = { slabToEdit = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Edit Rate: ${slab.categoryId.replace("_", " ").uppercase()}",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${slab.tierName} (${slab.minKg} kg to ${slab.maxKg ?: "∞"} kg)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = slabRateInput,
                        onValueChange = { slabRateInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Rate per kg (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = parsedRate != null && parsedRate > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        val rate = parsedRate ?: return@Button
                        slabToEdit = null
                        scope.launch {
                            SupabaseClient.updatePricingSlabRate(slab.id, rate)
                            val msg = "Updated ${slab.tierName} rate to ₹$rate/kg"
                            statusMessage = msg
                            SessionManager.showPopup("Slab Rate Updated ✓", msg, PopupType.SUCCESS)
                            refresh(showLoader = false)
                        }
                    }
                ) {
                    Text("Save Rate", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { slabToEdit = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (notifToEdit != null) {
        val original = notifToEdit!!
        AlertDialog(
            onDismissRequest = { notifToEdit = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.EditNotifications, contentDescription = null, tint = TechBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Edit Push Notification", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editNotifTitle,
                        onValueChange = { editNotifTitle = it },
                        label = { Text("Notification Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNotifMessage,
                        onValueChange = { editNotifMessage = it },
                        label = { Text("Message Body *") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Target Audience", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("all" to "All", "user" to "Citizens", "agent" to "Agents", "company" to "Buyers").forEach { (roleCode, label) ->
                            val selected = editNotifRole == roleCode
                            Surface(
                                color = if (selected) EcoEmerald600 else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { editNotifRole = roleCode }
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 7.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = editNotifTitle.isNotBlank() && editNotifMessage.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    onClick = {
                        val updated = original.copy(
                            title = editNotifTitle.trim(),
                            message = editNotifMessage.trim(),
                            targetRole = editNotifRole
                        )
                        notifToEdit = null
                        scope.launch {
                            SupabaseClient.updateAdminNotification(updated)
                            SessionManager.syncNotifications(context, triggerAlerts = false)
                            val msg = "Updated alert '${updated.title}'."
                            statusMessage = msg
                            SessionManager.showPopup("Notification Updated ✓", msg, PopupType.SUCCESS)
                            refresh(showLoader = false)
                        }
                    }
                ) {
                    Text("Save Changes", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { notifToEdit = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (notifToDelete != null) {
        val target = notifToDelete!!
        AlertDialog(
            onDismissRequest = { notifToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, tint = CoralRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Notification?", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Text(
                    text = "Remove \"${target.title}\" from all user notification inboxes? This cannot be undone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed),
                    onClick = {
                        notifToDelete = null
                        scope.launch {
                            SupabaseClient.deleteAdminNotification(target.id)
                            SessionManager.syncNotifications(context, triggerAlerts = false)
                            val msg = "Deleted notification '${target.title}'."
                            statusMessage = msg
                            SessionManager.showPopup("Notification Deleted", msg, PopupType.INFO)
                            refresh(showLoader = false)
                        }
                    }
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { notifToDelete = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun AdminHeroKpiTile(
    label: String,
    value: String,
    valueColor: Color,
    isHighlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isHighlighted) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 4.dp)
    ) {
        Text(label, color = Color.White.copy(alpha = 0.78f), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
private fun AdminPageShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
