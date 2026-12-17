package org.ecovision.app.ui.navigation

sealed class Screen(val route: String, val title: String) {
    data object Splash : Screen("splash", "Welcome")
    data object Auth : Screen("auth", "Sign In / Sign Up")
    data object Maintenance : Screen("maintenance", "System Maintenance")

    // Household User
    data object UserHome : Screen("user_home", "Dashboard")
    data object AiScan : Screen("ai_scan", "AI Waste Scanner")
    data object VirtualBin : Screen("virtual_bin", "Virtual Bin")
    data object Marketplace : Screen("marketplace", "Upcycled Store")
    data object ProductDetail : Screen("product_detail/{productId}", "Product Details") {
        fun createRoute(productId: String) = "product_detail/$productId"
    }
    data object StoreCheckout : Screen("store_checkout", "Checkout")
    data object MyUpcycleProducts : Screen("my_upcycle_products", "My Products")
    data object AddEditUpcycleProduct : Screen("manage_upcycle_product?productId={productId}", "Manage Product") {
        fun createRoute(productId: String? = null) =
            if (productId.isNullOrBlank()) "manage_upcycle_product" else "manage_upcycle_product?productId=$productId"
    }
    data object StoreBargains : Screen("store_bargains", "Bargain Requests")
    data object Wallet : Screen("wallet", "Wallet")
    data object LeafCoins : Screen("wallet", "Wallet")
    data object DoorstepVerification : Screen("doorstep_verify/{requestId}", "Doorstep Verification") {
        fun createRoute(requestId: String) = "doorstep_verify/$requestId"
    }
    data object RateAgent : Screen("rate_agent/{requestId}", "Rate & Review Agent") {
        fun createRoute(requestId: String) = "rate_agent/$requestId"
    }

    // Agent Real Pages
    data object AgentDashboard : Screen("agent_dashboard", "Agent Home")
    data object AgentPickups : Screen("agent_pickups", "Doorstep Pickups")
    data object AgentHistory : Screen("agent_history", "History & Godown")

    // Company Real Pages
    data object CompanyDashboard : Screen("company_dashboard", "Godown Marketplace")
    data object CompanyOrders : Screen("company_orders", "Orders & Manifests")
    data object CompanyEsg : Screen("company_esg", "ESG & Credentials")

    // Admin Real Pages
    data object AdminDashboard : Screen("admin_dashboard", "Admin Home & KYC")
    data object AdminUsers : Screen("admin_users", "Users & Passwords")
    data object AdminVouchers : Screen("admin_vouchers", "Vouchers & Store")
    data object AdminPayouts : Screen("admin_payouts", "Cash Payouts")
    data object AdminAlertsSystem : Screen("admin_alerts_system", "Alerts & System")
    data object AdminSubscriptions : Screen("admin_subscriptions", "Subscriptions & Revenue")
    data object AdminIssueReports : Screen("admin_issue_reports", "App Issue Reports")

    // Subscriptions
    data object UserSubscriptions : Screen("user_subscriptions", "Membership & Plans")
    data object CompanySubscriptions : Screen("company_subscriptions", "Company Subscriptions")

    // Settings & Info Pages
    data object Settings : Screen("settings", "Settings")
    data object Notifications : Screen("notifications", "Notifications")
    data object Profile : Screen("profile", "Profile & Security")
    data object Security : Screen("security", "Security & Devices")
    data object MyOrders : Screen("my_orders", "My Orders")
    data object About : Screen("about", "About EcoVision")
    data object Terms : Screen("terms", "Terms and Conditions")
    data object PrivacyPolicy : Screen("privacy_policy", "Privacy Policy")
    data object Faq : Screen("faq", "FAQ")
}
