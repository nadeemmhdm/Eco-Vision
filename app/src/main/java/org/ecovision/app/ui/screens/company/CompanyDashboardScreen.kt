package org.ecovision.app.ui.screens.company

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*

// =========================================================================
// PAGE 1: COMPANY GODOWN MARKETPLACE HOME (Real Route: company_dashboard)
// =========================================================================
@Composable
fun CompanyDashboardScreen(
    onNavigateToOrders: () -> Unit = {},
    onNavigateToEsg: () -> Unit = {},
    onNavigateToSubscriptions: () -> Unit = {}
) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val companyDetails by SessionManager.companyDetails.collectAsState()
    val unreadNotifCount by SessionManager.unreadNotificationCount.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var feedItems by remember { mutableStateOf<List<GodownInventoryItem>>(emptyList()) }
    var pastOrders by remember { mutableStateOf<List<BulkOrder>>(emptyList()) }
    var selectedCategoryFilter by remember { mutableStateOf("all") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var lotToPurchase by remember { mutableStateOf<Pair<String, Double>?>(null) }
    var isPurchasing by remember { mutableStateOf(false) }
    var latestConfirmedOrder by remember { mutableStateOf<BulkOrder?>(null) }

    fun refresh() {
        scope.launch {
            feedItems = SupabaseClient.getVerifiedGodownFeed()
            if (profile != null) {
                pastOrders = SupabaseClient.getCompanyBulkOrders(profile!!.id)
            }
        }
    }

    LaunchedEffect(profile?.id, realtimeTick) {
        refresh()
    }

    val pooledStock = feedItems.groupBy { it.categoryId }.mapValues { entry ->
        entry.value.sumOf { it.verifiedWeightKg }
    }

    val filteredLots = pooledStock.entries.filter {
        selectedCategoryFilter == "all" || it.key == selectedCategoryFilter
    }.toList()

    val totalProcuredKg = pastOrders.sumOf { it.totalWeightKg }
    val totalCo2Saved = pastOrders.sumOf { it.esgCarbonOffsetKg }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // FULL-BLEED COBALT HERO HEADER
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF1E3A8A), Color(0xFF1D4ED8), Color(0xFF2563EB))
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
                            text = companyDetails?.companyName ?: profile?.fullName ?: "GreenLoop Recyclers",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "GSTIN: ${companyDetails?.gstNumber ?: "32AABCG1234F1Z5"} • ${profile?.district ?: "Ernakulam"}",
                            color = Color.White.copy(alpha = 0.85f),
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
                            onClick = { refresh() },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        StatusBadge(text = "VERIFIED", color = EcoEmerald300, backgroundColor = Color.Black.copy(alpha = 0.3f))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("GODOWN LOTS", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
                        Text("${pooledStock.size} Active", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(modifier = Modifier.clickable { onNavigateToOrders() }) {
                        Text("PROCURED", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
                        Text("${totalProcuredKg.toInt()} kg", color = LeafCoinGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.clickable { onNavigateToEsg() }) {
                        Text("CO₂ OFFSET", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
                        Text("${totalCo2Saved.toInt()} kg", color = EcoEmerald300, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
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
            // Quick Real Page Navigation Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassCard(modifier = Modifier.weight(1f).clickable { onNavigateToOrders() }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Receipt, null, tint = TechBlue, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Orders (${pastOrders.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                Text("Manifests & Waybills", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                    GlassCard(modifier = Modifier.weight(1f).clickable { onNavigateToEsg() }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, null, tint = EcoEmerald500, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("ESG Credits", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                Text("${totalCo2Saved.toInt()} kg CO₂", fontSize = 10.sp, color = EcoEmerald500, maxLines = 1)
                            }
                        }
                    }
                }
            }

            item {
                val activeCompSub by SessionManager.activeSubscription.collectAsState()
                val hasPro = SessionManager.hasFeature("full_godown_feed")
                val hasEnterprise = SessionManager.hasFeature("multi_branch")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!hasPro) {
                        org.ecovision.app.ui.screens.subscription.LockedFeatureGateCard(
                            featureTitle = "Buyer Pro Analytics, Full Godown Feed & ESG Manifests",
                            requiredPlanName = "Buyer Pro (₹1,499/mo)",
                            onUpgradeClick = onNavigateToSubscriptions
                        )
                    } else {
                        GlassCard(modifier = Modifier.clickable { onNavigateToSubscriptions() }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${activeCompSub?.planName ?: "Buyer Pro"}: Active ✓", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = EcoEmerald500)
                                    Text("Full Verified Godown Feed, Bulk Pooling & ESG Manifests unlocked", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Manage →", fontSize = 12.sp, color = TechBlue, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!hasEnterprise) {
                            org.ecovision.app.ui.screens.subscription.LockedFeatureGateCard(
                                featureTitle = "Multi-Branch Procurement, API Integration & Custom ESG",
                                requiredPlanName = "Enterprise Buyer (₹4,999/mo)",
                                onUpgradeClick = onNavigateToSubscriptions
                            )
                        }
                    }
                }
            }

            if (statusMessage != null) {
                item { StatusBadge(text = statusMessage!!, color = EcoEmerald600) }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Verified Godown Stock Feed",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Certified household collection lots ready for dispatch",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BoxIcon(
                        icon = Icons.Default.Warehouse,
                        boxColor = EcoEmerald600.copy(alpha = 0.16f),
                        iconColor = EcoEmerald600,
                        size = 36.dp,
                        iconSize = 18.dp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryFilterPill(label = "All Lots", isSelected = selectedCategoryFilter == "all", onClick = { selectedCategoryFilter = "all" })
                    CategoryFilterPill(label = "Plastics", isSelected = selectedCategoryFilter == "pet_plastic", onClick = { selectedCategoryFilter = "pet_plastic" })
                    CategoryFilterPill(label = "Glass", isSelected = selectedCategoryFilter == "glass", onClick = { selectedCategoryFilter = "glass" })
                    CategoryFilterPill(label = "Cardboard", isSelected = selectedCategoryFilter == "cardboard", onClick = { selectedCategoryFilter = "cardboard" })
                    CategoryFilterPill(label = "Aluminum", isSelected = selectedCategoryFilter == "aluminum", onClick = { selectedCategoryFilter = "aluminum" })
                    CategoryFilterPill(label = "E-Waste", isSelected = selectedCategoryFilter == "e_waste", onClick = { selectedCategoryFilter = "e_waste" })
                }
            }

            if (filteredLots.isEmpty()) {
                item {
                    LiquidGlassCard {
                        Text(
                            text = "No godown-accepted lots matching '$selectedCategoryFilter' available right now.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            } else {
                items(filteredLots, key = { it.key }, contentType = { "godown_lot" }) { entry ->
                    val categoryName = entry.key.replace("_", " ").uppercase()
                    val totalKg = entry.value
                    val ratePerKg = when (entry.key) {
                        "pet_plastic" -> 16.5
                        "glass" -> 14.0
                        "cardboard" -> 12.0
                        "aluminum" -> 110.0
                        "e_waste" -> 75.0
                        else -> 10.0
                    }
                    val lotTotal = totalKg * ratePerKg
                    val estCarbonOffset = Math.round(totalKg * 1.85 * 10.0) / 10.0

                    LiquidGlassCard(highlightColor = EcoEmerald500) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                BoxIcon(
                                    icon = when (entry.key) {
                                        "glass" -> Icons.Default.WineBar
                                        "pet_plastic" -> Icons.Default.LocalDrink
                                        "aluminum" -> Icons.Default.LocalBar
                                        "e_waste" -> Icons.Default.Memory
                                        else -> Icons.Default.Inventory
                                    },
                                    boxColor = MaterialTheme.colorScheme.surfaceVariant,
                                    iconColor = MaterialTheme.colorScheme.primary,
                                    size = 40.dp,
                                    iconSize = 20.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = categoryName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Hub: Central Godown, Malappuram",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            StatusBadge(text = "VERIFIED LOT", color = EcoEmerald600)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = "Available Weight", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${String.format(java.util.Locale.US, "%.1f", totalKg)} kg",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text(text = "Wholesale Price", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "₹$ratePerKg/kg",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LeafCoinGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(text = "Lot Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "₹${String.format(java.util.Locale.US, "%.2f", lotTotal)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Eco, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Estimated ESG Impact: Avoids ~$estCarbonOffset kg CO2 emissions",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = { lotToPurchase = Pair(entry.key, totalKg) },
                            colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.ShoppingCart, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Procure Lot & Generate Manifest", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }

    // Purchase Order Confirmation Modal Dialog (Partial or Full Quantity Selection)
    if (lotToPurchase != null) {
        val (catId, maxKg) = lotToPurchase!!
        val catName = catId.replace("_", " ").uppercase()
        val rate = when (catId) {
            "pet_plastic" -> 16.5
            "glass" -> 14.0
            "cardboard" -> 12.0
            "aluminum" -> 110.0
            "e_waste" -> 75.0
            else -> 10.0
        }
        var qtyInput by remember(catId, maxKg) {
            mutableStateOf(String.format(java.util.Locale.US, "%.1f", maxKg))
        }
        val selectedKg = (qtyInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, maxKg)
        val total = selectedKg * rate
        val carbonOffset = Math.round(selectedKg * 1.85 * 10.0) / 10.0

        AlertDialog(
            onDismissRequest = { if (!isPurchasing) lotToPurchase = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BoxIcon(icon = Icons.Default.LocalShipping, boxColor = EcoEmerald600.copy(alpha = 0.16f), iconColor = EcoEmerald600)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Order Quantity ($catName)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Available in Godown: ${String.format(java.util.Locale.US, "%.1f", maxKg)} kg @ ₹$rate/kg",
                        color = TechBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { ch -> ch.isDigit() || ch == '.' }
                            qtyInput = clean
                        },
                        label = { Text("Enter Quantity Needed (kg)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.25 to "25%", 0.5 to "50%", 1.0 to "100%").forEach { (frac, label) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    qtyInput = String.format(java.util.Locale.US, "%.1f", maxKg * frac)
                                },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text(
                        text = "Order Total: ₹${String.format(java.util.Locale.US, "%.2f", total)}",
                        color = LeafCoinGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "ESG Carbon Offset: 🌱 $carbonOffset kg CO2",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Godown stock decreases immediately when your order is sent to Admin for dispatch approval.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            isPurchasing = true
                            val order = SupabaseClient.placePartialBulkOrder(
                                companyId = profile?.id ?: "company_guest",
                                categoryId = catId,
                                requestedKg = selectedKg,
                                ratePerKg = rate
                            )
                            isPurchasing = false
                            lotToPurchase = null
                            if (order != null) {
                                latestConfirmedOrder = order
                                val msg = "Order #${order.manifestNumber} (${String.format(java.util.Locale.US, "%.1f", selectedKg)} kg) sent to Admin for approval."
                                statusMessage = msg
                                SessionManager.notifyEvent(
                                    context = context,
                                    title = "Bulk Order Placed!",
                                    message = msg,
                                    type = PopupType.SUCCESS,
                                    pushNotification = true
                                )
                                refresh()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    enabled = !isPurchasing && selectedKg > 0.0 && selectedKg <= maxKg
                ) {
                    Text(if (isPurchasing) "Placing Order..." else "Place Order", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { lotToPurchase = null }, enabled = !isPurchasing) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Waybill Preview Dialog
    if (latestConfirmedOrder != null) {
        WaybillPreviewDialog(order = latestConfirmedOrder!!, onDismiss = { latestConfirmedOrder = null })
    }
}

// =========================================================================
// PAGE 2: COMPANY ORDERS & MANIFESTS (Real Route: company_orders)
// =========================================================================
@Composable
fun CompanyOrdersScreen(onBack: () -> Unit) {
    val profile by SessionManager.currentProfile.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var pastOrders by remember { mutableStateOf<List<BulkOrder>>(emptyList()) }
    var selectedOrder by remember { mutableStateOf<BulkOrder?>(null) }

    fun refresh() {
        scope.launch {
            if (profile != null) {
                pastOrders = SupabaseClient.getCompanyBulkOrders(profile!!.id)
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
            title = "Orders & Manifests",
            subtitle = "${pastOrders.size} confirmed bulk shipments",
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pastOrders.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.LocalShipping,
                        title = "No Bulk Orders Yet",
                        subtitle = "Procure verified godown lots from the Godown Marketplace to generate digital waybills.",
                        ctaText = "Go to Marketplace",
                        onCtaClick = onBack
                    )
                }
            } else {
                items(pastOrders, key = { it.id }, contentType = { "bulk_order" }) { order ->
                    LiquidGlassCard(highlightColor = TechBlue) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Manifest: ${order.manifestNumber}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Material: ${order.categoryId.replace("_", " ").uppercase()} • ${String.format(java.util.Locale.US, "%.1f", order.totalWeightKg)} kg",
                                    color = TechBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            StatusBadge(text = order.status.uppercase(), color = EcoEmerald600)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Invoice: ₹${String.format(java.util.Locale.US, "%.2f", order.totalAmount)}", color = LeafCoinGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("CO2 Saved: 🌱 ${String.format(java.util.Locale.US, "%.1f", order.esgCarbonOffsetKg)} kg", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = { selectedOrder = order },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Download, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("View Digital Dispatch Waybill", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }

    if (selectedOrder != null) {
        WaybillPreviewDialog(order = selectedOrder!!, onDismiss = { selectedOrder = null })
    }
}

// =========================================================================
// PAGE 3: COMPANY ESG & CREDENTIALS (Real Route: company_esg)
// =========================================================================
@Composable
fun CompanyEsgScreen(onBack: () -> Unit) {
    val profile by SessionManager.currentProfile.collectAsState()
    val companyDetails by SessionManager.companyDetails.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    var pastOrders by remember { mutableStateOf<List<BulkOrder>>(emptyList()) }

    LaunchedEffect(profile?.id, realtimeTick) {
        if (profile != null) {
            pastOrders = SupabaseClient.getCompanyBulkOrders(profile!!.id)
        }
    }

    val totalProcuredKg = pastOrders.sumOf { it.totalWeightKg }
    val totalCo2Saved = pastOrders.sumOf { it.esgCarbonOffsetKg }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EcoTopAppBar(
            title = "ESG & Credentials",
            subtitle = "Carbon offset & accreditation",
            onBack = onBack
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
            item {
                LiquidGlassCard(highlightColor = EcoEmerald500) {
                    Text(
                        text = "Green Business Accreditation",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Company: ${companyDetails?.companyName ?: profile?.fullName ?: "GreenLoop Recyclers"}",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "GSTIN: ${companyDetails?.gstNumber ?: "32AABCG1234F1Z5"} • Verified Industrial Recycler",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Procured Volume", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text("${String.format(java.util.Locale.US, "%.1f", totalProcuredKg)} kg", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Cumulative ESG Offset", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text("🌱 ${String.format(java.util.Locale.US, "%.1f", totalCo2Saved)} kg CO2", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Verified, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("ESG Carbon Credit Compliant", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Every kilogram of post-consumer material procured through EcoVision generates auditable ESG carbon offsets adhering to national circular economy guidelines.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaybillPreviewDialog(order: BulkOrder, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BoxIcon(icon = Icons.Default.Receipt, boxColor = TechBlue.copy(alpha = 0.16f), iconColor = TechBlue)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Digital Waybill & Manifest", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "Manifest Number: ${order.manifestNumber}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(text = "Material: ${order.categoryId.replace("_", " ").uppercase()}", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    Text(text = "Net Weight: ${order.totalWeightKg} kg", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text(text = "Total Value: ₹${order.totalAmount}", color = LeafCoinGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(text = "ESG Credit: ${order.esgCarbonOffsetKg} kg CO2", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    Text(text = "Dispatch Hub: Godown #4, Malappuram Hub", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600)
            ) {
                Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun CategoryFilterPill(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (isSelected) EcoEmerald600 else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) EcoEmerald500 else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}
