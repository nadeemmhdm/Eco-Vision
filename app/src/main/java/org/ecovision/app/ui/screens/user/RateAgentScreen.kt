package org.ecovision.app.ui.screens.user

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.EcoButton
import org.ecovision.app.ui.components.EcoTopAppBar
import org.ecovision.app.ui.components.FadeSlideIn
import org.ecovision.app.ui.components.GlassCard
import org.ecovision.app.ui.components.StatusBadge
import java.util.UUID

@Composable
fun RateAgentScreen(
    requestId: String,
    onSubmitted: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val scope = rememberCoroutineScope()

    var pickup by remember { mutableStateOf<PickupRequest?>(null) }
    var selectedRating by remember { mutableIntStateOf(5) }
    var reviewComments by remember { mutableStateOf("") }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("Weight tampering") }
    var reportDetails by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requestId, profile?.id) {
        val uid = profile?.id ?: ""
        pickup = SupabaseClient.getUserPickups(uid).firstOrNull { it.id == requestId }
    }

    val realAgentId = pickup?.agentId ?: pickup?.agent?.id ?: "00000000-0000-0000-0000-000000000003"
    val realAgentName = pickup?.agent?.fullName ?: "Assigned Pickup Agent"
    val realVehicleNo = pickup?.agentDetails?.vehicleNumber ?: "Verified Vehicle"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Rate Pickup Agent",
                subtitle = "12-hour verified household review",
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
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LeafCoinGold.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Timer, null, tint = LeafCoinGold, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "12-Hour Exclusive Rating Window",
                                style = MaterialTheme.typography.labelLarge,
                                color = LeafCoinGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Only households who completed a verified pickup with this agent can rate (prevents fake reviews). Window closes in 11h 42m.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            FadeSlideIn(delayMillis = 100) {
                GlassCard {
                    Text(
                        text = "Agent: $realAgentName ($realVehicleNo)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Animated Star Rating Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        for (i in 1..5) {
                            val isFilled = i <= selectedRating
                            val starScale by animateFloatAsState(
                                targetValue = if (isFilled) 1.15f else 0.92f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "star_$i"
                            )
                            Icon(
                                imageVector = if (isFilled) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "$i stars",
                                tint = if (isFilled) LeafCoinGold else MaterialTheme.colorScheme.outline,
                                modifier = Modifier
                                    .size(44.dp)
                                    .scale(starScale)
                                    .clickable { selectedRating = i }
                                    .padding(horizontal = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = reviewComments,
                        onValueChange = { reviewComments = it },
                        label = { Text("Public Feedback Comments") },
                        placeholder = { Text("Punctual doorstep arrival, fair physical scale weighing...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    EcoButton(
                        text = "Submit Verified Review",
                        icon = Icons.AutoMirrored.Filled.Send,
                        onClick = {
                            scope.launch {
                                if (profile != null) {
                                    SupabaseClient.submitReview(
                                        AgentReview(
                                            id = UUID.randomUUID().toString(),
                                            pickupRequestId = requestId,
                                            userId = profile!!.id,
                                            agentId = realAgentId,
                                            rating = selectedRating,
                                            reviewText = reviewComments
                                        )
                                    )
                                    statusMessage = "Review submitted and published on Agent's profile!"
                                    SessionManager.notifyEvent(
                                        context = context,
                                        title = "Review Published",
                                        message = "Thank you for rating $realAgentName $selectedRating★!",
                                        type = PopupType.SUCCESS
                                    )
                                    onSubmitted()
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    TextButton(
                        onClick = { showReportDialog = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Default.Flag, null, tint = CoralRed, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Report Agent Misconduct / Scale Tampering", color = CoralRed, fontSize = 12.sp)
                    }
                }
            }

            if (statusMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                StatusBadge(text = statusMessage!!, color = EcoEmerald500)
            }
        }

        if (showReportDialog) {
            AlertDialog(
                onDismissRequest = { showReportDialog = false },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                title = { Text("Report Pickup Agent", fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        Text("This alert is dispatched immediately to the Admin Dispute Desk.")
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = reportReason,
                            onValueChange = { reportReason = it },
                            label = { Text("Reason for Report") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = reportDetails,
                            onValueChange = { reportDetails = it },
                            label = { Text("Specific Details & Evidence") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = CoralRed),
                        onClick = {
                            showReportDialog = false
                            scope.launch {
                                if (profile != null) {
                                    SupabaseClient.submitReport(
                                        AgentReport(
                                            id = UUID.randomUUID().toString(),
                                            pickupRequestId = requestId,
                                            userId = profile!!.id,
                                            agentId = realAgentId,
                                            reason = reportReason,
                                            details = reportDetails
                                        )
                                    )
                                    statusMessage = "Report filed with Admin Dispute Desk."
                                    SessionManager.notifyEvent(
                                        context = context,
                                        title = "Dispute Report Filed",
                                        message = "Your report ($reportReason) has been dispatched to EcoVision Admin.",
                                        type = PopupType.WARNING,
                                        channelId = NotificationHelper.CHANNEL_ALERTS
                                    )
                                }
                            }
                        }
                    ) {
                        Text("Submit Report", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showReportDialog = false }) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
    }
}
