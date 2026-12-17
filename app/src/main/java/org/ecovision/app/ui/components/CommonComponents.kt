package org.ecovision.app.ui.components

import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import kotlin.math.roundToInt
import org.ecovision.app.R
import org.ecovision.app.data.AdminNotification
import org.ecovision.app.data.EcoVoucher
import org.ecovision.app.data.InAppPopupMessage
import org.ecovision.app.data.PopupType
import org.ecovision.app.data.Profile
import org.ecovision.app.data.SessionManager
import org.ecovision.app.data.UserRole
import org.ecovision.app.theme.*

/**
 * Official EcoVision Waste Management Truck Logo Composable
 */
@Composable
fun EcoVisionAppLogo(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    contentScale: ContentScale = ContentScale.Fit,
    framed: Boolean = true
) {
    val shape = RoundedCornerShape(26)
    Image(
        painter = painterResource(id = R.drawable.app_logo),
        contentDescription = "EcoVision Logo",
        modifier = modifier
            .size(size)
            .then(
                if (framed) {
                    Modifier
                        .clip(shape)
                        .background(Color.White)
                        .border(1.dp, EcoEmerald400.copy(alpha = 0.45f), shape)
                        .padding(3.dp)
                } else {
                    Modifier
                }
            ),
        contentScale = contentScale
    )
}

/**
 * Animated EcoVision Brand Emblem with ambient breathing halo & subtle vertical float.
 */
@Composable
fun AnimatedEcoLogo(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 64.dp,
    glowColor: Color = EcoEmerald500,
    enableFloat: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "eco_logo_motion")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eco_logo_scale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eco_logo_glow"
    )
    val floatY by infiniteTransition.animateFloat(
        initialValue = if (enableFloat) -3f else 0f,
        targetValue = if (enableFloat) 3f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eco_logo_float"
    )

    Box(
        modifier = modifier
            .size(size + 8.dp)
            .offset(y = floatY.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = glowAlpha), Color.Transparent)
                    )
                )
        )
        EcoVisionAppLogo(
            size = size,
            framed = true
        )
    }
}

/**
 * Pulsing live indicator dot with expanding ripple ring.
 */
@Composable
fun PulsingLiveDot(
    color: Color = EcoEmerald500,
    dotSize: androidx.compose.ui.unit.Dp = 8.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "live_dot")
    val ringScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "live_dot_scale"
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "live_dot_alpha"
    )
    Box(
        modifier = Modifier.size(dotSize * 2.2f),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .scale(ringScale)
                .clip(CircleShape)
                .background(color.copy(alpha = ringAlpha))
        )
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Subtle Fade + Vertical Slide entrance wrapper for cards & sections.
 */
@Composable
fun FadeSlideIn(
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.fadeIn(tween(340, easing = FastOutSlowInEasing)) +
            androidx.compose.animation.slideInVertically(
                initialOffsetY = { it / 8 },
                animationSpec = tween(360, easing = FastOutSlowInEasing)
            )
    ) {
        content()
    }
}

/**
 * Custom Coin Design with Center Leaf Motif:
 * A minted circular coin with beveled metallic golden rim, inner milled concentric ring,
 * and a stylized organic green leaf centered inside the coin.
 */
@Composable
fun EcoCoinIcon(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 24.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFDF70),
                        Color(0xFFF59E0B),
                        Color(0xFFB45309)
                    )
                )
            )
            .border(
                width = (size.value * 0.08f).coerceAtLeast(1f).dp,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFBEB), Color(0xFFD97706), Color(0xFF78350F))
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        // Inner milled rim of the coin
        Box(
            modifier = Modifier
                .fillMaxSize(0.82f)
                .clip(CircleShape)
                .background(Color(0xFFFEF3C7).copy(alpha = 0.15f))
                .border(
                    width = (size.value * 0.04f).coerceAtLeast(0.75f).dp,
                    color = Color(0xFF78350F).copy(alpha = 0.5f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            // Stylized Leaf Emblem in the Center of the Coin
            Icon(
                imageVector = Icons.Default.Eco,
                contentDescription = "Coin",
                tint = Color(0xFF047857),
                modifier = Modifier.fillMaxSize(0.68f)
            )
        }
    }
}

/**
 * BoxIcon Component:
 * Clean square-rounded container with background, border, and centered icon
 * inspired by modern Boxicons design.
 */
