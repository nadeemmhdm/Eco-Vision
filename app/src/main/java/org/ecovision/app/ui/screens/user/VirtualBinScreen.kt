package org.ecovision.app.ui.screens.user

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.util.Locale

@Composable
fun VirtualBinScreen(
    onPickupRequested: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val settings by SessionManager.platformSettings.collectAsState()
    val scope = rememberCoroutineScope()

    var binItems by remember { mutableStateOf<List<VirtualBinItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var deliveryAddress by remember { mutableStateOf(profile?.defaultAddress ?: "Flat 4B, Kakkanad, Kochi") }
    var deliveryPincode by remember { mutableStateOf(profile?.pincode ?: "682030") }

    fun refreshBin() {
        if (profile != null) {
            scope.launch {
                isLoading = true
                binItems = SupabaseClient.getVirtualBin(profile!!.id)
                isLoading = false
            }
        } else {
            isLoading = false
        }
    }

    LaunchedEffect(profile?.id) {
        refreshBin()
    }

    val totalWeight = binItems.sumOf { it.estimatedWeightKg }
    val totalAmount = binItems.sumOf { it.estimatedPrice }
    val thresholdAmount = settings.minPickupThresholdAmount
    val thresholdWeight = settings.minPickupThresholdWeight

    // Threshold rule: Met if either total value >= threshold OR total weight >= threshold
    val isThresholdMet = totalAmount >= thresholdAmount || totalWeight >= thresholdWeight

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Raw Waste Virtual Bin",
                subtitle = "Collect recyclables until doorstep pickup unlocks",
                onBack = onBack
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            FadeSlideIn {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Accumulated Bin Total",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "₹${String.format(Locale.US, "%.2f", totalAmount)}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = EcoEmerald500,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${String.format(Locale.US, "%.1f", totalWeight)} kg",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${binItems.size} items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    ThresholdProgressBar(
                        currentValue = totalAmount,
                        thresholdValue = thresholdAmount,
                        unit = "₹",
                        isMet = isThresholdMet
                    )

                    if (!isThresholdMet) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "🔒 Pickup Request Locked: Accumulate at least ₹$thresholdAmount or $thresholdWeight kg of recyclables to request free doorstep collection.",
                            fontSize = 11.sp,
                            color = LeafCoinGold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            SectionHeaderRow(
                title = "Items in Virtual Bin",
                subtitle = if (binItems.isEmpty()) "Scan waste items to add them here" else "${binItems.size} verified items ready"
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (isLoading) {
                StitchSkeletonCard(height = 120.dp)
                Spacer(modifier = Modifier.weight(1f))
            } else if (binItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyStateCard(
                        icon = Icons.Default.DeleteOutline,
                        title = "Your Virtual Bin is Empty",
                        subtitle = "Scan plastic bottles, cardboard, glass, or aluminum using the AI Waste Scanner to fill your bin and unlock free pickup."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(binItems) { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.imageUrl != null) {
                                    AsyncImage(
                                        model = item.imageUrl,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.categoryId.replace("_", " ").uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Weight: ${item.estimatedWeightKg} kg · AI Match: ${item.aiConfidence}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹${String.format(Locale.US, "%.2f", item.estimatedPrice)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EcoEmerald500,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                SupabaseClient.deleteVirtualBinItem(item.id)
                                                SessionManager.showPopup("Item Removed", "Removed item from your Virtual Bin.", PopupType.INFO)
                                                refreshBin()
                                            }
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, null, tint = CoralRed.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            DisclaimerBanner()
            Spacer(modifier = Modifier.height(12.dp))

            EcoButton(
                text = if (isThresholdMet) "Request Doorstep Pickup" else "Threshold Not Met (Need ₹$thresholdAmount)",
                icon = if (isThresholdMet) Icons.Default.LocalShipping else Icons.Default.Lock,
                enabled = isThresholdMet && binItems.isNotEmpty(),
                onClick = {
                    if (profile?.kycStatus == "verified") {
                        showConfirmDialog = true
                    } else {
                        SessionManager.showPopup(
                            "KYC Verification Required",
                            "Please complete and verify your KYC in Profile & Account before requesting a doorstep pickup.",
                            PopupType.WARNING
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.height(92.dp))
        }

        if (showConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showConfirmDialog = false },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                title = { Text("Confirm Pickup Request", fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        Text("Doorstep pickup will be assigned to a verified agent in your zone ($deliveryPincode).")
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = deliveryAddress,
                            onValueChange = { deliveryAddress = it },
                            label = { Text("Pickup Address") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = deliveryPincode,
                            onValueChange = { deliveryPincode = it },
                            label = { Text("Pincode / Zone") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Estimated Cash Payout: ₹${String.format(Locale.US, "%.2f", totalAmount)} (${String.format(Locale.US, "%.1f", totalWeight)} kg)",
                            color = EcoEmerald500,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                        onClick = {
                            showConfirmDialog = false
                            scope.launch {
                                if (profile != null) {
                                    val req = SupabaseClient.createPickupRequest(
                                        userId = profile!!.id,
                                        pincode = deliveryPincode,
                                        address = deliveryAddress,
                                        totalWeight = totalWeight,
                                        totalAmount = totalAmount,
                                        binItemIds = binItems.map { it.id },
                                        district = profile!!.district,
                                        scannedImages = binItems.mapNotNull { it.imageUrl }.filter { it.isNotBlank() }.distinct()
                                    )
                                    if (req != null) {
                                        SessionManager.notifyEvent(
                                            context = context,
                                            title = "Doorstep Pickup Requested!",
                                            message = "Assigned to $deliveryPincode zone · Est. ₹${String.format(Locale.US, "%.0f", totalAmount)}.",
                                            type = PopupType.SUCCESS,
                                            pushNotification = true
                                        )
                                        onPickupRequested()
                                    }
                                }
                            }
                        }
                    ) {
                        Text("Confirm Request", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmDialog = false }) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
    }
}
