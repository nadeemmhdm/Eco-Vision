package org.ecovision.app.ui.screens.maintenance

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.ecovision.app.data.SessionManager
import org.ecovision.app.data.SupabaseClient
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.AnimatedEcoLogo
import org.ecovision.app.ui.components.EcoButton
import org.ecovision.app.ui.components.GlassCard

@Composable
fun MaintenanceScreen(
    onRecovery: () -> Unit,
    onAdminSignIn: (() -> Unit)? = null
) {
    val settings by SessionManager.platformSettings.collectAsState()
    val profile by SessionManager.currentProfile.collectAsState()
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "maint_pulse")
    val iconScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "maint_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedEcoLogo(size = 56.dp, glowColor = LeafCoinGold)
                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(iconScale)
                        .clip(RoundedCornerShape(20.dp))
                        .background(LeafCoinGold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Construction,
                        contentDescription = "Maintenance",
                        tint = LeafCoinGold,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Platform Maintenance",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = settings.maintenanceNotice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (settings.estimatedRecovery != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Estimated Recovery: ${settings.estimatedRecovery}",
                            fontSize = 12.sp,
                            color = LeafCoinGold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                EcoButton(
                    text = if (isChecking) "Checking..." else "Refresh Status",
                    icon = Icons.Default.Refresh,
                    onClick = {
                        scope.launch {
                            isChecking = true
                            val fresh = SupabaseClient.getPlatformSettings()
                            if (fresh != null) {
                                SessionManager.updateSettings(fresh)
                                if (!fresh.maintenanceMode) {
                                    onRecovery()
                                }
                            }
                            isChecking = false
                        }
                    }
                )

                if (profile == null && onAdminSignIn != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onAdminSignIn) {
                        Text(
                            text = "Administrator Sign In",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
