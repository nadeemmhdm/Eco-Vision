package org.ecovision.app.ui.screens.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import org.ecovision.app.data.Profile
import org.ecovision.app.data.SessionManager
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.EcoVisionAppLogo
import org.ecovision.app.ui.components.PulsingLiveDot

@Composable
fun SplashScreen(
    onNavigateToAuth: () -> Unit,
    onNavigateToHome: (Profile) -> Unit
) {
    val isInitialized by SessionManager.isInitialized.collectAsState()
    val currentProfile by SessionManager.currentProfile.collectAsState()
    var hasNavigated by remember { mutableStateOf(false) }
    var minSplashElapsed by remember { mutableStateOf(false) }

    // Entrance spring animation
    var entered by remember { mutableStateOf(false) }
    val logoScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splash_logo_enter"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "splash_alpha_enter"
    )

    // Continuous motion graphics
    val infiniteTransition = rememberInfiniteTransition(label = "splash_motion")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val ringWave1 by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringWave1"
    )
    val ringWave2 by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringWave2"
    )
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatOffset"
    )
    val barProgress by animateFloatAsState(
        targetValue = if (isInitialized) 1f else 0.65f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "splash_bar"
    )

    LaunchedEffect(Unit) {
        entered = true
        if (!isInitialized) {
            SessionManager.init()
        }
    }

    LaunchedEffect(Unit) {
        delay(850.milliseconds)
        minSplashElapsed = true
    }

    LaunchedEffect(isInitialized, minSplashElapsed, currentProfile) {
        if (!hasNavigated && isInitialized && minSplashElapsed) {
            hasNavigated = true
            val profile = currentProfile
            if (profile != null) {
                onNavigateToHome(profile)
            } else {
                onNavigateToAuth()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF040814),
                        Color(0xFF071B16),
                        Color(0xFF052E20)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Ambient motion graphics expanding eco radar rings
        Canvas(
            modifier = Modifier
                .size(280.dp)
                .alpha(contentAlpha)
        ) {
            val maxR = size.minDimension / 2f
            val alpha1 = ((1.45f - ringWave1) / 0.9f).coerceIn(0f, 1f) * 0.35f
            val alpha2 = ((1.45f - ringWave2) / 0.9f).coerceIn(0f, 1f) * 0.30f

            drawCircle(
                color = EcoEmerald400.copy(alpha = alpha1),
                radius = maxR * ringWave1 * 0.72f,
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawCircle(
                color = LeafCoinGold.copy(alpha = alpha2),
                radius = maxR * ringWave2 * 0.72f,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .alpha(contentAlpha)
                .padding(horizontal = 32.dp)
        ) {
            // Animated Logo Orb
            Box(
                modifier = Modifier
                    .offset(y = floatOffset.dp)
                    .scale(logoScale * pulseScale)
                    .size(144.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                EcoEmerald500.copy(alpha = 0.45f),
                                EcoEmerald600.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.White)
                        .border(2.dp, EcoEmerald400.copy(alpha = 0.75f), RoundedCornerShape(30.dp))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EcoVisionAppLogo(
                        size = 108.dp,
                        contentScale = ContentScale.Fit,
                        framed = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Text(
                text = "EcoVision",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 38.sp,
                    letterSpacing = 1.2.sp
                ),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Smart Waste • Dynamic Pricing • Verified Loop",
                style = MaterialTheme.typography.bodyMedium,
                color = EcoEmerald400,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(30.dp))

            LinearProgressIndicator(
                progress = { barProgress },
                modifier = Modifier
                    .width(170.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = EcoEmerald400,
                trackColor = Color.White.copy(alpha = 0.14f)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                PulsingLiveDot(color = EcoEmerald400, dotSize = 7.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (currentProfile != null) "Restoring session..." else "Connecting circular network...",
                    style = MaterialTheme.typography.labelSmall,
                    color = Slate200
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            val context = LocalContext.current
            val versionName = remember(context) {
                try {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.15"
                } catch (_: Exception) {
                    "1.0.15"
                }
            }
            Text(
                text = "v$versionName • Circular Economy Platform",
                style = MaterialTheme.typography.labelSmall,
                color = Slate400
            )
        }
    }
}
