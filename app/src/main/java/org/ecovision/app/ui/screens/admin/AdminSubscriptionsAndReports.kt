package org.ecovision.app.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun AdminSubscriptionsScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var plans by remember { mutableStateOf<List<SubscriptionPlan>>(emptyList()) }
    var subscriptions by remember { mutableStateOf<List<ActiveSubscription>>(emptyList()) }
    var payments by remember { mutableStateOf<List<SubscriptionPayment>>(emptyList()) }
    var commissionConfig by remember { mutableStateOf(PlatformCommissionConfig()) }
    var commissionInput by remember { mutableStateOf("5.0") }
    var isLoading by remember { mutableStateOf(true) }

    // Plan editor dialog
    var editingPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var showPlanDialog by remember { mutableStateOf(false) }
    var pName by remember { mutableStateOf("") }
    var pRole by remember { mutableStateOf("user") }
    var pMonthly by remember { mutableStateOf("49") }
    var pYearly by remember { mutableStateOf("490") }
    var pDesc by remember { mutableStateOf("") }
    var pFeaturesText by remember { mutableStateOf("") }
    var pLimitOrders by remember { mutableStateOf("10") }

    // Promo grant dialog
    var showPromoDialog by remember { mutableStateOf(false) }
    var promoTargetId by remember { mutableStateOf("") }
    var promoRole by remember { mutableStateOf("user") }
    var promoPlanId by remember { mutableStateOf("eco_plus") }
    var selectedPlanRoleFilter by remember { mutableStateOf("user") }

    fun refresh() {
        scope.launch {
            isLoading = true
            plans = SupabaseClient.getSubscriptionPlans()
            subscriptions = SupabaseClient.getAllSubscriptions()
            payments = SupabaseClient.getSubscriptionPayments()
            commissionConfig = SupabaseClient.getPlatformCommissionConfig()
            commissionInput = "${commissionConfig.bulkOrderCommissionPercent}"
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val totalRevenue = payments.filter { it.status == "verified" }.sumOf { it.amountInr }
    val activeCount = subscriptions.count { it.status == "active" }
    val expiredCount = subscriptions.count { it.status == "expired" || it.status == "cancelled" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EcoTopAppBar(
            title = "Subscriptions & Revenue",
            subtitle = "Plans, Pricing, Commissions & Promos",
            onBack = onBack,
            actions = {
                IconButton(onClick = { refresh() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                UiverseCrossingLoader()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 104.dp)
            ) {
                // Revenue & Subscription KPIs
                item {
                    GlassCard {
                        Text("Revenue & Subscription Overview", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Total Revenue", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("₹${totalRevenue.toInt()}", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = EcoEmerald500)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Active", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$activeCount", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = TechBlue)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Expired / Off", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$expiredCount", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = LeafCoinGold)
                            }
                        }
                    }
                }

                // Commission & Global Subscriptions Toggle
                item {
                    GlassCard {
                        Text("Platform Commission & Subscription Controls", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Subscriptions Globally", fontSize = 13.sp)
                            Switch(
                                checked = commissionConfig.subscriptionsEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        val updated = commissionConfig.copy(subscriptionsEnabled = enabled)
                                        SupabaseClient.savePlatformCommissionConfig(updated)
                                        commissionConfig = updated
                                    }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = commissionInput,
                                onValueChange = { commissionInput = it },
                                label = { Text("Bulk Order Commission (%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val pct = commissionInput.toDoubleOrNull() ?: 5.0
                                    scope.launch {
                                        val updated = commissionConfig.copy(bulkOrderCommissionPercent = pct)
                                        SupabaseClient.savePlatformCommissionConfig(updated)
                                        commissionConfig = updated
                                        SessionManager.showPopup("Commission Saved", "Bulk order commission set to $pct%.", PopupType.SUCCESS)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600)
                            ) {
                                Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    editingPlan = null
                                    pName = ""
                                    pRole = "user"
                                    pMonthly = "49"
                                    pYearly = "490"
                                    pDesc = ""
                                    pFeaturesText = ""
                                    pLimitOrders = "10"
                                    showPlanDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New Plan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { showPromoDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Grant Promo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Plans Management (Role-based: User & Company only)
                val roleFilteredPlans = plans.filter { it.targetRole == selectedPlanRoleFilter }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Manage Subscription Plans (${roleFilteredPlans.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("user" to "User Plans", "company" to "Company Plans").forEach { (roleKey, label) ->
                                FilterChip(
                                    selected = selectedPlanRoleFilter == roleKey,
                                    onClick = { selectedPlanRoleFilter = roleKey },
                                    label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                                )
                            }
                        }
                    }
                }
                items(roleFilteredPlans, key = { it.id }) { plan ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${plan.name} (${plan.targetRole.uppercase()})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("₹${plan.monthlyPriceInr.toInt()}/mo • ₹${plan.yearlyPriceInr.toInt()}/yr", fontSize = 12.sp, color = EcoEmerald500, fontWeight = FontWeight.SemiBold)
                                Text(plan.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(
                                text = if (plan.isActive) "ACTIVE" else "DISABLED",
                                color = if (plan.isActive) EcoEmerald500 else CoralRed
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    editingPlan = plan
                                    pName = plan.name
                                    pRole = plan.targetRole
                                    pMonthly = "${plan.monthlyPriceInr.toInt()}"
                                    pYearly = "${plan.yearlyPriceInr.toInt()}"
                                    pDesc = plan.description
                                    pFeaturesText = plan.features.joinToString("\n")
                                    pLimitOrders = "${plan.featureLimits["bulk_orders_per_month"] ?: 10}"
                                    showPlanDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        SupabaseClient.saveSubscriptionPlan(plan.copy(isActive = !plan.isActive))
                                        refresh()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (plan.isActive) "Disable" else "Enable", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (!plan.isDefault) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            SupabaseClient.deleteSubscriptionPlan(plan)
                                            refresh()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Delete", color = CoralRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Active & Expired Subscriptions
                item {
                    Text("Active & Expired Subscriptions (${subscriptions.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                items(subscriptions, key = { "${it.subscriberId}_${it.subscriberRole}_${it.id}" }) { sub ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${sub.planName} (${sub.subscriberRole})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("ID: ${sub.subscriberId} • ${sub.billingCycle}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(
                                text = sub.status.uppercase(),
                                color = if (sub.status == "active") EcoEmerald500 else CoralRed
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPlanDialog) {
        AlertDialog(
            onDismissRequest = { showPlanDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (editingPlan != null) "Edit Plan" else "Create Subscription Plan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pName, onValueChange = { pName = it }, label = { Text("Plan Name *") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("user", "company").forEach { r ->
                            FilterChip(selected = pRole == r, onClick = { pRole = r }, label = { Text(r.uppercase()) })
                        }
                    }
                    OutlinedTextField(value = pMonthly, onValueChange = { pMonthly = it.filter { c -> c.isDigit() } }, label = { Text("Monthly Price (₹)") }, singleLine = true)
                    OutlinedTextField(value = pYearly, onValueChange = { pYearly = it.filter { c -> c.isDigit() } }, label = { Text("Yearly Price (₹)") }, singleLine = true)
                    OutlinedTextField(value = pLimitOrders, onValueChange = { pLimitOrders = it.filter { c -> c.isDigit() } }, label = { Text("Feature Limit (Orders/Mo)") }, singleLine = true)
                    OutlinedTextField(value = pDesc, onValueChange = { pDesc = it }, label = { Text("Description") })
                    OutlinedTextField(value = pFeaturesText, onValueChange = { pFeaturesText = it }, label = { Text("Features (one per line)") })
                }
            },
            confirmButton = {
                Button(
                    enabled = pName.isNotBlank(),
                    onClick = {
                        val existing = editingPlan
                        val planId = existing?.id ?: pName.trim().lowercase().replace(" ", "_")
                        val plan = SubscriptionPlan(
                            id = planId,
                            code = planId,
                            name = pName.trim(),
                            targetRole = pRole,
                            badge = existing?.badge ?: "Custom",
                            description = pDesc.trim(),
                            monthlyPriceInr = pMonthly.toDoubleOrNull() ?: 0.0,
                            yearlyPriceInr = pYearly.toDoubleOrNull() ?: 0.0,
                            features = pFeaturesText.lines().map { it.trim() }.filter { it.isNotBlank() },
                            featureLimits = mapOf("bulk_orders_per_month" to (pLimitOrders.toIntOrNull() ?: 10)),
                            isActive = true,
                            isDefault = existing?.isDefault ?: false,
                            sortOrder = existing?.sortOrder ?: 10
                        )
                        showPlanDialog = false
                        scope.launch {
                            SupabaseClient.saveSubscriptionPlan(plan)
                            refresh()
                            SessionManager.showPopup("Plan Saved ✓", "${plan.name} updated.", PopupType.SUCCESS)
                        }
                    }
                ) {
                    Text("Save Plan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPlanDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPromoDialog) {
        AlertDialog(
            onDismissRequest = { showPromoDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Grant Promotional Subscription", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = promoTargetId, onValueChange = { promoTargetId = it }, label = { Text("User / Company ID *") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("user" to "eco_plus", "company" to "buyer_pro").forEach { (r, defaultPid) ->
                            FilterChip(
                                selected = promoRole == r,
                                onClick = { promoRole = r; promoPlanId = defaultPid },
                                label = { Text(r.uppercase()) }
                            )
                        }
                    }
                    OutlinedTextField(value = promoPlanId, onValueChange = { promoPlanId = it }, label = { Text("Plan ID (e.g. eco_plus, buyer_pro)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = promoTargetId.isNotBlank() && promoPlanId.isNotBlank(),
                    onClick = {
                        val targetPlan = plans.find { it.id == promoPlanId.trim() }
                        val nowStr = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
                        showPromoDialog = false
                        scope.launch {
                            SupabaseClient.activateSubscription(
                                ActiveSubscription(
                                    id = UUID.randomUUID().toString(),
                                    subscriberId = promoTargetId.trim(),
                                    subscriberRole = promoRole,
                                    planId = promoPlanId.trim(),
                                    planName = targetPlan?.name ?: promoPlanId.trim(),
                                    billingCycle = "promotional",
                                    status = "active",
                                    startsAt = nowStr,
                                    isPromotional = true
                                )
                            )
                            refresh()
                            SessionManager.showPopup("Promo Granted ✓", "Promotional subscription activated.", PopupType.SUCCESS)
                        }
                    }
                ) {
                    Text("Grant Access")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPromoDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AdminIssueReportsScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var reports by remember { mutableStateOf<List<AppIssueReport>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    fun refresh() {
        scope.launch {
            isLoading = true
            reports = SupabaseClient.getIssueReports()
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EcoTopAppBar(
            title = "App Issue Reports",
            subtitle = "Shake-to-Report Submissions & User Details",
            onBack = onBack,
            actions = {
                IconButton(onClick = { refresh() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                UiverseCrossingLoader()
            }
        } else if (reports.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                GlassCard {
                    Text(
                        text = "No shake-to-report app issues submitted yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 104.dp)
            ) {
                items(reports, key = { it.id }) { rep ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(rep.category, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CoralRed)
                            StatusBadge(
                                text = rep.status.uppercase(),
                                color = if (rep.status == "resolved") EcoEmerald500 else LeafCoinGold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(rep.description, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Reporter Account Details", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TechBlue)
                                Text("Name: ${rep.userName} (@${rep.userUsername ?: "user"})", fontSize = 11.sp)
                                Text("Mobile: ${rep.userMobile} • Role: ${rep.userRole.uppercase()}", fontSize = 11.sp)
                                Text("District: ${rep.userDistrict ?: "N/A"} • KYC: ${rep.userKycStatus.uppercase()}", fontSize = 11.sp)
                                if (rep.route.isNotBlank()) {
                                    Text("Screen: ${rep.route}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (rep.status != "resolved") {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        SupabaseClient.submitIssueReport(rep.copy(status = "resolved"))
                                        refresh()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Mark Resolved ✓", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
