package org.ecovision.app.ui.screens.user

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.EcoTopAppBar
import org.ecovision.app.ui.components.EmptyStateCard
import org.ecovision.app.ui.components.FadeSlideIn
import org.ecovision.app.ui.components.UiverseCrossingLoader

@Composable
fun MarketplaceScreen(
    onBack: () -> Unit,
    onNavigateToOrders: () -> Unit = {},
    onNavigateToProductDetail: (String) -> Unit = {},
    onNavigateToCheckout: () -> Unit = {},
    onNavigateToMyProducts: () -> Unit = {},
    onNavigateToAddProduct: () -> Unit = {},
    onNavigateToBargains: () -> Unit = {}
) {
    val profile by SessionManager.currentProfile.collectAsState()
    val realtimeTick by SessionManager.realtimeTick.collectAsState()
    val cartItems by SessionManager.cartItems.collectAsState()
    val scope = rememberCoroutineScope()

    var products by remember { mutableStateOf<List<MarketplaceProduct>>(emptyList()) }
    var bargainOffers by remember { mutableStateOf<List<BargainOffer>>(emptyList()) }
    var productLikes by remember { mutableStateOf<List<ProductLike>>(emptyList()) }
    var productReviews by remember { mutableStateOf<List<ProductReview>>(emptyList()) }
    var allOrders by remember { mutableStateOf<List<MarketplaceOrder>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var isLoading by remember { mutableStateOf(true) }

    fun refresh() {
        scope.launch {
            kotlinx.coroutines.coroutineScope {
                val pDef = kotlinx.coroutines.async { SupabaseClient.getMarketplaceProducts() }
                val bDef = kotlinx.coroutines.async { SupabaseClient.getBargainOffers() }
                val lDef = kotlinx.coroutines.async { SupabaseClient.getProductLikes() }
                val rDef = kotlinx.coroutines.async { SupabaseClient.getProductReviews() }
                val oDef = kotlinx.coroutines.async { SupabaseClient.getAllMarketplaceOrders() }
                products = pDef.await()
                bargainOffers = bDef.await()
                productLikes = lDef.await()
                productReviews = rDef.await()
                allOrders = oDef.await()
            }
            isLoading = false
        }
    }

    LaunchedEffect(realtimeTick) {
        refresh()
    }

    val uid = profile?.id
    val activeBargainCount = remember(bargainOffers, products, uid) {
        if (uid == null) 0
        else {
            val myProductIds = products.filter { it.sellerId == uid }.map { it.id }.toSet()
            bargainOffers.count { offer ->
                val activeStatus = offer.status.lowercase() in listOf("pending", "countered", "accepted")
                activeStatus && (offer.buyerId == uid || offer.productId in myProductIds)
            }
        }
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { prod ->
            val matchesQuery = searchQuery.isBlank() ||
                prod.title.contains(searchQuery, ignoreCase = true) ||
                prod.sourceWasteMaterial.contains(searchQuery, ignoreCase = true) ||
                prod.category.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == "All" || prod.category.equals(selectedCategory, ignoreCase = true)
            matchesQuery && matchesCat
        }
    }

    val totalCartCount = cartItems.sumOf { it.quantity }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            EcoTopAppBar(
                title = "Upcycled Store",
                subtitle = "Crafts, Bargains & Orders",
                onBack = onBack,
                actions = {
                    BadgedBox(
                        badge = {
                            if (activeBargainCount > 0) {
                                Badge(containerColor = LeafCoinGold, contentColor = Slate950) {
                                    Text("$activeBargainCount", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                }
                            }
                        }
                    ) {
                        IconButton(onClick = onNavigateToBargains, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Forum, contentDescription = "Bargains", tint = LeafCoinGold, modifier = Modifier.size(20.dp))
                        }
                    }
                    BadgedBox(
                        badge = {
                            if (totalCartCount > 0) {
                                Badge(containerColor = EcoEmerald500, contentColor = Color.White) {
                                    Text("$totalCartCount", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                }
                            }
                        }
                    ) {
                        IconButton(onClick = onNavigateToCheckout, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.ShoppingCart,
                                contentDescription = "Checkout",
                                tint = if (totalCartCount > 0) EcoEmerald500 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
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

            // Quick Action Pages Row (Real Page Navigation)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StoreQuickPageChip(
                    label = "My Products",
                    icon = Icons.Default.Inventory2,
                    tint = TechBlue,
                    onClick = onNavigateToMyProducts
                )
                StoreQuickPageChip(
                    label = if (activeBargainCount > 0) "Bargains ($activeBargainCount)" else "Bargains",
                    icon = Icons.Default.Forum,
                    tint = LeafCoinGold,
                    onClick = onNavigateToBargains
                )
                StoreQuickPageChip(
                    label = "My Orders",
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    tint = EcoEmerald500,
                    onClick = onNavigateToOrders
                )
                StoreQuickPageChip(
                    label = "+ Add Product",
                    icon = Icons.Default.AddCircleOutline,
                    tint = EcoEmerald600,
                    onClick = onNavigateToAddProduct
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search + Free Delivery Strip
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search crafts, materials...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("All") + UpcycleProductCategories).forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, fontSize = 11.sp, maxLines = 1) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, EcoEmerald500.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.LocalShipping, null, tint = EcoEmerald500, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "FREE Eco-Agent Delivery on orders ₹200+ • COD Available",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    UiverseCrossingLoader()
                }
            } else if (filteredProducts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Default.Storefront,
                        title = "No Upcycled Crafts Found",
                        subtitle = "Try clearing your filter or publish a handcrafted eco-product.",
                        ctaText = "Add Product",
                        onCtaClick = onNavigateToAddProduct
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    modifier = Modifier.fillMaxSize().clipToBounds()
                ) {
                    items(filteredProducts, key = { it.id }, contentType = { "store_product" }) { item ->
                        val inStock = item.effectiveInStock
                        val isMine = item.sellerId == uid
                        val itemLikes = productLikes.filter { it.productId == item.id }
                        val isLikedByMe = uid != null && itemLikes.any { it.userId == uid }
                        val itemReviews = productReviews.filter { it.productId == item.id }
                        val avgRating = if (itemReviews.isNotEmpty()) itemReviews.map { it.rating }.average() else 0.0
                        val soldCount = allOrders.count {
                            it.status.lowercase() != "cancelled" && it.itemsSummary.contains(item.title, ignoreCase = true)
                        }
                        FadeSlideIn {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onNavigateToProductDetail(item.id) }
                            ) {
                                Column {
                                    val displayImg = item.imageUrl ?: item.images.firstOrNull()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(126.dp)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        if (displayImg != null) {
                                            AsyncImage(
                                                model = displayImg,
                                                contentDescription = item.title,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Recycling, null, tint = EcoEmerald500, modifier = Modifier.size(36.dp))
                                            }
                                        }

                                        if (!inStock) {
                                            Surface(
                                                color = CoralRed.copy(alpha = 0.92f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(6.dp)
                                            ) {
                                                Text(
                                                    text = "OUT OF STOCK",
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (item.stockCount <= 2) {
                                            Surface(
                                                color = LeafCoinGold.copy(alpha = 0.92f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(6.dp)
                                            ) {
                                                Text(
                                                    text = "Only ${item.stockCount} left",
                                                    color = Slate950,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        val count = if (item.images.isNotEmpty()) item.images.size else if (displayImg != null) 1 else 0
                                        if (count > 1) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.7f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(10.dp))
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text("$count", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }

                                        // Like pill (top-right)
                                        Surface(
                                            color = if (isLikedByMe) CoralRed.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.62f),
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable(enabled = !isMine && uid != null) {
                                                    val userId = uid ?: return@clickable
                                                    scope.launch {
                                                        SupabaseClient.toggleProductLike(item.id, userId)
                                                        productLikes = SupabaseClient.getProductLikes()
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (isLikedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                    contentDescription = "Like",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("${itemLikes.size}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Column(modifier = Modifier.padding(11.dp)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            minLines = 2,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "♻️ ${item.sourceWasteMaterial}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LeafCoinGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.Star, null, tint = LeafCoinGold, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = if (itemReviews.isNotEmpty()) "${String.format(java.util.Locale.US, "%.1f", avgRating)} (${itemReviews.size})" else "New",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "• $soldCount sold",
                                                fontSize = 10.sp,
                                                color = EcoEmerald500,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "₹${item.askingPrice.toInt()}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (inStock) EcoEmerald500 else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            if (isMine) {
                                                IconButton(
                                                    onClick = onNavigateToMyProducts,
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(TechBlue.copy(alpha = 0.16f))
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Manage", tint = TechBlue, modifier = Modifier.size(16.dp))
                                                }
                                            } else {
                                                IconButton(
                                                    enabled = inStock,
                                                    onClick = {
                                                        SessionManager.addToCart(item)
                                                        SessionManager.showPopup("Added to Cart", "${item.title} (₹${item.askingPrice.toInt()})", PopupType.SUCCESS)
                                                    },
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(if (inStock) EcoEmerald600 else MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    Icon(
                                                        Icons.Default.AddShoppingCart,
                                                        contentDescription = "Add to Cart",
                                                        tint = if (inStock) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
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
            }
        }
    }
}

@Composable
private fun StoreQuickPageChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}
