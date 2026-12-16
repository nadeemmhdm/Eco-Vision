package org.ecovision.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ecovision.app.theme.*

/*
 * From Uiverse.io by SchawnnahJ - https://uiverse.io/SchawnnahJ/tough-baboon-87
 * MIT License, Copyright (c) SchawnnahJ
 */
@Composable
fun UiverseCrossingLoader(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val transition = rememberInfiniteTransition(label = "uiverse_crossing_loader")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "crossing_progress"
    )

    // Keyframe interpolation matching 0% -> 35% -> 70% -> 100%
    fun interp(p: Float): Pair<Float, Float> {
        return when {
            p < 0.35f -> {
                val t = p / 0.35f
                val stretch = 0.2f + 0.8f * t
                val shift = 0.4f * (1f - t)
                stretch to shift
            }
            p < 0.70f -> {
                val t = (p - 0.35f) / 0.35f
                val stretch = 1.0f - 0.8f * t
                val shift = -0.4f * t
                stretch to shift
            }
            else -> {
                val t = (p - 0.70f) / 0.30f
                val stretch = 0.2f
                val shift = -0.4f + 0.8f * t
                stretch to shift
            }
        }
    }

    val (wFrac, xShift) = interp(progress)
    val (hFrac, yShift) = interp(progress)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .rotate(165f)
        ) {
            val s = this.size.minDimension
            val barThickness = s * 0.2f
            val corner = CornerRadius(barThickness / 2f, barThickness / 2f)

            // Horizontal bars (pink & cyan)
            val w = s * wFrac
            val xOff = s * xShift
            val yOff = s * 0.2f
            drawRoundRect(
                color = Color(0xFFE11462).copy(alpha = 0.75f),
                topLeft = Offset((s - w) / 2f + xOff, s / 2f - yOff - barThickness / 2f),
                size = Size(w, barThickness),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color(0xFF6FCADC).copy(alpha = 0.75f),
                topLeft = Offset((s - w) / 2f - xOff, s / 2f + yOff - barThickness / 2f),
                size = Size(w, barThickness),
                cornerRadius = corner
            )

            // Vertical bars (emerald & amber)
            val h = s * hFrac
            val yMove = s * yShift
            val xOffV = s * 0.2f
            drawRoundRect(
                color = Color(0xFF3DB88F).copy(alpha = 0.75f),
                topLeft = Offset(s / 2f + xOffV - barThickness / 2f, (s - h) / 2f + yMove),
                size = Size(barThickness, h),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color(0xFFE9A920).copy(alpha = 0.75f),
                topLeft = Offset(s / 2f - xOffV - barThickness / 2f, (s - h) / 2f - yMove),
                size = Size(barThickness, h),
                cornerRadius = corner
            )
        }
    }
}

/*
 * From Uiverse.io by gharsh11032000 - https://uiverse.io/gharsh11032000/selfish-owl-57
 * MIT License, Copyright (c) gharsh11032000 (Harsh Gupta)
 */
@Composable
fun UiverseRevealCard(
    revealed: Boolean,
    onToggleReveal: () -> Unit,
    modifier: Modifier = Modifier,
    frontContent: @Composable BoxScope.() -> Unit,
    revealContent: @Composable ColumnScope.() -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (revealed) 1.02f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "uiverse_reveal_scale"
    )
    val contentRotX by animateFloatAsState(
        targetValue = if (revealed) 0f else -90f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "uiverse_reveal_rotx"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "uiverse_reveal_alpha"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onToggleReveal() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (revealed) 10.dp else 4.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.5.dp,
            color = if (revealed) EcoEmerald500.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.25f)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(1f - contentAlpha),
                content = frontContent
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationX = contentRotX
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        cameraDistance = 12f * density
                    }
                    .alpha(contentAlpha)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
                content = revealContent
            )
        }
    }
}

/*
 * From Uiverse.io by PriyanshuGupta28 - https://uiverse.io/PriyanshuGupta28/orange-newt-23
 * MIT License, Copyright (c) PriyanshuGupta28 (Priyanshu Gupta)
 */