@Composable
fun BoxIcon(
    icon: ImageVector,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 36.dp,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp,
    boxColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    iconColor: Color = MaterialTheme.colorScheme.primary,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    cornerRadius: androidx.compose.ui.unit.Dp = 10.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(boxColor)
            .border(1.dp, borderColor, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun EcoHeader(
    title: String,
    subtitle: String? = null,
    onProfileClick: () -> Unit,
    onWalletClick: () -> Unit
) {
    val profile by SessionManager.currentProfile.collectAsState()
    val themeMode by SessionManager.themeMode.collectAsState()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EcoVisionAppLogo(
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Coins Counter Pill (Only for Household Users)
                    if (profile != null && (profile?.role == "user" || profile?.role == null)) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .clickable { onWalletClick() }
                                .padding(end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EcoCoinIcon(size = 18.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${profile?.leafCoins ?: 0}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LeafCoinGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else if (profile != null) {
                        // Role Badge for Admin, Agent, Company
                        val badgeColor = when (profile?.role) {
                            "admin" -> Color(0xFFF472B6)
                            "agent" -> LeafCoinGold
                            "company" -> Color(0xFF60A5FA)
                            else -> EcoEmerald400
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = badgeColor.copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text(
                                text = (profile?.role ?: "").uppercase(),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = badgeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Auto/Light/Dark Theme Switcher Quick Toggle
                    IconButton(
                        onClick = { SessionManager.toggleThemeMode() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = when (themeMode) {
                                ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                                ThemeMode.LIGHT -> Icons.Default.LightMode
                                ThemeMode.DARK -> Icons.Default.DarkMode
                            },
                            contentDescription = "Toggle Theme (Auto / Light / Dark)",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Profile Avatar
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { onProfileClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RoleSwitcherPill() {
    val profile by SessionManager.currentProfile.collectAsState()
    val scope = rememberCoroutineScope()
    val currentRoleCode = profile?.role ?: "user"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val roles = listOf(
            UserRole.USER to "Seller",
            UserRole.AGENT to "Agent",
            UserRole.COMPANY to "Recycler",
            UserRole.ADMIN to "Admin"
        )

        for ((role, label) in roles) {
            val isSelected = currentRoleCode == role.code
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) EcoEmerald600 else Color.Transparent)
                    .clickable {
                        // Role switching is only permitted via authenticated sign-in
                    }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Clean, conflict-free Top App Bar that extends behind the status bar and adds
 * statusBarsPadding() internally so there are zero double-padding gaps or status bar overlaps.
 */
@Composable
fun EcoTopAppBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(2f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                } else {
                    Spacer(modifier = Modifier.width(6.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    content = actions
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), thickness = 0.75.dp)
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.ExtraBold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionText != null && onActionClick != null) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onActionClick() }
            ) {
                Text(
                    text = actionText,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color = EcoEmerald500,
    ctaText: String? = null,
    onCtaClick: (() -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "empty_float")
    val floatY by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "empty_float_y"
    )

    GlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .offset(y = floatY.dp)
                    .size(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
            if (ctaText != null && onCtaClick != null) {
                Spacer(modifier = Modifier.height(14.dp))
                EcoButton(
                    text = ctaText,
                    onClick = onCtaClick,
                    modifier = Modifier.fillMaxWidth(0.85f)
                )
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = if (isDark) {
                        listOf(
                            Color.White.copy(alpha = 0.22f),
                            borderColor.copy(alpha = 0.55f),
                            EcoEmerald500.copy(alpha = 0.20f)
                        )
                    } else {
                        listOf(
                            EcoEmerald500.copy(alpha = 0.25f),
                            borderColor.copy(alpha = 0.65f),
                            Color.White
                        )
                    }
                ),
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        color = backgroundColor,
        shadowElevation = if (isDark) 6.dp else 3.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

@Composable
fun StitchSkeletonCard(
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 110.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val shimmerShift by infiniteTransition.animateFloat(
        initialValue = -350f,
        targetValue = 950f,
        animationSpec = infiniteRepeatable(
            animation = tween(1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeleton_shift"
    )
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(baseColor, highlightColor.copy(alpha = 0.85f), baseColor),
                    start = Offset(shimmerShift, 0f),
                    end = Offset(shimmerShift + 280f, 180f)
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    )
}

@Composable
fun StatusBadge(
    text: String,
    color: Color = EcoEmerald500,
    backgroundColor: Color = color.copy(alpha = 0.14f)
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(backgroundColor)
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EcoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    isSecondary: Boolean = false,
    isLoading: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.965f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "btn_press_scale"
    )

    val containerModifier = if (isSecondary) {
        Modifier
            .background(
                if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(999.dp)
            )
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
    } else if (enabled) {
        Modifier
            .background(
                Brush.horizontalGradient(
                    colors = listOf(EcoEmerald500, EcoEmerald600, EcoEmerald700)
                ),
                RoundedCornerShape(999.dp)
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.38f),
                        Color.Transparent
                    )
                ),
                shape = RoundedCornerShape(999.dp)
            )
    } else {
        Modifier.background(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
            RoundedCornerShape(999.dp)
        )
    }

    val fgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        isSecondary -> MaterialTheme.colorScheme.primary
        else -> Color.White
    }

    Surface(
        onClick = { if (enabled && !isLoading) onClick() },
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(999.dp),
        color = Color.Transparent,
        shadowElevation = if (enabled && !isSecondary) 6.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .scale(pressScale)
            .clip(RoundedCornerShape(999.dp))
            .then(containerModifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = fgColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = fgColor,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DisclaimerBanner(
    text: String = "Physical Weighing Scale Disclaimer: AI estimation is approximate. Final cash payout will be determined only after the Pickup Agent weighs the batch on a certified physical scale."
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        color = if (isDark) Color(0xFF2E1A04) else Color(0xFFFEF3C7),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isDark) Color(0xFF78350F) else Color(0xFFF59E0B).copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Notice",
                tint = if (isDark) LeafCoinGold else Color(0xFFB45309),
                modifier = Modifier
                    .size(20.dp)
                    .padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = if (isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
            )
        }
    }
}

@Composable
fun ThresholdProgressBar(
    currentValue: Double,
    thresholdValue: Double = 100.0,
    unit: String = "₹",
    isMet: Boolean
) {
    val targetProgress = (currentValue / thresholdValue).toFloat().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "threshold_progress"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Minimum Pickup Threshold ($unit$thresholdValue)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$unit${String.format("%.1f", currentValue)} / $unit$thresholdValue",
                style = MaterialTheme.typography.labelSmall,
                color = if (isMet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (isMet) EcoEmerald500 else LeafCoinGold,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

/**
 * Modern Live Tracking Card (Exact Match to User Reference Image 3):
 * Features:
 * - Green Scheduled Slot Header Banner with "✓ On Time"
 * - Live Tracking indicator with 4-step Horizontal Stepper:
 *   Request Placed -> Agent Assigned -> On the Way -> Arriving Soon
 * - Route map card with curved track, delivery vehicle, destination pin, and floating ETA pill
 * - Driver profile (Photo/Avatar, verified badge, rating) + Vehicle badge (Plate, Model)
 * - 3 Action pills: Call, Chat, Verify Vehicle / Action
 */
@Composable
fun Image3PickupLiveCard(
    modifier: Modifier = Modifier,
    scheduledSlot: String = "Today, 4:00 PM - 5:00 PM",
    isOnTime: Boolean = true,
    step: Int = 3, // 1: Request Placed, 2: Agent Assigned, 3: On the Way, 4: Arriving Soon
    etaMinutes: Int = 12,
    agentName: String = "Awaiting Agent",
    agentRole: String = "Pickup Agent",
    agentRating: String = "5.0",
    vehiclePlate: String = "Pending",
    vehicleType: String = "Green Van",
    addressText: String? = null,
    agentLat: Double? = null,
    agentLng: Double? = null,
    onCallClick: () -> Unit = {},
    onChatClick: () -> Unit = {},
    onVerifyClick: () -> Unit = {},
    verifyButtonText: String = "Verify Vehicle",
    verifyButtonIcon: ImageVector = Icons.Default.VerifiedUser
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val context = LocalContext.current

    // Native 60fps route animation
    val routeTransition = rememberInfiniteTransition(label = "live_route_motion")
    val truckProgress by routeTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "truck_progress"
    )
    val dashPhase by routeTransition.animateFloat(
        initialValue = 0f,
        targetValue = 40f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dash_phase"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Green Scheduled Banner
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(EcoEmerald700, EcoEmerald600, EcoEmerald500)
                    )
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalShipping,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pickup Scheduled",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = scheduledSlot,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 11.sp
                    )
                }
                if (isOnTime) {
                    Surface(
                        color = Color(0xFF022C22).copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Check, null, tint = EcoEmerald300, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("On Time", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Track Your Pickup Header + Live Pulse Dot
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pickup Progress",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulsingLiveDot(color = EcoEmerald500, dotSize = 7.dp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Live GPS Tracking",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        // 3. 4-Step Horizontal Stepper
        val stepLabels = listOf("Request\nPlaced", "Agent\nAssigned", "On the\nWay", "Arriving\nSoon")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 1..4) {
                val isCompleted = step > i
                val isActive = step == i

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCompleted || isActive -> EcoEmerald500
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isCompleted -> Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            isActive -> Icon(Icons.Default.LocalShipping, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            else -> Icon(Icons.Default.Home, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stepLabels[i - 1],
                        fontSize = 9.sp,
                        color = if (isActive || isCompleted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        lineHeight = 11.sp
                    )
                }

                if (i < 4) {
                    val connectorFill by animateFloatAsState(
                        targetValue = if (step > i) 1f else 0f,
                        animationSpec = tween(500, easing = FastOutSlowInEasing),
                        label = "step_conn_$i"
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.65f)
                            .padding(bottom = 18.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(connectorFill)
                                .background(EcoEmerald500)
                        )
                    }
                }
            }
        }

        // 4. Real Google Maps Live Tracking WebView (with Canvas fallback when offline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isDark) Color(0xFF0A1624) else Color(0xFFE7F2EC))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            val isOnline = org.ecovision.app.data.DeviceLocationHelper.isNetworkAvailable(context)
            val destQuery = Uri.encode(addressText?.takeIf { it.isNotBlank() } ?: "Malappuram, Kerala")
            val embedUrl = if (agentLat != null && agentLng != null) {
                "https://maps.google.com/maps?saddr=$agentLat,$agentLng&daddr=$destQuery&output=embed"
            } else {
                "https://maps.google.com/maps?q=$destQuery&z=15&output=embed"
            }
            val embedHtml = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
                  <style>
                    html, body { margin: 0; padding: 0; width: 100%; height: 100%; overflow: hidden; background: transparent; }
                    iframe { border: 0; width: 100%; height: 100%; display: block; }
                  </style>
                </head>
                <body>
                  <iframe src="$embedUrl" allowfullscreen loading="lazy" referrerpolicy="no-referrer-when-downgrade"></iframe>
                </body>
                </html>
            """.trimIndent()
            if (isOnline) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        android.webkit.WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = android.webkit.WebViewClient()
                            tag = embedUrl
                            loadDataWithBaseURL("https://maps.google.com", embedHtml, "text/html", "UTF-8", null)
                        }
                    },
                    update = { webView ->
                        if (webView.tag != embedUrl) {
                            webView.tag = embedUrl
                            webView.loadDataWithBaseURL("https://maps.google.com", embedHtml, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val roadColor = if (isDark) Color(0xFF16273B) else Color(0xFFFFFFFF)
                val gridColor = if (isDark) Color(0xFF1D334D).copy(alpha = 0.6f) else Color(0xFFCFE4DA)
                val parkColor = if (isDark) Color(0xFF0E2A25) else Color(0xFFD2EBDD)

                // Stylized map green zones
                drawRoundRect(
                    color = parkColor,
                    topLeft = Offset(w * 0.08f, h * 0.18f),
                    size = Size(w * 0.24f, h * 0.34f),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )
                drawRoundRect(
                    color = parkColor,
                    topLeft = Offset(w * 0.68f, h * 0.50f),
                    size = Size(w * 0.22f, h * 0.34f),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )

                // City road network grid
                for (i in 1..4) {
                    val y = h * (i / 5f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.5.dp.toPx())
                }
                for (j in 1..5) {
                    val x = w * (j / 6f)
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.5.dp.toPx())
                }
                // Main arterial avenue
                drawLine(roadColor, Offset(0f, h * 0.62f), Offset(w, h * 0.34f), strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
                drawLine(roadColor, Offset(w * 0.36f, 0f), Offset(w * 0.56f, h), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)

                // Curved route from Truck Start (bottom-left) to Destination Home (top-right)
                val p0 = Offset(w * 0.16f, h * 0.72f)
                val p1 = Offset(w * 0.44f, h * 0.78f)
                val p2 = Offset(w * 0.56f, h * 0.30f)
                val p3 = Offset(w * 0.84f, h * 0.36f)

                val routePath = Path().apply {
                    moveTo(p0.x, p0.y)
                    cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
                }

                // Soft glow under route
                drawPath(
                    path = routePath,
                    color = EcoEmerald500.copy(alpha = 0.22f),
                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                )
                // Animated dashed route line
                drawPath(
                    path = routePath,
                    color = EcoEmerald500,
                    style = Stroke(
                        width = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), dashPhase)
                    )
                )

                // Destination Home Beacon
                drawCircle(EcoEmerald500.copy(alpha = 0.22f), radius = 16.dp.toPx(), center = p3)
                drawCircle(Color.White, radius = 9.dp.toPx(), center = p3)
                drawCircle(EcoEmerald600, radius = 6.dp.toPx(), center = p3)

                // Cubic Bezier interpolation for moving truck position
                val t = truckProgress
                val u = 1f - t
                val tx = u * u * u * p0.x + 3 * u * u * t * p1.x + 3 * u * t * t * p2.x + t * t * t * p3.x
                val ty = u * u * u * p0.y + 3 * u * u * t * p1.y + 3 * u * t * t * p2.y + t * t * t * p3.y
                val truckPos = Offset(tx, ty)

                drawCircle(EcoEmerald400.copy(alpha = 0.28f), radius = 20.dp.toPx(), center = truckPos)
                drawCircle(Color.White, radius = 13.dp.toPx(), center = truckPos)
                drawCircle(EcoEmerald600, radius = 10.dp.toPx(), center = truckPos)
            }
            }

            // Top-Left Clean Route Status Pill
            Surface(
                color = if (isDark) Slate900.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.94f),
                shape = RoundedCornerShape(999.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PulsingLiveDot(color = EcoEmerald500, dotSize = 6.dp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "En Route • 1.8 km",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Top-Right Google Maps Launcher Pill
            Surface(
                color = Color(0xFF0F172A).copy(alpha = 0.86f),
                shape = RoundedCornerShape(999.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald400.copy(alpha = 0.45f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        try {
                            val dest = Uri.encode(addressText?.takeIf { it.isNotBlank() } ?: "Malappuram, Kerala")
                            val mapUri = if (agentLat != null && agentLng != null) {
                                Uri.parse("https://www.google.com/maps/dir/?api=1&origin=$agentLat,$agentLng&destination=$dest&travelmode=driving")
                            } else {
                                Uri.parse("https://www.google.com/maps/search/?api=1&query=$dest")
                            }
                            context.startActivity(Intent(Intent.ACTION_VIEW, mapUri))
                        } catch (_: Exception) {
                            val webUri = Uri.parse("https://maps.google.com/?q=11.0570,76.0770")
                            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                        }
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Navigation, null, tint = EcoEmerald400, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Maps ↗", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Bottom-Left Non-Overlapping ETA Floating Badge
            Surface(
                color = if (isDark) Slate900.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.96f),
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 4.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Schedule, null, tint = EcoEmerald500, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (etaMinutes <= 0) "At Doorstep" else "ETA $etaMinutes min",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Bottom-Right Destination Label
            Surface(
                color = if (isDark) Slate900.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.92f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Home, null, tint = EcoEmerald600, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Your Location", color = MaterialTheme.colorScheme.onSurface, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 5. Driver & Vehicle Details Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(44.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(EcoEmerald700),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = agentName.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString(""),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(EcoEmerald400)
                            .border(1.5.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            .align(Alignment.BottomEnd),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(9.dp))
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1.25f)) {
                    Text(
                        text = agentName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = agentRole,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "★ $agentRating",
                        style = MaterialTheme.typography.bodySmall,
                        color = LeafCoinGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocalShipping, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = vehiclePlate,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = vehicleType,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (addressText != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Place, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = addressText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 6. 2 Action Pill Buttons (visible only after an agent accepts the pickup)
        if (isOnTime) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCallClick,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Default.Phone, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = onVerifyClick,
                    modifier = Modifier.weight(1.5f).height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(verifyButtonIcon, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(verifyButtonText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Modern Floating Bottom Navigation Bar with Center Elevated Scanner FAB
 * Matches Image 1, Image 2, and Image 3 navigation docks.
 */
@Composable
fun EcoFloatingBottomBar(
    currentRoute: String?,
    role: String?,
    onNavigate: (String) -> Unit,
    onCenterScanClick: () -> Unit
) {
    val item1Selected = when (role) {
        "company" -> currentRoute == "company_dashboard"
        "admin" -> currentRoute == "admin_dashboard"
        "agent" -> currentRoute == "agent_dashboard"
        else -> currentRoute == "user_home"
    }
    val item2Selected = when (role) {
        "company" -> currentRoute == "company_orders"
        "admin" -> currentRoute == "admin_users"
        "agent" -> currentRoute == "agent_pickups"
        else -> currentRoute == "virtual_bin"
    }
    val item3Selected = when (role) {
        "company" -> currentRoute == "company_esg"
        "admin" -> currentRoute == "admin_payouts"
        "agent" -> currentRoute == "agent_history"
        else -> currentRoute == "wallet" || currentRoute == "leaf_coins"
    }
    val item4Selected = currentRoute in listOf("settings", "profile", "about", "terms", "privacy_policy", "faq")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        // Full-bleed Bottom Dock Surface extending behind navigation bar insets cleanly
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 18.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(66.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Item 1: Home
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BottomNavIconItem(
                        label = "Home",
                        icon = Icons.Default.Home,
                        isSelected = item1Selected,
                        onClick = {
                            when (role) {
                                "agent" -> onNavigate("agent_dashboard")
                                "company" -> onNavigate("company_dashboard")
                                "admin" -> onNavigate("admin_dashboard")
                                else -> onNavigate("user_home")
                            }
                        }
                    )
                }

                // Item 2: Operations / Pickups / Orders / User Governance
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BottomNavIconItem(
                        label = when (role) {
                            "company" -> "Orders"
                            "admin" -> "Users"
                            "agent" -> "Pickups"
                            else -> "Bin"
                        },
                        icon = when (role) {
                            "company" -> Icons.Default.Inventory
                            "admin" -> Icons.Default.People
                            "agent" -> Icons.Default.LocalShipping
                            else -> Icons.Default.DeleteOutline
                        },
                        isSelected = item2Selected,
                        onClick = {
                            when (role) {
                                "agent" -> onNavigate("agent_pickups")
                                "company" -> onNavigate("company_orders")
                                "admin" -> onNavigate("admin_users")
                                else -> onNavigate("virtual_bin")
                            }
                        }
                    )
                }

                // Spacer for the center elevated floating button (hidden for Agent role)
                if (role != "agent") {
                    Spacer(modifier = Modifier.width(64.dp))
                }

                // Item 3: Wallet / Redeems / History / ESG
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BottomNavIconItem(
                        label = when (role) {
                            "company" -> "ESG"
                            "admin" -> "Payouts"
                            "agent" -> "History"
                            else -> "Wallet"
                        },
                        icon = when (role) {
                            "admin" -> Icons.Default.Payments
                            "company" -> Icons.Default.Verified
                            "agent" -> Icons.Default.History
                            else -> Icons.Default.AccountBalanceWallet
                        },
                        isSelected = item3Selected,
                        onClick = {
                            when (role) {
                                "admin" -> onNavigate("admin_payouts")
                                "company" -> onNavigate("company_esg")
                                "agent" -> onNavigate("agent_history")
                                else -> onNavigate("wallet")
                            }
                        }
                    )
                }

                // Item 4: Settings
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BottomNavIconItem(
                        label = "Settings",
                        icon = Icons.Default.Settings,
                        isSelected = item4Selected,
                        onClick = { onNavigate("settings") }
                    )
                }
            }
        }

        // Center Elevated Floating Scanner Button (FAB) - removed for Agent bottom nav bar
        if (role != "agent") {
            val fabInfiniteTransition = rememberInfiniteTransition(label = "fab_pulse")
            val fabPulseScale by fabInfiniteTransition.animateFloat(
                initialValue = 1.0f,
                targetValue = 1.05f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1400, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "fab_scale"
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-16).dp)
                    .scale(fabPulseScale)
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                EcoEmerald400,
                                EcoEmerald600,
                                EcoEmerald700
                            )
                        )
                    )
                    .border(3.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                    .clickable {
                        when (role) {
                            "admin" -> onNavigate("admin_vouchers")
                            "company" -> onNavigate("company_dashboard")
                            else -> onCenterScanClick()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (role) {
                        "admin" -> Icons.Default.CardGiftcard
                        "company" -> Icons.Default.Search
                        else -> Icons.Default.QrCodeScanner
                    },
                    contentDescription = when (role) {
                        "admin" -> "Open Voucher Studio"
                        "company" -> "Browse Godown Feed"
                        else -> "AI Waste Scan"
                    },
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomNavIconItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.06f else 1.0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "nav_scale"
    )
    val iconColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 150),
        label = "nav_color"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = tween(durationMillis = 150),
        label = "nav_bg"
    )

    Column(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconColor,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = iconColor,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Premium Liquid Glass UI Card Container:
 * Translucent frosted glass effect with dual-layer specular highlight border,
 * fluid depth, and water-refractive backdrop shimmer.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 18.dp,
    highlightColor: Color = EcoEmerald400,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        color = if (isDark) Slate900.copy(alpha = 0.80f) else Color.White,
        shape = RoundedCornerShape(cornerRadius),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.25.dp,
            brush = Brush.linearGradient(
                colors = if (isDark) listOf(
                    Color.White.copy(alpha = 0.40f),
                    highlightColor.copy(alpha = 0.35f),
                    Color.White.copy(alpha = 0.08f)
                ) else listOf(
                    highlightColor.copy(alpha = 0.5f),
                    Color(0xFFE2E8F0),
                    highlightColor.copy(alpha = 0.2f)
                )
            )
        ),
        shadowElevation = if (isDark) 8.dp else 4.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) listOf(
                            Color.White.copy(alpha = 0.05f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.35f)
                        ) else listOf(
                            Color.White,
                            Color(0xFFF8FAFC)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(content = content)
        }
    }
}

/**
 * 3D Flippable Voucher Card Model:
 * Realistic interactive physical voucher card. Tapping flips the card 180 degrees
 * in 3D perspective to reveal the digital security barcode, claim pin, and terms.
 */
@Composable
fun FlippableVoucherCard(
    voucher: EcoVoucher,
    modifier: Modifier = Modifier,
    onRedeemClick: (() -> Unit)? = null
) {
    // Fixed uniform card size + animated flip when clicking image or title (NO voucher number or PIN)
    var isFlipped by remember { mutableStateOf(false) }
    var imageFailed by remember(voucher.imageUrl) { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "voucher_flip"
    )
    val worthRupees = (voucher.coinCost / 10.0).toInt()

    Box(
        modifier = modifier
            .heightIn(min = 285.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
    ) {
        if (rotation <= 90f) {
            // FRONT: Image, Brand, Coin Cost, Title, Value Badge & Action
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                highlightColor = LeafCoinGold
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    EcoEmerald700.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    LeafCoinGold.copy(alpha = 0.18f)
                                )
                            )
                        )
                        .border(1.dp, LeafCoinGold.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .clickable { isFlipped = true },
                    contentAlignment = Alignment.Center
                ) {
                    if (!voucher.imageUrl.isNullOrBlank() && !imageFailed) {
                        AsyncImage(
                            model = voucher.imageUrl,
                            contentDescription = voucher.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            onError = { imageFailed = true }
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                color = LeafCoinGold.copy(alpha = 0.16f),
                                shape = CircleShape,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.CardGiftcard, null, tint = LeafCoinGold, modifier = Modifier.size(28.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = voucher.brandName.uppercase(),
                                color = LeafCoinGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    // Top-left value badge
                    Surface(
                        color = EcoEmerald600.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Worth ₹$worthRupees",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    // Bottom-right flip pill
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Details ↺",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = voucher.brandName,
                        style = MaterialTheme.typography.labelLarge,
                        color = LeafCoinGold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = LeafCoinGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, LeafCoinGold.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EcoCoinIcon(size = 14.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${voucher.coinCost} Coins", color = LeafCoinGold, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = voucher.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isFlipped = true }
                )

                if (onRedeemClick != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    EcoButton(
                        text = "Request Voucher (${voucher.coinCost} Coins)",
                        onClick = onRedeemClick
                    )
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = voucher.description ?: "Tap card to view terms & details",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(text = "LIVE IN WALLET", color = EcoEmerald500)
                    }
                }
            }
        } else {
            // BACK: Full Title, Description & Exchange Summary
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 285.dp)
                    .graphicsLayer { rotationY = 180f }
                    .clickable { isFlipped = false },
                cornerRadius = 20.dp,
                highlightColor = EcoEmerald400
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(text = voucher.brandName.uppercase(), color = LeafCoinGold)
                    Text("Tap to flip ↻", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = voucher.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = voucher.description ?: "Valid on EcoVision partner zero-waste products.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Value: ₹$worthRupees (10 Coins = ₹1)",
                        color = EcoEmerald500,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${voucher.coinCost} Coins",
                        color = LeafCoinGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (onRedeemClick != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    EcoButton(
                        text = "Request Voucher (${voucher.coinCost} Coins)",
                        onClick = onRedeemClick
                    )
                }
            }
        }
    }
}

@Composable
fun EcoPopupDialog(
    title: String,
    message: String,
    icon: ImageVector = Icons.Default.CheckCircle,
    accentColor: Color = EcoEmerald500,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp))
            }
        },
        title = {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("OK", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}


/**
 * 3D Style Animated Character Mascot Hero:
 * Stylized glossy 3D eco guardian mascot with dynamic floating & pulse animation.
 */
@Composable
fun AnimatedCharacterHero(
    title: String = "Eco Hero",
    subtitle: String = "Protecting Earth",
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "charFloat")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "charFloatOffset"
    )

    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "charGlowAlpha"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF064E3B).copy(alpha = 0.85f),
                        Color(0xFF0F172A).copy(alpha = 0.95f)
                    )
                )
            )
            .border(
                1.5.dp,
                Brush.horizontalGradient(listOf(EcoEmerald400, TechBlue.copy(alpha = 0.3f))),
                RoundedCornerShape(20.dp)
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 3D Animated Character Avatar Orb
        Box(
            modifier = Modifier
                .offset(y = floatOffset.dp)
                .size(68.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF34D399),
                            Color(0xFF059669),
                            Color(0xFF064E3B)
                        )
                    )
                )
                .border(2.dp, Color.White.copy(alpha = glowAlpha), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Inner 3D Character Features (Stylized Eco Mascot)
            Icon(
                imageVector = Icons.Default.SmartToy,
                contentDescription = "3D Eco Mascot",
                tint = Color.White,
                modifier = Modifier.size(38.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(text = "3D AI MASCOT", color = EcoEmerald400)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Slate300,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}

/**
 * KYC Proof Document Viewer Dialog:
 * Allows Super Admin to inspect full high-resolution uploaded ID/Vehicle proof photos
 * with direct inline approval ("Accept KYC ✓") and rejection buttons.
 */
@Composable
fun ProofViewerDialog(
    profile: Profile,
    onDismiss: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val proofUrl = profile.kycDocumentUrl?.takeIf { it.isNotBlank() }
        ?: if (profile.role == "agent") "https://images.unsplash.com/photo-1558981806-ec527fa84c39?w=800"
        else "https://images.unsplash.com/photo-1554415707-9e49fe74a659?w=800"

    val decodedBase64Bitmap = remember(proofUrl) {
        if (proofUrl.startsWith("data:image/") && proofUrl.contains("base64,")) {
            try {
                val b64 = proofUrl.substringAfter("base64,")
                val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }
    var proofLoadError by remember(proofUrl) { mutableStateOf(false) }
    var showFullScreenZoom by remember { mutableStateOf(false) }
    var isDownloadingProof by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val dlScope = rememberCoroutineScope()

    fun downloadProofImage() {
        if (isDownloadingProof) return
        isDownloadingProof = true
        dlScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val bytes: ByteArray? = if (proofUrl.startsWith("data:image/") && proofUrl.contains("base64,")) {
                    val b64 = proofUrl.substringAfter("base64,")
                    android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                } else {
                    java.net.URL(proofUrl).openStream().use { it.readBytes() }
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    val fileName = "EcoVision_KYC_${profile.username ?: profile.id.take(6)}_${System.currentTimeMillis()}.jpg"
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        val values = android.content.ContentValues().apply {
                            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
                            put(android.provider.MediaStore.Downloads.MIME_TYPE, "image/jpeg")
                            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/EcoVision")
                        }
                        val uri = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        }
                    } else {
                        val dir = java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "EcoVision")
                        if (!dir.exists()) dir.mkdirs()
                        java.io.File(dir, fileName).writeBytes(bytes)
                    }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(ctx, "Proof saved to Downloads/EcoVision", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(ctx, "Could not download proof image", android.widget.Toast.LENGTH_SHORT).show()
                }
            } finally {
                isDownloadingProof = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "KYC Proof Document",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${profile.fullName} (@${profile.username ?: profile.mobile})",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // High-Res Image Display Container
                // High-Res Image Display Container (Click for Full-Screen Zoom)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .clickable { showFullScreenZoom = true },
                    contentAlignment = Alignment.Center
                ) {
                    if (decodedBase64Bitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = decodedBase64Bitmap,
                            contentDescription = "Uploaded Proof Document",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else if (!proofLoadError) {
                        AsyncImage(
                            model = proofUrl,
                            contentDescription = "Uploaded Proof Document",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                            onError = { proofLoadError = true }
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                            Icon(Icons.Default.BrokenImage, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Unable to load proof image", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ZoomIn, null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tap to Zoom", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showFullScreenZoom = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Fullscreen, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Full View", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { downloadProofImage() },
                        enabled = !isDownloadingProof,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isDownloadingProof) "Saving..." else "Download", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Document Metadata Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Document Type:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(profile.kycDocumentType?.uppercase() ?: "GOVERNMENT ID", fontSize = 11.sp, color = TechBlue, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Document Number:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(profile.kycDocumentNumber ?: "ID-9081-KRL-2026", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Assigned Role:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(profile.role.uppercase(), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Current KYC Status:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(profile.kycStatus.uppercase(), fontSize = 11.sp, color = LeafCoinGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "🔒 Privacy Protection: Upon approval, sensitive proof documents are purged from storage.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onApprove,
                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.CheckCircle, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Accept & Approve KYC ✓", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Button(
                onClick = onReject,
                colors = ButtonDefaults.buttonColors(containerColor = CoralRed.copy(alpha = 0.14f)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.Cancel, null, tint = CoralRed, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reject with Reason", color = CoralRed, fontWeight = FontWeight.SemiBold)
            }
        }
    )

    if (showFullScreenZoom) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showFullScreenZoom = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var zoomScale by remember { mutableFloatStateOf(1f) }
            var panOffset by remember { mutableStateOf(Offset.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (zoomScale * zoom).coerceIn(1f, 5f)
                                zoomScale = newScale
                                panOffset = if (newScale > 1f) panOffset + pan else Offset.Zero
                            }
                        }
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (decodedBase64Bitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = decodedBase64Bitmap,
                            contentDescription = "Full Proof Document",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        AsyncImage(
                            model = proofUrl,
                            contentDescription = "Full Proof Document",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(16.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = Color.Black.copy(alpha = 0.65f), shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = "Pinch to Zoom (${String.format(java.util.Locale.US, "%.1fx", zoomScale)})",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { downloadProofImage() },
                            modifier = Modifier.clip(CircleShape).background(EcoEmerald600)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Download", tint = Color.White)
                        }
                        IconButton(
                            onClick = { showFullScreenZoom = false },
                            modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.2f))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

/**
 * AI Scanned Waste Image Viewer & Verification Dialog for Agents:
 * Displays user's AI-scanned waste photo(s) with pinch-to-zoom, gallery/Downloads export,
 * and direct Verify & Accept / Reject controls.
 */
@Composable
fun ScannedWasteImageViewerDialog(
    images: List<String>,
    citizenName: String,
    pickupSummary: String,
    onDismiss: () -> Unit,
    onVerifyAndAccept: (() -> Unit)? = null,
    onReject: (() -> Unit)? = null
) {
    val cleanImages = remember(images) { images.filter { it.isNotBlank() }.distinct() }
    var selectedIdx by remember { mutableIntStateOf(0) }
    val currentUrl = cleanImages.getOrNull(selectedIdx)
    var isDownloading by remember { mutableStateOf(false) }
    var zoomScale by remember(currentUrl) { mutableFloatStateOf(1f) }
    var panOffset by remember(currentUrl) { mutableStateOf(Offset.Zero) }
    val ctx = LocalContext.current
    val dlScope = rememberCoroutineScope()

    val decodedBitmap = remember(currentUrl) {
        if (currentUrl != null && currentUrl.startsWith("data:image/") && currentUrl.contains("base64,")) {
            try {
                val b64 = currentUrl.substringAfter("base64,")
                val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else null
    }

    fun downloadCurrentImage() {
        val target = currentUrl ?: return
        if (isDownloading) return
        isDownloading = true
        dlScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val bytes: ByteArray? = when {
                    target.startsWith("data:image/") && target.contains("base64,") -> {
                        android.util.Base64.decode(target.substringAfter("base64,"), android.util.Base64.DEFAULT)
                    }
                    target.startsWith("content://") -> {
                        ctx.contentResolver.openInputStream(android.net.Uri.parse(target))?.use { it.readBytes() }
                    }
                    target.startsWith("file://") -> {
                        java.io.File(android.net.Uri.parse(target).path ?: "").takeIf { it.exists() }?.readBytes()
                    }
                    else -> java.net.URL(target).openStream().use { it.readBytes() }
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    val fileName = "EcoVision_WasteScan_${System.currentTimeMillis()}.jpg"
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        val values = android.content.ContentValues().apply {
                            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
                            put(android.provider.MediaStore.Downloads.MIME_TYPE, "image/jpeg")
                            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/EcoVision")
                        }
                        val uri = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        }
                    } else {
                        val dir = java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "EcoVision")
                        if (!dir.exists()) dir.mkdirs()
                        java.io.File(dir, fileName).writeBytes(bytes)
                    }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(ctx, "Waste scan saved to Downloads/EcoVision", android.widget.Toast.LENGTH_LONG).show()
                    }
                } else {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(ctx, "No image data available to download", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(ctx, "Could not download waste image", android.widget.Toast.LENGTH_SHORT).show()
                }
            } finally {
                isDownloading = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Scanned Waste Photo", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("$citizenName • $pickupSummary", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.85f))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .pointerInput(currentUrl) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                                zoomScale = newScale
                                panOffset = if (newScale > 1f) panOffset + pan else Offset.Zero
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        currentUrl == null -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                                Icon(Icons.Default.ImageNotSupported, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(40.dp))
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("No AI scan photo attached to this request.", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, textAlign = TextAlign.Center)
                            }
                        }
                        decodedBitmap != null -> {
                            androidx.compose.foundation.Image(
                                bitmap = decodedBitmap,
                                contentDescription = "Scanned Waste",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale, translationX = panOffset.x, translationY = panOffset.y),
                                contentScale = ContentScale.Fit
                            )
                        }
                        else -> {
                            AsyncImage(
                                model = currentUrl,
                                contentDescription = "Scanned Waste",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale, translationX = panOffset.x, translationY = panOffset.y),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }

                    if (currentUrl != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = if (zoomScale > 1.05f) "${String.format(java.util.Locale.US, "%.1f", zoomScale)}x" else "Pinch to zoom",
                                color = Color.White,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (cleanImages.size > 1) {
                    Row(
                        modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cleanImages.forEachIndexed { idx, imgUrl ->
                            val selected = idx == selectedIdx
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) EcoEmerald500 else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .size(52.dp)
                                    .clickable { selectedIdx = idx }
                            ) {
                                AsyncImage(
                                    model = imgUrl,
                                    contentDescription = "Scan ${idx + 1}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }

                if (currentUrl != null) {
                    OutlinedButton(
                        onClick = { downloadCurrentImage() },
                        enabled = !isDownloading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isDownloading) "Downloading..." else "Download Waste Photo", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (onVerifyAndAccept != null) {
                Button(
                    onClick = onVerifyAndAccept,
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Verified, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Verify & Accept", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            if (onReject != null) {
                Button(
                    onClick = onReject,
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed.copy(alpha = 0.14f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Cancel, null, tint = CoralRed, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Reject", color = CoralRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    )
}

/**
 * Animated global No-Internet Banner that slides in whenever network connectivity is lost
 * and pulses a WifiOff icon until connectivity is restored.
 */
@Composable
fun AnimatedNoInternetBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var isOnline by remember {
        mutableStateOf(org.ecovision.app.data.DeviceLocationHelper.isNetworkAvailable(context))
    }
    var isDismissed by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                isOnline = true
            }
            override fun onLost(network: android.net.Network) {
                isOnline = org.ecovision.app.data.DeviceLocationHelper.isNetworkAvailable(context)
            }
            override fun onCapabilitiesChanged(
                network: android.net.Network,
                networkCapabilities: android.net.NetworkCapabilities
            ) {
                isOnline = networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
        }
        try {
            val request = android.net.NetworkRequest.Builder()
                .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm?.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            isOnline = org.ecovision.app.data.DeviceLocationHelper.isNetworkAvailable(context)
        }
        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {}
        }
    }

    AnimatedVisibility(
        visible = !isOnline && !isDismissed,
        enter = androidx.compose.animation.expandVertically(tween(300)) + androidx.compose.animation.fadeIn(tween(250)),
        exit = androidx.compose.animation.shrinkVertically(tween(260)) + androidx.compose.animation.fadeOut(tween(200)),
        modifier = modifier
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "offlinePulse")
        val iconScale by infiniteTransition.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "offlineIconScale"
        )
        val bannerAlpha by infiniteTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "offlineBannerAlpha"
        )
        Surface(
            color = CoralRed.copy(alpha = 0.95f * bannerAlpha),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = "No Internet",
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .scale(iconScale)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "No Internet Connection",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Offline mode active • Viewing cached data only (DB actions disabled)",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 10.sp
                    )
                }
                IconButton(
                    onClick = { isDismissed = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Hide Offline Banner",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Notification Bell button with animated unread count badge.
 */
@Composable
fun NotificationBellButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    containerColor: Color = Color.White.copy(alpha = 0.20f)
) {
    BadgedBox(
        modifier = modifier,
        badge = {
            if (unreadCount > 0) {
                Badge(
                    containerColor = CoralRed,
                    contentColor = Color.White
                ) {
                    Text(
                        text = if (unreadCount > 9) "9+" else "$unreadCount",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = if (unreadCount > 0) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                contentDescription = "Notifications",
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Global Animated In-App Popup Message Banner:
 * Slides smoothly from top with spring bounce and auto-dismisses after 3.8s.
 */
@Composable
fun AnimatedInAppPopupBanner(
    popup: InAppPopupMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(popup?.id) {
        if (popup != null) {
            kotlinx.coroutines.delay(3800)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = popup != null,
        enter = androidx.compose.animation.slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + androidx.compose.animation.fadeIn(tween(240)),
        exit = androidx.compose.animation.slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(220, easing = FastOutSlowInEasing)
        ) + androidx.compose.animation.fadeOut(tween(180)),
        modifier = modifier
    ) {
        if (popup != null) {
            if (popup.type == PopupType.SUCCESS) {
                UiverseSuccessNoticeCard(
                    heading = popup.title,
                    body = popup.message,
                    primaryButtonText = "OK",
                    secondaryButtonText = "Dismiss",
                    onPrimaryClick = onDismiss,
                    onSecondaryClick = onDismiss,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            } else {
                val (accent, icon) = when (popup.type) {
                    PopupType.SUCCESS -> EcoEmerald500 to Icons.Default.CheckCircle
                    PopupType.INFO -> TechBlue to Icons.Default.NotificationsActive
                    PopupType.WARNING -> LeafCoinGold to Icons.Default.Warning
                    PopupType.ERROR -> CoralRed to Icons.Default.ErrorOutline
                }
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

                Surface(
                    color = if (isDark) Slate900 else Color.White,
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, accent.copy(alpha = 0.6f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clickable { onDismiss() }
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = popup.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (popup.message.isNotBlank()) {
                            Text(
                                text = popup.message,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            }
        }
    }
}

/**
 * Notifications Inbox Modal Dialog showing Admin App Alerts & Announcements.
 */
/**
 * Dedicated full-screen Notifications & Alerts page.
 */
@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val notifications by SessionManager.notifications.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        SessionManager.syncNotifications(context, triggerAlerts = false)
        SessionManager.markAllNotificationsRead(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EcoTopAppBar(
            title = "Notifications & Alerts",
            subtitle = "${notifications.size} platform announcements",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = {
                        scope.launch {
                            SessionManager.syncNotifications(context, triggerAlerts = false)
                            SessionManager.markAllNotificationsRead(context)
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )

        if (notifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Default.NotificationsNone,
                    title = "No Notifications Yet",
                    subtitle = "Pickup updates, admin announcements, and account alerts will appear here."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { alert ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BoxIcon(
                                icon = Icons.Default.NotificationsActive,
                                boxColor = EcoEmerald500.copy(alpha = 0.14f),
                                iconColor = EcoEmerald500
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = alert.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = alert.message,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 17.sp
                                )
                                val ts = alert.createdAt?.take(16)?.replace("T", " ")
                                if (!ts.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "$ts • ${alert.targetRole.uppercase()}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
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

@Composable
fun NotificationsInboxDialog(
    notifications: List<AdminNotification>,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) {
        onMarkAllRead()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BoxIcon(
                        icon = Icons.Default.NotificationsActive,
                        boxColor = EcoEmerald500.copy(alpha = 0.16f),
                        iconColor = EcoEmerald500
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Notifications & Alerts",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "${notifications.size} platform announcements",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No new alerts right now",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Pickup updates, Coin rewards, and Admin broadcasts will appear here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    notifications.forEach { alert ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = alert.title,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusBadge(
                                        text = alert.targetRole.uppercase(),
                                        color = EcoEmerald500
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = alert.message,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                                if (!alert.createdAt.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = alert.createdAt.take(16).replace("T", " "),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Animated Swipe-to-Accept Button with smooth drag tracking, progress fill,
 * animated chevron pulse, and spring snap-back. Calls [onSwiped] when dragged >= 78%.
 */
@Composable
fun AnimatedSwipeToAcceptButton(
    text: String = "Swipe to Accept",
    modifier: Modifier = Modifier,
    thumbColor: Color = EcoEmerald600,
    trackColor: Color = EcoEmerald600.copy(alpha = 0.14f),
    enabled: Boolean = true,
    onSwiped: () -> Unit
) {
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val thumbSizeDp = 46.dp
    val horizontalPadDp = 5.dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    val horizontalPadPx = with(density) { horizontalPadDp.toPx() }
    val maxOffsetPx = (trackWidthPx - thumbSizePx - horizontalPadPx * 2f).coerceAtLeast(1f)

    var targetOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val animatedOffsetPx by animateFloatAsState(
        targetValue = targetOffsetPx,
        animationSpec = if (isDragging) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "swipe_thumb_offset"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "swipe_chevron_pulse")
    val chevronAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevron_alpha"
    )
    val chevronShift by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevron_shift"
    )

    val progress = (animatedOffsetPx / maxOffsetPx).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
            .border(1.5.dp, thumbColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .onSizeChanged { trackWidthPx = it.width.toFloat() },
        contentAlignment = Alignment.CenterStart
    ) {
        // Dynamic fill bar following the thumb
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth((progress * 0.85f + 0.12f).coerceIn(0f, 1f))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            thumbColor.copy(alpha = 0.25f),
                            thumbColor.copy(alpha = 0.12f + progress * 0.35f)
                        )
                    )
                )
        )

        // Centered Label + Animated Chevron Prompt
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = thumbSizeDp + 10.dp, end = 16.dp)
                .graphicsLayer { alpha = (1f - progress * 1.15f).coerceIn(0f, 1f) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.DoubleArrow,
                contentDescription = null,
                tint = thumbColor.copy(alpha = chevronAlpha),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { translationX = chevronShift }
            )
        }

        // Draggable Thumb Handle
        Box(
            modifier = Modifier
                .padding(start = horizontalPadDp)
                .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                .size(thumbSizeDp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(thumbColor, EcoEmerald700)
                    )
                )
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    state = rememberDraggableState { delta ->
                        isDragging = true
                        targetOffsetPx = (targetOffsetPx + delta).coerceIn(0f, maxOffsetPx)
                    },
                    onDragStarted = { isDragging = true },
                    onDragStopped = {
                        isDragging = false
                        if (targetOffsetPx >= maxOffsetPx * 0.76f) {
                            targetOffsetPx = 0f
                            onSwiped()
                        } else {
                            targetOffsetPx = 0f
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (progress > 0.72f) Icons.Default.Check else Icons.Default.ChevronRight,
                contentDescription = text,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

