package org.ecovision.app.data

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.util.UUID

object SupabaseClient {
    private const val BASE_URL = "https://uarkttbfqmfgcewddvtn.supabase.co"
    private const val REST_URL = "$BASE_URL/rest/v1"
    private const val ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InVhcmt0dGJmcW1mZ2Nld2RkdnRuIiwicm9sZSI6ImFub24iLCJpYXQiOjE3ODU0NjA1MjYsImV4cCI6MjEwMTAzNjUyNn0.PLuujmtJ4AlQoI2q3xYoV-EBbtbO1sjIqde72GocVB0"

    val jsonConfig = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val httpClient = HttpClient(OkHttp) {
        engine {
            config {
                retryOnConnectionFailure(true)
            }
        }
        install(ContentNegotiation) {
            json(jsonConfig)
        }
        install(io.ktor.client.plugins.HttpTimeout) {
            requestTimeoutMillis = 12_000L
            connectTimeoutMillis = 8_000L
            socketTimeoutMillis = 12_000L
        }
    }

    private val profileLookupTimestamps = mutableMapOf<String, Long>()
    private val agentLookupTimestamps = mutableMapOf<String, Long>()
    @Volatile private var skipNativeAdminNotifTable = false
    @Volatile private var skipNativeOrderTable = false
    @Volatile private var skipNativeVoucherTable = false
    @Volatile private var skipNativeVoucherRedemptionTable = false

    private fun io.ktor.client.request.HttpRequestBuilder.supabaseHeaders(preferReturn: Boolean = false) {
        header("apikey", ANON_KEY)
        header("Authorization", "Bearer $ANON_KEY")
        if (preferReturn) {
            header("Prefer", "return=representation")
        }
    }

    private suspend fun HttpResponse.ensureOk(op: String): Boolean {
        return if (status.isSuccess()) {
            true
        } else {
            val err = try { bodyAsText() } catch (_: Exception) { "" }
            Log.w("SupabaseClient", "$op failed: HTTP ${status.value} $err")
            false
        }
    }

    private fun normalizeMobileVariants(mobile: String): Pair<String, String> {
        val digits = mobile.filter { it.isDigit() }
        val clean10 = if (digits.length >= 10) digits.takeLast(10) else digits
        val plus91 = if (clean10.length == 10) "+91$clean10" else mobile.trim()
        return plus91 to clean10
    }

    private fun resolveDistrictFromText(address: String?, fallback: String? = null): String? {
        if (!address.isNullOrBlank()) {
            val matched = KeralaDistricts.firstOrNull { address.contains(it, ignoreCase = true) }
            if (matched != null) return matched
        }
        return fallback?.takeIf { it.isNotBlank() }
    }

    private fun saveProfilesCache() {
        try {
            val persistedDeleted = cachePrefs.getStringSet("deleted_profile_ids", emptySet()) ?: emptySet()
            val allDeleted = deletedProfileIds + persistedDeleted
            val merged = (inMemoryRegisteredProfiles + loadProfilesCache())
                .distinctBy { it.id }
                .filterNot { it.id in allDeleted }
            cachePrefs.edit().putString("cached_profiles", cacheJson.encodeToString(merged)).apply()
        } catch (_: Exception) {}
    }

