package org.ecovision.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import org.ecovision.app.EcoVisionApplication
import org.ecovision.app.theme.ThemeMode

enum class PopupType {
    SUCCESS,
    INFO,
    WARNING,
    ERROR
}

data class InAppPopupMessage(
    val id: Long = System.nanoTime(),
    val title: String,
    val message: String,
    val type: PopupType = PopupType.SUCCESS
)

object SessionManager {

    private const val PREFS_NAME = "ecovision_session_prefs"
    private const val KEY_USER_MOBILE = "saved_user_mobile"
    private const val KEY_USER_ID = "saved_user_id"
    private const val KEY_USER_PROFILE_JSON = "saved_user_profile_json"
    private const val KEY_AGENT_DETAILS_JSON = "saved_agent_details_json"
    private const val KEY_COMPANY_DETAILS_JSON = "saved_company_details_json"
    private const val KEY_THEME_MODE = "saved_theme_mode"
    private const val KEY_SUBSCRIPTION_JSON = "saved_subscription_json"

    private val prefs: SharedPreferences by lazy {
        EcoVisionApplication.instance.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _themeMode = MutableStateFlow<ThemeMode>(
        try {
            when (prefs.getString(KEY_THEME_MODE, "SYSTEM")) {
                "LIGHT" -> ThemeMode.LIGHT
                "DARK" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
        } catch (e: Exception) {
            ThemeMode.SYSTEM
        }
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _activeSubscription = MutableStateFlow<ActiveSubscription?>(null)
    val activeSubscription: StateFlow<ActiveSubscription?> = _activeSubscription.asStateFlow()

    private val _activePlan = MutableStateFlow<SubscriptionPlan?>(null)
    val activePlan: StateFlow<SubscriptionPlan?> = _activePlan.asStateFlow()

    private val _planActivatedPopup = MutableStateFlow<ActiveSubscription?>(null)
    val planActivatedPopup: StateFlow<ActiveSubscription?> = _planActivatedPopup.asStateFlow()

    fun dismissPlanActivatedPopup() {
        _planActivatedPopup.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        try {
            prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        } catch (e: Exception) { }
    }

    fun toggleThemeMode() {
        val next = when (_themeMode.value) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
    }

    private val _currentProfile = MutableStateFlow<Profile?>(null)
    val currentProfile: StateFlow<Profile?> = _currentProfile.asStateFlow()

    private val _agentDetails = MutableStateFlow<AgentDetails?>(null)
    val agentDetails: StateFlow<AgentDetails?> = _agentDetails.asStateFlow()

    private val _companyDetails = MutableStateFlow<CompanyDetails?>(null)
    val companyDetails: StateFlow<CompanyDetails?> = _companyDetails.asStateFlow()

    private val _platformSettings = MutableStateFlow<PlatformSettings>(PlatformSettings())
    val platformSettings: StateFlow<PlatformSettings> = _platformSettings.asStateFlow()

    private val _maintenanceBlocked = MutableStateFlow<Boolean>(false)
    val maintenanceBlocked: StateFlow<Boolean> = _maintenanceBlocked.asStateFlow()

    // Global In-App Animated Popup Banner State
    private val _popupMessage = MutableStateFlow<InAppPopupMessage?>(null)
    val popupMessage: StateFlow<InAppPopupMessage?> = _popupMessage.asStateFlow()

    fun showPopup(title: String, message: String, type: PopupType = PopupType.SUCCESS) {
        _popupMessage.value = InAppPopupMessage(
            id = System.nanoTime(),
            title = title,
            message = message,
            type = type
        )
    }

    fun dismissPopup() {
        _popupMessage.value = null
    }

    fun notifyEvent(
        context: Context,
        title: String,
        message: String,
        type: PopupType = PopupType.SUCCESS,
        pushNotification: Boolean = true,
        channelId: String = NotificationHelper.CHANNEL_ACTIVITY
    ) {
        showPopup(title = title, message = message, type = type)
        if (pushNotification) {
            NotificationHelper.showPushNotification(
                context = context,
                title = title,
                message = message,
                channelId = channelId
            )
        }
    }

    // Notifications Inbox & Live Alert Sync
    private val _notifications = MutableStateFlow<List<AdminNotification>>(emptyList())
    val notifications: StateFlow<List<AdminNotification>> = _notifications.asStateFlow()

    private val _unreadNotificationCount = MutableStateFlow(0)
    val unreadNotificationCount: StateFlow<Int> = _unreadNotificationCount.asStateFlow()

    private val _showNotificationsInbox = MutableStateFlow(false)
    val showNotificationsInbox: StateFlow<Boolean> = _showNotificationsInbox.asStateFlow()

    // Real-time Cross-Device Sync StateFlows
    private val _realtimeTick = MutableStateFlow(0L)
    val realtimeTick: StateFlow<Long> = _realtimeTick.asStateFlow()

    private val _userPickups = MutableStateFlow<List<PickupRequest>>(emptyList())
    val userPickups: StateFlow<List<PickupRequest>> = _userPickups.asStateFlow()

    private val _userOrders = MutableStateFlow<List<MarketplaceOrder>>(emptyList())
    val userOrders: StateFlow<List<MarketplaceOrder>> = _userOrders.asStateFlow()

    private val _bargainOffers = MutableStateFlow<List<BargainOffer>>(emptyList())
    val bargainOffers: StateFlow<List<BargainOffer>> = _bargainOffers.asStateFlow()

    private val _wasAccountBlockedLogout = MutableStateFlow(false)
    val wasAccountBlockedLogout: StateFlow<Boolean> = _wasAccountBlockedLogout.asStateFlow()

    fun clearBlockedLogoutFlag() {
        _wasAccountBlockedLogout.value = false
    }

    private var hasSeededUserSync = false

    fun openNotificationsInbox() {
        _showNotificationsInbox.value = true
    }

    fun closeNotificationsInbox() {
        _showNotificationsInbox.value = false
    }

    fun markAllNotificationsRead(context: Context = EcoVisionApplication.instance) {
        val ids = _notifications.value.map { it.id }.filter { it.isNotBlank() }
        NotificationHelper.markAllRead(context, ids)
        _unreadNotificationCount.value = 0
    }

    suspend fun syncNotifications(
        context: Context = EcoVisionApplication.instance,
        triggerAlerts: Boolean = true
    ) {
        val role = _currentProfile.value?.role ?: return
        val alerts = SupabaseClient.getAdminNotifications(role)
        _notifications.value = alerts

        val readIds = NotificationHelper.getReadIds(context)
        _unreadNotificationCount.value = alerts.count { it.id.isNotBlank() && it.id !in readIds }

        val seenIds = NotificationHelper.getSeenIds(context)
        val unseen = alerts.filter { it.id.isNotBlank() && it.id !in seenIds }
        if (unseen.isNotEmpty()) {
            NotificationHelper.markSeen(context, unseen.map { it.id })
            if (triggerAlerts) {
                val newest = unseen.first()
                showPopup(
                    title = newest.title,
                    message = newest.message,
                    type = PopupType.INFO
                )
                unseen.take(2).forEachIndexed { idx, alert ->
                    NotificationHelper.showPushNotification(
                        context = context,
                        title = alert.title,
                        message = alert.message,
                        channelId = NotificationHelper.CHANNEL_ALERTS,
                        notificationId = alert.id.hashCode() + idx
                    )
                }
            }
        }
    }

    suspend fun syncMaintenanceStatus() {
        try {
            val freshSettings = SupabaseClient.getPlatformSettings()
            if (freshSettings != null) {
                updateSettings(freshSettings)
            }
        } catch (_: Exception) {}

        val current = _currentProfile.value ?: return
        try {
            val freshProf = SupabaseClient.findProfileById(current.id, forceRefresh = true)
            if (freshProf != null) {
                if (freshProf.accountStatus in listOf("blocked", "banned")) {
                    clearSession()
                    return
                }
                if (freshProf != current) {
                    setProfile(freshProf, persist = true)
                }
            }
        } catch (_: Exception) {}
    }

    suspend fun syncRealtimeState(context: Context = EcoVisionApplication.instance) {
        syncMaintenanceStatus()

        val current = _currentProfile.value ?: run {
            _realtimeTick.value = System.currentTimeMillis()
            return
        }

        // Check if Admin blocked this user's account -> push notification + auto logout
        try {
            val freshProf = SupabaseClient.findProfileById(current.id)
            if (freshProf != null && freshProf.accountStatus in listOf("blocked", "banned")) {
                notifyEvent(
                    context = context,
                    title = "Account Blocked",
                    message = "Your EcoVision account has been blocked by Admin. You have been signed out.",
                    type = PopupType.ERROR,
                    pushNotification = true
                )
                _wasAccountBlockedLogout.value = true
                logout()
                return
            }
        } catch (_: Exception) {}

        try {
            syncNotifications(context, triggerAlerts = true)
        } catch (_: Exception) {}

        // Sync active subscription & plan permissions from backend (single source of truth)
        try {
            val subRole = if (current.role == "company") "company" else "user"
            val plans = SupabaseClient.getSubscriptionPlans()
            val latestSub = SupabaseClient.getActiveSubscription(current.id, subRole)
            val effectivePlanId = if (latestSub != null && latestSub.status == "active" && !isSubscriptionExpired(latestSub)) {
                latestSub.planId
            } else {
                if (subRole == "company") "buyer_starter" else "eco_free"
            }
            _activePlan.value = plans.firstOrNull { it.id == effectivePlanId }

            if (latestSub != null && latestSub.status == "active" && !isSubscriptionExpired(latestSub) &&
                latestSub.planId !in listOf("eco_free", "buyer_starter")
            ) {
                val activationKey = "${latestSub.planId}:${latestSub.status}:${latestSub.startsAt ?: ""}"
                val prefKey = "last_notified_sub_${current.id}"
                val prevKey = prefs.getString(prefKey, null)
                if (prevKey != activationKey) {
                    prefs.edit().putString(prefKey, activationKey).apply()
                    NotificationHelper.showPushNotification(
                        context = context,
                        title = "Your Plan Is Active!",
                        message = "${latestSub.planName} has been activated. Enjoy your premium features!",
                        channelId = NotificationHelper.CHANNEL_ALERTS
                    )
                    _planActivatedPopup.value = latestSub
                }
            }
        } catch (_: Exception) {}

        if (current.role == "user") {
            try {
                val freshPickups = SupabaseClient.getUserPickups(current.id)
                val prevById = _userPickups.value.associateBy { it.id }
                if (hasSeededUserSync) {
                    freshPickups.forEach { p ->
                        val prev = prevById[p.id]
                        if (prev != null && prev.status != p.status) {
                            val label = when (p.status) {
                                "agent_assigned" -> "Accepted by ${p.agent?.fullName ?: "District Agent"}!"
                                "on_the_way", "in_transit" -> "Agent ${p.agent?.fullName ?: ""} is on the way to your location!"
                                "at_doorstep" -> "Agent ${p.agent?.fullName ?: ""} has arrived at your doorstep!"
                                "spot_weighed" -> "Waste weighed! Review final payout amount."
                                "completed" -> "Pickup completed & Coins credited!"
                                else -> "Status updated to ${p.status.replace("_", " ").uppercase()}"
                            }
                            notifyEvent(
                                context = context,
                                title = "Pickup Status Updated",
                                message = label,
                                type = PopupType.SUCCESS,
                                pushNotification = true
                            )
                        }
                    }
                }
                _userPickups.value = freshPickups
            } catch (_: Exception) {}

            try {
                val freshOrders = SupabaseClient.getUserMarketplaceOrders(current.id)
                val prevOrdById = _userOrders.value.associateBy { it.id }
                if (hasSeededUserSync) {
                    freshOrders.forEach { o ->
                        val prev = prevOrdById[o.id]
                        if (prev != null && prev.status != o.status) {
                            notifyEvent(
                                context = context,
                                title = "Store Order Updated",
                                message = "Order #${o.id.take(8).uppercase()} is now ${o.status.replace("_", " ").uppercase()}.",
                                type = PopupType.INFO,
                                pushNotification = true
                            )
                        }
                    }
                }
                _userOrders.value = freshOrders
            } catch (_: Exception) {}

            try {
                val freshOffers = SupabaseClient.getBargainOffers()
                val prevOfferById = _bargainOffers.value.associateBy { it.id }
                if (hasSeededUserSync) {
                    freshOffers.forEach { b ->
                        val prev = prevOfferById[b.id]
                        if (prev != null && prev.status != b.status && b.buyerId == current.id) {
                            val msg = when (b.status) {
                                "accepted" -> "Seller accepted your offer of ₹${b.offerPrice.toInt()}!"
                                "countered" -> "Seller proposed counter-price ₹${(b.counterPrice ?: b.offerPrice).toInt()}!"
                                "rejected" -> "Seller declined your bargain offer."
                                else -> null
                            }
                            if (msg != null) {
                                notifyEvent(
                                    context = context,
                                    title = "Bargain Update",
                                    message = msg,
                                    type = if (b.status == "rejected") PopupType.WARNING else PopupType.SUCCESS,
                                    pushNotification = true
                                )
                            }
                        }
                    }
                }
                _bargainOffers.value = freshOffers
            } catch (_: Exception) {}

            hasSeededUserSync = true
        }

        _realtimeTick.value = System.currentTimeMillis()
    }

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    fun addToCart(product: MarketplaceProduct, customPrice: Double? = null) {
        val targetProduct = if (customPrice != null) product.copy(askingPrice = customPrice) else product
        val current = _cartItems.value
        val existing = current.find { it.product.id == targetProduct.id }
        _cartItems.value = if (existing != null) {
            current.map {
                if (it.product.id == targetProduct.id) {
                    it.copy(product = targetProduct, quantity = it.quantity + 1)
                } else it
            }
        } else {
            current + CartItem(targetProduct, 1)
        }
    }

    fun updateCartQuantity(productId: String, delta: Int) {
        _cartItems.value = _cartItems.value.mapNotNull { item ->
            if (item.product.id == productId) {
                val nextQty = item.quantity + delta
                if (nextQty > 0) item.copy(quantity = nextQty) else null
            } else item
        }
    }

    fun removeFromCart(productId: String) {
        _cartItems.value = _cartItems.value.filterNot { it.product.id == productId }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    private val _isInitialized = MutableStateFlow<Boolean>(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    fun restoreCachedSession(): Profile? {
        val current = _currentProfile.value
        if (current != null) return current
        val cachedProfile = loadCachedProfile() ?: return null
        _currentProfile.value = cachedProfile
        _activeSubscription.value = loadCachedSubscription()
        if (cachedProfile.role == "agent") {
            _agentDetails.value = loadCachedAgentDetails()
        } else if (cachedProfile.role == "company") {
            _companyDetails.value = loadCachedCompanyDetails()
        }
        return cachedProfile
    }

    suspend fun init() {
        // Restore locally cached session immediately so closing & reopening the app never drops login
        val cachedProfile = restoreCachedSession()

        val settings = SupabaseClient.getPlatformSettings() ?: PlatformSettings()
        _platformSettings.value = settings

        val savedUserId = prefs.getString(KEY_USER_ID, null) ?: cachedProfile?.id
        val savedMobile = prefs.getString(KEY_USER_MOBILE, null) ?: cachedProfile?.mobile

        val freshProfile = when {
            savedUserId != null -> SupabaseClient.findProfileById(savedUserId)
                ?: savedMobile?.let { SupabaseClient.findProfileByMobile(it) }
            savedMobile != null -> SupabaseClient.findProfileByMobile(savedMobile)
            else -> null
        }

        if (freshProfile != null) {
            if (freshProfile.accountStatus in listOf("blocked", "banned")) {
                clearSession()
            } else {
                setProfile(freshProfile, persist = true)
                SupabaseClient.getActiveSubscription(freshProfile.id, freshProfile.role)
            }
        } else if (cachedProfile != null) {
            // Keep cached signed-in user even if network/remote lookup failed
            if (cachedProfile.accountStatus in listOf("blocked", "banned")) {
                clearSession()
            } else {
                setProfile(cachedProfile, persist = false)
            }
        }
        checkMaintenance()
        _isInitialized.value = true
    }

    private fun saveCachedProfile(profile: Profile) {
        try {
            prefs.edit()
                .putString(KEY_USER_MOBILE, profile.mobile)
                .putString(KEY_USER_ID, profile.id)
                .putString(KEY_USER_PROFILE_JSON, SupabaseClient.jsonConfig.encodeToString(profile))
                .apply()
        } catch (_: Exception) {}
    }

    private fun loadCachedProfile(): Profile? {
        return try {
            prefs.getString(KEY_USER_PROFILE_JSON, null)?.let {
                SupabaseClient.jsonConfig.decodeFromString<Profile>(it)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun loadCachedAgentDetails(): AgentDetails? {
        return try {
            prefs.getString(KEY_AGENT_DETAILS_JSON, null)?.let {
                SupabaseClient.jsonConfig.decodeFromString<AgentDetails>(it)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun loadCachedCompanyDetails(): CompanyDetails? {
        return try {
            prefs.getString(KEY_COMPANY_DETAILS_JSON, null)?.let {
                SupabaseClient.jsonConfig.decodeFromString<CompanyDetails>(it)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setProfile(profile: Profile?, persist: Boolean = true) {
        _currentProfile.value = profile
        if (profile != null) {
            if (persist) {
                saveCachedProfile(profile)
            }
            if (profile.role == "agent") {
                val det = SupabaseClient.getAgentDetails(profile.id) ?: loadCachedAgentDetails()
                _agentDetails.value = det
                if (det != null) {
                    try {
                        prefs.edit().putString(KEY_AGENT_DETAILS_JSON, SupabaseClient.jsonConfig.encodeToString(det)).apply()
                    } catch (_: Exception) {}
                }
            } else {
                _agentDetails.value = null
            }
            if (profile.role == "company") {
                val comp = SupabaseClient.getCompanyDetails(profile.id) ?: loadCachedCompanyDetails()
                _companyDetails.value = comp
                if (comp != null) {
                    try {
                        prefs.edit().putString(KEY_COMPANY_DETAILS_JSON, SupabaseClient.jsonConfig.encodeToString(comp)).apply()
                    } catch (_: Exception) {}
                }
            } else {
                _companyDetails.value = null
            }
        } else {
            if (persist) {
                clearSession()
            }
            _agentDetails.value = null
            _companyDetails.value = null
        }
        checkMaintenance()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_USER_MOBILE)
            .remove(KEY_USER_ID)
            .remove(KEY_USER_PROFILE_JSON)
            .remove(KEY_AGENT_DETAILS_JSON)
            .remove(KEY_COMPANY_DETAILS_JSON)
            .apply()
        _currentProfile.value = null
        _agentDetails.value = null
        _companyDetails.value = null
        _cartItems.value = emptyList()
        _notifications.value = emptyList()
        _unreadNotificationCount.value = 0
        _showNotificationsInbox.value = false
        _maintenanceBlocked.value = false
        _userPickups.value = emptyList()
        _userOrders.value = emptyList()
        _bargainOffers.value = emptyList()
        hasSeededUserSync = false
    }

    fun checkMaintenance() {
        val settings = _platformSettings.value
        val profile = _currentProfile.value
        if (!settings.maintenanceMode) {
            _maintenanceBlocked.value = false
            return
        }
        if (profile?.role == "admin") {
            _maintenanceBlocked.value = false
            return
        }
        if (settings.maintenanceRoles.isEmpty()) {
            _maintenanceBlocked.value = true
        } else {
            _maintenanceBlocked.value = profile?.role in settings.maintenanceRoles
        }
    }

    fun updateSettings(settings: PlatformSettings) {
        _platformSettings.value = settings
        checkMaintenance()
    }

    fun updateCurrentProfile(updated: Profile) {
        _currentProfile.value = updated
        saveCachedProfile(updated)
    }

    suspend fun refreshProfile(forceRefresh: Boolean = true) {
        val curr = _currentProfile.value ?: return
        val fresh = SupabaseClient.findProfileById(curr.id, forceRefresh = forceRefresh)
            ?: SupabaseClient.findProfileByMobile(curr.mobile)
        if (fresh != null) {
            setProfile(fresh, persist = true)
        }
    }

    fun setActiveSubscription(sub: ActiveSubscription?) {
        _activeSubscription.value = sub
        try {
            if (sub != null) {
                prefs.edit().putString(KEY_SUBSCRIPTION_JSON, SupabaseClient.jsonConfig.encodeToString(sub)).apply()
            } else {
                prefs.edit().remove(KEY_SUBSCRIPTION_JSON).apply()
            }
        } catch (_: Exception) {}
    }

    private fun loadCachedSubscription(): ActiveSubscription? {
        return try {
            prefs.getString(KEY_SUBSCRIPTION_JSON, null)?.let {
                SupabaseClient.jsonConfig.decodeFromString<ActiveSubscription>(it)
            }
        } catch (_: Exception) { null }
    }

    private fun isSubscriptionExpired(sub: ActiveSubscription): Boolean {
        val exp = sub.expiresAt?.trim()?.takeIf { it.isNotBlank() } ?: return false
        val expMs = runCatching { java.time.OffsetDateTime.parse(exp).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.Instant.parse(exp).toEpochMilli() }.getOrNull()
            ?: runCatching {
                java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.parse(exp)?.time
            }.getOrNull()
            ?: return false
        return System.currentTimeMillis() > expMs
    }

    fun hasPaidSubscription(): Boolean {
        val sub = _activeSubscription.value ?: return false
        if (sub.status != "active") return false
        if (isSubscriptionExpired(sub)) return false
        return sub.planId !in listOf("eco_free", "buyer_starter")
    }

    fun hasFeature(featureKey: String): Boolean {
        val sub = _activeSubscription.value
        val activePlanId = if (sub != null && sub.status == "active" && !isSubscriptionExpired(sub)) {
            sub.planId
        } else {
            val role = _currentProfile.value?.role
            if (role == "company") "buyer_starter" else "eco_free"
        }
        val plan = _activePlan.value?.takeIf { it.id == activePlanId }
        if (plan != null && plan.featureLimits.containsKey(featureKey)) {
            return (plan.featureLimits[featureKey] ?: 0) > 0
        }
        return when (activePlanId) {
            "eco_family" -> featureKey in setOf(
                "advanced_analytics", "impact_reports", "premium_upcycle",
                "coin_multiplier", "priority_support", "history_export",
                "family_profiles", "family_dashboard", "combined_stats"
            )
            "eco_plus" -> featureKey in setOf(
                "advanced_analytics", "impact_reports", "premium_upcycle",
                "coin_multiplier", "priority_support", "history_export"
            )
            "enterprise_buyer" -> featureKey in setOf(
                "full_godown_feed", "advanced_filters", "bulk_pooling",
                "purchase_analytics", "download_invoices", "esg_reports",
                "priority_support", "multi_branch", "multi_employee",
                "custom_sourcing", "api_integration", "custom_esg"
            )
            "buyer_pro" -> featureKey in setOf(
                "full_godown_feed", "advanced_filters", "bulk_pooling",
                "purchase_analytics", "download_invoices", "esg_reports",
                "priority_support"
            )
            else -> false
        }
    }

    fun logout() {
        setActiveSubscription(null)
        clearSession()
    }
}
