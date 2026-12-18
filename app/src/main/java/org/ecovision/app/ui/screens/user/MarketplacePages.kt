package org.ecovision.app.ui.screens.user

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.io.File
import java.util.UUID

val UpcycleProductCategories = listOf(
    "Upcycled Craft",
    "Planters",
    "Home Decor",
    "Bags & Fashion",
    "Accessories",
    "Furniture & Wood"
)

// =========================================================================
// 1. PRODUCT DETAILS PAGE (Real Screen - No Modal)
// =========================================================================
@Composable
fun ProductDetailScreen(
    productId: String,
    onBack: () -> Unit,
    onNavigateToCheckout: () -> Unit,
    onNavigateToBargains: () -> Unit,
    onNavigateToEditProduct: (String) -> Unit
) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var product by remember { mutableStateOf<MarketplaceProduct?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var activePhotoIndex by remember(productId) { mutableIntStateOf(0) }
    var quantity by remember(productId) { mutableIntStateOf(1) }
    var showBargainCard by remember { mutableStateOf(false) }
    var bargainOfferInput by remember { mutableStateOf("") }
    var isSubmittingBargain by remember { mutableStateOf(false) }

    var productLikes by remember { mutableStateOf<List<ProductLike>>(emptyList()) }
    var productReviews by remember { mutableStateOf<List<ProductReview>>(emptyList()) }
    var allOrders by remember { mutableStateOf<List<MarketplaceOrder>>(emptyList()) }
    var showReviewsModal by remember { mutableStateOf(false) }
    var selectedStarRating by remember { mutableIntStateOf(5) }
    var reviewCommentInput by remember { mutableStateOf("") }
    var isSubmittingReview by remember { mutableStateOf(false) }

    LaunchedEffect(productId, realtimeTick) {
        val all = SupabaseClient.getMarketplaceProducts()
        product = all.find { it.id == productId }
        productLikes = SupabaseClient.getProductLikes(productId)
        productReviews = SupabaseClient.getProductReviews(productId)
        allOrders = SupabaseClient.getAllMarketplaceOrders()
        if (product != null && bargainOfferInput.isBlank()) {
            bargainOfferInput = "${(product!!.askingPrice * 0.85).toInt().coerceAtLeast(10)}"
        }
        isLoading = false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Product Details",
                subtitle = product?.category ?: "Upcycled Craft",
                onBack = onBack,
                actions = {
                    val isOwner = product != null && product?.sellerId == profile?.id
                    if (isOwner) {
                        IconButton(
                            onClick = { onNavigateToEditProduct(product!!.id) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Product", tint = EcoEmerald500, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(
                        onClick = onNavigateToCheckout,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = "Cart", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
    ) { paddingValues ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                UiverseCrossingLoader()
            }
            return@Scaffold
        }

        val prod = product
        if (prod == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(paddingValues).padding(20.dp),
                verticalArrangement = Arrangement.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Default.Inventory2,
                    title = "Product Not Found",
                    subtitle = "This upcycled product may have been removed or sold out.",
                    ctaText = "Back to Store",
                    onCtaClick = onBack
                )
            }
            return@Scaffold
        }

        val isOwner = prod.sellerId == profile?.id
        val inStock = prod.effectiveInStock
        val maxQty = prod.stockCount.coerceAtLeast(1)
        val allPhotos = prod.images.ifEmpty { listOfNotNull(prod.imageUrl) }
        val currentPhoto = allPhotos.getOrNull(activePhotoIndex) ?: prod.imageUrl

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Image & Gallery Thumbnails
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (currentPhoto != null) {
                        AsyncImage(
                            model = currentPhoto,
                            contentDescription = prod.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Recycling, null, tint = EcoEmerald500, modifier = Modifier.size(64.dp))
                        }
                    }

                    // Stock Overlay Pill
                    Surface(
                        color = if (inStock) EcoEmerald600.copy(alpha = 0.92f) else CoralRed.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = if (inStock) "IN STOCK (${prod.stockCount})" else "OUT OF STOCK",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (allPhotos.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allPhotos.forEachIndexed { idx, url ->
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (idx == activePhotoIndex) 2.5.dp else 1.dp,
                                        color = if (idx == activePhotoIndex) EcoEmerald500 else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { activePhotoIndex = idx }
                            ) {
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }

                // Title, Price & Category
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusBadge(text = prod.category.uppercase(), color = TechBlue)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = prod.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "₹${prod.askingPrice.toInt()}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = EcoEmerald500,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = LeafCoinGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Eco, null, tint = LeafCoinGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Made from: ${prod.sourceWasteMaterial}",
                                color = LeafCoinGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = prod.description.ifBlank { "Handcrafted upcycled piece made from clean, sorted circular waste materials." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }

                // Likes, Purchases & Verified Buyer Reviews Summary + Interactive Rating
                val currentUserId = profile?.id
                val isLikedByMe = currentUserId != null && productLikes.any { it.userId == currentUserId }
                val totalPurchases = allOrders.count {
                    it.status.lowercase() != "cancelled" && it.itemsSummary.contains(prod.title, ignoreCase = true)
                }
                val avgRating = if (productReviews.isNotEmpty()) productReviews.map { it.rating }.average() else 0.0
                val myOrdersForProduct = if (currentUserId == null) emptyList() else allOrders.filter {
                    it.userId == currentUserId && it.status.lowercase() != "cancelled" && it.itemsSummary.contains(prod.title, ignoreCase = true)
                }
                val alreadyReviewed = currentUserId != null && productReviews.any { it.userId == currentUserId }
                val bestOrder = myOrdersForProduct.firstOrNull { it.status.lowercase() == "completed" } ?: myOrdersForProduct.lastOrNull()
                val waitCooldownMs = 10 * 60 * 1000L
                val elapsedSincePurchaseMs = remember(bestOrder?.id, bestOrder?.createdAt) {
                    val raw = bestOrder?.createdAt
                    if (raw.isNullOrBlank()) 0L else try {
                        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply {
                            timeZone = java.util.TimeZone.getTimeZone("UTC")
                        }
                        val parsed = sdf.parse(raw.take(19))
                        if (parsed != null) (System.currentTimeMillis() - parsed.time).coerceAtLeast(0L) else 0L
                    } catch (_: Exception) { 0L }
                }
                val isDeliveredOrWaited = bestOrder != null && (
                    bestOrder.status.lowercase() == "completed" || elapsedSincePurchaseMs >= waitCooldownMs
                )
                val remainingWaitMin = ((waitCooldownMs - elapsedSincePurchaseMs).coerceAtLeast(0L) / 60_000L) + 1L

                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Community & Verified Reviews",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${productLikes.size} Likes • $totalPurchases Purchases • ${productReviews.size} Reviews",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                        if (!isOwner && currentUserId != null) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        SupabaseClient.toggleProductLike(prod.id, currentUserId)
                                        productLikes = SupabaseClient.getProductLikes(prod.id)
                                    }
                                },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isLikedByMe) CoralRed else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Icon(
                                    imageVector = if (isLikedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Like",
                                    tint = if (isLikedByMe) CoralRed else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isLikedByMe) "Liked (${productLikes.size})" else "Like (${productLikes.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLikedByMe) CoralRed else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = LeafCoinGold.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Star, null, tint = LeafCoinGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (productReviews.isNotEmpty()) "${String.format(java.util.Locale.US, "%.1f", avgRating)} / 5" else "No ratings",
                                    color = LeafCoinGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            color = EcoEmerald500.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.ShoppingBag, null, tint = EcoEmerald500, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$totalPurchases Purchased",
                                    color = EcoEmerald500,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { showReviewsModal = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.RateReview, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "View All Buyer Reviews (${productReviews.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    if (!isOwner && currentUserId != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        when {
                            alreadyReviewed -> {
                                StatusBadge(text = "YOU REVIEWED THIS PRODUCT ✓", color = EcoEmerald500)
                            }
                            bestOrder == null -> {
                                Text(
                                    text = "Only verified purchasers can rate and review this product.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                            !isDeliveredOrWaited -> {
                                Text(
                                    text = "Purchase verified! Rating & review unlocks in ~$remainingWaitMin min (or after delivery).",
                                    color = LeafCoinGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            else -> {
                                Text(
                                    text = "Rate & Share Your Verified Review",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    (1..5).forEach { star ->
                                        IconButton(
                                            onClick = { selectedStarRating = star },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (star <= selectedStarRating) Icons.Default.Star else Icons.Default.StarBorder,
                                                contentDescription = "$star Stars",
                                                tint = LeafCoinGold,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = reviewCommentInput,
                                    onValueChange = { reviewCommentInput = it },
                                    label = { Text("Write your review") },
                                    placeholder = { Text("Share quality, finish, or delivery feedback...") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                EcoButton(
                                    text = if (isSubmittingReview) "Submitting..." else "Submit Verified Review",
                                    enabled = !isSubmittingReview && reviewCommentInput.isNotBlank(),
                                    isLoading = isSubmittingReview,
                                    onClick = {
                                        scope.launch {
                                            isSubmittingReview = true
                                            val review = ProductReview(
                                                id = UUID.randomUUID().toString(),
                                                productId = prod.id,
                                                userId = currentUserId,
                                                userName = profile?.fullName ?: "Verified Buyer",
                                                rating = selectedStarRating,
                                                comment = reviewCommentInput.trim(),
                                                orderId = bestOrder.id
                                            )
                                            SupabaseClient.submitProductReview(review)
                                            productReviews = SupabaseClient.getProductReviews(prod.id)
                                            reviewCommentInput = ""
                                            isSubmittingReview = false
                                            SessionManager.showPopup("Review Published ✓", "Thank you for sharing your verified buyer review!", PopupType.SUCCESS)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                if (showReviewsModal) {
                    AlertDialog(
                        onDismissRequest = { showReviewsModal = false },
                        containerColor = MaterialTheme.colorScheme.surface,
                        title = {
                            Column {
                                Text("Buyer Reviews & Stats", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${productLikes.size} Likes • $totalPurchases Purchased • ${productReviews.size} Reviews",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        text = {
                            if (productReviews.isEmpty()) {
                                Text(
                                    text = "No buyer reviews yet. Verified purchasers can rate this item after delivery or the post-purchase wait window.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    productReviews.forEach { rev ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(rev.userName, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                                    StatusBadge(text = "VERIFIED BUYER", color = EcoEmerald500)
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    repeat(rev.rating.coerceIn(1, 5)) {
                                                        Icon(Icons.Default.Star, null, tint = LeafCoinGold, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(rev.comment, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showReviewsModal = false }) {
                                Text("Close")
                            }
                        }
                    )
                }

                // Seller & Delivery Info Card
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(EcoEmerald600.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, null, tint = EcoEmerald500)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOwner) "Listed by You" else (prod.seller?.fullName ?: "EcoVision Creator"),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${prod.district ?: prod.seller?.district ?: "Malappuram"} • Eco Agent Doorstep Delivery",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                        StatusBadge(
                            text = if (prod.askingPrice >= 200.0) "FREE DELIVERY" else "₹25 DELIVERY",
                            color = if (prod.askingPrice >= 200.0) EcoEmerald500 else TechBlue
                        )
                    }
                }

                // Inline Bargain Proposal Card (non-owner & in stock)
                if (!isOwner && inStock && showBargainCard) {
                    GlassCard {
                        Text(
                            text = "Propose Your Bargain Price",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Asking Price: ₹${prod.askingPrice.toInt()}. Seller can accept or send a counter-offer.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = bargainOfferInput,
                            onValueChange = { bargainOfferInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Your Offer Amount (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showBargainCard = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Cancel",
                                    maxLines = 1,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            Button(
                                enabled = !isSubmittingBargain && (bargainOfferInput.toDoubleOrNull() ?: 0.0) > 0.0,
                                colors = ButtonDefaults.buttonColors(containerColor = LeafCoinGold),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 46.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                onClick = {
                                    if (!DeviceLocationHelper.isNetworkAvailable(context)) {
                                        SessionManager.showPopup("Offline", "Sending bargain offers requires internet.", PopupType.WARNING)
                                        return@Button
                                    }
                                    val buyerId = profile?.id ?: return@Button
                                    val offerPrice = bargainOfferInput.toDoubleOrNull() ?: return@Button
                                    isSubmittingBargain = true
                                    scope.launch {
                                        SupabaseClient.submitBargainOffer(
                                            BargainOffer(
                                                id = UUID.randomUUID().toString(),
                                                productId = prod.id,
                                                buyerId = buyerId,
                                                offerPrice = offerPrice,
                                                status = "pending",
                                                buyer = profile
                                            )
                                        )
                                        isSubmittingBargain = false
                                        showBargainCard = false
                                        SessionManager.showPopup("Offer Sent!", "Your ₹${offerPrice.toInt()} offer was sent to the seller.", PopupType.SUCCESS)
                                        onNavigateToBargains()
                                    }
                                }
                            ) {
                                Text(
                                    text = if (isSubmittingBargain) "Sending..." else "Send Bargain Offer",
                                    color = Slate950,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Sticky Action Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isOwner) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onNavigateToBargains,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Forum, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Offers", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Button(
                                onClick = { onNavigateToEditProduct(prod.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.4f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit / Stock", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else if (!inStock) {
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Out of Stock", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        // Quantity + Bargain Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Qty:", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = { if (quantity > 1) quantity-- },
                                    modifier = Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Remove, null, modifier = Modifier.size(16.dp))
                                }
                                Text("$quantity", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
                                IconButton(
                                    onClick = { if (quantity < maxQty) quantity++ },
                                    modifier = Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                }
                            }
                            TextButton(onClick = { showBargainCard = !showBargainCard }) {
                                Icon(Icons.Default.LocalOffer, null, tint = LeafCoinGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bargain Price", color = LeafCoinGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    repeat(quantity) { SessionManager.addToCart(prod) }
                                    SessionManager.showPopup("Added to Cart", "$quantity x ${prod.title}", PopupType.SUCCESS)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.AddShoppingCart, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Cart", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    repeat(quantity) { SessionManager.addToCart(prod) }
                                    onNavigateToCheckout()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.2f).height(48.dp)
                            ) {
                                Text("Buy Now ₹${(prod.askingPrice * quantity).toInt()}", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. DEDICATED CHECKOUT PAGE (Real Screen - Replaces Cart Modal)
// =========================================================================
@Composable
fun StoreCheckoutScreen(
    onBack: () -> Unit,
    onOrderPlaced: () -> Unit
) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val cartItems by SessionManager.cartItems.collectAsState()
    val scope = rememberCoroutineScope()

    var deliveryAddress by remember(profile?.id) {
        mutableStateOf(profile?.defaultAddress?.takeIf { it.isNotBlank() } ?: "${profile?.district ?: "Malappuram"}, Kerala")
    }
    var isPlacingOrder by remember { mutableStateOf(false) }

    val cartSubtotal = cartItems.sumOf { it.product.askingPrice * it.quantity }
    val isFreeDelivery = cartSubtotal >= 200.0
    val deliveryFee = if (cartSubtotal == 0.0 || isFreeDelivery) 0.0 else 25.0
    val cartTotal = cartSubtotal + deliveryFee

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Checkout",
                subtitle = "${cartItems.sumOf { it.quantity }} item(s) • Cash on Delivery",
                onBack = onBack
            )
        }
    ) { paddingValues ->
        if (cartItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Default.RemoveShoppingCart,
                    title = "Your Cart is Empty",
                    subtitle = "Browse handcrafted upcycled products and add items to checkout.",
                    ctaText = "Browse Store",
                    onCtaClick = onBack
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = if (isFreeDelivery) EcoEmerald500.copy(alpha = 0.14f) else LeafCoinGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.LocalShipping,
                                null,
                                tint = if (isFreeDelivery) EcoEmerald500 else LeafCoinGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isFreeDelivery) "FREE Doorstep Eco-Agent Delivery Unlocked!" else "Add ₹${(200.0 - cartSubtotal).toInt()} more for FREE Delivery!",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isFreeDelivery) EcoEmerald500 else LeafCoinGold
                            )
                        }
                    }
                }

                items(cartItems, key = { it.product.id }) { item ->
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val img = item.product.imageUrl ?: item.product.images.firstOrNull()
                            if (img != null) {
                                AsyncImage(
                                    model = img,
                                    contentDescription = item.product.title,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.product.title,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "₹${item.product.askingPrice.toInt()} each • ${item.product.category}",
                                    color = EcoEmerald500,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { SessionManager.updateCartQuantity(item.product.id, -1) },
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Icon(Icons.Default.Remove, null, modifier = Modifier.size(15.dp))
                                    }
                                    Text("${item.quantity}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
                                    IconButton(
                                        onClick = {
                                            if (item.quantity < item.product.stockCount.coerceAtLeast(1)) {
                                                SessionManager.updateCartQuantity(item.product.id, 1)
                                            }
                                        },
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Icon(Icons.Default.Add, null, modifier = Modifier.size(15.dp))
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = { SessionManager.removeFromCart(item.product.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, "Remove", tint = CoralRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "Delivery Details",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = deliveryAddress,
                            onValueChange = { deliveryAddress = it },
                            label = { Text("Doorstep Delivery Address *") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = EcoEmerald500.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Payments, null, tint = EcoEmerald500, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Payment: Cash on Delivery (Pay ₹${cartTotal.toInt()} to Eco Agent)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EcoEmerald600
                                )
                            }
                        }
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "Order Summary",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Items Subtotal", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            Text("₹${cartSubtotal.toInt()}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Delivery Fee", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            Text(if (isFreeDelivery) "FREE" else "₹25", color = if (isFreeDelivery) EcoEmerald500 else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Payable", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("₹${cartTotal.toInt()}", color = EcoEmerald500, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    EcoButton(
                        text = if (isPlacingOrder) "Placing Order..." else "Place COD Order (₹${cartTotal.toInt()})",
                        icon = Icons.Default.CheckCircle,
                        enabled = !isPlacingOrder && deliveryAddress.isNotBlank(),
                        onClick = {
                            if (!DeviceLocationHelper.isNetworkAvailable(context)) {
                                SessionManager.showPopup("Offline", "Internet connection required to place order.", PopupType.WARNING)
                                return@EcoButton
                            }
                            val uid = profile?.id ?: return@EcoButton
                            isPlacingOrder = true
                            scope.launch {
                                val snapshotItems = cartItems.toList()
                                val summary = snapshotItems.joinToString(", ") { "${it.quantity}x ${it.product.title}" }
                                val order = MarketplaceOrder(
                                    id = UUID.randomUUID().toString(),
                                    userId = uid,
                                    subtotal = cartSubtotal,
                                    deliveryFee = deliveryFee,
                                    totalAmount = cartTotal,
                                    deliveryAddress = deliveryAddress.trim(),
                                    status = "placed",
                                    assignedAgentId = null,
                                    paymentMethod = "Cash on Delivery (COD)",
                                    itemsSummary = summary,
                                    district = profile?.district ?: "Malappuram"
                                )
                                SupabaseClient.createMarketplaceOrder(order)
                                SupabaseClient.decrementProductStockAfterOrder(snapshotItems)
                                SessionManager.clearCart()
                                isPlacingOrder = false
                                SessionManager.notifyEvent(
                                    context = context,
                                    title = "COD Order Placed!",
                                    message = "Order #${order.id.take(8).uppercase()} confirmed (₹${cartTotal.toInt()}).",
                                    type = PopupType.SUCCESS,
                                    pushNotification = true
                                )
                                onOrderPlaced()
                            }
                        }
                    )
                }
            }
        }
    }
}

// =========================================================================
// 3. MY UPCYCLED PRODUCTS MANAGEMENT PAGE (Add, Edit, Delete, Stock, Out-of-Stock)
// =========================================================================
@Composable
fun MyUpcycleProductsScreen(
    onBack: () -> Unit,
    onAddProduct: () -> Unit,
    onEditProduct: (String) -> Unit,
    onViewProduct: (String) -> Unit
) {
    val profile by SessionManager.currentProfile.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var myProducts by remember { mutableStateOf<List<MarketplaceProduct>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf("all") } // all, in_stock, out_of_stock
    var productToDelete by remember { mutableStateOf<MarketplaceProduct?>(null) }

    fun reload() {
        scope.launch {
            val all = SupabaseClient.getMarketplaceProducts()
            val uid = profile?.id
            myProducts = if (uid != null) all.filter { it.sellerId == uid } else emptyList()
        }
    }

    LaunchedEffect(profile?.id, realtimeTick) {
        reload()
    }

    val filtered = myProducts.filter { p ->
        val matchesQuery = searchQuery.isBlank() ||
            p.title.contains(searchQuery, ignoreCase = true) ||
            p.sourceWasteMaterial.contains(searchQuery, ignoreCase = true)
        val matchesFilter = when (stockFilter) {
            "in_stock" -> p.effectiveInStock
            "out_of_stock" -> !p.effectiveInStock
            else -> true
        }
        matchesQuery && matchesFilter
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "My Products",
                subtitle = "Manage listings, stock & availability",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onAddProduct, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.AddCircle, contentDescription = "Add Product", tint = EcoEmerald500, modifier = Modifier.size(22.dp))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddProduct,
                containerColor = EcoEmerald600,
                contentColor = Color.White,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Product")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search your products...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val inCount = myProducts.count { it.effectiveInStock }
                val outCount = myProducts.count { !it.effectiveInStock }
                FilterChip(
                    selected = stockFilter == "all",
                    onClick = { stockFilter = "all" },
                    label = { Text("All (${myProducts.size})") }
                )
                FilterChip(
                    selected = stockFilter == "in_stock",
                    onClick = { stockFilter = "in_stock" },
                    label = { Text("In Stock ($inCount)") }
                )
                FilterChip(
                    selected = stockFilter == "out_of_stock",
                    onClick = { stockFilter = "out_of_stock" },
                    label = { Text("Out of Stock ($outCount)") }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Default.Inventory2,
                        title = if (myProducts.isEmpty()) "No Products Listed Yet" else "No Matching Products",
                        subtitle = "Create an upcycled craft listing and manage stock counts in real time.",
                        ctaText = "Add First Product",
                        onCtaClick = onAddProduct
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }, contentType = { "my_product" }) { prod ->
                        val inStock = prod.effectiveInStock
                        GlassCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onViewProduct(prod.id) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val thumb = prod.imageUrl ?: prod.images.firstOrNull()
                                if (thumb != null) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = prod.title,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prod.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "₹${prod.askingPrice.toInt()} • ${prod.category}",
                                        color = EcoEmerald500,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    StatusBadge(
                                        text = if (inStock) "IN STOCK (${prod.stockCount})" else "OUT OF STOCK",
                                        color = if (inStock) EcoEmerald500 else CoralRed
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(8.dp))

                            // Quick Stock Controls + Out-of-Stock Switch + Edit / Delete
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Stock:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = {
                                            val next = (prod.stockCount - 1).coerceAtLeast(0)
                                            val updated = prod.copy(
                                                stockCount = next,
                                                isOutOfStock = next <= 0,
                                                status = if (next <= 0) "out_of_stock" else "active"
                                            )
                                            myProducts = myProducts.map { if (it.id == prod.id) updated else it }
                                            scope.launch { SupabaseClient.updateMarketplaceProduct(updated) }
                                        },
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Icon(Icons.Default.Remove, null, modifier = Modifier.size(14.dp))
                                    }
                                    Text("${prod.stockCount}", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp))
                                    IconButton(
                                        onClick = {
                                            val next = prod.stockCount + 1
                                            val updated = prod.copy(
                                                stockCount = next,
                                                isOutOfStock = false,
                                                status = "active"
                                            )
                                            myProducts = myProducts.map { if (it.id == prod.id) updated else it }
                                            scope.launch { SupabaseClient.updateMarketplaceProduct(updated) }
                                        },
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (inStock) "Available" else "Sold Out",
                                        fontSize = 11.sp,
                                        color = if (inStock) EcoEmerald500 else CoralRed,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Switch(
                                        checked = inStock,
                                        onCheckedChange = { makeAvailable ->
                                            val nextStock = if (makeAvailable && prod.stockCount <= 0) 1 else prod.stockCount
                                            val updated = prod.copy(
                                                stockCount = nextStock,
                                                isOutOfStock = !makeAvailable,
                                                status = if (makeAvailable) "active" else "out_of_stock"
                                            )
                                            myProducts = myProducts.map { if (it.id == prod.id) updated else it }
                                            scope.launch {
                                                SupabaseClient.updateMarketplaceProduct(updated)
                                                SessionManager.showPopup(
                                                    title = if (makeAvailable) "Marked In Stock" else "Marked Out of Stock",
                                                    message = "'${prod.title}' updated.",
                                                    type = PopupType.INFO
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onEditProduct(prod.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Edit Product", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { productToDelete = prod },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralRed),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Delete, null, tint = CoralRed, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Delete", color = CoralRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (productToDelete != null) {
        val target = productToDelete!!
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete Product?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to remove '${target.title}' from the Upcycled Store?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed),
                    onClick = {
                        productToDelete = null
                        myProducts = myProducts.filterNot { it.id == target.id }
                        scope.launch {
                            SupabaseClient.deleteMarketplaceProduct(target.id)
                            SessionManager.showPopup("Product Deleted", "'${target.title}' removed from store.", PopupType.INFO)
                        }
                    }
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// =========================================================================
// 4. ADD / EDIT UPCYCLED PRODUCT PAGE (Real Screen - No Modal)
// =========================================================================
@Composable
fun AddEditUpcycleProductScreen(
    productId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val profile by SessionManager.currentProfile.collectAsState()
    val scope = rememberCoroutineScope()

    val isEditMode = !productId.isNullOrBlank()
    var existingProduct by remember { mutableStateOf<MarketplaceProduct?>(null) }
    var isLoading by remember { mutableStateOf(isEditMode) }
    var isSaving by remember { mutableStateOf(false) }
    var isUploadingImage by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var sourceMaterial by remember { mutableStateOf("PET Plastic Bottles") }
    var category by remember { mutableStateOf("Upcycled Craft") }
    var priceText by remember { mutableStateOf("250") }
    var stockText by remember { mutableStateOf("5") }
    var isOutOfStock by remember { mutableStateOf(false) }
    var images by remember { mutableStateOf<List<String>>(emptyList()) }

    val samplePresetPhotos = listOf(
        "https://images.unsplash.com/photo-1544816155-12df9643f363?w=600",
        "https://images.unsplash.com/photo-1578749556568-bc2c40e68b61?w=600",
        "https://images.unsplash.com/photo-1485955900006-10f4d324d411?w=600",
        "https://images.unsplash.com/photo-1590402494682-cd3fb53b1f70?w=600"
    )

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        val remaining = 4 - images.size
        if (remaining > 0 && uris.isNotEmpty()) {
            scope.launch {
                isUploadingImage = true
                val uploaded = uris.take(remaining).map { uri ->
                    SupabaseClient.uploadProofImage(context, uri.toString(), folder = "marketplace") ?: uri.toString()
                }
                images = (images + uploaded).distinct().take(4)
                isUploadingImage = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null && images.size < 4) {
            scope.launch {
                isUploadingImage = true
                val uploaded = SupabaseClient.uploadBitmapImage(bitmap, folder = "marketplace")
                if (!uploaded.isNullOrBlank()) {
                    images = (images + uploaded).distinct().take(4)
                }
                isUploadingImage = false
            }
        }
    }

    LaunchedEffect(productId) {
        if (isEditMode) {
            val found = SupabaseClient.getMarketplaceProducts().find { it.id == productId }
            if (found != null) {
                existingProduct = found
                title = found.title
                description = found.description
                sourceMaterial = found.sourceWasteMaterial
                category = found.category.ifBlank { "Upcycled Craft" }
                priceText = found.askingPrice.toInt().toString()
                stockText = found.stockCount.toString()
                isOutOfStock = !found.effectiveInStock
                images = found.images.ifEmpty { listOfNotNull(found.imageUrl) }
            }
            isLoading = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = if (isEditMode) "Edit Product" else "Add Upcycled Product",
                subtitle = if (isEditMode) "Update listing details & stock" else "Publish a craft to Upcycled Store",
                onBack = onBack
            )
        }
    ) { paddingValues ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                UiverseCrossingLoader()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard {
                    Text("Craft Photos (1–4 images)*", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            enabled = images.size < 4,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Gallery", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { cameraLauncher.launch(null) },
                            enabled = images.size < 4,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Camera", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val next = samplePresetPhotos.firstOrNull { it !in images } ?: samplePresetPhotos.first()
                                images = (images + next).distinct().take(4)
                            },
                            enabled = images.size < 4,
                            modifier = Modifier.weight(1.1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, null, tint = LeafCoinGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Preset", fontSize = 12.sp, color = LeafCoinGold)
                        }
                    }

                    if (isUploadingImage) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(
                                color = EcoEmerald500,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Uploading image...", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EcoEmerald500)
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    color = EcoEmerald500,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }

                    if (images.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            images.forEachIndexed { index, imgUri ->
                                Box(
                                    modifier = Modifier
                                        .size(74.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.5.dp, if (index == 0) EcoEmerald500 else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                ) {
                                    AsyncImage(
                                        model = imgUri,
                                        contentDescription = "Photo $index",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Surface(
                                        color = CoralRed,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .clickable { images = images.filterIndexed { i, _ -> i != index } }
                                    ) {
                                        Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.padding(2.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                GlassCard {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Product Title *") },
                        placeholder = { Text("e.g. Self-Watering Bottle Planters") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Category", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UpcycleProductCategories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = sourceMaterial,
                        onValueChange = { sourceMaterial = it },
                        label = { Text("Source Waste Material *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Product Description") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Price (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stockText,
                            onValueChange = {
                                val clean = it.filter { ch -> ch.isDigit() }
                                stockText = clean
                                val num = clean.toIntOrNull() ?: 0
                                if (num <= 0) isOutOfStock = true
                            },
                            label = { Text("Stock Qty *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Mark as Out of Stock", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = "Customers cannot order while out of stock",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isOutOfStock,
                            onCheckedChange = { isOutOfStock = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CoralRed)
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    EcoButton(
                        text = if (isSaving) "Saving..." else if (isEditMode) "Save Changes" else "Publish Product",
                        icon = Icons.Default.CheckCircle,
                        enabled = !isSaving && title.isNotBlank() && images.isNotEmpty() && (priceText.toDoubleOrNull() ?: 0.0) > 0.0,
                        onClick = {
                            if (!DeviceLocationHelper.isNetworkAvailable(context)) {
                                SessionManager.showPopup("Offline", "Internet connection required to publish changes.", PopupType.WARNING)
                                return@EcoButton
                            }
                            val seller = profile ?: return@EcoButton
                            val parsedStock = (stockText.toIntOrNull() ?: 0).coerceAtLeast(0)
                            val outFlag = isOutOfStock || parsedStock <= 0
                            isSaving = true
                            scope.launch {
                                val uploadedImages = images.map { rawImg ->
                                    if (rawImg.startsWith("content://") || rawImg.startsWith("file://")) {
                                        SupabaseClient.uploadProofImage(context, rawImg, folder = "marketplace") ?: rawImg
                                    } else {
                                        rawImg
                                    }
                                }
                                val model = (existingProduct ?: MarketplaceProduct(
                                    id = UUID.randomUUID().toString(),
                                    sellerId = seller.id,
                                    title = "",
                                    description = "",
                                    sourceWasteMaterial = "",
                                    askingPrice = 0.0
                                )).copy(
                                    title = title.trim(),
                                    description = description.trim(),
                                    sourceWasteMaterial = sourceMaterial.trim().ifBlank { "Recycled Material" },
                                    category = category,
                                    askingPrice = priceText.toDoubleOrNull() ?: 200.0,
                                    stockCount = parsedStock,
                                    isOutOfStock = outFlag,
                                    status = if (outFlag) "out_of_stock" else "active",
                                    imageUrl = uploadedImages.firstOrNull(),
                                    images = uploadedImages,
                                    district = seller.district ?: "Malappuram",
                                    seller = seller
                                )
                                if (isEditMode) {
                                    SupabaseClient.updateMarketplaceProduct(model)
                                    SessionManager.showPopup("Product Updated!", "'${model.title}' saved.", PopupType.SUCCESS)
                                } else {
                                    SupabaseClient.createMarketplaceProduct(model)
                                    SessionManager.showPopup("Product Published!", "'${model.title}' is live in Store.", PopupType.SUCCESS)
                                }
                                isSaving = false
                                onSaved()
                            }
                        }
                    )
                }
            }
        }
    }
}

// =========================================================================
// 5. DEDICATED BARGAIN REQUESTS PAGE (Fixes Buyer vs Seller & Accepted State Bug)
// =========================================================================
@Composable
fun StoreBargainsScreen(
    onBack: () -> Unit,
    onNavigateToCheckout: () -> Unit,
    onNavigateToProduct: (String) -> Unit
) {
    val profile by SessionManager.currentProfile.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val scope = rememberCoroutineScope()

    var offers by remember { mutableStateOf<List<BargainOffer>>(emptyList()) }
    var products by remember { mutableStateOf<List<MarketplaceProduct>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Incoming (Seller), 1 = My Sent Offers (Buyer)
    var counterOfferTarget by remember { mutableStateOf<BargainOffer?>(null) }
    var counterOfferInput by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch {
            products = SupabaseClient.getMarketplaceProducts()
            offers = SupabaseClient.getBargainOffers()
            isLoading = false
        }
    }

    LaunchedEffect(profile?.id, realtimeTick) {
        refresh()
    }

    val currentUserId = profile?.id ?: ""
    val productMap = remember(products) { products.associateBy { it.id } }

    // Incoming offers on products I own (exclude offers I sent myself)
    val incomingOffers = offers.filter { offer ->
        val prod = productMap[offer.productId]
        prod != null && prod.sellerId == currentUserId && offer.buyerId != currentUserId
    }

    // Offers I sent as a buyer
    val mySentOffers = offers.filter { offer ->
        offer.buyerId == currentUserId
    }

    val displayedOffers = if (activeTab == 0) incomingOffers else mySentOffers

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Bargain Requests",
                subtitle = "Seller offers & your price negotiations",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { refresh() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Incoming (${incomingOffers.size})", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("My Sent Offers (${mySentOffers.size})", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    UiverseCrossingLoader()
                }
            } else if (displayedOffers.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Default.Forum,
                        title = if (activeTab == 0) "No Incoming Bargains" else "No Sent Offers Yet",
                        subtitle = if (activeTab == 0)
                            "When buyers propose prices on your listed crafts, they will appear here."
                        else
                            "Open any craft in Upcycled Store and tap 'Bargain Price' to negotiate.",
                        ctaText = "Browse Store",
                        onCtaClick = onBack
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayedOffers, key = { it.id }, contentType = { "bargain_offer" }) { offer ->
                        val prod = productMap[offer.productId]
                        val statusLower = offer.status.lowercase()
                        val agreedPrice = if (statusLower == "countered" && offer.counterPrice != null) {
                            offer.counterPrice
                        } else {
                            offer.offerPrice
                        }

                        GlassCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (prod != null) onNavigateToProduct(prod.id) },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prod?.title ?: "Upcycled Craft",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (activeTab == 0 && offer.buyer != null) {
                                        Text(
                                            text = "Buyer: ${offer.buyer.fullName}",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusBadge(
                                    text = statusLower.uppercase(),
                                    color = when (statusLower) {
                                        "accepted", "completed" -> EcoEmerald500
                                        "countered" -> LeafCoinGold
                                        "rejected" -> CoralRed
                                        else -> TechBlue
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Asking: ₹${prod?.askingPrice?.toInt() ?: 0} • Proposed Offer: ₹${offer.offerPrice.toInt()}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            if (offer.counterPrice != null) {
                                Text(
                                    text = "Seller Counter-Offer: ₹${offer.counterPrice.toInt()}",
                                    color = LeafCoinGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (activeTab == 0) {
                                // SELLER VIEW
                                when (statusLower) {
                                    "pending" -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                onClick = {
                                                    val next = offer.copy(status = "accepted")
                                                    offers = offers.map { if (it.id == offer.id) next else it }
                                                    scope.launch {
                                                        SupabaseClient.respondToBargainOffer(offer.id, "accepted")
                                                        SessionManager.showPopup("Offer Accepted ✓", "Buyer can now checkout at ₹${offer.offerPrice.toInt()}.", PopupType.SUCCESS)
                                                        refresh()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Accept ✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    counterOfferTarget = offer
                                                    counterOfferInput = "${((prod?.askingPrice ?: offer.offerPrice) * 0.92).toInt()}"
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Counter", color = LeafCoinGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            IconButton(
                                                onClick = {
                                                    val next = offer.copy(status = "rejected")
                                                    offers = offers.map { if (it.id == offer.id) next else it }
                                                    scope.launch {
                                                        SupabaseClient.respondToBargainOffer(offer.id, "rejected")
                                                        refresh()
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.Close, "Reject", tint = CoralRed)
                                            }
                                        }
                                    }
                                    "accepted" -> {
                                        Text(
                                            text = "Accepted at ₹${offer.offerPrice.toInt()} ✓ — Awaiting buyer checkout.",
                                            color = EcoEmerald500,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    "countered" -> {
                                        Text(
                                            text = "Counter-offer ₹${(offer.counterPrice ?: offer.offerPrice).toInt()} sent — Awaiting buyer decision.",
                                            color = LeafCoinGold,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    "completed" -> {
                                        Text("Order Completed ✓", color = EcoEmerald500, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    else -> {
                                        Text("Offer Declined", color = CoralRed, fontSize = 12.sp)
                                    }
                                }
                            } else {
                                // BUYER VIEW (My Sent Offers)
                                when (statusLower) {
                                    "pending" -> {
                                        Text(
                                            text = "Waiting for seller to review your ₹${offer.offerPrice.toInt()} offer...",
                                            color = TechBlue,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    "accepted" -> {
                                        if (prod != null && prod.effectiveInStock) {
                                            Button(
                                                onClick = {
                                                    SessionManager.addToCart(prod, agreedPrice)
                                                    val next = offer.copy(status = "completed")
                                                    offers = offers.map { if (it.id == offer.id) next else it }
                                                    scope.launch {
                                                        SupabaseClient.respondToBargainOffer(offer.id, "completed")
                                                    }
                                                    onNavigateToCheckout()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Checkout at Agreed ₹${agreedPrice.toInt()}", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        } else {
                                            Text("Accepted at ₹${agreedPrice.toInt()} (Product unavailable)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                        }
                                    }
                                    "countered" -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            if (prod != null && prod.effectiveInStock) {
                                                Button(
                                                    onClick = {
                                                        SessionManager.addToCart(prod, agreedPrice)
                                                        val next = offer.copy(status = "completed")
                                                        offers = offers.map { if (it.id == offer.id) next else it }
                                                        scope.launch {
                                                            SupabaseClient.respondToBargainOffer(offer.id, "completed", agreedPrice)
                                                        }
                                                        onNavigateToCheckout()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1.4f)
                                                ) {
                                                    Text("Accept ₹${agreedPrice.toInt()} & Buy", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val next = offer.copy(status = "rejected")
                                                    offers = offers.map { if (it.id == offer.id) next else it }
                                                    scope.launch {
                                                        SupabaseClient.respondToBargainOffer(offer.id, "rejected")
                                                        refresh()
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Decline", color = CoralRed, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                    "completed" -> {
                                        Text("Checked Out & Completed ✓", color = EcoEmerald500, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    else -> {
                                        Text("Offer Declined", color = CoralRed, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (counterOfferTarget != null) {
        val target = counterOfferTarget!!
        AlertDialog(
            onDismissRequest = { counterOfferTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Counter Offer Price", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Buyer offered ₹${target.offerPrice.toInt()}. Propose your counter price:",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = counterOfferInput,
                        onValueChange = { counterOfferInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Counter Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = LeafCoinGold),
                    onClick = {
                        val valDouble = counterOfferInput.toDoubleOrNull() ?: target.offerPrice
                        counterOfferTarget = null
                        val next = target.copy(status = "countered", counterPrice = valDouble)
                        offers = offers.map { if (it.id == target.id) next else it }
                        scope.launch {
                            SupabaseClient.respondToBargainOffer(target.id, "countered", valDouble)
                            SessionManager.showPopup("Counter-Offer Sent", "Proposed ₹${valDouble.toInt()} to buyer.", PopupType.INFO)
                            refresh()
                        }
                    }
                ) {
                    Text("Send Counter", color = Slate950, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { counterOfferTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