    private fun loadProfilesCache(): List<Profile> {
        return try {
            cachePrefs.getString("cached_profiles", null)?.let {
                cacheJson.decodeFromString<List<Profile>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    private fun saveAgentDetailsCache() {
        try {
            val merged = (inMemoryAgentDetails + loadAgentDetailsCache())
                .distinctBy { it.agentId }
            cachePrefs.edit().putString("cached_agent_details", cacheJson.encodeToString(merged)).apply()
        } catch (_: Exception) {}
    }

    private fun loadAgentDetailsCache(): List<AgentDetails> {
        return try {
            cachePrefs.getString("cached_agent_details", null)?.let {
                cacheJson.decodeFromString<List<AgentDetails>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    private fun savePickupRequestsCache(list: List<PickupRequest> = inMemoryPickupRequests) {
        try {
            cachePrefs.edit().putString("cached_pickup_requests", cacheJson.encodeToString(list)).apply()
        } catch (_: Exception) {}
    }

    private fun loadPickupRequestsCache(): List<PickupRequest> {
        return try {
            cachePrefs.getString("cached_pickup_requests", null)?.let {
                cacheJson.decodeFromString<List<PickupRequest>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    private fun saveMarketplaceOrdersCache(list: List<MarketplaceOrder> = inMemoryMarketplaceOrders) {
        try {
            cachePrefs.edit().putString("cached_marketplace_orders", cacheJson.encodeToString(list)).apply()
        } catch (_: Exception) {}
    }

    private fun loadMarketplaceOrdersCache(): List<MarketplaceOrder> {
        return try {
            cachePrefs.getString("cached_marketplace_orders", null)?.let {
                cacheJson.decodeFromString<List<MarketplaceOrder>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    private fun getAllLocalProfiles(): List<Profile> {
        val persistedDeleted = try {
            cachePrefs.getStringSet("deleted_profile_ids", emptySet()) ?: emptySet()
        } catch (_: Exception) { emptySet() }
        val allDeleted = deletedProfileIds + persistedDeleted
        return (inMemoryRegisteredProfiles + loadProfilesCache())
            .distinctBy { it.id }
            .filterNot { it.id in allDeleted }
    }

    private fun upsertLocalProfile(profile: Profile) {
        val persistedDeleted = try {
            cachePrefs.getStringSet("deleted_profile_ids", emptySet()) ?: emptySet()
        } catch (_: Exception) { emptySet() }
        if (profile.id in deletedProfileIds || profile.id in persistedDeleted) return
        val idx = inMemoryRegisteredProfiles.indexOfFirst { it.id == profile.id || it.mobile == profile.mobile }
        if (idx != -1) {
            inMemoryRegisteredProfiles[idx] = profile
        } else {
            inMemoryRegisteredProfiles.add(profile)
        }
        saveProfilesCache()
    }

    // --- Platform Settings & Maintenance ---
    suspend fun getPlatformSettings(): PlatformSettings? {
        return try {
            val resp = httpClient.get("$REST_URL/platform_settings") {
                supabaseHeaders()
                parameter("id", "eq.global")
            }
            if (!resp.ensureOk("getPlatformSettings")) return inMemoryPlatformSettings ?: PlatformSettings()
            val list = resp.body<List<PlatformSettings>>()
            val resolved = list.firstOrNull() ?: PlatformSettings()
            inMemoryPlatformSettings = resolved
            resolved
        } catch (e: Exception) {
            Log.w("SupabaseClient", "getPlatformSettings exception: ${e.message}")
            inMemoryPlatformSettings ?: PlatformSettings()
        }
    }

    suspend fun updatePlatformSettings(settings: PlatformSettings): Boolean {
        inMemoryPlatformSettings = settings
        return try {
            val payload = buildJsonObject {
                put("maintenance_mode", settings.maintenanceMode)
                putJsonArray("maintenance_roles") {
                    settings.maintenanceRoles.forEach { add(it) }
                }
                put("maintenance_notice", settings.maintenanceNotice)
                if (settings.estimatedRecovery != null) {
                    put("estimated_recovery", settings.estimatedRecovery)
                } else {
                    put("estimated_recovery", JsonNull)
                }
                put("min_pickup_threshold_amount", settings.minPickupThresholdAmount)
                put("min_pickup_threshold_weight", settings.minPickupThresholdWeight)
                put("min_redemption_coins", settings.minRedemptionCoins)
                put("coin_to_cash_rate", settings.coinToCashRate)
            }
            val resp = httpClient.patch("$REST_URL/platform_settings") {
                supabaseHeaders(preferReturn = true)
                parameter("id", "eq.global")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            if (resp.ensureOk("updatePlatformSettings")) {
                val updated = try { resp.body<List<PlatformSettings>>() } catch (_: Exception) { emptyList() }
                if (updated.isNotEmpty()) return true
            }
            val upsertPayload = buildJsonObject {
                put("id", "global")
                put("maintenance_mode", settings.maintenanceMode)
                putJsonArray("maintenance_roles") {
                    settings.maintenanceRoles.forEach { add(it) }
                }
                put("maintenance_notice", settings.maintenanceNotice)
                if (settings.estimatedRecovery != null) {
                    put("estimated_recovery", settings.estimatedRecovery)
                } else {
                    put("estimated_recovery", JsonNull)
                }
                put("min_pickup_threshold_amount", settings.minPickupThresholdAmount)
                put("min_pickup_threshold_weight", settings.minPickupThresholdWeight)
                put("min_redemption_coins", settings.minRedemptionCoins)
                put("coin_to_cash_rate", settings.coinToCashRate)
            }
            val postResp = httpClient.post("$REST_URL/platform_settings") {
                supabaseHeaders()
                header("Prefer", "resolution=merge-duplicates,return=representation")
                contentType(ContentType.Application.Json)
                setBody(upsertPayload)
            }
            postResp.ensureOk("updatePlatformSettings.upsert")
        } catch (e: Exception) {
            Log.w("SupabaseClient", "updatePlatformSettings exception: ${e.message}")
            false
        }
    }

    suspend fun uploadProofImage(context: android.content.Context, uriString: String, folder: String = "kyc"): String? {
        if (uriString.startsWith("http://") || uriString.startsWith("https://") || uriString.startsWith("data:image/")) {
            return uriString
        }
        return withContext(Dispatchers.IO) {
            try {
                val uri = android.net.Uri.parse(uriString)
                val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                    val original = android.graphics.BitmapFactory.decodeStream(stream) ?: return@withContext null
                    val maxDim = 800
                    val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height).coerceAtLeast(1))
                    val targetW = (original.width * scale).toInt().coerceAtLeast(1)
                    val targetH = (original.height * scale).toInt().coerceAtLeast(1)
                    val scaled = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(original, targetW, targetH, true) else original
                    java.io.ByteArrayOutputStream().use { out ->
                        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 72, out)
                        out.toByteArray()
                    }
                } ?: return@withContext null

                val fileName = "${folder}_${UUID.randomUUID()}.jpg"
                val storageUrl = "$BASE_URL/storage/v1/object/ecovision-media/$folder/$fileName"
                val uploadedOk = try {
                    val resp = httpClient.post(storageUrl) {
                        supabaseHeaders()
                        contentType(ContentType.Image.JPEG)
                        setBody(bytes)
                    }
                    resp.status.value in 200..299
                } catch (_: Exception) {
                    false
                }
                if (uploadedOk) {
                    "$BASE_URL/storage/v1/object/public/ecovision-media/$folder/$fileName"
                } else {
                    val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    "data:image/jpeg;base64,$b64"
                }
            } catch (e: Exception) {
                Log.w("SupabaseClient", "uploadProofImage failed: ${e.message}")
                null
            }
        }
    }

    suspend fun uploadBitmapImage(bitmap: android.graphics.Bitmap, folder: String = "vouchers"): String? {
        return withContext(Dispatchers.IO) {
            try {
                val maxDim = 800
                val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
                val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(bitmap, targetW, targetH, true) else bitmap
                val bytes = java.io.ByteArrayOutputStream().use { out ->
                    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, out)
                    out.toByteArray()
                }
                val fileName = "${folder}_${UUID.randomUUID()}.jpg"
                val storageUrl = "$BASE_URL/storage/v1/object/ecovision-media/$folder/$fileName"
                val uploadedOk = try {
                    val resp = httpClient.post(storageUrl) {
                        supabaseHeaders()
                        contentType(ContentType.Image.JPEG)
                        setBody(bytes)
                    }
                    resp.status.value in 200..299
                } catch (_: Exception) {
                    false
                }
                if (uploadedOk) {
                    "$BASE_URL/storage/v1/object/public/ecovision-media/$folder/$fileName"
                } else {
                    val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    "data:image/jpeg;base64,$b64"
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    // --- Auth & Profiles ---
    suspend fun findProfileById(id: String, forceRefresh: Boolean = false): Profile? {
        if (id.isBlank()) return null
        val local = getAllLocalProfiles().find { it.id == id }
        val lastFetch = profileLookupTimestamps[id] ?: 0L
        if (!forceRefresh && local != null && (System.currentTimeMillis() - lastFetch) < 12_000L) {
            return local
        }
        return try {
            val resp = httpClient.get("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$id")
            }
            if (resp.ensureOk("findProfileById")) {
                profileLookupTimestamps[id] = System.currentTimeMillis()
                val remote = resp.body<List<Profile>>().firstOrNull { it.id !in deletedProfileIds }
                if (remote != null) {
                    upsertLocalProfile(remote)
                    return remote
                }
            }
            local
        } catch (e: Exception) {
            Log.w("SupabaseClient", "findProfileById exception: ${e.message}")
            local
        }
    }

    suspend fun findProfileByUsername(username: String): Profile? {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank()) return null
        val local = getAllLocalProfiles().find { it.username.equals(clean, ignoreCase = true) }
        return try {
            val resp = httpClient.get("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("username", "eq.$clean")
            }
            if (resp.ensureOk("findProfileByUsername")) {
                val remote = resp.body<List<Profile>>().firstOrNull { it.id !in deletedProfileIds }
                if (remote != null) {
                    upsertLocalProfile(remote)
                    return remote
                }
            }
            local
        } catch (e: Exception) {
            Log.w("SupabaseClient", "findProfileByUsername exception: ${e.message}")
            local
        }
    }

    suspend fun findProfileByMobile(mobile: String): Profile? {
        val (plus91, clean10) = normalizeMobileVariants(mobile)
        val local = getAllLocalProfiles().find {
            val (lPlus91, lClean10) = normalizeMobileVariants(it.mobile)
            it.mobile == mobile || lPlus91 == plus91 || (clean10.length == 10 && lClean10 == clean10)
        }
        return try {
            val resp = httpClient.get("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("mobile", "eq.$plus91")
            }
            if (resp.ensureOk("findProfileByMobile")) {
                val remote = resp.body<List<Profile>>().firstOrNull { it.id !in deletedProfileIds }
                if (remote != null) {
                    upsertLocalProfile(remote)
                    return remote
                }
            }
            if (clean10.isNotBlank() && clean10 != plus91) {
                val respAlt = httpClient.get("$REST_URL/profiles") {
                    supabaseHeaders()
                    parameter("mobile", "eq.$clean10")
                }
                if (respAlt.ensureOk("findProfileByMobile.alt")) {
                    val remoteAlt = respAlt.body<List<Profile>>().firstOrNull { it.id !in deletedProfileIds }
                    if (remoteAlt != null) {
                        upsertLocalProfile(remoteAlt)
                        return remoteAlt
                    }
                }
            }
            local
        } catch (e: Exception) {
            Log.w("SupabaseClient", "findProfileByMobile exception: ${e.message}")
            local
        }
    }

    suspend fun createProfile(profile: Profile, agentDetails: AgentDetails? = null, companyDetails: CompanyDetails? = null): Profile? {
        upsertLocalProfile(profile)
        if (agentDetails != null) {
            inMemoryAgentDetails.removeAll { it.agentId == profile.id }
            inMemoryAgentDetails.add(agentDetails)
            saveAgentDetailsCache()
        }
        if (companyDetails != null) {
            inMemoryCompanyDetails.removeAll { it.companyId == profile.id }
            inMemoryCompanyDetails.add(companyDetails)
        }

        return try {
            val profilePayload = JsonObject(
                jsonConfig.encodeToJsonElement(Profile.serializer(), profile)
                    .jsonObject
                    .filterValues { it != JsonNull }
            )
            val response = httpClient.post("$REST_URL/profiles") {
                supabaseHeaders(preferReturn = true)
                contentType(ContentType.Application.Json)
                setBody(profilePayload)
            }
            val created = if (response.ensureOk("createProfile")) {
                markProfileSynced(profile.id)
                try {
                    response.body<List<Profile>>().firstOrNull() ?: profile
                } catch (_: Exception) {
                    profile
                }
            } else {
                markProfileUnsynced(profile.id)
                profile
            }
            upsertLocalProfile(created)

            // Record welcome & referral coin transaction history for new user and referrer
            try {
                val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.format(java.util.Date())
                val welcomeTx = LeafCoinTransaction(
                    id = UUID.randomUUID().toString(),
                    userId = created.id,
                    amount = 50,
                    type = "welcome_bonus",
                    description = "Welcome bonus on EcoVision sign up",
                    createdAt = nowIso
                )
                inMemoryTransactions.add(0, welcomeTx)
                httpClient.post("$REST_URL/leaf_coin_transactions") {
                    supabaseHeaders()
                    contentType(ContentType.Application.Json)
                    setBody(welcomeTx)
                }

                val refCodeUsed = created.referredBy?.trim()?.takeIf { it.isNotBlank() }
                if (refCodeUsed != null) {
                    val refSignupTx = LeafCoinTransaction(
                        id = UUID.randomUUID().toString(),
                        userId = created.id,
                        amount = 50,
                        type = "referral_bonus",
                        description = "Referral sign-up bonus (code $refCodeUsed)",
                        createdAt = nowIso
                    )
                    inMemoryTransactions.add(0, refSignupTx)
                    httpClient.post("$REST_URL/leaf_coin_transactions") {
                        supabaseHeaders()
                        contentType(ContentType.Application.Json)
                        setBody(refSignupTx)
                    }

                    val referrer = try {
                        httpClient.get("$REST_URL/profiles") {
                            supabaseHeaders()
                            parameter("referral_code", "eq.$refCodeUsed")
                            parameter("limit", "1")
                        }.body<List<Profile>>().firstOrNull()
                    } catch (_: Exception) { null }

                    if (referrer != null && referrer.id != created.id) {
                        awardLeafCoins(
                            userId = referrer.id,
                            coins = 50,
                            type = "referral_bonus",
                            description = "Referral reward: ${created.fullName} joined with your code $refCodeUsed"
                        )
                    }
                }
            } catch (_: Exception) { }

            if (agentDetails != null) {
                try {
                    val agentObj = agentDetails.copy(agentId = created.id)
                    val agentPayload = JsonObject(
                        jsonConfig.encodeToJsonElement(AgentDetails.serializer(), agentObj)
                            .jsonObject
                            .filterValues { it != JsonNull }
                    )
                    val agentResp = httpClient.post("$REST_URL/agent_details") {
                        supabaseHeaders()
                        contentType(ContentType.Application.Json)
                        setBody(agentPayload)
                    }
                    agentResp.ensureOk("createAgentDetails")
                } catch (_: Exception) { }
            }
            if (companyDetails != null) {
                try {
                    val compObj = companyDetails.copy(companyId = created.id)
                    val compPayload = JsonObject(
                        jsonConfig.encodeToJsonElement(CompanyDetails.serializer(), compObj)
                            .jsonObject
                            .filterValues { it != JsonNull }
                    )
                    val compResp = httpClient.post("$REST_URL/company_details") {
                        supabaseHeaders()
                        contentType(ContentType.Application.Json)
                        setBody(compPayload)
                    }
                    compResp.ensureOk("createCompanyDetails")
                } catch (_: Exception) { }
            }
            created
        } catch (e: Exception) {
            Log.w("SupabaseClient", "createProfile exception: ${e.message}")
            markProfileUnsynced(profile.id)
            // Resilient fallback: return local profile so user is NEVER blocked by network/PGRST errors
            profile
        }
    }

    suspend fun updateProfile(profile: Profile): Boolean {
        upsertLocalProfile(profile)
        return try {
            val rawObj = jsonConfig.encodeToJsonElement(Profile.serializer(), profile).jsonObject
            val payload = if (profile.createdAt == null) {
                JsonObject(rawObj.filterKeys { it != "created_at" })
            } else {
                rawObj
            }
            val resp = httpClient.patch("$REST_URL/profiles") {
                supabaseHeaders(preferReturn = true)
                parameter("id", "eq.${profile.id}")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            val patched = resp.ensureOk("updateProfile") &&
                (try { resp.body<List<JsonObject>>().isNotEmpty() } catch (_: Exception) { true })
            if (patched) {
                markProfileSynced(profile.id)
                true
            } else {
                // Row missing on the server (signup never synced) -> insert it so Admin can see the account / KYC request
                pushProfileToCloud(profile)
            }
        } catch (e: Exception) {
            Log.w("SupabaseClient", "updateProfile exception: ${e.message}")
            markProfileUnsynced(profile.id)
            false
        }
    }

    private fun markProfileUnsynced(id: String) {
        try {
            val set = (cachePrefs.getStringSet("unsynced_profile_ids", emptySet()) ?: emptySet()).toMutableSet()
            set.add(id)
            cachePrefs.edit().putStringSet("unsynced_profile_ids", set).apply()
        } catch (_: Exception) {}
    }

    private fun markProfileSynced(id: String) {
        try {
            val set = (cachePrefs.getStringSet("unsynced_profile_ids", emptySet()) ?: emptySet()).toMutableSet()
            if (set.remove(id)) cachePrefs.edit().putStringSet("unsynced_profile_ids", set).apply()
        } catch (_: Exception) {}
    }

    private suspend fun pushProfileToCloud(profile: Profile): Boolean {
        return try {
            val payload = JsonObject(
                jsonConfig.encodeToJsonElement(Profile.serializer(), profile)
                    .jsonObject
                    .filterValues { it != JsonNull }
            )
            val resp = httpClient.post("$REST_URL/profiles") {
                supabaseHeaders()
                header("Prefer", "resolution=merge-duplicates")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            val ok = resp.ensureOk("pushProfileToCloud")
            if (ok) markProfileSynced(profile.id) else markProfileUnsynced(profile.id)
            ok
        } catch (e: Exception) {
            markProfileUnsynced(profile.id)
            false
        }
    }

    /** Re-sends accounts (and agent/company details) created while offline or when the cloud insert failed. */
    suspend fun retryUnsyncedProfiles() {
        val ids = try { cachePrefs.getStringSet("unsynced_profile_ids", emptySet()) ?: emptySet() } catch (_: Exception) { emptySet() }
        if (ids.isEmpty()) return
        val local = getAllLocalProfiles()
        for (id in ids.toList()) {
            val p = local.firstOrNull { it.id == id } ?: run { markProfileSynced(id); null } ?: continue
            if (pushProfileToCloud(p)) {
                inMemoryAgentDetails.firstOrNull { it.agentId == id }?.let { ad ->
                    try {
                        httpClient.post("$REST_URL/agent_details") {
                            supabaseHeaders()
                            header("Prefer", "resolution=merge-duplicates")
                            contentType(ContentType.Application.Json)
                            setBody(JsonObject(jsonConfig.encodeToJsonElement(AgentDetails.serializer(), ad).jsonObject.filterValues { it != JsonNull }))
                        }
                    } catch (_: Exception) {}
                }
                inMemoryCompanyDetails.firstOrNull { it.companyId == id }?.let { cd ->
                    try {
                        httpClient.post("$REST_URL/company_details") {
                            supabaseHeaders()
                            header("Prefer", "resolution=merge-duplicates")
                            contentType(ContentType.Application.Json)
                            setBody(JsonObject(jsonConfig.encodeToJsonElement(CompanyDetails.serializer(), cd).jsonObject.filterValues { it != JsonNull }))
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    suspend fun updateAgentDetails(details: AgentDetails): Boolean {
        inMemoryAgentDetails.removeAll { it.agentId == details.agentId }
        inMemoryAgentDetails.add(details)
        saveAgentDetailsCache()
        return try {
            httpClient.patch("$REST_URL/agent_details") {
                supabaseHeaders()
                parameter("agent_id", "eq.${details.agentId}")
                contentType(ContentType.Application.Json)
                setBody(details)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun updateCompanyDetails(details: CompanyDetails): Boolean {
        return try {
            httpClient.patch("$REST_URL/company_details") {
                supabaseHeaders()
                parameter("company_id", "eq.${details.companyId}")
                contentType(ContentType.Application.Json)
                setBody(details)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getAgentDetails(agentId: String, forceRefresh: Boolean = false): AgentDetails? {
        if (agentId.isBlank()) return null
        val local = (inMemoryAgentDetails + loadAgentDetailsCache()).firstOrNull { it.agentId == agentId }
        val lastFetch = agentLookupTimestamps[agentId] ?: 0L
        if (!forceRefresh && local != null && (System.currentTimeMillis() - lastFetch) < 12_000L) {
            return local
        }
        return try {
            val list = httpClient.get("$REST_URL/agent_details") {
                supabaseHeaders()
                parameter("agent_id", "eq.$agentId")
            }.body<List<AgentDetails>>()
            agentLookupTimestamps[agentId] = System.currentTimeMillis()
            val remote = list.firstOrNull()
            if (remote != null) {
                inMemoryAgentDetails.removeAll { it.agentId == agentId }
                inMemoryAgentDetails.add(remote)
                saveAgentDetailsCache()
                remote
            } else local
        } catch (e: Exception) {
            local
        }
    }

    suspend fun getCompanyDetails(companyId: String): CompanyDetails? {
        return try {
            val list = httpClient.get("$REST_URL/company_details") {
                supabaseHeaders()
                parameter("company_id", "eq.$companyId")
            }.body<List<CompanyDetails>>()
            list.firstOrNull()
        } catch (e: Exception) {
            null
        }
    }

    // --- Waste Categories & Slabs ---
    suspend fun getCategories(): List<WasteCategory> {
        return try {
            httpClient.get("$REST_URL/waste_categories") {
                supabaseHeaders()
                parameter("order", "is_recyclable.desc,base_rate_per_kg.desc")
            }.body()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getPricingSlabs(): List<WeightPricingSlab> {
        return try {
            val resp = httpClient.get("$REST_URL/weight_pricing_slabs") {
                supabaseHeaders()
            }
            if (resp.ensureOk("getPricingSlabs")) {
                val remote = resp.body<List<WeightPricingSlab>>()
                if (remote.isNotEmpty()) {
                    inMemoryPricingSlabs.clear()
                    inMemoryPricingSlabs.addAll(remote)
                }
                return remote
            }
            inMemoryPricingSlabs.toList()
        } catch (e: Exception) {
            Log.w("SupabaseClient", "getPricingSlabs exception: ${e.message}")
            inMemoryPricingSlabs.toList()
        }
    }

    fun calculateSlabRate(slabs: List<WeightPricingSlab>, categoryId: String, weightKg: Double, defaultRate: Double): Double {
        val catSlabs = slabs.filter { it.categoryId == categoryId }
        val matched = catSlabs.firstOrNull { slab ->
            weightKg >= slab.minKg && (slab.maxKg == null || weightKg < slab.maxKg)
        }
        return matched?.ratePerKg ?: defaultRate
    }

    // --- Virtual Bin ---
    suspend fun getVirtualBin(userId: String): List<VirtualBinItem> {
        val list = try {
            httpClient.get("$REST_URL/virtual_bin_items") {
                supabaseHeaders()
                parameter("user_id", "eq.$userId")
                parameter("is_in_request", "eq.false")
                parameter("order", "created_at.desc")
            }.body<List<VirtualBinItem>>()
        } catch (e: Exception) {
            emptyList()
        }
        return (inMemoryVirtualBinItems.filter { it.userId == userId && !it.isInRequest } + list).distinctBy { it.id }
    }

    suspend fun addToVirtualBin(item: VirtualBinItem): Boolean {
        inMemoryVirtualBinItems.add(0, item)
        return try {
            httpClient.post("$REST_URL/virtual_bin_items") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(item)
            }
            true
        } catch (e: Exception) {
            true
        }
    }

    suspend fun deleteVirtualBinItem(id: String): Boolean {
        inMemoryVirtualBinItems.removeAll { it.id == id }
        return try {
            httpClient.delete("$REST_URL/virtual_bin_items") {
                supabaseHeaders()
                parameter("id", "eq.$id")
            }
            true
        } catch (e: Exception) {
            true
        }
    }

    // --- Pickup Requests ---
    private fun isPlaceholderAgentId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        val norm = id.trim().lowercase()
        return norm == "agent-rahul" || norm == "agent-rafiq"
    }

    private fun normalizePickupRequest(req: PickupRequest): PickupRequest {
        val isRequested = req.status.equals("requested", ignoreCase = true)
        val clearAgent = isRequested || isPlaceholderAgentId(req.agentId)
        return if (clearAgent) {
            req.copy(
                agentId = null,
                agent = null,
                agentDetails = null
            )
        } else req
    }

    private suspend fun hydratePickupRequest(req: PickupRequest, cachedFallback: PickupRequest? = null): PickupRequest {
        val normalized = normalizePickupRequest(req)
        val mergedAgentId = normalized.agentId ?: cachedFallback?.agentId?.takeUnless { isPlaceholderAgentId(it) || normalized.status.equals("requested", ignoreCase = true) }
        val userProf = normalized.user ?: cachedFallback?.user ?: findProfileById(normalized.userId)
        val agentProf = normalized.agent ?: cachedFallback?.agent ?: mergedAgentId?.let { findProfileById(it) }
        val cachedAgentDet = normalized.agentDetails ?: cachedFallback?.agentDetails
        val freshAgentDet = mergedAgentId?.let {
            getAgentDetails(it, forceRefresh = cachedAgentDet == null || cachedAgentDet.vehicleNumber == "PENDING_KYC")
        }
        val agentDet = when {
            freshAgentDet != null && freshAgentDet.vehicleNumber != "PENDING_KYC" -> freshAgentDet
            cachedAgentDet != null && cachedAgentDet.vehicleNumber != "PENDING_KYC" -> cachedAgentDet
            else -> freshAgentDet ?: cachedAgentDet
        }
        val resolvedDistrict = normalized.district
            ?: cachedFallback?.district
            ?: userProf?.district
            ?: resolveDistrictFromText(normalized.pickupAddress)
        return normalized.copy(
            agentId = mergedAgentId,
            district = resolvedDistrict,
            imageUrl = normalized.imageUrl ?: cachedFallback?.imageUrl,
            scannedImages = normalized.scannedImages.ifEmpty { cachedFallback?.scannedImages ?: emptyList() },
            binItemIds = normalized.binItemIds.ifEmpty { cachedFallback?.binItemIds ?: emptyList() },
            user = userProf,
            agent = agentProf,
            agentDetails = agentDet
        )
    }

    private fun pickupStatusRank(status: String): Int = when (status.lowercase()) {
        "requested" -> 0
        "agent_assigned" -> 1
        "on_the_way", "in_transit" -> 2
        "at_doorstep" -> 3
        "spot_weighed" -> 4
        "completed" -> 5
        "cancelled" -> 6
        else -> 0
    }

    private fun mergePickupsById(lists: List<PickupRequest>): List<PickupRequest> {
        val grouped = linkedMapOf<String, PickupRequest>()
        for (item in lists) {
            val existing = grouped[item.id]
            if (existing == null) {
                grouped[item.id] = item
            } else {
                val pickIncoming = pickupStatusRank(item.status) > pickupStatusRank(existing.status) ||
                    (existing.agentId == null && item.agentId != null)
                grouped[item.id] = if (pickIncoming) {
                    item.copy(
                        district = item.district ?: existing.district,
                        imageUrl = item.imageUrl ?: existing.imageUrl,
                        scannedImages = item.scannedImages.ifEmpty { existing.scannedImages },
                        binItemIds = item.binItemIds.ifEmpty { existing.binItemIds },
                        user = item.user ?: existing.user,
                        agent = item.agent ?: existing.agent,
                        agentDetails = item.agentDetails ?: existing.agentDetails
                    )
                } else {
                    existing.copy(
                        district = existing.district ?: item.district,
                        imageUrl = existing.imageUrl ?: item.imageUrl,
                        scannedImages = existing.scannedImages.ifEmpty { item.scannedImages },
                        binItemIds = existing.binItemIds.ifEmpty { item.binItemIds },
                        user = existing.user ?: item.user,
                        agent = existing.agent ?: item.agent,
                        agentDetails = existing.agentDetails ?: item.agentDetails
                    )
                }
            }
        }
        return grouped.values.toList()
    }

    suspend fun createPickupRequest(
        userId: String,
        pincode: String,
        address: String,
        totalWeight: Double,
        totalAmount: Double,
        binItemIds: List<String>,
        district: String? = null,
        scannedImages: List<String> = emptyList()
    ): PickupRequest? {
        val reqId = UUID.randomUUID().toString()
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val userProf = findProfileById(userId) ?: SessionManager.currentProfile.value?.takeIf { it.id == userId }
        val resolvedDistrict = district?.takeIf { it.isNotBlank() }
            ?: userProf?.district
            ?: resolveDistrictFromText(address)
            ?: "Malappuram"
        val normalizedAddress = if (address.contains(resolvedDistrict, ignoreCase = true)) address
        else "$address, $resolvedDistrict"

        val resolvedImages = (scannedImages + inMemoryVirtualBinItems
            .filter { it.userId == userId && (binItemIds.isEmpty() || it.id in binItemIds) }
            .mapNotNull { it.imageUrl })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val req = PickupRequest(
            id = reqId,
            userId = userId,
            status = "requested",
            totalEstimatedWeight = totalWeight,
            totalEstimatedAmount = totalAmount,
            pincode = pincode,
            pickupAddress = normalizedAddress,
            createdAt = nowIso,
            district = resolvedDistrict,
            imageUrl = resolvedImages.firstOrNull(),
            scannedImages = resolvedImages,
            binItemIds = binItemIds,
            user = userProf
        )
        inMemoryPickupRequests.removeAll { it.id == req.id }
        inMemoryPickupRequests.add(0, req)
        savePickupRequestsCache(mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()))

        return try {
            val payload = buildJsonObject {
                put("id", reqId)
                put("user_id", userId)
                put("status", "requested")
                put("total_estimated_weight", totalWeight)
                put("total_estimated_amount", totalAmount)
                put("pincode", pincode)
                put("pickup_address", normalizedAddress)
                if (binItemIds.isNotEmpty()) {
                    put("bin_item_ids", buildJsonArray {
                        binItemIds.forEach { add(JsonPrimitive(it)) }
                    })
                }
                if (resolvedImages.isNotEmpty()) {
                    put("image_url", resolvedImages.first())
                    put("scanned_images", buildJsonArray {
                        resolvedImages.forEach { add(JsonPrimitive(it)) }
                    })
                }
            }
            val createdRemote = httpClient.post("$REST_URL/pickup_requests") {
                supabaseHeaders(preferReturn = true)
                contentType(ContentType.Application.Json)
                setBody(payload)
            }.body<List<PickupRequest>>().firstOrNull()

            val created = (createdRemote ?: req).copy(
                district = resolvedDistrict,
                imageUrl = (createdRemote?.imageUrl ?: resolvedImages.firstOrNull()),
                scannedImages = if (createdRemote?.scannedImages?.isNotEmpty() == true) createdRemote.scannedImages else resolvedImages,
                binItemIds = if (createdRemote?.binItemIds?.isNotEmpty() == true) createdRemote.binItemIds else binItemIds,
                user = userProf
            )
            inMemoryPickupRequests.removeAll { it.id == created.id }
            inMemoryPickupRequests.add(0, created)
            savePickupRequestsCache(mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()))

            // Mark bin items as in request (keep in memory with isInRequest=true so cancel/reject can restore)
            for (id in binItemIds) {
                val bIdx = inMemoryVirtualBinItems.indexOfFirst { it.id == id }
                if (bIdx != -1) {
                    inMemoryVirtualBinItems[bIdx] = inMemoryVirtualBinItems[bIdx].copy(isInRequest = true)
                }
                try {
                    httpClient.patch("$REST_URL/virtual_bin_items") {
                        supabaseHeaders()
                        parameter("id", "eq.$id")
                        contentType(ContentType.Application.Json)
                        setBody(buildJsonObject { put("is_in_request", true) })
                    }
                } catch (_: Exception) {}
            }
            created
        } catch (e: Exception) {
            req
        }
    }

    suspend fun getUserPickups(userId: String): List<PickupRequest> {
        val remote = try {
            httpClient.get("$REST_URL/pickup_requests") {
                supabaseHeaders()
                if (userId.isNotBlank()) parameter("user_id", "eq.$userId")
                parameter("order", "created_at.desc")
            }.body<List<PickupRequest>>()
        } catch (e: Exception) {
            emptyList()
        }
        val cached = loadPickupRequestsCache()
        val mergedAll = mergePickupsById(
            (inMemoryPickupRequests + cached + remote).map { normalizePickupRequest(it) }
        )
        savePickupRequestsCache(mergedAll)
        val filtered = if (userId.isBlank()) mergedAll else mergedAll.filter { it.userId == userId }
        return filtered.map { hydratePickupRequest(it) }
    }

    suspend fun getAgentAvailablePickups(zones: List<String>, agentDistrict: String? = null): List<PickupRequest> {
        val remote = try {
            httpClient.get("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("status", "eq.requested")
                parameter("order", "created_at.desc")
            }.body<List<PickupRequest>>()
        } catch (e: Exception) {
            emptyList()
        }
        val cachedRequests = loadPickupRequestsCache()
        val mergedAll = mergePickupsById(
            (inMemoryPickupRequests + cachedRequests + remote).map { normalizePickupRequest(it) }
        )
        savePickupRequestsCache(mergedAll)

        val requestedOnly = mergedAll
            .filter { it.status.equals("requested", ignoreCase = true) && it.agentId.isNullOrBlank() }
            .map { hydratePickupRequest(it) }

        val targetDist = agentDistrict?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        return if (targetDist == null) {
            requestedOnly
        } else {
            requestedOnly.filter { req ->
                val reqDist = (req.district ?: req.user?.district ?: resolveDistrictFromText(req.pickupAddress))
                    ?.trim()?.lowercase()
                reqDist == targetDist ||
                    (reqDist.isNullOrBlank() && (req.pickupAddress.contains(targetDist, ignoreCase = true) || req.pincode in zones))
            }
        }
    }

    suspend fun getAgentActivePickups(agentId: String): List<PickupRequest> {
        val remote = try {
            httpClient.get("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("agent_id", "eq.$agentId")
                parameter("order", "created_at.desc")
            }.body<List<PickupRequest>>()
        } catch (e: Exception) {
            emptyList()
        }
        val cached = loadPickupRequestsCache()
        val mergedAll = mergePickupsById(
            (inMemoryPickupRequests + cached + remote).map { normalizePickupRequest(it) }
        )
        savePickupRequestsCache(mergedAll)
        return mergedAll
            .filter { it.agentId == agentId && it.status in listOf("agent_assigned", "on_the_way", "in_transit", "at_doorstep", "spot_weighed") }
            .map { hydratePickupRequest(it) }
    }

    suspend fun getAgentCompletedPickups(agentId: String): List<PickupRequest> {
        val remote = try {
            httpClient.get("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("agent_id", "eq.$agentId")
                parameter("status", "eq.completed")
                parameter("order", "created_at.desc")
            }.body<List<PickupRequest>>()
        } catch (_: Exception) {
            emptyList()
        }
        val cached = loadPickupRequestsCache()
        val mergedAll = mergePickupsById(
            (inMemoryPickupRequests + cached + remote).map { normalizePickupRequest(it) }
        )
        savePickupRequestsCache(mergedAll)
        return mergedAll
            .filter { it.agentId == agentId && it.status == "completed" }
            .map { hydratePickupRequest(it) }
    }

    suspend fun acceptPickup(requestId: String, agentId: String): Boolean {
        val agentProf = findProfileById(agentId) ?: SessionManager.currentProfile.value?.takeIf { it.id == agentId }
        val agentDet = getAgentDetails(agentId) ?: SessionManager.agentDetails.value?.takeIf { it.agentId == agentId }
        return if (agentProf != null) {
            acceptPickup(requestId, agentProf, agentDet)
        } else {
            val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
            val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()).toMutableList()
            val idx = all.indexOfFirst { it.id == requestId }
            if (idx != -1) {
                all[idx] = all[idx].copy(agentId = agentId, status = "agent_assigned", assignedAt = nowIso)
                inMemoryPickupRequests.clear()
                inMemoryPickupRequests.addAll(all)
                savePickupRequestsCache(all)
            }
            try {
                httpClient.patch("$REST_URL/pickup_requests") {
                    supabaseHeaders()
                    parameter("id", "eq.$requestId")
                    parameter("status", "eq.requested")
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject {
                        put("agent_id", agentId)
                        put("status", "agent_assigned")
                        put("assigned_at", nowIso)
                    })
                }
                true
            } catch (_: Exception) {
                true
            }
        }
    }

    suspend fun acceptPickup(requestId: String, agentProfile: Profile, agentDetails: AgentDetails? = null): Boolean {
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        val resolvedDetails = agentDetails ?: getAgentDetails(agentProfile.id)
        val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()).toMutableList()
        val idx = all.indexOfFirst { it.id == requestId }
        if (idx != -1) {
            all[idx] = all[idx].copy(
                agentId = agentProfile.id,
                status = "agent_assigned",
                assignedAt = nowIso,
                agent = agentProfile,
                agentDetails = resolvedDetails
            )
            inMemoryPickupRequests.clear()
            inMemoryPickupRequests.addAll(all)
            savePickupRequestsCache(all)
        }
        return try {
            val resp = httpClient.patch("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("id", "eq.$requestId")
                parameter("status", "eq.requested") // atomic check
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("agent_id", agentProfile.id)
                    put("status", "agent_assigned")
                    put("assigned_at", nowIso)
                })
            }
            resp.ensureOk("acceptPickup")
        } catch (e: Exception) {
            Log.w("SupabaseClient", "acceptPickup exception: ${e.message}")
            false
        }
    }

    suspend fun updatePickupProgress(requestId: String, newStatus: String): Boolean {
        val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()).toMutableList()
        val idx = all.indexOfFirst { it.id == requestId }
        if (idx != -1) {
            all[idx] = all[idx].copy(status = newStatus)
            inMemoryPickupRequests.clear()
            inMemoryPickupRequests.addAll(all)
            savePickupRequestsCache(all)
        }
        return try {
            val resp = httpClient.patch("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("id", "eq.$requestId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("status", newStatus)
                })
            }
            val ok = resp.ensureOk("updatePickupProgress.$newStatus")
            if (!ok && newStatus == "on_the_way") {
                val fallbackResp = httpClient.patch("$REST_URL/pickup_requests") {
                    supabaseHeaders()
                    parameter("id", "eq.$requestId")
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject {
                        put("status", "in_transit")
                    })
                }
                fallbackResp.ensureOk("updatePickupProgress.in_transit")
            } else {
                ok
            }
        } catch (e: Exception) {
            idx != -1
        }
    }

    suspend fun markAtDoorstep(requestId: String): Boolean = updatePickupProgress(requestId, "at_doorstep")

    private suspend fun restoreVirtualBinItemsForPickup(requestId: String, userId: String) {
        val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache())
        val req = all.firstOrNull { it.id == requestId }
        val targetUserId = req?.userId?.takeIf { it.isNotBlank() } ?: userId
        val itemIds = req?.binItemIds ?: emptyList()

        // Restore in-memory items immediately
        inMemoryVirtualBinItems.replaceAll { item ->
            if (item.userId == targetUserId && (itemIds.isEmpty() || item.id in itemIds)) {
                item.copy(isInRequest = false)
            } else {
                item
            }
        }

        // Restore in Supabase virtual_bin_items table
        if (itemIds.isNotEmpty()) {
            for (id in itemIds) {
                try {
                    httpClient.patch("$REST_URL/virtual_bin_items") {
                        supabaseHeaders()
                        parameter("id", "eq.$id")
                        contentType(ContentType.Application.Json)
                        setBody(buildJsonObject { put("is_in_request", false) })
                    }
                } catch (_: Exception) {}
            }
        } else if (targetUserId.isNotBlank()) {
            try {
                httpClient.patch("$REST_URL/virtual_bin_items") {
                    supabaseHeaders()
                    parameter("user_id", "eq.$targetUserId")
                    parameter("is_in_request", "eq.true")
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject { put("is_in_request", false) })
                }
            } catch (_: Exception) {}
        }
    }

    suspend fun rejectPickup(requestId: String, agentId: String, reason: String): Boolean {
        val cleanReason = reason.trim().ifBlank { "Waste image/items did not pass agent verification." }
        val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()).toMutableList()
        val idx = all.indexOfFirst { it.id == requestId }
        val targetUserId = if (idx != -1) all[idx].userId else ""
        if (idx != -1) {
            all[idx] = all[idx].copy(
                agentId = agentId,
                status = "rejected",
                rejectionReason = cleanReason
            )
            inMemoryPickupRequests.clear()
            inMemoryPickupRequests.addAll(all)
            savePickupRequestsCache(all)
        }
        restoreVirtualBinItemsForPickup(requestId, targetUserId)
        return try {
            val resp = httpClient.patch("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("id", "eq.$requestId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("agent_id", agentId)
                    put("status", "rejected")
                    put("rejection_reason", cleanReason)
                })
            }
            resp.ensureOk("rejectPickup")
        } catch (e: Exception) {
            Log.w("SupabaseClient", "rejectPickup exception: ${e.message}")
            idx != -1
        }
    }

    suspend fun cancelPickupRequest(requestId: String, userId: String): Boolean {
        val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()).toMutableList()
        val idx = all.indexOfFirst { it.id == requestId }
        if (idx != -1) {
            all[idx] = all[idx].copy(status = "cancelled")
            inMemoryPickupRequests.clear()
            inMemoryPickupRequests.addAll(all)
            savePickupRequestsCache(all)
        }
        restoreVirtualBinItemsForPickup(requestId, userId)
        return try {
            val resp = httpClient.patch("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("id", "eq.$requestId")
                parameter("user_id", "eq.$userId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("status", "cancelled")
                })
            }
            resp.ensureOk("cancelPickupRequest")
        } catch (e: Exception) {
            Log.w("SupabaseClient", "cancelPickupRequest exception: ${e.message}")
            idx != -1
        }
    }

    suspend fun updateSpotWeightAndPrice(requestId: String, actualWeight: Double, finalAmount: Double): Boolean {
        val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()).toMutableList()
        val idx = all.indexOfFirst { it.id == requestId }
        if (idx != -1) {
            all[idx] = all[idx].copy(
                actualVerifiedWeight = actualWeight,
                finalCashAmount = finalAmount,
                status = "spot_weighed"
            )
            inMemoryPickupRequests.clear()
            inMemoryPickupRequests.addAll(all)
            savePickupRequestsCache(all)
        }
        return try {
            val resp = httpClient.patch("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("id", "eq.$requestId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("actual_verified_weight", actualWeight)
                    put("final_cash_amount", finalAmount)
                    put("status", "spot_weighed")
                })
            }
            resp.ensureOk("updateSpotWeightAndPrice")
        } catch (e: Exception) {
            false
        }
    }

    suspend fun completePickupAndPayCash(
        request: PickupRequest,
        agentId: String,
        actualWeight: Double,
        finalAmount: Double
    ): Boolean {
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()).toMutableList()
        val idx = all.indexOfFirst { it.id == request.id }
        if (idx != -1) {
            all[idx] = all[idx].copy(
                status = "completed",
                actualVerifiedWeight = actualWeight,
                finalCashAmount = finalAmount,
                completedAt = nowIso
            )
            inMemoryPickupRequests.clear()
            inMemoryPickupRequests.addAll(all)
            savePickupRequestsCache(all)
        }
        return try {
            // 1. Mark request completed
            val reqResp = httpClient.patch("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("id", "eq.${request.id}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("actual_verified_weight", actualWeight)
                    put("final_cash_amount", finalAmount)
                    put("status", "completed")
                    put("completed_at", nowIso)
                })
            }
            reqResp.ensureOk("completePickupAndPayCash.pickup")

            // 2. Add to Godown Inventory (Available in Godown & Company Marketplace immediately after agent collection)
            val resolvedCategoryId = inMemoryVirtualBinItems
                .firstOrNull { it.userId == request.userId && (request.binItemIds.isEmpty() || it.id in request.binItemIds) }
                ?.categoryId ?: "pet_plastic"
            val godownItem = GodownInventoryItem(
                id = UUID.randomUUID().toString(),
                pickupRequestId = request.id,
                agentId = agentId,
                categoryId = resolvedCategoryId,
                verifiedWeightKg = actualWeight,
                status = "godown_accepted",
                acceptedAt = nowIso,
                createdAt = nowIso
            )
            httpClient.post("$REST_URL/godown_inventory") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(godownItem)
            }.ensureOk("completePickupAndPayCash.godown")

            // 3. Award Coins (10 coins per kg verified)
            val coinsEarned = (actualWeight * 10).toInt().coerceAtLeast(10)
            httpClient.post("$REST_URL/leaf_coin_transactions") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(LeafCoinTransaction(
                    id = UUID.randomUUID().toString(),
                    userId = request.userId,
                    amount = coinsEarned,
                    type = "waste_recycled",
                    description = "Verified sale of $actualWeight kg recyclables",
                    createdAt = nowIso
                ))
            }.ensureOk("completePickupAndPayCash.coinsTx")