data class UiverseStepItem(
    val title: String,
    val statusLabel: String,
    val timeLabel: String
)

@Composable
fun UiverseProgressStepper(
    steps: List<UiverseStepItem>,
    currentStepIndex: Int,
    onSelectStep: ((Int) -> Unit)? = null,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            steps.forEachIndexed { idx, step ->
                val isCompleted = idx < currentStepIndex
                val isActive = idx == currentStepIndex
                val isLast = idx == steps.lastIndex

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (onSelectStep != null) Modifier.clickable { onSelectStep(idx) } else Modifier),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCompleted -> EcoEmerald600
                                        isActive -> MaterialTheme.colorScheme.surface
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .border(
                                    width = 2.dp,
                                    color = when {
                                        isCompleted -> EcoEmerald600
                                        isActive -> EcoEmerald500
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCompleted) {
                                Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            } else {
                                Text(
                                    text = "${idx + 1}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) EcoEmerald500 else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!isLast) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(28.dp)
                                    .background(
                                        if (isCompleted) EcoEmerald500 else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f).padding(bottom = if (isLast) 0.dp else 12.dp)) {
                        Text(
                            text = step.title,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = if (isCompleted || isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val pillBg = when {
                            isCompleted -> Color(0xFFDCFCE7)
                            isActive -> Color(0xFFDBEAFE)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val pillFg = when {
                            isCompleted -> Color(0xFF166534)
                            isActive -> Color(0xFF1D4ED8)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(color = pillBg, shape = RoundedCornerShape(12.dp)) {
                            Text(
                                text = step.statusLabel,
                                color = pillFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (step.timeLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = step.timeLabel,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (onPrevious != null || onNext != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onPrevious != null) {
                        OutlinedButton(
                            onClick = onPrevious,
                            enabled = currentStepIndex > 0,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Previous", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    if (onNext != null) {
                        Button(
                            onClick = onNext,
                            enabled = currentStepIndex < steps.lastIndex,
                            colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Next", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

/*
 * From Uiverse.io by kennyotsu - https://uiverse.io/kennyotsu/short-ape-5
 * MIT License, Copyright (c) kennyotsu (kotsu)
 */
@Composable
fun UiverseSuccessNoticeCard(
    heading: String,
    body: String,
    primaryButtonText: String = "View status",
    secondaryButtonText: String = "Dismiss",
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF0FDF4),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF4ADE80),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = heading,
                    color = Color(0xFF166534),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = body,
                    color = Color(0xFF15803D),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = Color(0xFFECFDF5),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onPrimaryClick() }
                    ) {
                        Text(
                            text = primaryButtonText,
                            color = Color(0xFF166534),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFFECFDF5),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSecondaryClick() }
                    ) {
                        Text(
                            text = secondaryButtonText,
                            color = Color(0xFF065F46),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/*
 * From Uiverse.io by Yaya12085 - https://uiverse.io/Yaya12085/silent-liger-85
 * MIT License, Copyright (c) Yaya12085 (Yaya Mohamed)
 */
@Composable
fun UiverseVehicleTypeSelector(
    selectedVehicle: String,
    onSelectVehicle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val options: List<Pair<String, ImageVector>> = listOf(
        "Bike" to Icons.Default.TwoWheeler,
        "Car" to Icons.Default.DirectionsCar,
        "Lorry" to Icons.Default.LocalShipping
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        options.forEach { (label, icon) ->
            val selected = selectedVehicle.equals(label, ignoreCase = true)
            val accent = Color(0xFF2260FF)
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectVehicle(label) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(
                    width = 2.dp,
                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                ),
                shadowElevation = if (selected) 6.dp else 2.dp
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .align(Alignment.TopStart)
                            .clip(CircleShape)
                            .background(if (selected) accent else Color.Transparent)
                            .border(
                                1.5.dp,
                                if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                                CircleShape
                            )
                    )
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/*
 * From Uiverse.io by ayman-ashine - https://uiverse.io/ayman-ashine/wicked-liger-39
 * MIT License, Copyright (c) ayman-ashine (Ayman Ashine)
 */
@Composable
fun UiverseGenderSelector(
    selectedGender: String,
    onSelectGender: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        Triple("male", "Male", Triple(Icons.Default.Male, Color(0xFFDBEAFE), Color(0xFF60A5FA))),
        Triple("female", "Female", Triple(Icons.Default.Female, Color(0xFFFCE7F3), Color(0xFFF472B6))),
        Triple("non-binary", "Other", Triple(Icons.Default.Transgender, Color(0xFFF3E8FF), Color(0xFFC084FC))),
        Triple("none", "Skip", Triple(Icons.Default.HelpOutline, Color(0xFFF5F5F5), Color(0xFFA3A3A3)))
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "PLEASE SELECT YOUR GENDER",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEach { (key, label, style) ->
                    val (icon, bgColor, ringColor) = style
                    val selected = selectedGender == key
                    val circleScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1.0f,
                        animationSpec = tween(durationMillis = 250),
                        label = "gender_scale_$key"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onSelectGender(key) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .scale(circleScale)
                                .clip(CircleShape)
                                .background(bgColor)
                                .then(
                                    if (selected) Modifier.border(2.5.dp, ringColor, CircleShape)
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = ringColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) ringColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/*
 * From Uiverse.io by vinodjangid07 - https://uiverse.io/vinodjangid07/popular-owl-27
 * MIT License, Copyright (c) vinodjangid07 (Vinod Jangid)
 */
@Composable
fun UiverseTruckSplashLoader(
    modifier: Modifier = Modifier,
    onTeamAlifClick: (() -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "uiverse_truck_splash")
    val truckBob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "truck_bob"
    )
    val roadShift by transition.animateFloat(
        initialValue = 0f,
        targetValue = -1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "road_shift"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(220.dp)
                .height(110.dp)
                .clip(RoundedCornerShape(12.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val bobPx = truckBob.dp.toPx()

                // Passing lamp post
                val postX = w * (1.05f + roadShift * 1.45f)
                drawLine(
                    color = Color(0xFF94A3B8).copy(alpha = 0.6f),
                    start = Offset(postX, h - 4.dp.toPx()),
                    end = Offset(postX, h - 82.dp.toPx()),
                    strokeWidth = 3.dp.toPx()
                )
                drawCircle(
                    color = Color(0xFFFFFCAB).copy(alpha = 0.85f),
                    radius = 5.dp.toPx(),
                    center = Offset(postX - 8.dp.toPx(), h - 78.dp.toPx())
                )

                // Road line + moving dashes
                val roadY = h - 4.dp.toPx()
                drawLine(
                    color = Color(0xFF334155),
                    start = Offset(0f, roadY),
                    end = Offset(w, roadY),
                    strokeWidth = 2.dp.toPx()
                )
                val dashX1 = ((w * 1.2f + roadShift * w * 1.6f) % w + w) % w
                val dashX2 = ((dashX1 + w * 0.45f) % w)
                drawLine(Color.White.copy(alpha = 0.7f), Offset(dashX1, roadY), Offset(dashX1 + 18.dp.toPx(), roadY), strokeWidth = 2.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.7f), Offset(dashX2, roadY), Offset(dashX2 + 12.dp.toPx(), roadY), strokeWidth = 2.dp.toPx())

                // Truck cargo body
                val truckLeft = w * 0.18f
                val truckTop = h - 78.dp.toPx() + bobPx
                drawRoundRect(
                    color = Color(0xFFDFDFDF),
                    topLeft = Offset(truckLeft, truckTop),
                    size = Size(82.dp.toPx(), 58.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF282828),
                    topLeft = Offset(truckLeft, truckTop),
                    size = Size(82.dp.toPx(), 58.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )

                // Truck cabin (EcoVision emerald/red accent)
                val cabLeft = truckLeft + 84.dp.toPx()
                val cabPath = Path().apply {
                    moveTo(cabLeft, truckTop + 14.dp.toPx())
                    lineTo(cabLeft + 28.dp.toPx(), truckTop + 14.dp.toPx())
                    lineTo(cabLeft + 40.dp.toPx(), truckTop + 34.dp.toPx())
                    lineTo(cabLeft + 40.dp.toPx(), truckTop + 58.dp.toPx())
                    lineTo(cabLeft, truckTop + 58.dp.toPx())
                    close()
                }
                drawPath(cabPath, color = Color(0xFFF83D3D))
                drawPath(cabPath, color = Color(0xFF282828), style = Stroke(width = 2.dp.toPx()))

                // Cabin window & headlight
                drawRoundRect(
                    color = Color(0xFF7D7C7C),
                    topLeft = Offset(cabLeft + 6.dp.toPx(), truckTop + 20.dp.toPx()),
                    size = Size(22.dp.toPx(), 14.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawRect(
                    color = Color(0xFFFFFCAB),
                    topLeft = Offset(cabLeft + 36.dp.toPx(), truckTop + 42.dp.toPx()),
                    size = Size(4.dp.toPx(), 6.dp.toPx())
                )

                // Tires
                val tireY = h - 14.dp.toPx()
                listOf(truckLeft + 20.dp.toPx(), cabLeft + 18.dp.toPx()).forEach { cx ->
                    drawCircle(Color(0xFF282828), radius = 11.dp.toPx(), center = Offset(cx, tireY))
                    drawCircle(Color(0xFFDFDFDF), radius = 5.dp.toPx(), center = Offset(cx, tireY))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "EcoVision",
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = EcoEmerald400,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            color = EcoEmerald600.copy(alpha = 0.20f),
            shape = RoundedCornerShape(999.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald400.copy(alpha = 0.5f)),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .then(if (onTeamAlifClick != null) Modifier.clickable { onTeamAlifClick() } else Modifier)
        ) {
            Text(
                text = "From : Team Alif",
                color = EcoEmerald300,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

/*
 * From Uiverse.io by Yaya12085 - https://uiverse.io/Yaya12085/splendid-firefox-37
 * MIT License, Copyright (c) Yaya12085 (Yaya Mohamed)
 */
@Composable
fun UiversePlanCard(
    title: String,
    priceText: String,
    periodText: String,
    description: String,
    features: List<String>,
    buttonText: String,
    isCurrentPlan: Boolean = false,
    badgeText: String? = null,
    onChoosePlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val outerBg = if (isDark) Slate900 else Color.White
    val innerBg = if (isDark) Color(0xFF1E293B) else Color(0xFFECF0FF)
    val pricingBg = if (isDark) Color(0xFF1E3A8A) else Color(0xFFBED6FB)
    val pricingFg = if (isDark) Color(0xFFE0F2FE) else Color(0xFF425475)
    val titleColor = if (isDark) Color.White else Color(0xFF425675)
    val bodyColor = if (isDark) Slate300 else Color(0xFF697E91)
    val ctaColor = if (isCurrentPlan) EcoEmerald600 else Color(0xFF6558D3)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = outerBg,
        shadowElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = if (isCurrentPlan) 2.dp else 1.dp,
            color = if (isCurrentPlan) EcoEmerald500 else Color(0xFF6558D3).copy(alpha = 0.25f)
        )
    ) {
        Box(modifier = Modifier.padding(10.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = innerBg
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Top-right pricing pill
                    Surface(
                        color = pricingBg,
                        shape = RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp, topEnd = 12.dp, bottomEnd = 0.dp),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = priceText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = pricingFg
                            )
                            if (periodText.isNotBlank()) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = periodText,
                                    fontSize = 12.sp,
                                    color = pricingFg.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 46.dp, bottom = 18.dp)
                    ) {
                        if (!badgeText.isNullOrBlank()) {
                            StatusBadge(
                                text = badgeText.uppercase(),
                                color = if (isCurrentPlan) EcoEmerald500 else Color(0xFF6558D3)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        Text(
                            text = title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = titleColor
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = description,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = bodyColor
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            features.forEach { feat ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1FCAC5)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = feat,
                                        fontSize = 13.sp,
                                        color = bodyColor,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = onChoosePlan,
                            colors = ButtonDefaults.buttonColors(containerColor = ctaColor),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                        ) {
                            Text(
                                text = buttonText,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
