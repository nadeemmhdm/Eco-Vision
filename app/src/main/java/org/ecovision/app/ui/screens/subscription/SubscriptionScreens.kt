package org.ecovision.app.ui.screens.subscription

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun SubscriptionHubScreen(
    roleMode: String, // "user" or "company"
    initialTab: Int = 0,
    onBack: () -> Unit
) {
    val profile by SessionManager.currentProfile.collectAsState()
    val activeSub by SessionManager.activeSubscription.collectAsState()
    val scope = rememberCoroutineScope()

    val tabs = if (roleMode == "company") {
        listOf(
            "Company Subscription",
            "Compare Buyer Plans",
            "Upgrade to Pro",
            "Billing & Invoices",
            "Order Usage Statistics",
            "Enterprise Enquiry"
        )
    } else {
        listOf(
            "My Membership",
            "Compare Plans",
            "Upgrade Plan",
            "Payment History",
            "Subscription Status",
            "Cancel / Renew"
        )
    }

    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, tabs.lastIndex)) }
    var plans by remember { mutableStateOf<List<SubscriptionPlan>>(emptyList()) }
    var payments by remember { mutableStateOf<List<SubscriptionPayment>>(emptyList()) }
    var commissionConfig by remember { mutableStateOf(PlatformCommissionConfig()) }
    var isLoading by remember { mutableStateOf(true) }
    var billingCycle by remember { mutableStateOf("monthly") }

    // Razorpay checkout modal state
    var checkoutPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var razorpayOrderId by remember { mutableStateOf<String?>(null) }
    var razorpayKeyId by remember { mutableStateOf<String?>(null) }
    var isCreatingOrder by remember { mutableStateOf(false) }

    // Enterprise enquiry state
    var entEmail by remember { mutableStateOf(profile?.email ?: "") }
    var entPhone by remember { mutableStateOf(profile?.mobile ?: "") }
    var entBranches by remember { mutableStateOf("3") }
    var entRequirements by remember { mutableStateOf("") }
    var isSendingEnquiry by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            isLoading = true
            plans = SupabaseClient.getSubscriptionPlans().filter { it.targetRole == roleMode && it.isActive }
            commissionConfig = SupabaseClient.getPlatformCommissionConfig()
            val uid = profile?.id
            if (uid != null) {
                SupabaseClient.getActiveSubscription(uid, roleMode)
                payments = SupabaseClient.getSubscriptionPayments(uid)
            }
            isLoading = false
        }
    }

    LaunchedEffect(profile?.id, roleMode) {
        refresh()
    }

    val defaultFreePlanId = if (roleMode == "company") "buyer_starter" else "eco_free"
    val currentPlan = plans.find { it.id == activeSub?.planId }
        ?: plans.find { it.id == defaultFreePlanId }
        ?: plans.firstOrNull()

    fun startRazorpayCheckout(plan: SubscriptionPlan) {
        val uid = profile?.id ?: return
        val amountInr = if (billingCycle == "yearly") plan.yearlyPriceInr else plan.monthlyPriceInr
        if (amountInr <= 0.0) {
            scope.launch {
                val sub = ActiveSubscription(
                    id = UUID.randomUUID().toString(),
                    subscriberId = uid,
                    subscriberRole = roleMode,
                    planId = plan.id,
                    planName = plan.name,
                    billingCycle = "monthly",
                    status = "active",
                    autoRenew = false
                )
                SupabaseClient.activateSubscription(sub)
                SessionManager.showPopup("Plan Activated", "Switched to ${plan.name}.", PopupType.SUCCESS)
                refresh()
            }
            return
        }
        scope.launch {
            isCreatingOrder = true
            val amountPaise = (amountInr * 100).toInt().coerceAtLeast(100)
            val (orderId, keyId, err) = SupabaseClient.createRazorpayOrder(
                amountPaise = amountPaise,
                receipt = "eco_${plan.code}_${System.currentTimeMillis()}",
                subscriberId = uid,
                subscriberRole = roleMode,
                planId = plan.id
            )
            isCreatingOrder = false
            if (orderId != null && keyId != null) {
                checkoutPlan = plan
                razorpayOrderId = orderId
                razorpayKeyId = keyId
            } else {
                SessionManager.showPopup(
                    "Checkout Unavailable",
                    err ?: "Deploy the Supabase create-razorpay-order Edge Function with your Razorpay secrets to complete live checkout.",
                    PopupType.WARNING
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EcoTopAppBar(
            title = if (roleMode == "company") "Company Subscriptions" else "EcoVision Membership",
            subtitle = "Current: ${currentPlan?.name ?: "Free"} • Razorpay Secured",
            onBack = onBack,
            actions = {
                IconButton(onClick = { refresh() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )

        // 6-tab horizontal bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text("${idx + 1}. $label", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                UiverseCrossingLoader()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                when (selectedTab) {
                    // 1. My Membership / Company Subscription
                    0 -> {
                        item {
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentPlan?.name ?: if (roleMode == "company") "Buyer Starter" else "Eco Free",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (SessionManager.hasPaidSubscription())
                                                "Unlocked & cached for offline access • ${activeSub?.billingCycle?.uppercase() ?: "MONTHLY"}"
                                            else
                                                "Core waste & pickup features always free. Upgrade for analytics & reports.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(
                                        text = (activeSub?.status ?: "ACTIVE").uppercase(),
                                        color = if (activeSub?.status == "cancelled" || activeSub?.status == "expired") CoralRed else EcoEmerald500
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                EcoButton(
                                    text = if (SessionManager.hasPaidSubscription()) "Manage / Compare Plans" else "Upgrade Membership",
                                    onClick = { selectedTab = 2 }
                                )
                            }
                        }
                        if (currentPlan != null) {
                            item {
                                Text(
                                    text = "Included in Your Plan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            items(currentPlan.features) { feat ->
                                GlassCard {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, null, tint = EcoEmerald500, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(feat, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }

                    // 2. Compare Plans / Compare Buyer Plans
                    1 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("monthly" to "Monthly", "yearly" to "Yearly (Save)").forEach { (key, title) ->
                                    FilterChip(
                                        selected = billingCycle == key,
                                        onClick = { billingCycle = key },
                                        label = { Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                    )
                                }
                            }
                        }
                        items(plans, key = { it.id }) { plan ->
                            val isCurrent = currentPlan?.id == plan.id
                            val price = if (billingCycle == "yearly") plan.yearlyPriceInr else plan.monthlyPriceInr
                            UiversePlanCard(
                                title = plan.name,
                                priceText = if (price <= 0.0) "₹0" else "₹${price.toInt()}",
                                periodText = if (price <= 0.0) "" else if (billingCycle == "yearly") "/ yr" else "/ m",
                                description = plan.description,
                                features = plan.features,
                                buttonText = if (isCurrent) "Current Plan ✓" else if (price <= 0.0) "Free Plan" else "Choose ${plan.name}",
                                isCurrentPlan = isCurrent,
                                badgeText = plan.badge,
                                onChoosePlan = {
                                    if (!isCurrent) startRazorpayCheckout(plan)
                                }
                            )
                        }
                    }

                    // 3. Upgrade Plan / Upgrade to Pro
                    2 -> {
                        item {
                            if (!commissionConfig.subscriptionsEnabled) {
                                GlassCard {
                                    Text("Subscriptions are currently paused by Admin.", color = LeafCoinGold, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        items(plans.filter { it.monthlyPriceInr > 0 }, key = { "up_${it.id}" }) { plan ->
                            val isCurrent = currentPlan?.id == plan.id
                            val price = if (billingCycle == "yearly") plan.yearlyPriceInr else plan.monthlyPriceInr
                            UiversePlanCard(
                                title = plan.name,
                                priceText = "₹${price.toInt()}",
                                periodText = if (billingCycle == "yearly") "/ yr" else "/ m",
                                description = plan.description,
                                features = plan.features,
                                buttonText = if (isCurrent) "Active Plan ✓" else if (isCreatingOrder) "Preparing Razorpay..." else "Pay ₹${price.toInt()} via Razorpay",
                                isCurrentPlan = isCurrent,
                                badgeText = plan.badge ?: "Premium",
                                onChoosePlan = {
                                    if (!isCurrent && !isCreatingOrder && commissionConfig.subscriptionsEnabled) {
                                        startRazorpayCheckout(plan)
                                    }
                                }
                            )
                        }
                    }

                    // 4. Payment History / Billing & Invoices
                    3 -> {
                        if (payments.isEmpty()) {
                            item {
                                GlassCard {
                                    Text(
                                        text = "No subscription payments recorded yet.",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(payments, key = { it.id }) { pay ->
                                GlassCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pay.planName.ifBlank { pay.planId }, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text("Order: ${pay.razorpayOrderId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (!pay.razorpayPaymentId.isNullOrBlank()) {
                                                Text("Payment: ${pay.razorpayPaymentId}", fontSize = 11.sp, color = TechBlue)
                                            }
                                            Text("Verified via: ${pay.verifiedVia}", fontSize = 10.sp, color = EcoEmerald500)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("₹${pay.amountInr.toInt()}", fontWeight = FontWeight.ExtraBold, color = EcoEmerald500, fontSize = 15.sp)
                                            StatusBadge(text = pay.status.uppercase(), color = EcoEmerald500)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Subscription Status / Order Usage Statistics
                    4 -> {
                        item {
                            GlassCard {
                                Text(
                                    text = if (roleMode == "company") "Order Usage & Commission Summary" else "Subscription Status & Offline Cache",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Plan: ${currentPlan?.name ?: "Free"}", fontSize = 13.sp)
                                Text("Status: ${activeSub?.status?.uppercase() ?: "ACTIVE (FREE)"}", fontSize = 13.sp, color = EcoEmerald500)
                                Text("Expires: ${activeSub?.expiresAt?.take(10) ?: "No expiry (Free tier)"}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Auto-Renew: ${if (activeSub?.autoRenew == true) "Enabled" else "Off"}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (roleMode == "company") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Bulk Order Platform Commission: ${commissionConfig.bulkOrderCommissionPercent}%",
                                        fontSize = 12.sp,
                                        color = LeafCoinGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // 6. Cancel / Renew Subscription (User) OR Enterprise Enquiry (Company)
                    5 -> {
                        if (roleMode == "company") {
                            item {
                                GlassCard {
                                    Text("Enterprise Buyer Enquiry", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("Request multi-branch procurement, custom ESG reports & API access.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(value = entEmail, onValueChange = { entEmail = it }, label = { Text("Work Email *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(value = entPhone, onValueChange = { entPhone = it }, label = { Text("Contact Phone *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(value = entBranches, onValueChange = { entBranches = it.filter { c -> c.isDigit() } }, label = { Text("Number of Branches") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(value = entRequirements, onValueChange = { entRequirements = it }, label = { Text("Sourcing & API Requirements *") }, modifier = Modifier.fillMaxWidth())
                                    Spacer(modifier = Modifier.height(12.dp))
                                    EcoButton(
                                        text = if (isSendingEnquiry) "Submitting..." else "Submit Enterprise Enquiry",
                                        enabled = !isSendingEnquiry && entEmail.isNotBlank() && entRequirements.isNotBlank(),
                                        isLoading = isSendingEnquiry,
                                        onClick = {
                                            val uid = profile?.id ?: return@EcoButton
                                            scope.launch {
                                                isSendingEnquiry = true
                                                SupabaseClient.submitEnterpriseEnquiry(
                                                    EnterpriseEnquiry(
                                                        id = UUID.randomUUID().toString(),
                                                        companyId = uid,
                                                        companyName = profile?.fullName ?: "Company",
                                                        contactEmail = entEmail.trim(),
                                                        contactPhone = entPhone.trim(),
                                                        branchesCount = entBranches.toIntOrNull() ?: 1,
                                                        requirements = entRequirements.trim()
                                                    )
                                                )
                                                isSendingEnquiry = false
                                                entRequirements = ""
                                                SessionManager.showPopup("Enquiry Submitted", "Our Enterprise team will contact you shortly.", PopupType.SUCCESS)
                                            }
                                        }
                                    )
                                }
                            }
                        } else {
                            item {
                                GlassCard {
                                    Text("Cancel or Renew Subscription", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (SessionManager.hasPaidSubscription())
                                            "Active plan: ${currentPlan?.name}. Cancelling switches auto-renew off while keeping core Eco Free features."
                                        else
                                            "You are currently on Eco Free. Upgrade anytime to unlock analytics, reports & coin multiplier.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    if (SessionManager.hasPaidSubscription() && activeSub != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch {
                                                        SupabaseClient.activateSubscription(activeSub!!.copy(status = "cancelled", autoRenew = false))
                                                        SessionManager.showPopup("Subscription Cancelled", "Auto-renewal disabled. Core free features remain active.", PopupType.INFO)
                                                        refresh()
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text("Cancel Plan", color = CoralRed, fontWeight = FontWeight.Bold)
                                            }
                                            EcoButton(
                                                text = "Renew Now",
                                                modifier = Modifier.weight(1f),
                                                onClick = { currentPlan?.let { startRazorpayCheckout(it) } }
                                            )
                                        }
                                    } else {
                                        EcoButton(
                                            text = "View Paid Plans",
                                            onClick = { selectedTab = 2 }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Razorpay Standard Web Checkout Dialog
    if (checkoutPlan != null && razorpayOrderId != null && razorpayKeyId != null) {
        val plan = checkoutPlan!!
        val orderId = razorpayOrderId!!
        val keyId = razorpayKeyId!!
        val uid = profile?.id ?: ""
        val amountPaise = ((if (billingCycle == "yearly") plan.yearlyPriceInr else plan.monthlyPriceInr) * 100).toInt()

        RazorpayCheckoutDialog(
            keyId = keyId,
            orderId = orderId,
            amountPaise = amountPaise,
            planName = plan.name,
            userName = profile?.fullName ?: "EcoVision User",
            userEmail = profile?.email ?: "user@ecovision.app",
            userPhone = profile?.mobile ?: "",
            onPaymentSuccess = { paymentId, rzpOrderId, signature ->
                checkoutPlan = null
                razorpayOrderId = null
                razorpayKeyId = null
                scope.launch {
                    val verified = SupabaseClient.verifyRazorpayPayment(
                        orderId = rzpOrderId,
                        paymentId = paymentId,
                        signature = signature,
                        subscriberId = uid,
                        subscriberRole = roleMode,
                        planId = plan.id,
                        billingCycle = billingCycle
                    )
                    if (verified) {
                        val nowStr = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
                        SupabaseClient.activateSubscription(
                            ActiveSubscription(
                                id = UUID.randomUUID().toString(),
                                subscriberId = uid,
                                subscriberRole = roleMode,
                                planId = plan.id,
                                planName = plan.name,
                                billingCycle = billingCycle,
                                status = "active",
                                startsAt = nowStr,
                                lastPaymentId = paymentId
                            )
                        )
                        SupabaseClient.recordSubscriptionPayment(
                            SubscriptionPayment(
                                id = UUID.randomUUID().toString(),
                                subscriberId = uid,
                                subscriberRole = roleMode,
                                planId = plan.id,
                                planName = plan.name,
                                razorpayOrderId = rzpOrderId,
                                razorpayPaymentId = paymentId,
                                amountInr = amountPaise / 100.0,
                                status = "verified",
                                verifiedVia = "verify_endpoint",
                                createdAt = nowStr
                            )
                        )
                        SessionManager.showPopup("Subscription Active ✓", "${plan.name} unlocked and saved for offline use!", PopupType.SUCCESS)
                        refresh()
                    } else {
                        SessionManager.showPopup("Verification Failed", "Payment signature could not be verified server-side.", PopupType.ERROR)
                    }
                }
            },
            onDismissOrFail = { reason ->
                checkoutPlan = null
                razorpayOrderId = null
                razorpayKeyId = null
                SessionManager.showPopup("Checkout Cancelled", reason, PopupType.WARNING)
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RazorpayCheckoutDialog(
    keyId: String,
    orderId: String,
    amountPaise: Int,
    planName: String,
    userName: String,
    userEmail: String,
    userPhone: String,
    onPaymentSuccess: (paymentId: String, orderId: String, signature: String) -> Unit,
    onDismissOrFail: (reason: String) -> Unit
) {
    val safeName = remember(userName) { userName.replace("\\", "\\\\").replace("\"", "\\\"") }
    val safeEmail = remember(userEmail) { userEmail.replace("\\", "\\\\").replace("\"", "\\\"") }
    val safePhone = remember(userPhone) { userPhone.filter { it.isDigit() }.takeLast(10) }
    val safePlan = remember(planName) { planName.replace("\\", "\\\\").replace("\"", "\\\"") }
    val html = remember(keyId, orderId, amountPaise, safeName, safeEmail, safePhone, safePlan) {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <script src="https://checkout.razorpay.com/v1/checkout.js"></script>
        </head>
        <body style="background:#0f172a;color:#fff;font-family:sans-serif;display:flex;align-items:center;justify-content:center;height:100vh;margin:0;">
          <div style="text-align:center;padding:20px;">
            <h3 style="margin-bottom:6px;">Opening Razorpay Checkout...</h3>
            <p style="color:#94a3b8;font-size:13px;">$safePlan</p>
          </div>
          <script>
            function launchRazorpay() {
              try {
                if (typeof Razorpay === 'undefined') {
                  AndroidBridge.onDismiss("Could not load Razorpay Checkout. Check your internet connection.");
                  return;
                }
                var options = {
                  "key": "$keyId",
                  "amount": "$amountPaise",
                  "currency": "INR",
                  "name": "EcoVision",
                  "description": "$safePlan Subscription",
                  "order_id": "$orderId",
                  "prefill": { "name": "$safeName", "email": "$safeEmail", "contact": "$safePhone" },
                  "theme": { "color": "#10B981" },
                  "handler": function (response) {
                    AndroidBridge.onSuccess(response.razorpay_payment_id, response.razorpay_order_id, response.razorpay_signature);
                  },
                  "modal": {
                    "ondismiss": function() {
                      AndroidBridge.onDismiss("Payment cancelled by user");
                    }
                  }
                };
                var rzp = new Razorpay(options);
                rzp.on('payment.failed', function (resp) {
                  AndroidBridge.onDismiss(resp.error && resp.error.description ? resp.error.description : "Payment failed");
                });
                rzp.open();
              } catch (e) {
                AndroidBridge.onDismiss("Checkout error: " + (e && e.message ? e.message : String(e)));
              }
            }
            if (document.readyState === 'complete') {
              launchRazorpay();
            } else {
              window.addEventListener('load', launchRazorpay);
            }
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    @OptIn(ExperimentalMaterial3Api::class)
    ModalBottomSheet(
        onDismissRequest = { onDismissOrFail("Checkout closed") },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Razorpay Secure Checkout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("$planName • Drag up for full screen", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDismissOrFail("Payment cancelled") }) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 520.dp, max = 680.dp)) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                            android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: android.webkit.WebResourceRequest?
                                ): Boolean {
                                    val urlStr = request?.url?.toString() ?: return false
                                    if (!urlStr.startsWith("http://") && !urlStr.startsWith("https://")) {
                                        return try {
                                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(urlStr))
                                            ctx.startActivity(intent)
                                            true
                                        } catch (_: Exception) {
                                            true
                                        }
                                    }
                                    return false
                                }
                            }
                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onSuccess(paymentId: String, rzpOrderId: String, signature: String) {
                                        post { onPaymentSuccess(paymentId, rzpOrderId, signature) }
                                    }

                                    @JavascriptInterface
                                    fun onDismiss(reason: String) {
                                        post { onDismissOrFail(reason) }
                                    }
                                },
                                "AndroidBridge"
                            )
                            loadDataWithBaseURL("https://checkout.razorpay.com", html, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun LockedFeatureGateCard(
    featureTitle: String,
    requiredPlanName: String,
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleText: String? = null
) {
    GlassCard(modifier = modifier, borderColor = LeafCoinGold.copy(alpha = 0.5f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = LeafCoinGold, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(featureTitle, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitleText ?: "Locked on Free Plan • Unlock with $requiredPlanName", fontSize = 11.sp, color = LeafCoinGold)
            }
            TextButton(onClick = onUpgradeClick) {
                Text("Upgrade", fontWeight = FontWeight.Bold)
            }
        }
    }
}
