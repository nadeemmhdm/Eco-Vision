package org.ecovision.app.ui.screens.user

import android.content.ClipData
import android.content.ClipboardManager as AndroidClipboardManager
import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.util.Locale
import java.util.UUID

@Composable
fun LeafCoinWalletScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val scope = rememberCoroutineScope()

    var transactions by remember { mutableStateOf<List<LeafCoinTransaction>>(emptyList()) }
    var availableVouchers by remember { mutableStateOf<List<EcoVoucher>>(emptyList()) }
    var myVoucherRedemptions by remember { mutableStateOf<List<VoucherRedemption>>(emptyList()) }
    var cashRedemptions by remember { mutableStateOf<List<CashRedemption>>(emptyList()) }
    var isLoadingVouchers by remember { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var selectedVoucherForRedeem by remember { mutableStateOf<EcoVoucher?>(null) }

    // Cash Redeem Dialog State (10 Coins = 1 Rupee)
    var showCashRedeemDialog by remember { mutableStateOf(false) }
    var redeemUpiId by remember { mutableStateOf(profile?.upiId ?: "") }
    var redeemHolderName by remember { mutableStateOf(profile?.upiHolderName ?: profile?.fullName ?: "") }
    var redeemCoinsInput by remember { mutableStateOf("1000") }
    var isSubmittingCashRedeem by remember { mutableStateOf(false) }

    val userCoins = profile?.leafCoins ?: 0
    val animatedCoins by animateIntAsState(
        targetValue = userCoins,
        animationSpec = tween(750, easing = FastOutSlowInEasing),
        label = "wallet_coins_count"
    )
    val coinFloatTransition = rememberInfiniteTransition(label = "coin_float")
    val coinFloatY by coinFloatTransition.animateFloat(
        initialValue = -2f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "coin_float_y"
    )

    val isOnline = DeviceLocationHelper.isNetworkAvailable(context)
    val cashEquivalent = userCoins / 10.0

    fun refresh() {
        val currentUser = profile ?: return
        scope.launch {
            isLoadingVouchers = true
            launch { SessionManager.refreshProfile(forceRefresh = true) }
            transactions = SupabaseClient.getLeafCoinTransactions(currentUser.id)
            availableVouchers = SupabaseClient.getVouchers()
            val allCashRedemptions = SupabaseClient.getCashRedemptions()
            cashRedemptions = allCashRedemptions.filter { it.userId == currentUser.id }

            val allVoucherRedemptions = SupabaseClient.getVoucherRedemptions()
            myVoucherRedemptions = allVoucherRedemptions.filter { it.userId == currentUser.id }
            isLoadingVouchers = false
        }
    }

    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    LaunchedEffect(profile?.id, realtimeTick) {
        refresh()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "LeafCoin Wallet",
                subtitle = "Redeem Coins for UPI Cash or Partner Vouchers",
                onBack = onBack
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                FadeSlideIn {
                    LiquidGlassCard(highlightColor = LeafCoinGold) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Total Coins Balance",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    EcoCoinIcon(
                                        size = 38.dp,
                                        modifier = Modifier.offset(y = coinFloatY.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "$animatedCoins",
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = LeafCoinGold,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Redeemable Cash",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "₹${String.format(Locale.US, "%.2f", cashEquivalent)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = EcoEmerald500,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = LeafCoinGold.copy(alpha = 0.15f),
                                    border = androidx.compose.foundation.BorderStroke(0.8.dp, LeafCoinGold.copy(alpha = 0.4f)),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(
                                        text = "10 Coins = ₹1.00",
                                        color = LeafCoinGold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (!isOnline) {
                            Surface(
                                color = CoralRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CoralRed.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Offline Mode: Connect to the internet to redeem vouchers or cash.",
                                    color = CoralRed,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        EcoButton(
                            text = if (!isOnline) "Offline · Internet Required" else if (userCoins >= 1000) "Redeem Coins for Cash via UPI" else "Min ₹100 (1,000 Coins) to Redeem Cash",
                            icon = Icons.Default.CurrencyRupee,
                            enabled = isOnline && userCoins >= 1000,
                            onClick = { showCashRedeemDialog = true }
                        )
                    }
                }
            }

            if (statusMessage != null) {
                item {
                    StatusBadge(text = statusMessage!!, color = EcoEmerald500)
                }
            }

            item {
                SectionHeaderRow(
                    title = "Partner Eco Vouchers",
                    subtitle = "Redeem Coins for shopping & zero-waste rewards"
                )
            }

            if (isLoadingVouchers && availableVouchers.isEmpty()) {
                item {
                    StitchSkeletonCard(height = 120.dp)
                }
            } else if (availableVouchers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CardGiftcard,
                        title = "No Partner Vouchers Yet",
                        subtitle = "New eco-friendly shopping vouchers appear here as soon as partners publish deals.",
                        accentColor = LeafCoinGold
                    )
                }
            } else {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(availableVouchers) { voucher ->
                            val canAfford = isOnline && userCoins >= voucher.coinCost
                            FlippableVoucherCard(
                                voucher = voucher,
                                modifier = Modifier.width(280.dp),
                                onRedeemClick = if (canAfford) {
                                    { selectedVoucherForRedeem = voucher }
                                } else null
                            )
                        }
                    }
                }
            }

            item {
                SectionHeaderRow(
                    title = "Voucher History",
                    subtitle = "Track pending requests & active coupon codes"
                )
            }

            if (myVoucherRedemptions.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No voucher history yet. Request a voucher above to see your waiting list and purchased voucher codes here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                items(myVoucherRedemptions) { red ->
                    val isPending = red.status == "waitlist" || red.status == "pending"
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isPending) LeafCoinGold.copy(alpha = 0.5f) else EcoEmerald500.copy(alpha = 0.6f)
                        ),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = red.voucherTitle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "${red.brandName} · Paid ${red.coinCost} Coins",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                                StatusBadge(
                                    text = if (isPending) "WAITING LIST" else "ACTIVE ✓",
                                    color = if (isPending) LeafCoinGold else EcoEmerald500
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (isPending) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, tint = LeafCoinGold, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Waiting for Admin to issue digital voucher code. Details will be delivered here and to ${profile?.email ?: "your email"}.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EcoEmerald500.copy(alpha = 0.12f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.4f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "VOUCHER DETAILS & CODE",
                                                    color = EcoEmerald500,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = red.voucherDetails ?: "ECO-CLAIMED",
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                )
                                            }
                                            IconButton(onClick = {
                                                red.voucherDetails?.let { code ->
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? AndroidClipboardManager
                                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Voucher Code", code))
                                                    statusMessage = "Copied voucher code to clipboard!"
                                                    SessionManager.showPopup("Voucher Code Copied!", code, PopupType.SUCCESS)
                                                }
                                            }) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = EcoEmerald500)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Voucher code and usage terms delivered to ${red.userEmail ?: profile?.email} ✓",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (cashRedemptions.isNotEmpty()) {
                item {
                    Text(
                        text = "💸 Cash UPI Redemptions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(cashRedemptions) { red ->
                    val isPending = red.status == "waitlist" || red.status == "processing"
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isPending) LeafCoinGold.copy(alpha = 0.4f) else EcoEmerald500.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "₹${String.format(Locale.US, "%.2f", red.cashAmount)} Cash Payout",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "UPI: ${red.upiId} · ${red.coinsAmount} Coins Redeemed",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = if (isPending) "Status: Waiting List Queue (Processing)" else "Status: Settled · Credited to UPI ✓",
                                    color = if (isPending) LeafCoinGold else EcoEmerald500,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            StatusBadge(
                                text = if (isPending) "WAITLIST" else "SETTLED ✓",
                                color = if (isPending) LeafCoinGold else EcoEmerald500
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Coins Activity Ledger",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            if (transactions.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EcoCoinIcon(size = 18.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Initial Welcome Bonus: +50 Coins credited",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LeafCoinGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                items(transactions) { tx ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = tx.type.replace("_", " ").uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (tx.amount > 0) "+${tx.amount}" else "${tx.amount}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (tx.amount > 0) EcoEmerald500 else CoralRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(96.dp)) }
        }

        if (selectedVoucherForRedeem != null) {
            val v = selectedVoucherForRedeem!!
            val rupeeValue = v.coinCost / 10.0
            AlertDialog(
                onDismissRequest = { selectedVoucherForRedeem = null },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                title = { Text("Redeem ${v.brandName} Voucher?", fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        Text("You are redeeming ${v.coinCost} Coins for:")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(v.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(v.description ?: "", fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Value: ₹${String.format(Locale.US, "%.0f", rupeeValue)} (10 Coins = ₹1.00)", color = EcoEmerald500, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "Notice: This request is sent to the Waiting List. Once approved, Admin will issue your official digital voucher code, which will appear in your Wallet and be delivered to your registered email (${profile?.email ?: "account"}).",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Remaining Balance after redemption: ${userCoins - v.coinCost} Coins", color = LeafCoinGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                        onClick = {
                            scope.launch {
                                if (profile != null) {
                                    SupabaseClient.redeemLeafCoins(profile!!.id, v.coinCost, "Redeemed ${v.title}")

                                    val newRedemption = VoucherRedemption(
                                        id = UUID.randomUUID().toString(),
                                        userId = profile!!.id,
                                        userName = profile!!.fullName,
                                        userEmail = profile!!.email,
                                        voucherId = v.id,
                                        voucherTitle = v.title,
                                        brandName = v.brandName,
                                        coinCost = v.coinCost,
                                        status = "waitlist",
                                        createdAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(java.util.Date())
                                    )
                                    SupabaseClient.submitVoucherRedemption(newRedemption)

                                    val msg = "Voucher requested! Added to waiting list."
                                    statusMessage = msg
                                    SessionManager.notifyEvent(
                                        context = context,
                                        title = "Voucher Claim Submitted",
                                        message = "${v.title} (${v.coinCost} Coins) added to waiting list.",
                                        type = PopupType.SUCCESS,
                                        pushNotification = true
                                    )
                                    refresh()
                                }
                            }
                            selectedVoucherForRedeem = null
                        }
                    ) {
                        Text("Confirm & Submit", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedVoucherForRedeem = null }) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }

        if (showCashRedeemDialog) {
            val coinsToRedeem = redeemCoinsInput.toIntOrNull() ?: 0
            val payoutRupees = coinsToRedeem / 10.0
            val isUpiValid = redeemUpiId.contains("@") && redeemUpiId.length >= 5
            val canSubmit = coinsToRedeem in 1000..userCoins && isUpiValid && redeemHolderName.isNotBlank()

            AlertDialog(
                onDismissRequest = { showCashRedeemDialog = false },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EcoCoinIcon(size = 22.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Redeem Coins for Cash", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column {
                        Text(
                            text = "Exchange your verified coins directly for cash sent to your UPI ID.\nRate: 10 Coins = ₹1.00",
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = redeemHolderName,
                            onValueChange = { redeemHolderName = it },
                            label = { Text("Account Holder Name *") },
                            placeholder = { Text("Full name as per bank") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = redeemUpiId,
                            onValueChange = { redeemUpiId = it.trim() },
                            label = { Text("UPI Virtual Payment Address (VPA) *") },
                            placeholder = { Text("e.g. adhil@oksbi") },
                            isError = redeemUpiId.isNotBlank() && !isUpiValid,
                            supportingText = {
                                if (redeemUpiId.isNotBlank() && !isUpiValid) {
                                    Text("Enter valid UPI ID (e.g. name@bank)", color = CoralRed, fontSize = 10.sp)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = redeemCoinsInput,
                            onValueChange = { redeemCoinsInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Coins to Redeem (Min 1,000 Coins = ₹100) *") },
                            supportingText = {
                                if (coinsToRedeem in 1..999) {
                                    Text("Minimum cash redemption is 1,000 Coins (₹100)", color = CoralRed, fontSize = 10.sp)
                                } else if (coinsToRedeem > userCoins) {
                                    Text("Insufficient balance. You have $userCoins Coins", color = CoralRed, fontSize = 10.sp)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Available: $userCoins Coins", fontSize = 11.sp)
                            Text("Payout Amount: ₹${String.format(Locale.US, "%.2f", payoutRupees)}", fontSize = 12.sp, color = EcoEmerald500, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = canSubmit && !isSubmittingCashRedeem,
                        colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                        onClick = {
                            scope.launch {
                                isSubmittingCashRedeem = true
                                if (profile != null) {
                                    SupabaseClient.redeemLeafCoins(profile!!.id, coinsToRedeem, "Redeemed $coinsToRedeem Coins for Cash via UPI")
                                    val newRed = CashRedemption(
                                        id = UUID.randomUUID().toString(),
                                        userId = profile!!.id,
                                        coinsAmount = coinsToRedeem,
                                        cashAmount = payoutRupees,
                                        upiId = redeemUpiId,
                                        holderName = redeemHolderName,
                                        status = "waitlist",
                                        createdAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(java.util.Date())
                                    )
                                    SupabaseClient.submitCashRedemption(newRed)

                                    val updatedProfile = profile!!.copy(upiId = redeemUpiId, upiHolderName = redeemHolderName)
                                    SupabaseClient.updateProfile(updatedProfile)

                                    val cashStr = String.format(Locale.US, "%.2f", payoutRupees)
                                    statusMessage = "Redemption of ₹$cashStr requested! Added to UPI payment waitlist."
                                    SessionManager.notifyEvent(
                                        context = context,
                                        title = "UPI Payout Requested",
                                        message = "₹$cashStr ($coinsToRedeem Coins) sent to $redeemUpiId queue.",
                                        type = PopupType.SUCCESS,
                                        pushNotification = true
                                    )
                                    refresh()
                                }
                                isSubmittingCashRedeem = false
                                showCashRedeemDialog = false
                            }
                        }
                    ) {
                        Text(
                            text = if (isSubmittingCashRedeem) "Submitting..." else "Confirm & Redeem ₹${String.format(Locale.US, "%.2f", payoutRupees)}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCashRedeemDialog = false }) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
    }
}
