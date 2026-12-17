package org.ecovision.app.ui.screens.user

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

@Composable
fun AiScanScreen(
    onAddedToBin: () -> Unit,
    onNavigateToMarketplace: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val scope = rememberCoroutineScope()

    var isScanning by remember { mutableStateOf(false) }
    var detectionResult by remember { mutableStateOf<AiDetectionResult?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var estimatedWeight by remember { mutableDoubleStateOf(1.2) }
    var categories by remember { mutableStateOf<List<WasteCategory>>(emptyList()) }
    var pricingSlabs by remember { mutableStateOf<List<WeightPricingSlab>>(emptyList()) }
    var selectedCategoryId by remember { mutableStateOf("pet_plastic") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var viewingInstructionsScreen by remember { mutableStateOf(false) }
    var showUpcycleDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = viewingInstructionsScreen) {
        viewingInstructionsScreen = false
    }

    // Camera Permission State
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (!isGranted) {
            statusMessage = "Camera permission is required to capture photos directly."
        }
    }

    // Camera Photo Capture Launcher
    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            capturedBitmap = bitmap
            scope.launch {
                isScanning = true
                try {
                    val stream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
                    val bytes = stream.toByteArray()

                    val scanDir = File(context.cacheDir, "waste_scans")
                    if (!scanDir.exists()) scanDir.mkdirs()
                    val savedFile = File(scanDir, "scan_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(savedFile).use { it.write(bytes) }

                    val result = AiVisionEngine.analyzeWasteImage(
                        imageUri = savedFile.absolutePath,
                        imageBytes = bytes
                    )
                    detectionResult = result
                    selectedCategoryId = result.categoryId
                    estimatedWeight = result.estimatedWeightKg
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                isScanning = false
            }
        }
    }

    // Gallery Picker Launcher
    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isScanning = true
                try {
                    val stream = context.contentResolver.openInputStream(uri)
                    val bytes = stream?.readBytes()
                    if (bytes != null) {
                        capturedBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        val result = AiVisionEngine.analyzeWasteImage(
                            imageUri = uri.toString(),
                            imageBytes = bytes
                        )
                        detectionResult = result
                        selectedCategoryId = result.categoryId
                        estimatedWeight = result.estimatedWeightKg
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                isScanning = false
            }
        }
    }

    LaunchedEffect(Unit) {
        categories = SupabaseClient.getCategories()
        pricingSlabs = SupabaseClient.getPricingSlabs()
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Viewfinder motion graphics: Laser beam sweep + corner pulse
    val scanTransition = rememberInfiniteTransition(label = "scanner_laser")
    val laserProgress by scanTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isScanning) 900 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_y"
    )
    val reticleAlpha by scanTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reticle_alpha"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            EcoTopAppBar(
                title = if (viewingInstructionsScreen) {
                    "${detectionResult?.wasteName ?: "Material"} Instructions"
                } else {
                    "AI Waste Scanner"
                },
                subtitle = if (viewingInstructionsScreen) {
                    "Curbside pickup rules & drop-off centers"
                } else {
                    "Instant AI Segregation & Recycling Value"
                },
                onBack = {
                    if (viewingInstructionsScreen) {
                        viewingInstructionsScreen = false
                    } else {
                        onBack()
                    }
                }
            )
        }
    ) { paddingValues ->
        if (viewingInstructionsScreen) {
            val result = detectionResult ?: AiDetectionResult(
                categoryId = "pet_plastic",
                categoryName = "PET Plastic Bottle",
                wasteName = "Plastic Bottle",
                wasteType = "Plastic",
                material = "PET Plastic",
                confidence = 98.0,
                isRecyclable = true,
                estimatedBasePrice = 16.50
            )
            val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }
            val baseRate = selectedCategory?.baseRatePerKg ?: result.estimatedBasePrice
            val currentSlabRate = SupabaseClient.calculateSlabRate(pricingSlabs, selectedCategoryId, estimatedWeight, baseRate)
            val estimatedTotal = estimatedWeight * currentSlabRate

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .clickable {
                            val v = result.upcycleVideos.firstOrNull()
                            if (v != null) {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${v.videoId}"))
                                context.startActivity(intent)
                            } else {
                                statusMessage = "Opening sorting tutorial..."
                            }
                        }
                ) {
                    AsyncImage(
                        model = "https://images.unsplash.com/photo-1532996122724-e3c354a0b15b?w=800",
                        contentDescription = "Sorting Tutorial Thumbnail",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                                )
                            )
                    )

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.9f))
                            .align(Alignment.Center),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Play Video",
                            tint = Color.Black,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Text(
                        text = "Learn about sorting ${result.material}",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    color = if (result.isRecyclable) EcoEmerald500.copy(alpha = 0.12f) else CoralRed.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        (if (result.isRecyclable) EcoEmerald500 else CoralRed).copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.LocalShipping,
                                null,
                                tint = if (result.isRecyclable) EcoEmerald500 else CoralRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (result.isRecyclable) "Doorstep Agent Pickup" else "Non-Recyclable Notice",
                                color = if (result.isRecyclable) EcoEmerald500 else CoralRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (result.isRecyclable) {
                                "This item is accepted in your doorstep recycling pickup! Please sanitize and place into your virtual bin. Our neighborhood collection van visits your area regularly."
                            } else {
                                "This material is non-recyclable in standard municipal streams. Please do not mix it with clean dry recyclables. Check upcycling ideas below."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Recycling Drop-Off Depots Nearby",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                DropOffDepotCard("Central Materials Recovery Hub", "Civil Station Road, Kannur, Kerala · Open 8 AM - 6 PM")
                Spacer(modifier = Modifier.height(8.dp))
                DropOffDepotCard("Zero-Waste Eco Drop Center", "Beach Road, Calicut, Kerala · Open 9 AM - 5 PM")

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showUpcycleDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Upscale Ideas 🎨",
                            color = LeafCoinGold,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }

                    if (result.isRecyclable) {
                        EcoButton(
                            text = "Add to Bin ♻️",
                            icon = Icons.Default.AddShoppingCart,
                            modifier = Modifier.weight(1.2f),
                            onClick = {
                                scope.launch {
                                    val currentUserId = profile?.id ?: "user-adhil"
                                    val rawImg = result.imageUrl
                                    val uploadedImg = if (!rawImg.isNullOrBlank() && (rawImg.startsWith("content://") || rawImg.startsWith("file://"))) {
                                        SupabaseClient.uploadProofImage(context, Uri.parse(rawImg), folder = "waste_scans") ?: rawImg
                                    } else {
                                        rawImg
                                    }
                                    val item = VirtualBinItem(
                                        id = UUID.randomUUID().toString(),
                                        userId = currentUserId,
                                        categoryId = selectedCategoryId,
                                        aiConfidence = result.confidence,
                                        imageUrl = uploadedImg,
                                        estimatedWeightKg = estimatedWeight,
                                        estimatedPrice = estimatedTotal
                                    )
                                    SupabaseClient.addToVirtualBin(item)
                                    val msg = "Added ${result.wasteName} to your Virtual Bin!"
                                    statusMessage = msg
                                    SessionManager.showPopup("Added to Virtual Bin", msg, PopupType.SUCCESS)
                                    onAddedToBin()
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. ANIMATED CAMERA VIEWFINDER WITH LASER BEAM & RETICLE BRACKETS
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF07101E), Color(0xFF0B1F1A))
                            )
                        )
                        .border(
                            2.dp,
                            if (detectionResult != null) EcoEmerald500 else EcoEmerald400.copy(alpha = 0.55f),
                            RoundedCornerShape(22.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (capturedBitmap != null) {
                        Image(
                            bitmap = capturedBitmap!!.asImageBitmap(),
                            contentDescription = "Captured Waste Item",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else if (detectionResult?.imageUrl != null) {
                        AsyncImage(
                            model = detectionResult?.imageUrl,
                            contentDescription = "Scanned Waste",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    // 4 Animated Corner Brackets + Laser Scan Beam
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val bracketLen = 34.dp.toPx()
                        val strokeW = 3.5.dp.toPx()
                        val pad = 26.dp.toPx()
                        val bracketColor = EcoEmerald400.copy(alpha = reticleAlpha)

                        // Top-Left [
                        drawLine(bracketColor, Offset(pad, pad), Offset(pad + bracketLen, pad), strokeW)
                        drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + bracketLen), strokeW)
                        // Top-Right ]
                        drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad - bracketLen, pad), strokeW)
                        drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad, pad + bracketLen), strokeW)
                        // Bottom-Left [
                        drawLine(bracketColor, Offset(pad, h - pad), Offset(pad + bracketLen, h - pad), strokeW)
                        drawLine(bracketColor, Offset(pad, h - pad), Offset(pad, h - pad - bracketLen), strokeW)
                        // Bottom-Right ]
                        drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad - bracketLen, h - pad), strokeW)
                        drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad, h - pad - bracketLen), strokeW)

                        // Sweeping laser scan beam when scanning or idle before result
                        if (isScanning || detectionResult == null) {
                            val beamY = h * laserProgress
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        EcoEmerald400,
                                        Color(0xFF6EE7B7),
                                        EcoEmerald400,
                                        Color.Transparent
                                    )
                                ),
                                start = Offset(pad, beamY),
                                end = Offset(w - pad, beamY),
                                strokeWidth = 3.dp.toPx()
                            )
                        }
                    }

                    if (isScanning) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = EcoEmerald400, strokeWidth = 3.dp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "AI Vision Analyzing...",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else if (capturedBitmap == null && detectionResult == null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .scale(0.95f + (reticleAlpha * 0.08f))
                                    .clip(CircleShape)
                                    .background(EcoEmerald500.copy(alpha = 0.16f))
                                    .border(1.dp, EcoEmerald400.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.QrCodeScanner, null, tint = EcoEmerald400, modifier = Modifier.size(34.dp))
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Use camera or gallery to scan waste for instant AI classification & value estimation",
                                color = Color.White,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (detectionResult != null) {
                        Surface(
                            color = if (detectionResult!!.isRecyclable) EcoEmerald600 else CoralRed,
                            shape = RoundedCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = if (detectionResult!!.isRecyclable) {
                                    "✓ RECYCLABLE · ${detectionResult!!.confidence.toInt()}% AI SCORE"
                                } else {
                                    "✗ NON-RECYCLABLE · ${detectionResult!!.confidence.toInt()}% AI SCORE"
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. SCAN BUTTONS ROW
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (hasCameraPermission) {
                                takePhotoLauncher.launch(null)
                            } else {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(vertical = 14.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isScanning) "AI Analyzing..." else if (detectionResult != null) "Scan Another" else "Start Camera Scan",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    OutlinedButton(
                        onClick = { pickGalleryLauncher.launch("image/*") },
                        modifier = Modifier.weight(0.9f),
                        shape = RoundedCornerShape(24.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(vertical = 14.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }

                // 3. ANIMATED SCAN RESULTS & COMPREHENSIVE WASTE DETAILS
                AnimatedVisibility(
                    visible = detectionResult != null,
                    enter = fadeIn(tween(350)) + slideInVertically(initialOffsetY = { it / 6 })
                ) {
                    val result = detectionResult!!
                    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }
                    val baseRate = selectedCategory?.baseRatePerKg ?: result.estimatedBasePrice
                    val currentSlabRate = SupabaseClient.calculateSlabRate(pricingSlabs, selectedCategoryId, estimatedWeight, baseRate)
                    val estimatedTotal = estimatedWeight * currentSlabRate

                    Column {
                        Spacer(modifier = Modifier.height(18.dp))

                        GlassCard {
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.outline)
                                    .align(Alignment.CenterHorizontally)
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = result.wasteName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${result.wasteType} · ${result.material}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(
                                    text = if (result.isRecyclable) "RECYCLABLE" else "NON-RECYCLABLE",
                                    color = if (result.isRecyclable) EcoEmerald500 else CoralRed
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // AI Confidence Score Card (Accuracy-based analysis score)
                            val confidencePct = result.confidence.toInt().coerceIn(0, 100)
                            val animatedConfidence by animateIntAsState(
                                targetValue = confidencePct,
                                animationSpec = tween(750, easing = FastOutSlowInEasing),
                                label = "ai_confidence_pct"
                            )
                            val animatedConfidenceProgress by animateFloatAsState(
                                targetValue = (confidencePct / 100f).coerceIn(0.05f, 1f),
                                animationSpec = tween(750, easing = FastOutSlowInEasing),
                                label = "ai_confidence_bar"
                            )
                            val (confidenceTier, confidenceColor) = when {
                                result.confidence >= 85.0 -> "High Accuracy" to EcoEmerald500
                                result.confidence >= 65.0 -> "Moderate Match" to LeafCoinGold
                                else -> "Low Confidence" to CoralRed
                            }

                            Surface(
                                color = confidenceColor.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, confidenceColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = "AI Confidence Score",
                                                tint = confidenceColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "AI Confidence Score",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            StatusBadge(text = confidenceTier.uppercase(), color = confidenceColor)
                                            Text(
                                                text = "$animatedConfidence%",
                                                color = confidenceColor,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    LinearProgressIndicator(
                                        progress = { animatedConfidenceProgress },
                                        color = confidenceColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = result.confidenceReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    )

                                    if (result.confidence < 85.0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Tip: Try brighter lighting or a closer angle for higher AI accuracy.",
                                            color = confidenceColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Waste Name", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                            Text(result.wasteName, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Waste Type", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                            Text(result.wasteType, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Material", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                            Text(result.material, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Recyclable?", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                            Text(
                                                text = if (result.isRecyclable) "Yes (100% Recyclable)" else "No (Non-Recyclable)",
                                                color = if (result.isRecyclable) EcoEmerald500 else CoralRed,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Applicable Rate", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                            Text("₹${String.format(Locale.US, "%.2f", currentSlabRate)} / kg", color = LeafCoinGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Estimated Value", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                            Text("₹${String.format(Locale.US, "%.2f", estimatedTotal)}", color = EcoEmerald500, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Adjust Weight: ${String.format(Locale.US, "%.1f", estimatedWeight)} kg",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { if (estimatedWeight > 0.2) estimatedWeight -= 0.2 },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", estimatedWeight)} kg",
                                        color = LeafCoinGold,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                    IconButton(
                                        onClick = { estimatedWeight += 0.5 },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase", tint = EcoEmerald500)
                                    }
                                }
                            }

                            Slider(
                                value = estimatedWeight.toFloat(),
                                onValueChange = { estimatedWeight = it.toDouble() },
                                valueRange = 0.2f..20f,
                                steps = 39,
                                colors = SliderDefaults.colors(
                                    thumbColor = EcoEmerald500,
                                    activeTrackColor = EcoEmerald500,
                                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )

                            Surface(
                                color = EcoEmerald500.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Total Collected Weight", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                        Text("${String.format(Locale.US, "%.1f", estimatedWeight)} kg", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Estimated Collection Price", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                        Text("₹${String.format(Locale.US, "%.2f", estimatedTotal)}", color = EcoEmerald500, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Surface(
                                onClick = { showUpcycleDialog = true },
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Transparent,
                                shadowElevation = 4.dp,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    Color.White.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            colors = listOf(Color(0xFFF59E0B), LeafCoinGold, Color(0xFFFBBF24))
                                        )
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.PlayCircle, contentDescription = null, tint = Slate950, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Upcycle This Product • DIY",
                                        color = Slate950,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = Color(0xFFFF0000),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "YouTube",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (result.isRecyclable) {
                                EcoButton(
                                    text = "Add to Recyclable Bin ♻️",
                                    icon = Icons.Default.AddShoppingCart,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        scope.launch {
                                            val currentUserId = profile?.id ?: "user-adhil"
                                            val rawImg = result.imageUrl
                                            val uploadedImg = if (!rawImg.isNullOrBlank() && (rawImg.startsWith("content://") || rawImg.startsWith("file://"))) {
                                                SupabaseClient.uploadProofImage(context, Uri.parse(rawImg), folder = "waste_scans") ?: rawImg
                                            } else {
                                                rawImg
                                            }
                                            val item = VirtualBinItem(
                                                id = UUID.randomUUID().toString(),
                                                userId = currentUserId,
                                                categoryId = selectedCategoryId,
                                                aiConfidence = result.confidence,
                                                imageUrl = uploadedImg,
                                                estimatedWeightKg = estimatedWeight,
                                                estimatedPrice = estimatedTotal
                                            )
                                            SupabaseClient.addToVirtualBin(item)
                                            val msg = "Added ${String.format(Locale.US, "%.1f", estimatedWeight)} kg of ${result.wasteName} to Recyclable Bin!"
                                            statusMessage = msg
                                            SessionManager.showPopup("Added to Virtual Bin", msg, PopupType.SUCCESS)
                                            onAddedToBin()
                                        }
                                    }
                                )
                            } else {
                                Surface(
                                    color = CoralRed.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, CoralRed.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = CoralRed, modifier = Modifier.size(22.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Non-Recyclable Item: This item cannot be added to the Recyclable Bin. Check 'Upscale This Product' above for creative reuse ideas!",
                                            color = CoralRed,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewingInstructionsScreen = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Instructions 📖", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                                }

                                OutlinedButton(
                                    onClick = onNavigateToMarketplace,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Craft Store 🛍️", color = LeafCoinGold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                if (detectionResult == null && !isScanning) {
                    Spacer(modifier = Modifier.height(20.dp))
                    FadeSlideIn {
                        GlassCard {
                            SectionHeaderRow(
                                title = "Supported Materials & Live Rates",
                                subtitle = "AI automatically identifies & estimates market value"
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            val rates = listOf(
                                Triple("PET Plastic Bottles", "₹16.50 / kg", EcoEmerald500),
                                Triple("Cardboard & Kraft Paper", "₹10.00 / kg", TechBlue),
                                Triple("Aluminum & Metal Cans", "₹95.00 / kg", LeafCoinGold),
                                Triple("Glass Bottles & Jars", "₹4.00 / kg", Color(0xFF06B6D4)),
                                Triple("E-Waste & Batteries", "Hazardous / Special", CoralRed)
                            )
                            rates.forEachIndexed { idx, (mat, rate, col) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = mat,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    StatusBadge(text = rate, color = col)
                                }
                                if (idx < rates.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    FadeSlideIn(delayMillis = 90) {
                        GlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BoxIcon(
                                    icon = Icons.Default.TipsAndUpdates,
                                    boxColor = LeafCoinGold.copy(alpha = 0.14f),
                                    iconColor = LeafCoinGold,
                                    borderColor = Color.Transparent
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Best Scanning Tip",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Place item on a bright surface. For non-recyclables, EcoVision suggests DIY upcycling tutorials.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (statusMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    StatusBadge(text = statusMessage!!, color = EcoEmerald500)
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

    if (showUpcycleDialog && detectionResult != null) {
        val currentResult = detectionResult!!
        var videos by remember(currentResult.wasteName) {
            mutableStateOf(
                currentResult.upcycleVideos.ifEmpty {
                    AiVisionEngine.getUpcycleVideosForCategory(selectedCategoryId, currentResult.wasteName)
                }.take(5)
            )
        }
        var isLoadingVideos by remember(currentResult.wasteName) { mutableStateOf(true) }

        LaunchedEffect(showUpcycleDialog, currentResult.wasteName) {
            isLoadingVideos = true
            val apiKey = context.getSharedPreferences("ecovision_ai", android.content.Context.MODE_PRIVATE)
                .getString("gemini_api_key", null)
                ?: org.ecovision.app.BuildConfig.AI_GATEWAY_KEY
            videos = AiVisionEngine.fetchLiveUpcycleVideos(
                googleApiKey = apiKey,
                wasteName = currentResult.wasteName,
                material = currentResult.material,
                categoryId = selectedCategoryId
            ).take(5)
            isLoadingVideos = false
        }

        AlertDialog(
            onDismissRequest = { showUpcycleDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayCircle, contentDescription = null, tint = LeafCoinGold, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Upscale ${detectionResult!!.wasteName}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Creative DIY & reuse ideas on YouTube", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = "Discover how to transform your ${detectionResult!!.material} waste into valuable, functional products instead of throwing it away:",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }

                    items(videos) { vid ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${vid.videoId}"))
                                    context.startActivity(intent)
                                }
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                ) {
                                    AsyncImage(
                                        model = vid.thumbnailUrl,
                                        contentDescription = vid.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .align(Alignment.Center),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                    }
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = vid.duration,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = vid.title,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 2
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "📺 ${vid.channel}",
                                        color = LeafCoinGold,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (vid.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = vid.description,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            maxLines = 2
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${vid.videoId}"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0000)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Watch on YouTube", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        val q = Uri.encode("DIY upcycle ${detectionResult!!.wasteName} ${detectionResult!!.material}")
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$q")))
                    }) {
                        Text("More on YouTube ↗", color = Color(0xFFFF0000), fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { showUpcycleDialog = false }) {
                        Text("Close", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }
}

@Composable
private fun DropOffDepotCard(name: String, address: String) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                try {
                    val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode("$name $address"))
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: Exception) {}
            }
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(EcoEmerald500.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Place, null, tint = EcoEmerald500, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = name, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(text = address, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }
            Icon(Icons.Default.Navigation, contentDescription = "Navigate", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        }
    }
}
