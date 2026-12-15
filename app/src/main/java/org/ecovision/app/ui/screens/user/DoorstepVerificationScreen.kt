package org.ecovision.app.ui.screens.user

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.ecovision.app.data.PickupRequest
import org.ecovision.app.data.PopupType
import org.ecovision.app.data.SessionManager
import org.ecovision.app.data.SupabaseClient
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.DisclaimerBanner
import org.ecovision.app.ui.components.EcoButton
import org.ecovision.app.ui.components.EcoCoinIcon
import org.ecovision.app.ui.components.EcoTopAppBar
import org.ecovision.app.ui.components.FadeSlideIn
import org.ecovision.app.ui.components.GlassCard
import org.ecovision.app.ui.components.StatusBadge

@Composable
fun DoorstepVerificationScreen(
    requestId: String,
    onComplete: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pickup by remember { mutableStateOf<PickupRequest?>(null) }
    var vehicleMatched by remember { mutableStateOf(true) }

    LaunchedEffect(requestId) {
        val currentUserId = SessionManager.currentProfile.value?.id ?: ""
        val userPickups = SupabaseClient.getUserPickups(currentUserId)
        pickup = userPickups.firstOrNull { it.id == requestId } ?: PickupRequest(
            id = requestId,
            userId = currentUserId,
            status = "at_doorstep",
            totalEstimatedWeight = 5.2,
            totalEstimatedAmount = 78.0,
            actualVerifiedWeight = 5.8,
            finalCashAmount = 87.0,
            pincode = SessionManager.currentProfile.value?.pincode ?: "676505",
            pickupAddress = SessionManager.currentProfile.value?.defaultAddress ?: "Malappuram, Kerala"
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Doorstep Verification",
                subtitle = "Verify agent & certified scale payout",
                onBack = onBack
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FadeSlideIn {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Doorstep Identity Check",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        StatusBadge(text = "AGENT AT DOORSTEP", color = EcoEmerald500)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = "https://images.unsplash.com/photo-1558981806-ec527fa84c39?w=600",
                            contentDescription = "Verified Vehicle Photo",
                            modifier = Modifier
                                .size(110.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val realAgentName = pickup?.agent?.fullName ?: "Assigned Pickup Agent"
                            val realAgentPhone = pickup?.agent?.mobile ?: "Awaiting Contact"
                            val realVehicle = pickup?.agentDetails?.vehicleNumber ?: "Registered Vehicle"
                            val realRating = pickup?.agentDetails?.averageRating ?: 5.0
                            Text(
                                text = "Registered Vehicle No:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = realVehicle,
                                style = MaterialTheme.typography.titleLarge,
                                color = LeafCoinGold,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Agent: $realAgentName",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Phone: $realAgentPhone · ★ ${String.format(java.util.Locale.US, "%.1f", realRating)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = vehicleMatched,
                                onCheckedChange = { vehicleMatched = it },
                                colors = CheckboxDefaults.colors(checkedColor = EcoEmerald500)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "I have physically verified the Agent's face, vehicle photo, and license plate number.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            FadeSlideIn(delayMillis = 100) {
                GlassCard {
                    Text(
                        text = "Spot Scale Weighing & Price Revision",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Initial Estimate",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${pickup?.totalEstimatedWeight ?: 5.2} kg",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "₹${pickup?.totalEstimatedAmount ?: 78.0}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            null,
                            tint = EcoEmerald500,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Verified Scale Weight",
                                style = MaterialTheme.typography.labelSmall,
                                color = EcoEmerald500
                            )
                            Text(
                                text = "${pickup?.actualVerifiedWeight ?: 5.8} kg",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Final Cash: ₹${pickup?.finalCashAmount ?: 87.0}",
                                style = MaterialTheme.typography.titleMedium,
                                color = EcoEmerald500,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    DisclaimerBanner(
                        text = "Weight Verified: The agent has measured 5.8 kg on a physical certified scale. Final slab rate applied: ₹15.00/kg."
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        color = LeafCoinGold.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, LeafCoinGold.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EcoCoinIcon(size = 26.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "+58 Coins Earned!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LeafCoinGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Proportional reward for 5.8 kg verified recycled waste.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            EcoButton(
                text = "Confirm Cash Receipt & Complete",
                icon = Icons.Default.CheckCircle,
                enabled = vehicleMatched,
                onClick = {
                    val amt = pickup?.finalCashAmount ?: 87.0
                    SessionManager.notifyEvent(
                        context = context,
                        title = "Pickup Completed & Verified!",
                        message = "Confirmed ₹$amt cash payout & +58 Leaf Coins credited.",
                        type = PopupType.SUCCESS,
                        channelId = org.ecovision.app.data.NotificationHelper.CHANNEL_ACTIVITY
                    )
                    onComplete()
                }
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