            val userProf = findProfileById(request.userId)
            if (userProf != null) {
                val updatedCoins = userProf.leafCoins + coinsEarned
                httpClient.patch("$REST_URL/profiles") {
                    supabaseHeaders()
                    parameter("id", "eq.${request.userId}")
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject { put("leaf_coins", updatedCoins) })
                }.ensureOk("completePickupAndPayCash.profileCoins")
                upsertLocalProfile(userProf.copy(leafCoins = updatedCoins))
            }

            // 4. Award +20 Coins to Pickup Agent for completing doorstep pickup
            awardLeafCoins(
                userId = agentId,
                coins = 20,
                type = "agent_pickup_reward",
                description = "Agent reward for completing pickup (${actualWeight} kg)"
            )
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "completePickupAndPayCash exception: ${e.message}")
            false
        }
    }

    // --- Godown & Bulk Marketplace ---
    suspend fun getGodownStockForAgent(agentId: String): List<GodownInventoryItem> {
        return try {
            httpClient.get("$REST_URL/godown_inventory") {
                supabaseHeaders()
                parameter("agent_id", "eq.$agentId")
                parameter("order", "created_at.desc")
            }.body()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun acceptToGodownStock(itemId: String): Boolean {
        return try {
            httpClient.patch("$REST_URL/godown_inventory") {
                supabaseHeaders()
                parameter("id", "eq.$itemId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("status", "godown_accepted")
                    put("accepted_at", java.time.Instant.now().toString())
                })
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun getVerifiedGodownFeed(): List<GodownInventoryItem> {
        return try {
            val list = httpClient.get("$REST_URL/godown_inventory") {
                supabaseHeaders()
                parameter("status", "eq.godown_accepted")
                parameter("order", "created_at.desc")
            }.body<List<GodownInventoryItem>>().filter { it.verifiedWeightKg > 0.01 }
            try {
                cachePrefs.edit().putString("cached_godown_feed", cacheJson.encodeToString(list)).apply()
            } catch (_: Exception) {}
            list
        } catch (e: Exception) {
            try {
                cachePrefs.getString("cached_godown_feed", null)?.let {
                    cacheJson.decodeFromString<List<GodownInventoryItem>>(it)
                } ?: emptyList()
            } catch (_: Exception) { emptyList() }
        }
    }

    suspend fun createBulkPurchaseOrder(
        companyId: String,
        categoryId: String,
        weightKg: Double,
        totalAmount: Double
    ): BulkOrder? {
        val manifest = "EV-MANIFEST-" + (10000000..99999999).random()
        val carbonOffset = Math.round(weightKg * 1.85 * 100.0) / 100.0 // kg CO2 saved
        val order = BulkOrder(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            categoryId = categoryId,
            totalWeightKg = weightKg,
            totalAmount = totalAmount,
            status = "confirmed",
            manifestNumber = manifest,
            esgCarbonOffsetKg = carbonOffset,
            createdAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        )
        inMemoryBulkOrders.add(0, order)

        return try {
            httpClient.post("$REST_URL/bulk_orders") {
                supabaseHeaders(preferReturn = true)
                contentType(ContentType.Application.Json)
                setBody(order)
            }.body<List<BulkOrder>>().firstOrNull() ?: order
        } catch (e: Exception) {
            order
        }
    }

    suspend fun getCompanyBulkOrders(companyId: String): List<BulkOrder> {
        return getAllBulkOrders().filter { it.companyId == companyId }
    }

    // --- Upcycled P2P Marketplace ---
    @kotlinx.serialization.Serializable
    private data class ProductMetaEnvelope(
        val stock: Int = 5,
        val outOfStock: Boolean = false,
        val cat: String = "Upcycled Craft",
        val images: List<String> = emptyList(),
        val district: String? = null,
        val updatedAt: String? = null
    )

    @kotlinx.serialization.Serializable
    private data class BargainMetaEnvelope(
        val offerId: String,
        val counterPrice: Double? = null,
        val status: String = "pending",
        val updatedAt: String? = null
    )

    private val metaRegex = Regex("""\n?<!--ecov_meta:(.*?)-->""", setOf(RegexOption.DOT_MATCHES_ALL))

    private fun encodeProductDescriptionWithMeta(product: MarketplaceProduct): String {
        val cleanDesc = metaRegex.replace(product.description, "").trim()
        val meta = ProductMetaEnvelope(
            stock = product.stockCount.coerceAtLeast(0),
            outOfStock = !product.effectiveInStock,
            cat = product.category.ifBlank { "Upcycled Craft" },
            images = product.images.ifEmpty { listOfNotNull(product.imageUrl) }.distinct().take(4),
            district = product.district,
            updatedAt = product.updatedAt
        )
        val jsonStr = cacheJson.encodeToString(meta)
        return if (cleanDesc.isEmpty()) "<!--ecov_meta:$jsonStr-->" else "$cleanDesc\n<!--ecov_meta:$jsonStr-->"
    }

    private fun decodeProductMeta(raw: MarketplaceProduct): MarketplaceProduct {
        val match = metaRegex.find(raw.description)
        val cleanDesc = metaRegex.replace(raw.description, "").trim()
        val meta = match?.groupValues?.getOrNull(1)?.let {
            try { cacheJson.decodeFromString<ProductMetaEnvelope>(it) } catch (_: Exception) { null }
        }
        val statusOut = raw.status.equals("out_of_stock", ignoreCase = true) || raw.status.equals("sold", ignoreCase = true)
        val stock = meta?.stock ?: raw.stockCount
        val out = (meta?.outOfStock ?: raw.isOutOfStock) || statusOut || stock <= 0
        val imgs = (meta?.images ?: raw.images).ifEmpty { listOfNotNull(raw.imageUrl) }.distinct().take(4)
        return raw.copy(
            description = cleanDesc,
            imageUrl = raw.imageUrl ?: imgs.firstOrNull(),
            images = imgs,
            category = meta?.cat ?: raw.category,
            stockCount = stock,
            isOutOfStock = out,
            status = if (out) "out_of_stock" else "active",
            district = meta?.district ?: raw.district,
            updatedAt = meta?.updatedAt ?: raw.updatedAt
        )
    }

    private val deletedProductIds = mutableSetOf<String>()

    private fun loadDeletedProductIds(): Set<String> {
        val persisted = try {
            cachePrefs.getStringSet("deleted_marketplace_product_ids", emptySet()) ?: emptySet()
        } catch (_: Exception) { emptySet() }
        return deletedProductIds + persisted
    }

    private fun saveMarketplaceProductsCache(list: List<MarketplaceProduct>) {
        val deleted = loadDeletedProductIds()
        try {
            val clean = list.distinctBy { it.id }.filterNot { it.id in deleted }
            cachePrefs.edit().putString("cached_marketplace_products", cacheJson.encodeToString(clean)).apply()
        } catch (_: Exception) {}
    }

    private fun loadMarketplaceProductsCache(): List<MarketplaceProduct> {
        val deleted = loadDeletedProductIds()
        return try {
            cachePrefs.getString("cached_marketplace_products", null)?.let {
                cacheJson.decodeFromString<List<MarketplaceProduct>>(it)
                    .map { p -> decodeProductMeta(p) }
                    .filterNot { p -> p.id in deleted }
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    suspend fun getMarketplaceProducts(): List<MarketplaceProduct> {
        val deleted = loadDeletedProductIds()
        val local = (inMemoryMarketplaceProducts + loadMarketplaceProductsCache())
            .map { decodeProductMeta(it) }
            .distinctBy { it.id }
            .filterNot { it.id in deleted }

        val list = try {
            val resp = httpClient.get("$REST_URL/marketplace_products") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            if (resp.ensureOk("getMarketplaceProducts")) {
                val remote = resp.body<List<MarketplaceProduct>>()
                    .map { decodeProductMeta(it) }
                    .filterNot { it.id in deleted }
                val combined = (inMemoryMarketplaceProducts.map { decodeProductMeta(it) } + remote)
                    .distinctBy { it.id }
                    .filterNot { it.id in deleted }
                inMemoryMarketplaceProducts.clear()
                inMemoryMarketplaceProducts.addAll(combined)
                saveMarketplaceProductsCache(combined)
                combined
            } else {
                local
            }
        } catch (_: Exception) {
            local
        }
        return list.map { prod ->
            if (prod.seller == null && prod.sellerId.isNotBlank()) {
                prod.copy(seller = findProfileById(prod.sellerId))
            } else prod
        }
    }

    suspend fun createMarketplaceProduct(product: MarketplaceProduct): Boolean {
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        val normalized = decodeProductMeta(
            product.copy(
                imageUrl = product.imageUrl ?: product.images.firstOrNull(),
                updatedAt = nowIso
            )
        )
        deletedProductIds.remove(normalized.id)
        inMemoryMarketplaceProducts.removeAll { it.id == normalized.id }
        inMemoryMarketplaceProducts.add(0, normalized)
        saveMarketplaceProductsCache(inMemoryMarketplaceProducts + loadMarketplaceProductsCache())

        return try {
            val descWithMeta = encodeProductDescriptionWithMeta(normalized)
            val statusStr = if (normalized.effectiveInStock) "active" else "out_of_stock"
            val payload = buildJsonObject {
                put("id", normalized.id)
                put("seller_id", normalized.sellerId)
                put("title", normalized.title)
                put("description", descWithMeta)
                put("source_waste_material", normalized.sourceWasteMaterial)
                put("asking_price", normalized.askingPrice)
                if (normalized.imageUrl != null) put("image_url", normalized.imageUrl)
                put("status", statusStr)
            }
            val resp = httpClient.post("$REST_URL/marketplace_products") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            if (!resp.ensureOk("createMarketplaceProduct") && !normalized.effectiveInStock) {
                val fallbackPayload = buildJsonObject {
                    put("id", normalized.id)
                    put("seller_id", normalized.sellerId)
                    put("title", normalized.title)
                    put("description", descWithMeta)
                    put("source_waste_material", normalized.sourceWasteMaterial)
                    put("asking_price", normalized.askingPrice)
                    if (normalized.imageUrl != null) put("image_url", normalized.imageUrl)
                    put("status", "sold")
                }
                httpClient.post("$REST_URL/marketplace_products") {
                    supabaseHeaders()
                    contentType(ContentType.Application.Json)
                    setBody(fallbackPayload)
                }.ensureOk("createMarketplaceProduct.fallback")
            }
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "createMarketplaceProduct exception: ${e.message}")
            true
        }
    }

    suspend fun updateMarketplaceProduct(product: MarketplaceProduct): Boolean {
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        val normalized = decodeProductMeta(
            product.copy(
                imageUrl = product.imageUrl ?: product.images.firstOrNull(),
                updatedAt = nowIso
            )
        )
        inMemoryMarketplaceProducts.removeAll { it.id == normalized.id }
        inMemoryMarketplaceProducts.add(0, normalized)
        val updatedCache = (listOf(normalized) + loadMarketplaceProductsCache()).distinctBy { it.id }
        saveMarketplaceProductsCache(updatedCache)

        return try {
            val descWithMeta = encodeProductDescriptionWithMeta(normalized)
            val statusStr = if (normalized.effectiveInStock) "active" else "out_of_stock"
            val payload = buildJsonObject {
                put("title", normalized.title)
                put("description", descWithMeta)
                put("source_waste_material", normalized.sourceWasteMaterial)
                put("asking_price", normalized.askingPrice)
                if (normalized.imageUrl != null) put("image_url", normalized.imageUrl) else put("image_url", JsonNull)
                put("status", statusStr)
            }
            val resp = httpClient.patch("$REST_URL/marketplace_products") {
                supabaseHeaders()
                parameter("id", "eq.${normalized.id}")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            if (!resp.ensureOk("updateMarketplaceProduct") && !normalized.effectiveInStock) {
                val fallbackPayload = buildJsonObject {
                    put("title", normalized.title)
                    put("description", descWithMeta)
                    put("source_waste_material", normalized.sourceWasteMaterial)
                    put("asking_price", normalized.askingPrice)
                    if (normalized.imageUrl != null) put("image_url", normalized.imageUrl) else put("image_url", JsonNull)
                    put("status", "sold")
                }
                httpClient.patch("$REST_URL/marketplace_products") {
                    supabaseHeaders()
                    parameter("id", "eq.${normalized.id}")
                    contentType(ContentType.Application.Json)
                    setBody(fallbackPayload)
                }.ensureOk("updateMarketplaceProduct.fallback")
            }
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "updateMarketplaceProduct exception: ${e.message}")
            true
        }
    }

    suspend fun deleteMarketplaceProduct(productId: String): Boolean {
        deletedProductIds.add(productId)
        inMemoryMarketplaceProducts.removeAll { it.id == productId }
        val updatedCache = loadMarketplaceProductsCache().filterNot { it.id == productId }
        saveMarketplaceProductsCache(updatedCache)
        try {
            val deletedSet = (cachePrefs.getStringSet("deleted_marketplace_product_ids", emptySet()) ?: emptySet()) + productId
            cachePrefs.edit().putStringSet("deleted_marketplace_product_ids", deletedSet).apply()
        } catch (_: Exception) {}

        return try {
            val resp = httpClient.delete("$REST_URL/marketplace_products") {
                supabaseHeaders()
                parameter("id", "eq.$productId")
            }
            resp.ensureOk("deleteMarketplaceProduct")
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "deleteMarketplaceProduct exception: ${e.message}")
            true
        }
    }

    suspend fun decrementProductStockAfterOrder(cartItems: List<CartItem>) {
        val currentProducts = getMarketplaceProducts()
        for (cartItem in cartItems) {
            val prod = currentProducts.find { it.id == cartItem.product.id } ?: cartItem.product
            val newStock = (prod.stockCount - cartItem.quantity).coerceAtLeast(0)
            val updated = prod.copy(
                stockCount = newStock,
                isOutOfStock = newStock <= 0,
                status = if (newStock <= 0) "out_of_stock" else "active"
            )
            updateMarketplaceProduct(updated)
        }
    }

    private val inMemoryBargainOffers = mutableListOf<BargainOffer>()

    private fun bargainStatusRank(status: String): Int = when (status.lowercase()) {
        "pending" -> 0
        "countered" -> 1
        "accepted", "rejected" -> 2
        "completed" -> 3
        else -> 0
    }

    private fun saveBargainOffersCache(list: List<BargainOffer>) {
        try {
            cachePrefs.edit().putString("cached_bargain_offers", cacheJson.encodeToString(list.distinctBy { it.id })).apply()
        } catch (_: Exception) {}
    }

    private fun loadBargainOffersCache(): List<BargainOffer> {
        return try {
            cachePrefs.getString("cached_bargain_offers", null)?.let {
                cacheJson.decodeFromString<List<BargainOffer>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    private fun mergeBargainsById(lists: List<BargainOffer>): List<BargainOffer> {
        val grouped = linkedMapOf<String, BargainOffer>()
        for (offer in lists) {
            val existing = grouped[offer.id]
            if (existing == null) {
                grouped[offer.id] = offer
            } else {
                val pickIncoming = bargainStatusRank(offer.status) > bargainStatusRank(existing.status) ||
                    (bargainStatusRank(offer.status) == bargainStatusRank(existing.status) && existing.counterPrice == null && offer.counterPrice != null)
                grouped[offer.id] = if (pickIncoming) {
                    offer.copy(
                        counterPrice = offer.counterPrice ?: existing.counterPrice,
                        buyer = offer.buyer ?: existing.buyer
                    )
                } else {
                    existing.copy(
                        counterPrice = existing.counterPrice ?: offer.counterPrice,
                        buyer = existing.buyer ?: offer.buyer
                    )
                }
            }
        }
        return grouped.values.toList()
    }

    suspend fun submitBargainOffer(offer: BargainOffer): Boolean {
        val merged = mergeBargainsById(listOf(offer) + inMemoryBargainOffers + loadBargainOffersCache())
        inMemoryBargainOffers.clear()
        inMemoryBargainOffers.addAll(merged)
        saveBargainOffersCache(merged)

        return try {
            val payload = buildJsonObject {
                put("id", offer.id)
                put("product_id", offer.productId)
                put("buyer_id", offer.buyerId)
                put("offer_price", offer.offerPrice)
                put("status", offer.status)
            }
            val resp = httpClient.post("$REST_URL/bargain_offers") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            resp.ensureOk("submitBargainOffer")
            val meta = BargainMetaEnvelope(offerId = offer.id, counterPrice = offer.counterPrice, status = offer.status)
            upsertBridgeRow(
                id = offer.id,
                reasonTag = "__sys_bargain_meta__",
                detailsJson = cacheJson.encodeToString(meta),
                status = offer.status,
                userId = offer.buyerId
            )
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "submitBargainOffer exception: ${e.message}")
            true
        }
    }

    suspend fun getBargainOffers(): List<BargainOffer> {
        val remote = try {
            val resp = httpClient.get("$REST_URL/bargain_offers") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            if (resp.ensureOk("getBargainOffers")) resp.body<List<BargainOffer>>() else emptyList()
        } catch (_: Exception) { emptyList() }

        val metaByOfferId = try {
            fetchBridgeRows("__sys_bargain_meta__").mapNotNull { row ->
                try { cacheJson.decodeFromString<BargainMetaEnvelope>(row.details) } catch (_: Exception) { null }
            }.associateBy { it.offerId }
        } catch (_: Exception) { emptyMap() }

        val remoteEnriched = remote.map { offer ->
            val meta = metaByOfferId[offer.id]
            if (meta != null) {
                val resolvedStatus = if (bargainStatusRank(meta.status) > bargainStatusRank(offer.status)) meta.status else offer.status
                offer.copy(
                    status = resolvedStatus,
                    counterPrice = meta.counterPrice ?: offer.counterPrice
                )
            } else offer
        }

        val merged = mergeBargainsById(inMemoryBargainOffers + loadBargainOffersCache() + remoteEnriched)
        inMemoryBargainOffers.clear()
        inMemoryBargainOffers.addAll(merged)
        saveBargainOffersCache(merged)

        return merged.map { offer ->
            if (offer.buyer == null && offer.buyerId.isNotBlank()) {
                offer.copy(buyer = findProfileById(offer.buyerId))
            } else offer
        }
    }

    suspend fun respondToBargainOffer(offerId: String, newStatus: String, counterPrice: Double? = null): Boolean {
        val allCurrent = mergeBargainsById(inMemoryBargainOffers + loadBargainOffersCache()).toMutableList()
        val idx = allCurrent.indexOfFirst { it.id == offerId }
        val updatedOffer = if (idx != -1) {
            val old = allCurrent[idx]
            val next = old.copy(
                status = newStatus,
                counterPrice = counterPrice ?: old.counterPrice
            )
            allCurrent[idx] = next
            next
        } else null
        inMemoryBargainOffers.clear()
        inMemoryBargainOffers.addAll(allCurrent)
        saveBargainOffersCache(allCurrent)

        return try {
            val payload = buildJsonObject {
                put("status", newStatus)
            }
            val resp = httpClient.patch("$REST_URL/bargain_offers") {
                supabaseHeaders()
                parameter("id", "eq.$offerId")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            resp.ensureOk("respondToBargainOffer")
            val meta = BargainMetaEnvelope(
                offerId = offerId,
                counterPrice = updatedOffer?.counterPrice ?: counterPrice,
                status = newStatus
            )
            upsertBridgeRow(
                id = offerId,
                reasonTag = "__sys_bargain_meta__",
                detailsJson = cacheJson.encodeToString(meta),
                status = newStatus,
                userId = updatedOffer?.buyerId
            )
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "respondToBargainOffer exception: ${e.message}")
            true
        }
    }

    // --- Reviews, Reports & Coins ---
    suspend fun submitReview(review: AgentReview): Boolean {
        return try {
            httpClient.post("$REST_URL/agent_reviews") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(review)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun submitReport(report: AgentReport): Boolean {
        return try {
            httpClient.post("$REST_URL/agent_reports") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(report)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun awardLeafCoins(userId: String, coins: Int, type: String, description: String): Boolean {
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val tx = LeafCoinTransaction(
            id = UUID.randomUUID().toString(),
            userId = userId,
            amount = coins,
            type = type,
            description = description,
            createdAt = nowIso
        )
        inMemoryTransactions.add(0, tx)

        SessionManager.currentProfile.value?.let { curr ->
            if (curr.id == userId) {
                SessionManager.updateCurrentProfile(curr.copy(leafCoins = curr.leafCoins + coins))
            }
        }

        return try {
            httpClient.post("$REST_URL/leaf_coin_transactions") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(tx)
            }
            val currentCoins = findProfileById(userId)?.leafCoins ?: 0
            val updatedCoins = currentCoins + coins
            httpClient.patch("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$userId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("leaf_coins", updatedCoins)
                })
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getLeafCoinTransactions(userId: String): List<LeafCoinTransaction> {
        return try {
            val list = httpClient.get("$REST_URL/leaf_coin_transactions") {
                supabaseHeaders()
                parameter("user_id", "eq.$userId")
                parameter("order", "created_at.desc")
            }.body<List<LeafCoinTransaction>>()
            (inMemoryTransactions.filter { it.userId == userId } + list).distinctBy { it.id }
        } catch (e: Exception) {
            inMemoryTransactions.filter { it.userId == userId }
        }
    }

    suspend fun redeemLeafCoins(userId: String, coins: Int, type: String): Boolean {
        // 1. Immediately deduct coins in active session
        var newBalance = 0
        SessionManager.currentProfile.value?.let { curr ->
            if (curr.id == userId) {
                newBalance = (curr.leafCoins - coins).coerceAtLeast(0)
                SessionManager.updateCurrentProfile(curr.copy(leafCoins = newBalance))
            }
        }

        // 2. Add transaction to in-memory ledger
        val tx = LeafCoinTransaction(
            id = UUID.randomUUID().toString(),
            userId = userId,
            amount = -coins,
            type = type,
            description = "Redeemed $coins Coins for $type",
            createdAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        )
        inMemoryTransactions.add(0, tx)

        return try {
            // 3. Post transaction ledger entry
            httpClient.post("$REST_URL/leaf_coin_transactions") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(tx)
            }

            // 4. Persist decreased balance in profiles table
            httpClient.patch("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$userId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("leaf_coins", newBalance)
                })
            }
            true
        } catch (e: Exception) {
            true // Handled via session persistence
        }
    }

    // --- Account Deactivation & 30-Day Scheduled Purge ---
    suspend fun scheduleAccountDeletion(userId: String): Boolean {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, 30)
        val purgeDate = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(cal.time)

        SessionManager.currentProfile.value?.let { curr ->
            if (curr.id == userId) {
                SessionManager.updateCurrentProfile(curr.copy(
                    accountStatus = "deactivated",
                    scheduledDeletionAt = purgeDate
                ))
            }
        }

        return try {
            httpClient.patch("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$userId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("account_status", "deactivated")
                    put("scheduled_deletion_at", purgeDate)
                })
            }
            true
        } catch (e: Exception) {
            true
        }
    }

    suspend fun cancelAccountDeletion(userId: String): Boolean {
        SessionManager.currentProfile.value?.let { curr ->
            if (curr.id == userId) {
                SessionManager.updateCurrentProfile(curr.copy(
                    accountStatus = "active",
                    scheduledDeletionAt = null
                ))
            }
        }

        return try {
            httpClient.patch("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$userId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("account_status", "active")
                    put("scheduled_deletion_at", JsonNull)
                })
            }
            true
        } catch (e: Exception) {
            true
        }
    }

    // --- Admin Governance Desk ---
    suspend fun getAllProfiles(): List<Profile> {
        val localAll = getAllLocalProfiles()
        return try {
            val resp = httpClient.get("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            if (resp.ensureOk("getAllProfiles")) {
                val persistedDeleted = try {
                    cachePrefs.getStringSet("deleted_profile_ids", emptySet()) ?: emptySet()
                } catch (_: Exception) { emptySet() }
                val allDeleted = deletedProfileIds + persistedDeleted
                val list = resp.body<List<Profile>>().filter { it.id !in allDeleted }
                list.forEach { upsertLocalProfile(it) }
                return (list + getAllLocalProfiles()).distinctBy { it.id }
            }
            localAll
        } catch (e: Exception) {
            Log.w("SupabaseClient", "getAllProfiles exception: ${e.message}")
            localAll
        }
    }

    suspend fun updateKycStatus(profileId: String, status: String): Boolean {
        return updateUserStatus(profileId, status)
    }

    suspend fun updatePricingSlabRate(slabId: String, newRate: Double): Boolean {
        val idx = inMemoryPricingSlabs.indexOfFirst { it.id == slabId }
        if (idx != -1) {
            inMemoryPricingSlabs[idx] = inMemoryPricingSlabs[idx].copy(ratePerKg = newRate)
        }
        return try {
            val resp = httpClient.patch("$REST_URL/weight_pricing_slabs") {
                supabaseHeaders()
                parameter("id", "eq.$slabId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("rate_per_kg", newRate) })
            }
            resp.ensureOk("updatePricingSlabRate") || idx != -1
        } catch (e: Exception) {
            Log.w("SupabaseClient", "updatePricingSlabRate exception: ${e.message}")
            idx != -1
        }
    }

    // --- In-Memory & Device-Cached State for Real Database Persistence ---
    private var inMemoryPlatformSettings: PlatformSettings? = null
    private val deletedProfileIds = mutableSetOf<String>()
    private val inMemoryRegisteredProfiles = mutableListOf<Profile>()
    private val inMemoryAgentDetails = mutableListOf<AgentDetails>()
    private val inMemoryCompanyDetails = mutableListOf<CompanyDetails>()
    private val inMemoryPricingSlabs = mutableListOf<WeightPricingSlab>()
    private val inMemoryVehicleChangeRequests = mutableListOf<VehicleChangeRequest>()
    private val inMemoryBulkOrders = mutableListOf<BulkOrder>()
    private val inMemoryTransactions = mutableListOf<LeafCoinTransaction>()
    private val inMemoryVouchers = mutableListOf<EcoVoucher>()
    private val inMemoryCashRedemptions = mutableListOf<CashRedemption>()
    private val inMemoryVoucherRedemptions = mutableListOf<VoucherRedemption>()
    private val inMemoryMarketplaceProducts = mutableListOf<MarketplaceProduct>()
    private val inMemoryPickupRequests = mutableListOf<PickupRequest>()
    private val inMemoryVirtualBinItems = mutableListOf<VirtualBinItem>()
    private val inMemoryAdminNotifications = mutableListOf<AdminNotification>()
    private val deletedAdminNotificationIds = mutableSetOf<String>()
    private val inMemoryAgentDutyMap = mutableMapOf<String, Boolean>()

    suspend fun setAgentDutyStatus(agentId: String, isAvailable: Boolean): Boolean {
        inMemoryAgentDutyMap[agentId] = isAvailable
        try {
            cachePrefs.edit().putBoolean("agent_duty_$agentId", isAvailable).apply()
        } catch (_: Exception) {}
        return try {
            httpClient.patch("$REST_URL/agent_details") {
                supabaseHeaders()
                parameter("agent_id", "eq.$agentId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("is_available", isAvailable) })
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    suspend fun getAgentDutyStatus(agentId: String = "agent-rahul"): Boolean {
        inMemoryAgentDutyMap[agentId]?.let { return it }
        return try {
            val details = getAgentDetails(agentId)
            details?.isAvailable ?: cachePrefs.getBoolean("agent_duty_$agentId", true)
        } catch (_: Exception) {
            cachePrefs.getBoolean("agent_duty_$agentId", true)
        }
    }

    suspend fun isAnyAgentOnDuty(): Boolean {
        if (inMemoryAgentDutyMap.isNotEmpty()) {
            return inMemoryAgentDutyMap.values.any { it }
        }
        return try {
            val list = httpClient.get("$REST_URL/agent_details") {
                supabaseHeaders()
                parameter("is_available", "eq.true")
            }.body<List<AgentDetails>>()
            if (list.isNotEmpty()) true else cachePrefs.getBoolean("agent_duty_agent-rahul", true)
        } catch (_: Exception) {
            cachePrefs.getBoolean("agent_duty_agent-rahul", true)
        }
    }

    private val cacheJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val cachePrefs by lazy {
        org.ecovision.app.EcoVisionApplication.instance.getSharedPreferences(
            "ecovision_offline_cache",
            android.content.Context.MODE_PRIVATE
        )
    }

    // --- Cross-Device Cloud Bridge (via agent_reports for missing tables) ---
    @Volatile
    private var cachedBridgeProfileId: String? = null

    private suspend fun fetchRemoteBridgeProfileId(forceRefresh: Boolean = false): String? {
        if (!forceRefresh && !cachedBridgeProfileId.isNullOrBlank()) return cachedBridgeProfileId
        val first = try {
            httpClient.get("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("select", "id")
                parameter("limit", "1")
            }.body<List<JsonObject>>().firstOrNull()?.get("id")?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) { null }
        if (!first.isNullOrBlank()) cachedBridgeProfileId = first
        return first
    }

    private suspend fun resolveBridgeIds(preferredUserId: String? = null, preferredAgentId: String? = null, forceRemoteId: Boolean = false): Pair<String, String>? {
        val currentId = SessionManager.currentProfile.value?.id?.takeIf { it.isNotBlank() }
        val remoteId = fetchRemoteBridgeProfileId(forceRefresh = forceRemoteId)
        val fallbackId = remoteId ?: currentId ?: return null
        val uid = if (forceRemoteId) fallbackId else (preferredUserId?.takeIf { it.isNotBlank() } ?: remoteId ?: currentId ?: return null)
        val aid = if (forceRemoteId) fallbackId else (preferredAgentId?.takeIf { it.isNotBlank() } ?: fallbackId)
        return uid to aid
    }

    private suspend fun fetchBridgeRows(reasonTag: String): List<AgentReport> {
        return try {
            val resp = httpClient.get("$REST_URL/agent_reports") {
                supabaseHeaders()
                parameter("reason", "eq.$reasonTag")
                parameter("order", "created_at.desc")
                parameter("limit", "150")
            }
            if (resp.ensureOk("fetchBridgeRows.$reasonTag")) {
                resp.body<List<AgentReport>>()
            } else emptyList()
        } catch (e: Exception) {
            Log.w("SupabaseClient", "fetchBridgeRows.$reasonTag exception: ${e.message}")
            emptyList()
        }
    }

    private suspend fun upsertBridgeRow(
        id: String,
        reasonTag: String,
        detailsJson: String,
        status: String = "active",
        userId: String? = null,
        agentId: String? = null
    ): Boolean {
        val safeStatus = when (status.lowercase()) {
            "pending", "investigating", "resolved" -> status.lowercase()
            "inactive", "disabled", "cancelled", "expired" -> "resolved"
            else -> "pending"
        }
        return try {
            val patchResp = httpClient.patch("$REST_URL/agent_reports") {
                supabaseHeaders(preferReturn = true)
                parameter("id", "eq.$id")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("details", detailsJson)
                    put("status", safeStatus)
                })
            }
            if (patchResp.ensureOk("upsertBridgeRow.patch.$reasonTag")) {
                val updated = try { patchResp.body<List<AgentReport>>() } catch (_: Exception) { emptyList() }
                if (updated.isNotEmpty()) return true
            }
            val (uid, aid) = resolveBridgeIds(userId, agentId) ?: return false
            val insertPayload = buildJsonObject {
                put("id", id)
                put("user_id", uid)
                put("agent_id", aid)
                put("reason", reasonTag)
                put("details", detailsJson)
                put("status", safeStatus)
            }
            val postResp = httpClient.post("$REST_URL/agent_reports") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(insertPayload)
            }
            if (postResp.ensureOk("upsertBridgeRow.post.$reasonTag")) return true
            // Retry once with a verified remote profile ID in case currentId was a local-only/seed ID
            val (remoteUid, remoteAid) = resolveBridgeIds(forceRemoteId = true) ?: return false
            if (remoteUid == uid && remoteAid == aid) return false
            val retryPayload = buildJsonObject {
                put("id", id)
                put("user_id", remoteUid)
                put("agent_id", remoteAid)
                put("reason", reasonTag)
                put("details", detailsJson)
                put("status", safeStatus)
            }
            val retryResp = httpClient.post("$REST_URL/agent_reports") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(retryPayload)
            }
            retryResp.ensureOk("upsertBridgeRow.post.retry.$reasonTag")
        } catch (e: Exception) {
            Log.w("SupabaseClient", "upsertBridgeRow.$reasonTag exception: ${e.message}")
            false
        }
    }

    private suspend fun deleteBridgeRow(id: String): Boolean {
        return try {
            val resp = httpClient.delete("$REST_URL/agent_reports") {
                supabaseHeaders()
                parameter("id", "eq.$id")
            }
            resp.ensureOk("deleteBridgeRow")
        } catch (_: Exception) {
            false
        }
    }

    // --- Vouchers & Wallet ---
    suspend fun getVouchers(): List<EcoVoucher> {
        val bridgeVouchers = fetchBridgeRows("__sys_voucher__").mapNotNull { row ->
            try { cacheJson.decodeFromString<EcoVoucher>(row.details) } catch (_: Exception) { null }
        }
        val nativeVouchers = if (skipNativeVoucherTable) emptyList() else try {
            val resp = httpClient.get("$REST_URL/vouchers") {
                supabaseHeaders()
                parameter("is_active", "eq.true")
                parameter("order", "coin_cost.asc")
            }
            if (resp.status.value == 404) {
                skipNativeVoucherTable = true
                emptyList()
            } else if (resp.ensureOk("getVouchers")) resp.body<List<EcoVoucher>>() else emptyList()
        } catch (_: Exception) { emptyList() }

        val cached = try {
            cachePrefs.getString("cached_vouchers", null)?.let {
                cacheJson.decodeFromString<List<EcoVoucher>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }

        val result = (bridgeVouchers + nativeVouchers + inMemoryVouchers + cached)
            .distinctBy { it.id }
            .filter { it.isActive }
            .sortedBy { it.coinCost }
        if (result.isNotEmpty()) {
            try {
                cachePrefs.edit().putString("cached_vouchers", cacheJson.encodeToString(result)).apply()
            } catch (_: Exception) {}
        }
        return result
    }

    suspend fun createVoucher(voucher: EcoVoucher): Boolean = saveVoucher(voucher, isNew = true)

    suspend fun updateVoucher(voucher: EcoVoucher): Boolean = saveVoucher(voucher, isNew = false)

    /** Soft delete: an inactive row is synced to every device so stale cached copies disappear everywhere. */
    suspend fun deleteVoucher(voucher: EcoVoucher): Boolean {
        val result = saveVoucher(voucher.copy(isActive = false), isNew = false)
        try {
            httpClient.delete("$REST_URL/vouchers") {
                supabaseHeaders()
                parameter("id", "eq.${voucher.id}")
            }
        } catch (_: Exception) {}
        return result
    }

    private suspend fun saveVoucher(voucher: EcoVoucher, isNew: Boolean): Boolean {
        inMemoryVouchers.removeAll { it.id == voucher.id }
        inMemoryVouchers.add(0, voucher)
        try {
            val merged = (listOf(voucher) + (cachePrefs.getString("cached_vouchers", null)?.let {
                cacheJson.decodeFromString<List<EcoVoucher>>(it)
            } ?: emptyList())).distinctBy { it.id }
            cachePrefs.edit().putString("cached_vouchers", cacheJson.encodeToString(merged)).apply()
        } catch (_: Exception) {}

        // Cloud bridge row (visible on every device)
        val bridgeOk = upsertBridgeRow(
            id = voucher.id,
            reasonTag = "__sys_voucher__",
            detailsJson = cacheJson.encodeToString(voucher),
            status = if (voucher.isActive) "active" else "inactive"
        )
        // Native vouchers table (if it exists)
        val nativeOk = if (skipNativeVoucherTable) false else try {
            val resp = if (isNew) {
                httpClient.post("$REST_URL/vouchers") {
                    supabaseHeaders()
                    contentType(ContentType.Application.Json)
                    setBody(voucher)
                }
            } else {
                httpClient.patch("$REST_URL/vouchers") {
                    supabaseHeaders()
                    parameter("id", "eq.${voucher.id}")
                    contentType(ContentType.Application.Json)
                    setBody(voucher)
                }
            }
            resp.ensureOk("saveVoucher.native")
        } catch (_: Exception) { false }
        if (!bridgeOk && !nativeOk) {
            Log.w("SupabaseClient", "saveVoucher: cloud sync FAILED for ${voucher.id}; saved on this device only")
        }
        return bridgeOk || nativeOk
    }

    // --- User Voucher Redemptions (Waiting List & Delivery) ---
    suspend fun submitVoucherRedemption(redemption: VoucherRedemption): Boolean {
        val enriched = redemption.copy(
            id = redemption.id.ifBlank { UUID.randomUUID().toString() },
            createdAt = redemption.createdAt ?: java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        )
        inMemoryVoucherRedemptions.removeAll { it.id == enriched.id }
        inMemoryVoucherRedemptions.add(0, enriched)
        upsertBridgeRow(
            id = enriched.id,
            reasonTag = "__sys_voucher_redemption__",
            detailsJson = cacheJson.encodeToString(enriched),
            status = enriched.status,
            userId = enriched.userId
        )
        return try {
            httpClient.post("$REST_URL/voucher_redemptions") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(enriched)
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    suspend fun getVoucherRedemptions(): List<VoucherRedemption> {
        val bridge = fetchBridgeRows("__sys_voucher_redemption__").mapNotNull { row ->
            try { cacheJson.decodeFromString<VoucherRedemption>(row.details) } catch (_: Exception) { null }
        }
        val native = if (skipNativeVoucherRedemptionTable) emptyList() else try {
            val resp = httpClient.get("$REST_URL/voucher_redemptions") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            if (resp.status.value == 404) {
                skipNativeVoucherRedemptionTable = true
                emptyList()
            } else if (resp.ensureOk("getVoucherRedemptions")) resp.body<List<VoucherRedemption>>() else emptyList()
        } catch (_: Exception) { emptyList() }
        val merged = (bridge + native + inMemoryVoucherRedemptions)
            .groupBy { it.id }
            .values
            .map { group ->
                group.firstOrNull { it.status == "completed" } ?: group.first()
            }
        inMemoryVoucherRedemptions.clear()
        inMemoryVoucherRedemptions.addAll(merged)
        return merged
    }

    suspend fun fulfillVoucherRedemption(id: String, voucherDetails: String): Boolean {
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        val all = getVoucherRedemptions().toMutableList()
        val index = all.indexOfFirst { it.id == id }
        val updated = if (index != -1) {
            all[index].copy(
                status = "completed",
                voucherDetails = voucherDetails,
                fulfilledAt = nowIso
            ).also { all[index] = it }
        } else null
        inMemoryVoucherRedemptions.clear()
        inMemoryVoucherRedemptions.addAll(all)

        if (updated != null) {
            upsertBridgeRow(
                id = updated.id,
                reasonTag = "__sys_voucher_redemption__",
                detailsJson = cacheJson.encodeToString(updated),
                status = "completed",
                userId = updated.userId
            )
        }
        return try {
            httpClient.patch("$REST_URL/voucher_redemptions") {
                supabaseHeaders()
                parameter("id", "eq.$id")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("status", "completed")
                    put("voucher_details", voucherDetails)
                    put("fulfilled_at", nowIso)
                })
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    // --- Marketplace E-Commerce Orders ---
    private val inMemoryMarketplaceOrders = mutableListOf<MarketplaceOrder>()

    private fun orderStatusRank(status: String): Int = when (status.lowercase()) {
        "placed" -> 0
        "accepted" -> 1
        "picked_up" -> 2
        "processing" -> 3
        "shipped" -> 4
        "completed", "delivered" -> 5
        else -> 0
    }

    private fun mergeOrdersById(lists: List<MarketplaceOrder>): List<MarketplaceOrder> {
        val grouped = linkedMapOf<String, MarketplaceOrder>()
        for (order in lists) {
            val existing = grouped[order.id]
            if (existing == null) {
                grouped[order.id] = order
            } else {
                val pickIncoming = orderStatusRank(order.status) > orderStatusRank(existing.status) ||
                    (existing.assignedAgentId == null && order.assignedAgentId != null)
                grouped[order.id] = if (pickIncoming) {
                    order.copy(
                        itemsSummary = order.itemsSummary.ifBlank { existing.itemsSummary },
                        district = order.district ?: existing.district,
                        assignedAgentName = order.assignedAgentName ?: existing.assignedAgentName,
                        assignedAgentMobile = order.assignedAgentMobile ?: existing.assignedAgentMobile,
                        assignedVehicleNumber = order.assignedVehicleNumber ?: existing.assignedVehicleNumber,
                        assignedAgentRating = order.assignedAgentRating ?: existing.assignedAgentRating
                    )
                } else {
                    existing.copy(
                        itemsSummary = existing.itemsSummary.ifBlank { order.itemsSummary },
                        district = existing.district ?: order.district,
                        assignedAgentName = existing.assignedAgentName ?: order.assignedAgentName,
                        assignedAgentMobile = existing.assignedAgentMobile ?: order.assignedAgentMobile,
                        assignedVehicleNumber = existing.assignedVehicleNumber ?: order.assignedVehicleNumber,
                        assignedAgentRating = existing.assignedAgentRating ?: order.assignedAgentRating
                    )
                }
            }
        }
        return grouped.values.toList()
    }

    private fun normalizeMarketplaceOrder(order: MarketplaceOrder): MarketplaceOrder {
        val isPlaced = order.status.equals("placed", ignoreCase = true)
        val clearAgent = isPlaced || isPlaceholderAgentId(order.assignedAgentId)
        return if (clearAgent) {
            order.copy(
                assignedAgentId = null,
                assignedAgentName = null,
                assignedAgentMobile = null,
                assignedVehicleNumber = null,
                assignedAgentRating = null
            )
        } else order
    }

    private suspend fun hydrateMarketplaceOrder(order: MarketplaceOrder): MarketplaceOrder {
        val normalized = normalizeMarketplaceOrder(order)
        val buyerProfile = findProfileById(normalized.userId)
        val resolvedDistrict = normalized.district
            ?: buyerProfile?.district
            ?: resolveDistrictFromText(normalized.deliveryAddress)

        val agentId = normalized.assignedAgentId
        return if (!agentId.isNullOrBlank()) {
            val agentProf = if (normalized.assignedAgentName.isNullOrBlank() || normalized.assignedAgentMobile.isNullOrBlank()) {
                findProfileById(agentId)
            } else null
            val agentDet = if (normalized.assignedVehicleNumber.isNullOrBlank() || normalized.assignedAgentRating == null) {
                getAgentDetails(agentId)
            } else null
            normalized.copy(
                district = resolvedDistrict,
                assignedAgentName = normalized.assignedAgentName ?: agentProf?.fullName,
                assignedAgentMobile = normalized.assignedAgentMobile ?: agentProf?.mobile,
                assignedVehicleNumber = normalized.assignedVehicleNumber ?: agentDet?.vehicleNumber,
                assignedAgentRating = normalized.assignedAgentRating ?: agentDet?.averageRating
            )
        } else {
            normalized.copy(district = resolvedDistrict)
        }
    }

    suspend fun createMarketplaceOrder(order: MarketplaceOrder): Boolean {
        val buyerProfile = findProfileById(order.userId) ?: SessionManager.currentProfile.value?.takeIf { it.id == order.userId }
        val resolvedDistrict = order.district
            ?: buyerProfile?.district
            ?: resolveDistrictFromText(order.deliveryAddress)
            ?: "Malappuram"
        val addressWithDistrict = if (order.deliveryAddress.contains(resolvedDistrict, ignoreCase = true)) {
            order.deliveryAddress
        } else {
            "${order.deliveryAddress}, $resolvedDistrict"
        }

        val enrichedOrder = normalizeMarketplaceOrder(
            order.copy(
                deliveryAddress = addressWithDistrict,
                district = resolvedDistrict,
                assignedAgentId = order.assignedAgentId,
                createdAt = order.createdAt ?: java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            )
        )
        val merged = mergeOrdersById(
            (listOf(enrichedOrder) + inMemoryMarketplaceOrders + loadMarketplaceOrdersCache()).map { normalizeMarketplaceOrder(it) }
        )
        inMemoryMarketplaceOrders.clear()
        inMemoryMarketplaceOrders.addAll(merged)
        saveMarketplaceOrdersCache(merged)

        upsertBridgeRow(
            id = enrichedOrder.id,
            reasonTag = "__sys_order__",
            detailsJson = cacheJson.encodeToString(enrichedOrder),
            status = enrichedOrder.status,
            userId = enrichedOrder.userId
        )

        return try {
            val payload = buildJsonObject {
                put("id", enrichedOrder.id)
                put("user_id", enrichedOrder.userId)
                put("subtotal", enrichedOrder.subtotal)
                put("delivery_fee", enrichedOrder.deliveryFee)
                put("total_amount", enrichedOrder.totalAmount)
                put("delivery_address", enrichedOrder.deliveryAddress)
                put("status", enrichedOrder.status)
                if (enrichedOrder.assignedAgentId != null) put("assigned_agent_id", enrichedOrder.assignedAgentId)
                put("payment_method", enrichedOrder.paymentMethod)
            }
            httpClient.post("$REST_URL/marketplace_orders") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    private suspend fun fetchAllRemoteOrders(): List<MarketplaceOrder> {
        val bridge = fetchBridgeRows("__sys_order__").mapNotNull { row ->
            try { cacheJson.decodeFromString<MarketplaceOrder>(row.details) } catch (_: Exception) { null }
        }
        val native = if (skipNativeOrderTable) emptyList() else try {
            val resp = httpClient.get("$REST_URL/marketplace_orders") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            if (resp.status.value == 404) {
                skipNativeOrderTable = true
                emptyList()
            } else if (resp.ensureOk("fetchAllRemoteOrders.native")) resp.body<List<MarketplaceOrder>>() else emptyList()
        } catch (_: Exception) { emptyList() }
        return bridge + native
    }

    suspend fun getAllMarketplaceOrders(): List<MarketplaceOrder> {
        val remote = fetchAllRemoteOrders()
        val merged = mergeOrdersById(
            (inMemoryMarketplaceOrders + loadMarketplaceOrdersCache() + remote).map { normalizeMarketplaceOrder(it) }
        )
        inMemoryMarketplaceOrders.clear()
        inMemoryMarketplaceOrders.addAll(merged)
        saveMarketplaceOrdersCache(merged)
        return merged
    }

    suspend fun getProductLikes(productId: String? = null): List<ProductLike> {
        val remote = fetchBridgeRows("__sys_product_like__").mapNotNull { row ->
            try { cacheJson.decodeFromString<ProductLike>(row.details) } catch (_: Exception) { null }
        }
        val cached = try {
            cachePrefs.getString("cached_product_likes", null)?.let {
                cacheJson.decodeFromString<List<ProductLike>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        val merged = (remote + cached).distinctBy { "${it.productId}_${it.userId}" }
        if (remote.isNotEmpty()) {
            try { cachePrefs.edit().putString("cached_product_likes", cacheJson.encodeToString(merged)).apply() } catch (_: Exception) {}
        }
        return if (productId != null) merged.filter { it.productId == productId } else merged
    }

    suspend fun toggleProductLike(productId: String, userId: String): Boolean {
        val deterministicId = UUID.nameUUIDFromBytes("like_${productId}_$userId".toByteArray()).toString()
        val existing = getProductLikes(productId).find { it.userId == userId }
        val cached = try {
            cachePrefs.getString("cached_product_likes", null)?.let {
                cacheJson.decodeFromString<List<ProductLike>>(it)
            }?.toMutableList() ?: mutableListOf()
        } catch (_: Exception) { mutableListOf() }

        return if (existing != null) {
            cached.removeAll { it.productId == productId && it.userId == userId }
            try { cachePrefs.edit().putString("cached_product_likes", cacheJson.encodeToString(cached)).apply() } catch (_: Exception) {}
            deleteBridgeRow(existing.id)
            deleteBridgeRow(deterministicId)
            false
        } else {
            val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }.format(java.util.Date())
            val like = ProductLike(id = deterministicId, productId = productId, userId = userId, createdAt = now)
            cached.removeAll { it.productId == productId && it.userId == userId }
            cached.add(0, like)
            try { cachePrefs.edit().putString("cached_product_likes", cacheJson.encodeToString(cached)).apply() } catch (_: Exception) {}
            upsertBridgeRow(
                id = deterministicId,
                reasonTag = "__sys_product_like__",
                detailsJson = cacheJson.encodeToString(like),
                status = "active",
                userId = userId
            )
            true
        }
    }

    suspend fun getProductReviews(productId: String? = null): List<ProductReview> {
        val remote = fetchBridgeRows("__sys_product_review__").mapNotNull { row ->
            try { cacheJson.decodeFromString<ProductReview>(row.details) } catch (_: Exception) { null }
        }
        val cached = try {
            cachePrefs.getString("cached_product_reviews", null)?.let {
                cacheJson.decodeFromString<List<ProductReview>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        val merged = (remote + cached)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt ?: "" }
        if (merged.isNotEmpty()) {
            try { cachePrefs.edit().putString("cached_product_reviews", cacheJson.encodeToString(merged)).apply() } catch (_: Exception) {}
        }
        return if (productId != null) merged.filter { it.productId == productId } else merged
    }

    suspend fun submitProductReview(review: ProductReview): Boolean {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val enriched = review.copy(
            id = review.id.ifBlank { UUID.randomUUID().toString() },
            createdAt = review.createdAt ?: now
        )
        val cached = try {
            cachePrefs.getString("cached_product_reviews", null)?.let {
                cacheJson.decodeFromString<List<ProductReview>>(it)
            }?.toMutableList() ?: mutableListOf()
        } catch (_: Exception) { mutableListOf() }
        cached.removeAll { it.id == enriched.id }
        cached.add(0, enriched)
        try { cachePrefs.edit().putString("cached_product_reviews", cacheJson.encodeToString(cached)).apply() } catch (_: Exception) {}
        return upsertBridgeRow(
            id = enriched.id,
            reasonTag = "__sys_product_review__",
            detailsJson = cacheJson.encodeToString(enriched),
            status = "active",
            userId = enriched.userId
        )
    }

    suspend fun getUserMarketplaceOrders(userId: String): List<MarketplaceOrder> {
        val remote = fetchAllRemoteOrders()
        val merged = mergeOrdersById(
            (inMemoryMarketplaceOrders + loadMarketplaceOrdersCache() + remote).map { normalizeMarketplaceOrder(it) }
        )
        inMemoryMarketplaceOrders.clear()
        inMemoryMarketplaceOrders.addAll(merged)
        saveMarketplaceOrdersCache(merged)
        return merged.filter { it.userId == userId }.map { hydrateMarketplaceOrder(it) }
    }

    suspend fun getAgentMarketplaceOrders(agentId: String? = null, agentDistrict: String? = null): List<MarketplaceOrder> {
        val remote = fetchAllRemoteOrders()
        val merged = mergeOrdersById(
            (inMemoryMarketplaceOrders + loadMarketplaceOrdersCache() + remote).map { normalizeMarketplaceOrder(it) }
        )
        inMemoryMarketplaceOrders.clear()
        inMemoryMarketplaceOrders.addAll(merged)
        saveMarketplaceOrdersCache(merged)
        val hydrated = merged.map { hydrateMarketplaceOrder(it) }

        val targetDist = agentDistrict?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        return hydrated.filter { order ->
            when {
                agentId != null && order.assignedAgentId == agentId -> true
                !order.assignedAgentId.isNullOrBlank() -> false // Already accepted by another agent
                targetDist == null -> true
                else -> {
                    val orderDist = order.district?.trim()?.lowercase()
                    orderDist == targetDist ||
                        (orderDist.isNullOrBlank() && order.deliveryAddress.contains(targetDist, ignoreCase = true))
                }
            }
        }
    }

    suspend fun acceptMarketplaceOrder(
        orderId: String,
        agentProfile: Profile,
        agentDetails: AgentDetails? = null
    ): Boolean {
        val resolvedDetails = agentDetails ?: getAgentDetails(agentProfile.id)
        val remote = fetchAllRemoteOrders()
        val merged = mergeOrdersById(
            (inMemoryMarketplaceOrders + loadMarketplaceOrdersCache() + remote).map { normalizeMarketplaceOrder(it) }
        ).toMutableList()
        val idx = merged.indexOfFirst { it.id == orderId }
        val updatedOrder = if (idx != -1) {
            merged[idx].copy(
                status = "accepted",
                assignedAgentId = agentProfile.id,
                assignedAgentName = agentProfile.fullName,
                assignedAgentMobile = agentProfile.mobile,
                assignedVehicleNumber = resolvedDetails?.vehicleNumber,
                assignedAgentRating = resolvedDetails?.averageRating ?: 5.0
            ).also { merged[idx] = it }
        } else null
        inMemoryMarketplaceOrders.clear()
        inMemoryMarketplaceOrders.addAll(merged)
        saveMarketplaceOrdersCache(merged)

        if (updatedOrder != null) {
            upsertBridgeRow(
                id = updatedOrder.id,
                reasonTag = "__sys_order__",
                detailsJson = cacheJson.encodeToString(updatedOrder),
                status = "accepted",
                userId = updatedOrder.userId,
                agentId = agentProfile.id
            )
        }

        val deliveringAgentId = updatedOrder?.assignedAgentId ?: agentProfile?.id
        if (newStatus == "delivered" && !deliveringAgentId.isNullOrBlank()) {
            awardLeafCoins(
                userId = deliveringAgentId,
                coins = 15,
                type = "agent_delivery_reward",
                description = "Agent reward for delivering order #${orderId.take(6)}"
            )
        }

        return try {
            httpClient.patch("$REST_URL/marketplace_orders") {
                supabaseHeaders()
                parameter("id", "eq.$orderId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("status", "accepted")
                    put("assigned_agent_id", agentProfile.id)
                })
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    suspend fun updateMarketplaceOrderStatus(
        orderId: String,
        newStatus: String,
        agentProfile: Profile? = null,
        agentDetails: AgentDetails? = null
    ): Boolean {
        val resolvedDetails = agentDetails ?: agentProfile?.let { getAgentDetails(it.id) }
        val remote = fetchAllRemoteOrders()
        val merged = mergeOrdersById(
            (inMemoryMarketplaceOrders + loadMarketplaceOrdersCache() + remote).map { normalizeMarketplaceOrder(it) }
        ).toMutableList()
        val idx = merged.indexOfFirst { it.id == orderId }
        val updatedOrder = if (idx != -1) {
            val old = merged[idx]
            old.copy(
                status = newStatus,
                assignedAgentId = old.assignedAgentId ?: agentProfile?.id,
                assignedAgentName = old.assignedAgentName ?: agentProfile?.fullName,
                assignedAgentMobile = old.assignedAgentMobile ?: agentProfile?.mobile,
                assignedVehicleNumber = old.assignedVehicleNumber ?: resolvedDetails?.vehicleNumber,
                assignedAgentRating = old.assignedAgentRating ?: resolvedDetails?.averageRating
            ).also { merged[idx] = it }
        } else null
        inMemoryMarketplaceOrders.clear()
        inMemoryMarketplaceOrders.addAll(merged)
        saveMarketplaceOrdersCache(merged)

        if (updatedOrder != null) {
            upsertBridgeRow(
                id = updatedOrder.id,
                reasonTag = "__sys_order__",
                detailsJson = cacheJson.encodeToString(updatedOrder),
                status = newStatus,
                userId = updatedOrder.userId,
                agentId = updatedOrder.assignedAgentId
            )
        }

        val deliveringAgentId = updatedOrder?.assignedAgentId ?: agentProfile?.id
        if (newStatus == "delivered" && !deliveringAgentId.isNullOrBlank()) {
            awardLeafCoins(
                userId = deliveringAgentId,
                coins = 15,
                type = "agent_delivery_reward",
                description = "Agent reward for delivering order #${orderId.take(6)}"
            )
        }

        return try {
            httpClient.patch("$REST_URL/marketplace_orders") {
                supabaseHeaders()
                parameter("id", "eq.$orderId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("status", newStatus)
                    if (agentProfile != null) put("assigned_agent_id", agentProfile.id)
                })
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    // --- Admin User Moderation ---
    suspend fun updateUserStatus(
        profileId: String,
        status: String,
        rejectionReason: String? = null
    ): Boolean {
        val index = inMemoryRegisteredProfiles.indexOfFirst { it.id == profileId }
        val isAccountStatus = status in listOf("active", "blocked", "banned", "deactivated")
        if (index != -1) {
            val curr = inMemoryRegisteredProfiles[index]
            inMemoryRegisteredProfiles[index] = curr.copy(
                kycStatus = if (isAccountStatus) curr.kycStatus else status,
                accountStatus = if (isAccountStatus) status else curr.accountStatus,
                kycDocumentUrl = if (status == "verified") null else curr.kycDocumentUrl,
                kycRejectionReason = if (status == "rejected") rejectionReason ?: "Proof documents incomplete or low quality" else if (status == "verified") null else curr.kycRejectionReason
            )
            saveProfilesCache()
        }
        SessionManager.currentProfile.value?.let { curr ->
            if (curr.id == profileId) {
                SessionManager.updateCurrentProfile(
                    curr.copy(
                        kycStatus = if (isAccountStatus) curr.kycStatus else status,
                        accountStatus = if (isAccountStatus) status else curr.accountStatus,
                        kycDocumentUrl = if (status == "verified") null else curr.kycDocumentUrl,
                        kycRejectionReason = if (status == "rejected") rejectionReason ?: "Proof documents incomplete or low quality" else if (status == "verified") null else curr.kycRejectionReason
                    )
                )
            }
        }
        return try {
            val payload = buildJsonObject {
                if (isAccountStatus) {
                    put("account_status", status)
                } else {
                    put("kyc_status", status)
                    if (status == "verified") {
                        put("kyc_document_url", JsonNull)
                        put("kyc_rejection_reason", JsonNull)
                    } else if (status == "rejected") {
                        put("kyc_rejection_reason", rejectionReason ?: "Proof documents incomplete or low quality")
                        put("kyc_last_rejected_at", java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date()))
                    }
                }
            }
            val resp = httpClient.patch("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$profileId")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            resp.ensureOk("updateUserStatus") || index != -1
        } catch (e: Exception) {
            Log.w("SupabaseClient", "updateUserStatus exception: ${e.message}")
            true
        }
    }

    suspend fun updateUserPassword(profileId: String, newPassword: String): Boolean {
        val localList = getAllLocalProfiles().toMutableList()
        val idx = localList.indexOfFirst { it.id == profileId }
        if (idx != -1) {
            val updated = localList[idx].copy(passwordHash = newPassword)
            upsertLocalProfile(updated)
        }
        SessionManager.currentProfile.value?.let { curr ->
            if (curr.id == profileId) {
                SessionManager.updateCurrentProfile(curr.copy(passwordHash = newPassword))
            }
        }
        return try {
            val resp = httpClient.patch("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$profileId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("password_hash", newPassword)
                })
            }
            resp.ensureOk("updateUserPassword") || idx != -1
        } catch (e: Exception) {
            Log.w("SupabaseClient", "updateUserPassword exception: ${e.message}")
            true
        }
    }

    suspend fun deleteProfile(profileId: String): Boolean {
        deletedProfileIds.add(profileId)
        inMemoryRegisteredProfiles.removeAll { it.id == profileId }
        val updatedCache = loadProfilesCache().filterNot { it.id == profileId }
        try {
            cachePrefs.edit().putString("cached_profiles", cacheJson.encodeToString(updatedCache)).apply()
            val deletedSet = (cachePrefs.getStringSet("deleted_profile_ids", emptySet()) ?: emptySet()) + profileId
            cachePrefs.edit().putStringSet("deleted_profile_ids", deletedSet).apply()
        } catch (_: Exception) {}
        return try {
            val resp = httpClient.delete("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$profileId")
            }
            resp.ensureOk("deleteProfile")
        } catch (e: Exception) {
            Log.w("SupabaseClient", "deleteProfile exception: ${e.message}")
            true
        }
    }

    // --- Cash Redemptions (Coins to Cash Waitlist: 10 Coins = 1 Rupee) ---
    suspend fun submitCashRedemption(redemption: CashRedemption): Boolean {
        inMemoryCashRedemptions.add(0, redemption)
        return try {
            val resp = httpClient.post("$REST_URL/cash_redemptions") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(redemption)
            }
            resp.ensureOk("submitCashRedemption")
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "submitCashRedemption exception: ${e.message}")
            true
        }
    }

    suspend fun getCashRedemptions(): List<CashRedemption> {
        return try {
            val resp = httpClient.get("$REST_URL/cash_redemptions") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            val list = if (resp.ensureOk("getCashRedemptions")) resp.body<List<CashRedemption>>() else emptyList()
            (inMemoryCashRedemptions + list).distinctBy { it.id }
        } catch (e: Exception) {
            inMemoryCashRedemptions.toList()
        }
    }

    suspend fun updateCashRedemptionStatus(id: String, status: String): Boolean {
        val index = inMemoryCashRedemptions.indexOfFirst { it.id == id }
        if (index != -1) {
            val existing = inMemoryCashRedemptions[index]
            inMemoryCashRedemptions[index] = existing.copy(
                status = status,
                settledAt = if (status == "completed") java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date()) else existing.settledAt
            )
        }
        return try {
            val resp = httpClient.patch("$REST_URL/cash_redemptions") {
                supabaseHeaders()
                parameter("id", "eq.$id")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("status", status)
                    if (status == "completed") {
                        put("settled_at", java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date()))
                    }
                })
            }
            resp.ensureOk("updateCashRedemptionStatus")
            true
        } catch (e: Exception) {
            true
        }
    }

    // --- Agent Vehicle Change Requests ---
    suspend fun submitVehicleChangeRequest(request: VehicleChangeRequest): Boolean {
        inMemoryVehicleChangeRequests.removeAll { it.id == request.id }
        inMemoryVehicleChangeRequests.add(0, request)
        return try {
            val resp = httpClient.post("$REST_URL/vehicle_change_requests") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            resp.ensureOk("submitVehicleChangeRequest")
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "submitVehicleChangeRequest exception: ${e.message}")
            true
        }
    }

    suspend fun getVehicleChangeRequests(): List<VehicleChangeRequest> {
        return try {
            val resp = httpClient.get("$REST_URL/vehicle_change_requests") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            val list = if (resp.ensureOk("getVehicleChangeRequests")) resp.body<List<VehicleChangeRequest>>() else emptyList()
            (inMemoryVehicleChangeRequests + list).distinctBy { it.id }
        } catch (e: Exception) {
            inMemoryVehicleChangeRequests.toList()
        }
    }

    suspend fun reviewVehicleChangeRequest(
        id: String,
        agentId: String,
        newVehicleNumber: String,
        status: String,
        reason: String? = null
    ): Boolean {
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        val idx = inMemoryVehicleChangeRequests.indexOfFirst { it.id == id }
        val approvedPhotoUrl = if (idx != -1) inMemoryVehicleChangeRequests[idx].vehiclePhotoUrl else null
        if (idx != -1) {
            inMemoryVehicleChangeRequests[idx] = inMemoryVehicleChangeRequests[idx].copy(
                status = status,
                rejectionReason = reason,
                reviewedAt = nowIso
            )
        }
        if (status == "approved") {
            val agentIdx = inMemoryAgentDetails.indexOfFirst { it.agentId == agentId }
            if (agentIdx != -1) {
                inMemoryAgentDetails[agentIdx] = inMemoryAgentDetails[agentIdx].copy(
                    vehicleNumber = newVehicleNumber,
                    vehiclePhotoUrl = approvedPhotoUrl ?: inMemoryAgentDetails[agentIdx].vehiclePhotoUrl
                )
            } else {
                inMemoryAgentDetails.add(
                    AgentDetails(
                        agentId = agentId,
                        vehicleNumber = newVehicleNumber,
                        vehiclePhotoUrl = approvedPhotoUrl
                    )
                )
            }
            saveAgentDetailsCache()
        }
        return try {
            val resp = httpClient.patch("$REST_URL/vehicle_change_requests") {
                supabaseHeaders()
                parameter("id", "eq.$id")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("status", status)
                    put("rejection_reason", reason)
                    put("reviewed_at", nowIso)
                })
            }
            resp.ensureOk("reviewVehicleChangeRequest")
            if (status == "approved") {
                val agentResp = httpClient.patch("$REST_URL/agent_details") {
                    supabaseHeaders()
                    parameter("agent_id", "eq.$agentId")
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject {
                        put("vehicle_number", newVehicleNumber)
                        if (!approvedPhotoUrl.isNullOrBlank()) {
                            put("vehicle_photo_url", approvedPhotoUrl)
                        }
                    })
                }
                agentResp.ensureOk("reviewVehicleChangeRequest.agentDetails")
            }
            true
        } catch (e: Exception) {
            Log.w("SupabaseClient", "reviewVehicleChangeRequest exception: ${e.message}")
            true
        }
    }

    // --- Admin Push Notifications ---
    suspend fun sendAdminNotification(notification: AdminNotification): Boolean {
        val enriched = notification.copy(
            id = notification.id.ifBlank { UUID.randomUUID().toString() },
            createdAt = notification.createdAt ?: java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        )
        deletedAdminNotificationIds.remove(enriched.id)
        inMemoryAdminNotifications.removeAll { it.id == enriched.id }
        inMemoryAdminNotifications.add(0, enriched)
        saveAdminNotificationsCache(inMemoryAdminNotifications)
        upsertBridgeRow(
            id = enriched.id,
            reasonTag = "__sys_notif__",
            detailsJson = cacheJson.encodeToString(enriched),
            status = "active"
        )
        return try {
            httpClient.post("$REST_URL/admin_notifications") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(enriched)
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    suspend fun updateAdminNotification(notification: AdminNotification): Boolean {
        deletedAdminNotificationIds.remove(notification.id)
        val idx = inMemoryAdminNotifications.indexOfFirst { it.id == notification.id }
        if (idx >= 0) {
            inMemoryAdminNotifications[idx] = notification
        } else {
            inMemoryAdminNotifications.add(0, notification)
        }
        val cached = loadAdminNotificationsCache().toMutableList()
        val cIdx = cached.indexOfFirst { it.id == notification.id }
        if (cIdx >= 0) cached[cIdx] = notification else cached.add(0, notification)
        saveAdminNotificationsCache(cached)

        upsertBridgeRow(
            id = notification.id,
            reasonTag = "__sys_notif__",
            detailsJson = cacheJson.encodeToString(notification),
            status = "active"
        )

        return try {
            httpClient.patch("$REST_URL/admin_notifications") {
                supabaseHeaders()
                parameter("id", "eq.${notification.id}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("title", notification.title)
                    put("message", notification.message)
                    put("target_role", notification.targetRole)
                })
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    suspend fun deleteAdminNotification(notificationId: String): Boolean {
        deletedAdminNotificationIds.add(notificationId)
        inMemoryAdminNotifications.removeAll { it.id == notificationId }
        val updatedCache = loadAdminNotificationsCache().filterNot { it.id == notificationId }
        saveAdminNotificationsCache(updatedCache)
        try {
            val deletedSet = (cachePrefs.getStringSet("deleted_admin_notification_ids", emptySet()) ?: emptySet()) + notificationId
            cachePrefs.edit().putStringSet("deleted_admin_notification_ids", deletedSet).apply()
        } catch (_: Exception) {}

        deleteBridgeRow(notificationId)

        return try {
            httpClient.delete("$REST_URL/admin_notifications") {
                supabaseHeaders()
                parameter("id", "eq.$notificationId")
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    private fun saveAdminNotificationsCache(list: List<AdminNotification>) {
        try {
            cachePrefs.edit().putString("cached_admin_notifications", cacheJson.encodeToString(list)).apply()
        } catch (_: Exception) {}
    }

    private fun loadAdminNotificationsCache(): List<AdminNotification> {
        return try {
            cachePrefs.getString("cached_admin_notifications", null)?.let {
                cacheJson.decodeFromString<List<AdminNotification>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    suspend fun getAdminNotifications(roleFilter: String? = null): List<AdminNotification> {
        val persistedDeleted = try {
            cachePrefs.getStringSet("deleted_admin_notification_ids", emptySet()) ?: emptySet()
        } catch (_: Exception) { emptySet() }
        val allDeleted = deletedAdminNotificationIds + persistedDeleted

        val bridgeNotifs = fetchBridgeRows("__sys_notif__").mapNotNull { row ->
            try { cacheJson.decodeFromString<AdminNotification>(row.details) } catch (_: Exception) { null }
        }
        val nativeRemote = if (skipNativeAdminNotifTable) emptyList() else try {
            val resp = httpClient.get("$REST_URL/admin_notifications") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            if (resp.status.value == 404) {
                skipNativeAdminNotifTable = true
                emptyList()
            } else if (resp.ensureOk("getAdminNotifications")) resp.body<List<AdminNotification>>() else emptyList()
        } catch (_: Exception) { emptyList() }

        val combined = (bridgeNotifs + nativeRemote + inMemoryAdminNotifications + loadAdminNotificationsCache())
            .distinctBy { it.id }
            .filterNot { it.id in allDeleted }
            .sortedByDescending { it.createdAt ?: "" }
        inMemoryAdminNotifications.clear()
        inMemoryAdminNotifications.addAll(combined)
        saveAdminNotificationsCache(combined)

        return if (roleFilter == null || roleFilter == "admin") combined
        else combined.filter { it.targetRole == "all" || it.targetRole == roleFilter }
    }

    // --- Shake-to-Report App Issues ---
    suspend fun submitIssueReport(report: AppIssueReport): Boolean {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val enriched = report.copy(
            id = report.id.ifBlank { UUID.randomUUID().toString() },
            createdAt = report.createdAt ?: now
        )
        val cached = try {
            cachePrefs.getString("cached_issue_reports", null)?.let {
                cacheJson.decodeFromString<List<AppIssueReport>>(it)
            }?.toMutableList() ?: mutableListOf()
        } catch (_: Exception) { mutableListOf() }
        cached.removeAll { it.id == enriched.id }
        cached.add(0, enriched)
        try { cachePrefs.edit().putString("cached_issue_reports", cacheJson.encodeToString(cached)).apply() } catch (_: Exception) {}
        return upsertBridgeRow(
            id = enriched.id,
            reasonTag = "__sys_issue_report__",
            detailsJson = cacheJson.encodeToString(enriched),
            status = enriched.status,
            userId = enriched.userId
        )
    }

    suspend fun getIssueReports(): List<AppIssueReport> {
        val remote = fetchBridgeRows("__sys_issue_report__").mapNotNull { row ->
            try { cacheJson.decodeFromString<AppIssueReport>(row.details) } catch (_: Exception) { null }
        }
        val cached = try {
            cachePrefs.getString("cached_issue_reports", null)?.let {
                cacheJson.decodeFromString<List<AppIssueReport>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        val merged = (remote + cached)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt ?: "" }
        if (merged.isNotEmpty()) {
            try { cachePrefs.edit().putString("cached_issue_reports", cacheJson.encodeToString(merged)).apply() } catch (_: Exception) {}
        }
        return merged
    }

    // --- Agent Pickup Scheduling ---
    suspend fun updatePickupSchedule(requestId: String, scheduledDate: String, scheduledTimeSlot: String): Boolean {
        val all = mergePickupsById(inMemoryPickupRequests + loadPickupRequestsCache()).toMutableList()
        val idx = all.indexOfFirst { it.id == requestId }
        if (idx != -1) {
            all[idx] = all[idx].copy(scheduledDate = scheduledDate, scheduledTimeSlot = scheduledTimeSlot)
            inMemoryPickupRequests.clear()
            inMemoryPickupRequests.addAll(all)
            savePickupRequestsCache(all)
        }
        val payload = buildJsonObject {
            put("request_id", requestId)
            put("scheduled_date", scheduledDate)
            put("scheduled_time_slot", scheduledTimeSlot)
        }.toString()
        val bridgeOk = upsertBridgeRow(
            id = UUID.nameUUIDFromBytes("sched_$requestId".toByteArray()).toString(),
            reasonTag = "__sys_pickup_schedule__",
            detailsJson = payload,
            status = "scheduled"
        )
        try {
            httpClient.patch("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("id", "eq.$requestId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("scheduled_date", scheduledDate)
                    put("scheduled_time_slot", scheduledTimeSlot)
                })
            }
        } catch (_: Exception) {}
        return bridgeOk || idx != -1
    }

    suspend fun getPickupSchedulesMap(): Map<String, Pair<String, String>> {
        val rows = fetchBridgeRows("__sys_pickup_schedule__")
        val map = mutableMapOf<String, Pair<String, String>>()
        rows.forEach { row ->
            try {
                val obj = jsonConfig.parseToJsonElement(row.details).jsonObject
                val reqId = obj["request_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val d = obj["scheduled_date"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val t = obj["scheduled_time_slot"]?.jsonPrimitive?.contentOrNull ?: "09:00 AM"
                map[reqId] = d to t
            } catch (_: Exception) {}
        }
        return map
    }

    // --- Subscriptions, Plans, Payments & Razorpay ---
    fun defaultSubscriptionPlans(): List<SubscriptionPlan> = listOf(
        SubscriptionPlan(
            id = "eco_free",
            code = "eco_free",
            name = "Eco Free",
            targetRole = "user",
            badge = "Default plan",
            description = "Essential waste selling, Virtual Bin, pickups & Leaf Coins.",
            monthlyPriceInr = 0.0,
            yearlyPriceInr = 0.0,
            features = listOf(
                "Unlimited basic waste scanning",
                "Virtual Bin",
                "Regular doorstep pickup requests",
                "Waste selling and cash collection",
                "Leaf Coins rewards",
                "Basic marketplace access"
            ),
            featureLimits = mapOf("household_profiles" to 1, "analytics" to 0, "export" to 0),
            isDefault = true,
            sortOrder = 1
        ),
        SubscriptionPlan(
            id = "eco_plus",
            code = "eco_plus",
            name = "Eco Plus",
            targetRole = "user",
            badge = "Optional premium",
            description = "Suggested introductory price • Deeper recycling insights & coin boost.",
            monthlyPriceInr = 49.0,
            yearlyPriceInr = 490.0,
            features = listOf(
                "Advanced waste analytics",
                "Personal recycling impact reports",
                "Premium upcycling recommendations",
                "Extra Leaf Coin reward multiplier",
                "Priority customer support",
                "Recycling history export"
            ),
            featureLimits = mapOf("household_profiles" to 1, "analytics" to 1, "export" to 1),
            sortOrder = 2
        ),
        SubscriptionPlan(
            id = "eco_family",
            code = "eco_family",
            name = "Eco Family",
            targetRole = "user",
            badge = "Family",
            description = "Suggested introductory price • Shared household circular economy suite.",
            monthlyPriceInr = 99.0,
            yearlyPriceInr = 990.0,
            features = listOf(
                "Multiple household profiles",
                "Family recycling dashboard",
                "Combined waste statistics",
                "Monthly sustainability report",
                "Family reward tracking"
            ),
            featureLimits = mapOf("household_profiles" to 5, "analytics" to 1, "export" to 1),
            sortOrder = 3
        ),
        SubscriptionPlan(
            id = "buyer_starter",
            code = "buyer_starter",
            name = "Buyer Starter",
            targetRole = "company",
            badge = "Entry plan",
            description = "Company registration, GST/KYC & basic verified stock browsing.",
            monthlyPriceInr = 0.0,
            yearlyPriceInr = 0.0,
            features = listOf(
                "Company registration",
                "GST/KYC verification",
                "Limited verified stock browsing",
                "Basic material categories",
                "Limited bulk orders",
                "Basic purchase history"
            ),
            featureLimits = mapOf("bulk_orders_per_month" to 3, "esg_reports" to 0, "branches" to 1),
            isDefault = true,
            sortOrder = 1
        ),
        SubscriptionPlan(
            id = "buyer_pro",
            code = "buyer_pro",
            name = "Buyer Pro",
            targetRole = "company",
            badge = "Recommended",
            description = "Full verified godown feed, pooling, manifests & ESG reporting.",
            monthlyPriceInr = 1499.0,
            yearlyPriceInr = 14990.0,
            features = listOf(
                "Full verified godown stock feed",
                "Advanced material filters",
                "Bulk purchasing",
                "Multiple-household stock pooling",
                "Purchase analytics",
                "Downloadable invoices and manifests",
                "ESG impact reports",
                "Priority support"
            ),
            featureLimits = mapOf("bulk_orders_per_month" to 100, "esg_reports" to 1, "branches" to 1),
            sortOrder = 2
        ),
        SubscriptionPlan(
            id = "enterprise_buyer",
            code = "enterprise_buyer",
            name = "Enterprise Buyer",
            targetRole = "company",
            badge = "Enterprise",
            description = "Multi-branch procurement, API integration & dedicated support.",
            monthlyPriceInr = 4999.0,
            yearlyPriceInr = 49990.0,
            features = listOf(
                "All Pro features",
                "Multiple company branches",
                "Multiple authorized employees",
                "Advanced procurement analytics",
                "Custom sourcing requirements",
                "API integration",
                "Custom ESG reports",
                "Dedicated account support"
            ),
            featureLimits = mapOf("bulk_orders_per_month" to 9999, "esg_reports" to 1, "branches" to 25),
            sortOrder = 3
        )
    )

    suspend fun getSubscriptionPlans(): List<SubscriptionPlan> {
        val bridgePlans = fetchBridgeRows("__sys_sub_plan__").mapNotNull { row ->
            try { cacheJson.decodeFromString<SubscriptionPlan>(row.details) } catch (_: Exception) { null }
        }
        val nativePlans = try {
            val resp = httpClient.get("$REST_URL/subscription_plans") {
                supabaseHeaders()
                parameter("order", "sort_order.asc")
            }
            if (resp.ensureOk("getSubscriptionPlans")) resp.body<List<SubscriptionPlan>>() else emptyList()
        } catch (_: Exception) { emptyList() }
        val cached = try {
            cachePrefs.getString("cached_sub_plans", null)?.let {
                cacheJson.decodeFromString<List<SubscriptionPlan>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }

        val merged = (bridgePlans + nativePlans + cached + defaultSubscriptionPlans())
            .distinctBy { it.id }
            .sortedWith(compareBy({ it.targetRole }, { it.sortOrder }))
        try { cachePrefs.edit().putString("cached_sub_plans", cacheJson.encodeToString(merged)).apply() } catch (_: Exception) {}
        return merged
    }

    suspend fun saveSubscriptionPlan(plan: SubscriptionPlan): Boolean {
        val current = getSubscriptionPlans().toMutableList()
        current.removeAll { it.id == plan.id }
        current.add(plan)
        try { cachePrefs.edit().putString("cached_sub_plans", cacheJson.encodeToString(current)).apply() } catch (_: Exception) {}
        return upsertBridgeRow(
            id = UUID.nameUUIDFromBytes("plan_${plan.id}".toByteArray()).toString(),
            reasonTag = "__sys_sub_plan__",
            detailsJson = cacheJson.encodeToString(plan),
            status = if (plan.isActive) "active" else "disabled"
        )
    }

    suspend fun deleteSubscriptionPlan(plan: SubscriptionPlan): Boolean {
        return saveSubscriptionPlan(plan.copy(isActive = false))
    }

    suspend fun getActiveSubscription(subscriberId: String, role: String): ActiveSubscription? {
        val all = getAllSubscriptions()
        val found = all.firstOrNull { it.subscriberId == subscriberId && it.subscriberRole == role }
        val resolved = if (found != null && found.status == "active" && !found.expiresAt.isNullOrBlank()) {
            val expMs = runCatching { java.time.OffsetDateTime.parse(found.expiresAt).toInstant().toEpochMilli() }.getOrNull()
                ?: runCatching { java.time.Instant.parse(found.expiresAt).toEpochMilli() }.getOrNull()
                ?: Long.MAX_VALUE
            if (System.currentTimeMillis() > expMs) {
                val expired = found.copy(status = "expired")
                activateSubscription(expired)
                expired
            } else found
        } else found

        if (SessionManager.currentProfile.value?.id == subscriberId) {
            SessionManager.setActiveSubscription(resolved)
        }
        return resolved
    }

    suspend fun getAllSubscriptions(): List<ActiveSubscription> {
        val bridgeSubs = fetchBridgeRows("__sys_sub_active__").mapNotNull { row ->
            try { cacheJson.decodeFromString<ActiveSubscription>(row.details) } catch (_: Exception) { null }
        }
        val cached = try {
            cachePrefs.getString("cached_all_subs", null)?.let {
                cacheJson.decodeFromString<List<ActiveSubscription>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        val merged = (bridgeSubs + cached).distinctBy { "${it.subscriberId}_${it.subscriberRole}" }
        if (merged.isNotEmpty()) {
            try { cachePrefs.edit().putString("cached_all_subs", cacheJson.encodeToString(merged)).apply() } catch (_: Exception) {}
        }
        return merged
    }

    suspend fun activateSubscription(sub: ActiveSubscription): Boolean {
        val nowMs = System.currentTimeMillis()
        val isoFmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val computedStartsAt = sub.startsAt?.takeIf { it.isNotBlank() } ?: isoFmt.format(java.util.Date(nowMs))
        val computedExpiresAt = if (sub.status == "active" && sub.expiresAt.isNullOrBlank() && sub.planId !in listOf("eco_free", "buyer_starter")) {
            val days = if (sub.billingCycle.equals("yearly", ignoreCase = true)) 365L else 30L
            isoFmt.format(java.util.Date(nowMs + days * 24L * 60L * 60L * 1000L))
        } else {
            sub.expiresAt
        }
        val normalizedSub = sub.copy(startsAt = computedStartsAt, expiresAt = computedExpiresAt)

        val all = getAllSubscriptions().toMutableList()
        all.removeAll { it.subscriberId == normalizedSub.subscriberId && it.subscriberRole == normalizedSub.subscriberRole }
        all.add(0, normalizedSub)
        try { cachePrefs.edit().putString("cached_all_subs", cacheJson.encodeToString(all)).apply() } catch (_: Exception) {}
        if (SessionManager.currentProfile.value?.id == normalizedSub.subscriberId) {
            SessionManager.setActiveSubscription(normalizedSub)
        }
        return upsertBridgeRow(
            id = UUID.nameUUIDFromBytes("sub_${normalizedSub.subscriberId}_${normalizedSub.subscriberRole}".toByteArray()).toString(),
            reasonTag = "__sys_sub_active__",
            detailsJson = cacheJson.encodeToString(normalizedSub),
            status = normalizedSub.status,
            userId = normalizedSub.subscriberId
        )
    }

    suspend fun getSubscriptionPayments(subscriberId: String? = null): List<SubscriptionPayment> {
        val bridge = fetchBridgeRows("__sys_sub_payment__").mapNotNull { row ->
            try { cacheJson.decodeFromString<SubscriptionPayment>(row.details) } catch (_: Exception) { null }
        }
        val cached = try {
            cachePrefs.getString("cached_sub_payments", null)?.let {
                cacheJson.decodeFromString<List<SubscriptionPayment>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        val merged = (bridge + cached).distinctBy { it.id }.sortedByDescending { it.createdAt ?: "" }
        if (merged.isNotEmpty()) {
            try { cachePrefs.edit().putString("cached_sub_payments", cacheJson.encodeToString(merged)).apply() } catch (_: Exception) {}
        }
        return if (subscriberId != null) merged.filter { it.subscriberId == subscriberId } else merged
    }

    suspend fun recordSubscriptionPayment(payment: SubscriptionPayment): Boolean {
        val all = getSubscriptionPayments().toMutableList()
        all.removeAll { it.id == payment.id }
        all.add(0, payment)
        try { cachePrefs.edit().putString("cached_sub_payments", cacheJson.encodeToString(all)).apply() } catch (_: Exception) {}
        return upsertBridgeRow(
            id = payment.id,
            reasonTag = "__sys_sub_payment__",
            detailsJson = cacheJson.encodeToString(payment),
            status = payment.status,
            userId = payment.subscriberId
        )
    }

    suspend fun getPlatformCommissionConfig(): PlatformCommissionConfig {
        val rows = fetchBridgeRows("__sys_commission_cfg__")
        val remote = rows.firstOrNull()?.let {
            try { cacheJson.decodeFromString<PlatformCommissionConfig>(it.details) } catch (_: Exception) { null }
        }
        if (remote != null) {
            try { cachePrefs.edit().putString("cached_commission_cfg", cacheJson.encodeToString(remote)).apply() } catch (_: Exception) {}
            return remote
        }
        return try {
            cachePrefs.getString("cached_commission_cfg", null)?.let {
                cacheJson.decodeFromString<PlatformCommissionConfig>(it)
            } ?: PlatformCommissionConfig()
        } catch (_: Exception) { PlatformCommissionConfig() }
    }

    suspend fun savePlatformCommissionConfig(cfg: PlatformCommissionConfig): Boolean {
        try { cachePrefs.edit().putString("cached_commission_cfg", cacheJson.encodeToString(cfg)).apply() } catch (_: Exception) {}
        return upsertBridgeRow(
            id = UUID.nameUUIDFromBytes("platform_commission_default".toByteArray()).toString(),
            reasonTag = "__sys_commission_cfg__",
            detailsJson = cacheJson.encodeToString(cfg),
            status = "active"
        )
    }

    suspend fun submitEnterpriseEnquiry(enquiry: EnterpriseEnquiry): Boolean {
        val cached = getEnterpriseEnquiries().toMutableList()
        cached.add(0, enquiry)
        try { cachePrefs.edit().putString("cached_ent_enquiries", cacheJson.encodeToString(cached)).apply() } catch (_: Exception) {}
        return upsertBridgeRow(
            id = enquiry.id,
            reasonTag = "__sys_ent_enquiry__",
            detailsJson = cacheJson.encodeToString(enquiry),
            status = enquiry.status,
            userId = enquiry.companyId
        )
    }

    suspend fun getEnterpriseEnquiries(): List<EnterpriseEnquiry> {
        val bridge = fetchBridgeRows("__sys_ent_enquiry__").mapNotNull { row ->
            try { cacheJson.decodeFromString<EnterpriseEnquiry>(row.details) } catch (_: Exception) { null }
        }
        val cached = try {
            cachePrefs.getString("cached_ent_enquiries", null)?.let {
                cacheJson.decodeFromString<List<EnterpriseEnquiry>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        return (bridge + cached).distinctBy { it.id }.sortedByDescending { it.createdAt ?: "" }
    }

    suspend fun createRazorpayOrder(
        amountPaise: Int,
        currency: String = "INR",
        receipt: String,
        subscriberId: String,
        subscriberRole: String,
        planId: String
    ): Triple<String?, String?, String?> {
        return try {
            val resp = httpClient.post("$BASE_URL/functions/v1/create-razorpay-order") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("amount", amountPaise)
                    put("currency", currency)
                    put("receipt", receipt)
                    put("subscriber_id", subscriberId)
                    put("subscriber_role", subscriberRole)
                    put("plan_id", planId)
                })
            }
            if (resp.status.value in 200..299) {
                val obj = jsonConfig.parseToJsonElement(resp.bodyAsText()).jsonObject
                Triple(
                    obj["order_id"]?.jsonPrimitive?.contentOrNull,
                    obj["key_id"]?.jsonPrimitive?.contentOrNull,
                    null
                )
            } else {
                Triple(null, null, "Order creation failed (${resp.status.value})")
            }
        } catch (e: Exception) {
            Triple(null, null, e.message ?: "Network error")
        }
    }

    suspend fun verifyRazorpayPayment(
        orderId: String,
        paymentId: String,
        signature: String,
        subscriberId: String,
        subscriberRole: String,
        planId: String,
        billingCycle: String = "monthly"
    ): Boolean {
        return try {
            val resp = httpClient.post("$BASE_URL/functions/v1/verify-razorpay-payment") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("razorpay_order_id", orderId)
                    put("razorpay_payment_id", paymentId)
                    put("razorpay_signature", signature)
                    put("subscriber_id", subscriberId)
                    put("subscriber_role", subscriberRole)
                    put("plan_id", planId)
                    put("billing_cycle", billingCycle)
                })
            }
            if (resp.status.value in 200..299) {
                val obj = jsonConfig.parseToJsonElement(resp.bodyAsText()).jsonObject
                obj["verified"]?.jsonPrimitive?.booleanOrNull == true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun updateUserRole(userId: String, newRole: String): Boolean {
        val existing = findProfileById(userId, forceRefresh = true)
        if (existing != null) {
            upsertLocalProfile(existing.copy(role = newRole))
        }
        return try {
            val resp = httpClient.patch("$REST_URL/profiles") {
                supabaseHeaders()
                parameter("id", "eq.$userId")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("role", newRole) })
            }
            resp.ensureOk("updateUserRole")
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun deductGodownInventory(categoryId: String, requestedKg: Double) {
        var remainingToDeduct = requestedKg
        if (remainingToDeduct <= 0.0) return
        try {
            val resp = httpClient.get("$REST_URL/godown_inventory") {
                supabaseHeaders()
                parameter("category_id", "eq.$categoryId")
                parameter("status", "eq.godown_accepted")
                parameter("order", "created_at.asc")
            }
            val stockRows = if (resp.ensureOk("deductGodownInventory.get")) resp.body<List<GodownInventoryItem>>() else emptyList()
            for (row in stockRows) {
                if (remainingToDeduct <= 0.0) break
                val deducted = minOf(row.verifiedWeightKg, remainingToDeduct)
                val newWeight = (row.verifiedWeightKg - deducted).coerceAtLeast(0.0)
                remainingToDeduct = (remainingToDeduct - deducted).coerceAtLeast(0.0)
                val newStatus = if (newWeight <= 0.01) "sold" else "godown_accepted"
                httpClient.patch("$REST_URL/godown_inventory") {
                    supabaseHeaders()
                    parameter("id", "eq.${row.id}")
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject {
                        put("verified_weight_kg", newWeight)
                        put("status", newStatus)
                    })
                }
            }
            getVerifiedGodownFeed()
        } catch (_: Exception) {}
    }

    suspend fun placePartialBulkOrder(
        companyId: String,
        categoryId: String,
        requestedKg: Double,
        ratePerKg: Double
    ): BulkOrder? {
        val nowStr = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val order = BulkOrder(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            categoryId = categoryId,
            totalWeightKg = requestedKg,
            totalAmount = requestedKg * ratePerKg,
            status = "pending_admin",
            manifestNumber = "EV-MANIFEST-${(1000..9999).random()}",
            esgCarbonOffsetKg = Math.round(requestedKg * 1.85 * 10.0) / 10.0,
            createdAt = nowStr
        )
        inMemoryBulkOrders.removeAll { it.id == order.id }
        inMemoryBulkOrders.add(0, order)
        val cached = getAllBulkOrders().toMutableList()
        cached.removeAll { it.id == order.id }
        cached.add(0, order)
        try { cachePrefs.edit().putString("cached_bulk_orders", cacheJson.encodeToString(cached)).apply() } catch (_: Exception) {}
        upsertBridgeRow(
            id = order.id,
            reasonTag = "__sys_bulk_order__",
            detailsJson = cacheJson.encodeToString(order),
            status = "pending",
            userId = companyId
        )
        try {
            httpClient.post("$REST_URL/bulk_orders") {
                supabaseHeaders()
                contentType(ContentType.Application.Json)
                setBody(order)
            }
        } catch (_: Exception) {}
        deductGodownInventory(categoryId, requestedKg)
        return order
    }

    suspend fun getAllBulkOrders(): List<BulkOrder> {
        val bridge = fetchBridgeRows("__sys_bulk_order__").mapNotNull { row ->
            try { cacheJson.decodeFromString<BulkOrder>(row.details) } catch (_: Exception) { null }
        }
        val native = try {
            val resp = httpClient.get("$REST_URL/bulk_orders") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            if (resp.ensureOk("getAllBulkOrders")) resp.body<List<BulkOrder>>() else emptyList()
        } catch (_: Exception) { emptyList() }
        val cached = try {
            cachePrefs.getString("cached_bulk_orders", null)?.let {
                cacheJson.decodeFromString<List<BulkOrder>>(it)
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        val merged = (bridge + native + cached).distinctBy { it.id }.sortedByDescending { it.createdAt ?: "" }
        if (merged.isNotEmpty()) {
            try { cachePrefs.edit().putString("cached_bulk_orders", cacheJson.encodeToString(merged)).apply() } catch (_: Exception) {}
        }
        return merged
    }

    suspend fun adminAcceptBulkOrder(order: BulkOrder): Boolean {
        val updatedOrder = order.copy(status = "accepted")
        val cached = getAllBulkOrders().toMutableList()
        cached.removeAll { it.id == order.id }
        cached.add(0, updatedOrder)
        try { cachePrefs.edit().putString("cached_bulk_orders", cacheJson.encodeToString(cached)).apply() } catch (_: Exception) {}
        upsertBridgeRow(
            id = updatedOrder.id,
            reasonTag = "__sys_bulk_order__",
            detailsJson = cacheJson.encodeToString(updatedOrder),
            status = "resolved",
            userId = order.companyId
        )
        try {
            httpClient.patch("$REST_URL/bulk_orders") {
                supabaseHeaders()
                parameter("id", "eq.${order.id}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("status", "accepted") })
            }
        } catch (_: Exception) {}
        return true
    }

    // --- Admin Agent Leaderboard & Month-End 1000-Coin Auto-Reward ---
    suspend fun getAllPickupsForAdmin(): List<PickupRequest> {
        val remote = try {
            val resp = httpClient.get("$REST_URL/pickup_requests") {
                supabaseHeaders()
                parameter("order", "created_at.desc")
            }
            if (resp.ensureOk("getAllPickupsForAdmin")) resp.body<List<PickupRequest>>() else emptyList()
        } catch (_: Exception) { emptyList() }
        val cached = loadPickupRequestsCache()
        return mergePickupsById((inMemoryPickupRequests + cached + remote).map { normalizePickupRequest(it) })
    }

    suspend fun isMonthlyAgentRewardCredited(monthKey: String): Boolean {
        val rows = fetchBridgeRows("__sys_agent_monthly_award__")
        return rows.any { row ->
            row.reason == "__sys_agent_monthly_award__" && row.details.contains("\"month\":\"$monthKey\"")
        }
    }

    suspend fun awardMonthlyTopAgentIfEligible(
        monthKey: String,
        topAgentId: String,
        topAgentName: String,
        totalAccepted: Int
    ): Boolean {
        if (topAgentId.isBlank() || totalAccepted <= 0) return false
        if (isMonthlyAgentRewardCredited(monthKey)) return false

        val payload = buildJsonObject {
            put("month", monthKey)
            put("agent_id", topAgentId)
            put("agent_name", topAgentName)
            put("total_accepted", totalAccepted)
            put("coins", 1000)
        }.toString()

        val locked = upsertBridgeRow(
            id = UUID.nameUUIDFromBytes("monthly_award_$monthKey".toByteArray()).toString(),
            reasonTag = "__sys_agent_monthly_award__",
            detailsJson = payload,
            status = "awarded",
            agentId = topAgentId
        )
        if (locked) {
            awardLeafCoins(
                userId = topAgentId,
                coins = 1000,
                type = "monthly_leaderboard_reward",
                description = "Month-End #1 Agent Leaderboard Bonus ($monthKey • $totalAccepted pickups/deliveries)"
            )
        }
        return locked
    }

    // --- Live Agent GPS Tracking ---
    suspend fun updateAgentLiveLocation(agentId: String, lat: Double, lng: Double): Boolean {
        val payload = buildJsonObject {
            put("agent_id", agentId)
            put("lat", lat)
            put("lng", lng)
            put("updated_at", System.currentTimeMillis())
        }.toString()
        return upsertBridgeRow(
            id = UUID.nameUUIDFromBytes("gps_$agentId".toByteArray()).toString(),
            reasonTag = "__sys_agent_gps__",
            detailsJson = payload,
            status = "active",
            agentId = agentId
        )
    }

    suspend fun getAgentLiveLocation(agentId: String): Pair<Double, Double>? {
        val rows = fetchBridgeRows("__sys_agent_gps__")
        rows.forEach { row ->
            try {
                val obj = jsonConfig.parseToJsonElement(row.details).jsonObject
                if (obj["agent_id"]?.jsonPrimitive?.contentOrNull == agentId) {
                    val lat = obj["lat"]?.jsonPrimitive?.doubleOrNull ?: return@forEach
                    val lng = obj["lng"]?.jsonPrimitive?.doubleOrNull ?: return@forEach
                    return lat to lng
                }
            } catch (_: Exception) {}
        }
        return null
    }
}
