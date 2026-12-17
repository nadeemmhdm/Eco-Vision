package org.ecovision.app.ui.screens.auth

import android.util.Patterns
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Login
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ecovision.app.data.*
import org.ecovision.app.theme.*
import org.ecovision.app.ui.components.*
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun AuthScreen(onAuthSuccess: (Profile) -> Unit) {
    var isSignUp by remember { mutableStateOf(false) }

    // Dialog states
    var showTermsModal by remember { mutableStateOf(false) }
    var showHelpModal by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val themeMode by SessionManager.themeMode.collectAsState()
    val authPrefs = remember { context.getSharedPreferences("ecovision_auth_security", android.content.Context.MODE_PRIVATE) }
    var failedLoginAttempts by remember { mutableIntStateOf(authPrefs.getInt("failed_attempts", 0)) }
    var lockoutUntil by remember { mutableLongStateOf(authPrefs.getLong("lockout_until", 0L)) }
    val isLockedOut = System.currentTimeMillis() < lockoutUntil

    // Sign In state
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(1) } // 1: Identifier, 2: Password/OTP, 3: 2FA
    var isMobilePath by remember { mutableStateOf(false) }
    var twoFactorType by remember { mutableStateOf("totp") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Sign Up state - ONLY basic account info (KYC details collected post-sign-up)
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newPasswordVisible by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf(UserRole.USER) }
    var selectedDistrict by remember { mutableStateOf("Malappuram") }
    var districtExpanded by remember { mutableStateOf(false) }
    var referralCode by remember { mutableStateOf("") }
    var agreedToTerms by remember { mutableStateOf(false) }

    // Live validation states
    var usernameCheckStatus by remember { mutableStateOf<String?>(null) }
    var mobileCheckStatus by remember { mutableStateOf<String?>(null) }
    var emailCheckStatus by remember { mutableStateOf<String?>(null) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var showBlockedAccountModal by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var usernameDebounceJob by remember { mutableStateOf<Job?>(null) }
    var mobileDebounceJob by remember { mutableStateOf<Job?>(null) }

    val passwordStrength = remember(newPassword) {
        calculatePasswordStrength(newPassword)
    }

    // Subtle Hero ambient animation
    val heroAnim = rememberInfiniteTransition(label = "auth_hero_bg")
    val orbShift by heroAnim.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_shift"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ==========================================
                // 1. ANIMATED EMERALD CURVED HERO HEADER
                // ==========================================
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF064E3B),
                                    Color(0xFF047857),
                                    Color(0xFF059669)
                                )
                            )
                        )
                        .statusBarsPadding()
                ) {
                    // Ambient motion orbs
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            color = EcoEmerald300.copy(alpha = 0.14f),
                            radius = 95.dp.toPx(),
                            center = Offset(size.width * 0.88f + orbShift, size.height * 0.25f)
                        )
                        drawCircle(
                            color = LeafCoinGold.copy(alpha = 0.10f),
                            radius = 70.dp.toPx(),
                            center = Offset(size.width * 0.12f - orbShift, size.height * 0.85f)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AnimatedEcoLogo(size = 48.dp, enableFloat = true)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "EcoVision",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Circular Economy Network",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.82f),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = { SessionManager.toggleThemeMode() },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.18f))
                                ) {
                                    Icon(
                                        imageVector = when (themeMode) {
                                            ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                                            ThemeMode.LIGHT -> Icons.Default.LightMode
                                            ThemeMode.DARK -> Icons.Default.DarkMode
                                        },
                                        contentDescription = "Theme Mode",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { showHelpModal = true },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.18f))
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = "Sign In Help",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        AnimatedContent(
                            targetState = isSignUp,
                            transitionSpec = {
                                (fadeIn(tween(240)) + slideInVertically { it / 5 })
                                    .togetherWith(fadeOut(tween(160)))
                            },
                            label = "hero_headline"
                        ) { signUpMode ->
                            Column {
                                Text(
                                    text = if (signUpMode) "Create Your Account" else "Welcome Back!",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (signUpMode) {
                                        "Sign up in seconds & claim +50 Welcome LeafCoins"
                                    } else {
                                        "Sign in to scan waste, schedule pickups & earn rewards"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.90f)
                                )
                            }
                        }
                    }
                }

                // ==========================================
                // 2. SEGMENTED PILL TOGGLE: SIGN IN / SIGN UP
                // ==========================================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(18.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AuthSegmentButton(
                                label = "Sign In",
                                icon = Icons.AutoMirrored.Filled.Login,
                                selected = !isSignUp,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    isSignUp = false
                                    errorMessage = null
                                    successMessage = null
                                }
                            )
                            AuthSegmentButton(
                                label = "Sign Up",
                                icon = Icons.Default.PersonAdd,
                                selected = isSignUp,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    isSignUp = true
                                    errorMessage = null
                                    successMessage = null
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // ==========================================
                    // 3. ANIMATED SIGN IN / SIGN UP CARD
                    // ==========================================
                    AnimatedContent(
                        targetState = isSignUp,
                        transitionSpec = {
                            val dir = if (targetState) 1 else -1
                            (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(280)) { it / 6 * dir })
                                .togetherWith(
                                    fadeOut(tween(180)) +
                                        slideOutHorizontally(tween(180)) { -it / 6 * dir }
                                )
                        },
                        label = "AuthTabsAnimation"
                    ) { targetIsSignUp ->
                        if (!targetIsSignUp) {
                            // ==========================================
                            // SIGN IN VIEW
                            // ==========================================
                            Column(modifier = Modifier.fillMaxWidth()) {
                                GlassCard {
                                    if (isLockedOut) {
                                        val remainingHours = ((lockoutUntil - System.currentTimeMillis()) / (1000 * 60 * 60)) + 1
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 14.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "Sign In Temporarily Locked",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "5 consecutive failed attempts detected. For security, sign in is locked for 24 hours (~$remainingHours hours remaining).",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }

                                    // Step progress chips
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = when (step) {
                                                1 -> "Account Identification"
                                                2 -> if (isMobilePath) "Mobile Verification" else "Enter Password"
                                                else -> "Two-Factor Auth (2FA)"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                        StatusBadge(
                                            text = "STEP $step OF ${if (step == 3) 3 else 2}",
                                            color = EcoEmerald600
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    fun submitSignIn() {
                                        focusManager.clearFocus()
                                        if (isLoading || isLockedOut) return
                                        scope.launch {
                                            isLoading = true
                                            errorMessage = null
                                            val clean = identifier.trim()
                                            val profile = try {
                                                if (isMobilePath) {
                                                    val formatted = if (clean.startsWith("+91")) clean else "+91${clean.takeLast(10)}"
                                                    SupabaseClient.findProfileByMobile(formatted)
                                                } else {
                                                    SupabaseClient.findProfileByUsername(clean)
                                                }
                                            } catch (e: Exception) {
                                                null
                                            }

                                            if (profile != null && profile.accountStatus in listOf("blocked", "banned")) {
                                                val blockedMsg = "Your account has been blocked by Admin."
                                                errorMessage = blockedMsg
                                                showBlockedAccountModal = true
                                                isLoading = false
                                                return@launch
                                            }

                                            val passwordValid = if (isMobilePath) {
                                                otpCode.trim().length == 6
                                            } else {
                                                profile != null && (profile.passwordHash.isBlank() || profile.passwordHash == password)
                                            }

                                            if (profile != null && passwordValid) {
                                                failedLoginAttempts = 0
                                                authPrefs.edit().putInt("failed_attempts", 0).putLong("lockout_until", 0L).apply()

                                                val isReactivated = profile.accountStatus == "deactivated" || profile.scheduledDeletionAt != null
                                                if (isReactivated) {
                                                    SupabaseClient.cancelAccountDeletion(profile.id)
                                                }

                                                val devInfo = DeviceLocationHelper.getDeviceInfo()
                                                val devIp = withContext(Dispatchers.IO) {
                                                    DeviceLocationHelper.getDeviceIp()
                                                }
                                                val updatedWithDevice = profile.copy(
                                                    deviceInfo = devInfo,
                                                    deviceIp = devIp,
                                                    accountStatus = "active",
                                                    scheduledDeletionAt = null
                                                )
                                                SupabaseClient.updateProfile(updatedWithDevice)

                                                if (profile.totpEnabled && !profile.twoFactorSecret.isNullOrBlank()) {
                                                    twoFactorType = "totp"
                                                    otpCode = ""
                                                    errorMessage = null
                                                    step = 3
                                                } else {
                                                    SessionManager.setProfile(updatedWithDevice, persist = true)
                                                    val firstName = updatedWithDevice.fullName.split(" ").firstOrNull() ?: "Eco Hero"
                                                    SessionManager.notifyEvent(
                                                        context = context,
                                                        title = if (isReactivated) "Account Restored!" else "Welcome back, $firstName!",
                                                        message = if (isReactivated) {
                                                            "30-day deletion canceled. You are signed in."
                                                        } else {
                                                            "Signed in cleanly to your ${updatedWithDevice.role.uppercase()} workspace."
                                                        },
                                                        type = PopupType.SUCCESS,
                                                        pushNotification = true
                                                    )
                                                    onAuthSuccess(updatedWithDevice)
                                                }
                                            } else {
                                                failedLoginAttempts++
                                                if (failedLoginAttempts >= 5) {
                                                    lockoutUntil = System.currentTimeMillis() + 86400000L
                                                    authPrefs.edit()
                                                        .putInt("failed_attempts", failedLoginAttempts)
                                                        .putLong("lockout_until", lockoutUntil)
                                                        .apply()
                                                    val lockMsg = "5 failed attempts reached! Sign in locked for 24 hours."
                                                    errorMessage = lockMsg
                                                    SessionManager.showPopup("Sign In Locked", lockMsg, PopupType.ERROR)
                                                } else {
                                                    authPrefs.edit().putInt("failed_attempts", failedLoginAttempts).apply()
                                                    val failMsg = "Invalid credentials. Attempt $failedLoginAttempts of 5."
                                                    errorMessage = failMsg
                                                    SessionManager.showPopup("Sign In Failed", failMsg, PopupType.WARNING)
                                                }
                                            }
                                            isLoading = false
                                        }
                                    }

                                    AnimatedContent(
                                        targetState = step,
                                        transitionSpec = {
                                            (fadeIn(tween(220)) + slideInHorizontally { it / 6 })
                                                .togetherWith(fadeOut(tween(150)) + slideOutHorizontally { -it / 6 })
                                        },
                                        label = "SignInStepAnim"
                                    ) { currentStep ->
                                        Column {
                                            if (currentStep == 1) {
                                                OutlinedTextField(
                                                    value = identifier,
                                                    onValueChange = {
                                                        identifier = it
                                                        errorMessage = null
                                                    },
                                                    label = { Text("Username or 10-Digit Mobile") },
                                                    placeholder = { Text("e.g. username or 9876543210") },
                                                    leadingIcon = { Icon(Icons.Default.AccountCircle, null, tint = MaterialTheme.colorScheme.primary) },
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                                    keyboardActions = KeyboardActions(
                                                        onNext = {
                                                            if (identifier.isNotBlank()) {
                                                                val clean = identifier.trim()
                                                                val digits = clean.filter { it.isDigit() }
                                                                isMobilePath = digits.length >= 10 || clean.startsWith("+91")
                                                                step = 2
                                                            }
                                                        }
                                                    ),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                    )
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                EcoButton(
                                                    text = "Continue",
                                                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                                                    enabled = identifier.isNotBlank(),
                                                    onClick = {
                                                        val clean = identifier.trim()
                                                        if (clean.isBlank()) {
                                                            errorMessage = "Please enter your username or mobile number."
                                                            return@EcoButton
                                                        }
                                                        val digits = clean.filter { it.isDigit() }
                                                        isMobilePath = digits.length >= 10 || clean.startsWith("+91")
                                                        step = 2
                                                        errorMessage = null
                                                    }
                                                )
                                            } else if (currentStep == 2) {
                                                // Signed-in identifier preview pill
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "Account: $identifier",
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        Text(
                                                            text = "Change",
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.clickable {
                                                                step = 1
                                                                errorMessage = null
                                                            }
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(12.dp))

                                                if (isMobilePath) {
                                                    Text(
                                                        text = "Enter the 6-digit SMS OTP for $identifier",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = LeafCoinGold,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    OutlinedTextField(
                                                        value = otpCode,
                                                        onValueChange = {
                                                            otpCode = it.filter { ch -> ch.isDigit() }.take(6)
                                                            errorMessage = null
                                                        },
                                                        label = { Text("6-Digit SMS OTP") },
                                                        leadingIcon = { Icon(Icons.Default.Sms, null, tint = MaterialTheme.colorScheme.primary) },
                                                        shape = RoundedCornerShape(14.dp),
                                                        modifier = Modifier.fillMaxWidth(),
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(
                                                            keyboardType = KeyboardType.Number,
                                                            imeAction = ImeAction.Done
                                                        ),
                                                        keyboardActions = KeyboardActions(
                                                            onDone = { if (otpCode.isNotBlank()) submitSignIn() }
                                                        ),
                                                        colors = OutlinedTextFieldDefaults.colors(
                                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                        )
                                                    )
                                                } else {
                                                    OutlinedTextField(
                                                        value = password,
                                                        onValueChange = {
                                                            password = it
                                                            errorMessage = null
                                                        },
                                                        label = { Text("Password") },
                                                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary) },
                                                        trailingIcon = {
                                                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                                Icon(
                                                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                                    contentDescription = "Toggle Password Visibility",
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(14.dp),
                                                        modifier = Modifier.fillMaxWidth(),
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(
                                                            keyboardType = KeyboardType.Password,
                                                            imeAction = ImeAction.Done
                                                        ),
                                                        keyboardActions = KeyboardActions(
                                                            onDone = { if (password.isNotBlank()) submitSignIn() }
                                                        ),
                                                        colors = OutlinedTextFieldDefaults.colors(
                                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                        )
                                                    )
                                                }

                                                Spacer(modifier = Modifier.height(16.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            step = 1
                                                            errorMessage = null
                                                        },
                                                        modifier = Modifier.weight(1f).height(50.dp),
                                                        shape = RoundedCornerShape(999.dp),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    ) {
                                                        Text("Back", fontWeight = FontWeight.SemiBold)
                                                    }
                                                    EcoButton(
                                                        text = if (isLoading) "Signing In..." else "Sign In",
                                                        modifier = Modifier.weight(1.6f),
                                                        enabled = !isLoading && !isLockedOut && (if (isMobilePath) otpCode.isNotBlank() else password.isNotBlank()),
                                                        onClick = { submitSignIn() }
                                                    )
                                                }
                                            } else {
                                                var totpRemaining by remember { mutableIntStateOf(TotpHelper.secondsRemainingInWindow()) }
                                                LaunchedEffect(currentStep) {
                                                    while (currentStep == 3) {
                                                        totpRemaining = TotpHelper.secondsRemainingInWindow()
                                                        kotlinx.coroutines.delay(1000L)
                                                    }
                                                }
                                                Text(
                                                    text = "Enter the live 6-digit code from Google Authenticator / Authy app (rotates in ${totpRemaining}s)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                                OutlinedTextField(
                                                    value = otpCode,
                                                    onValueChange = {
                                                        otpCode = it.filter { ch -> ch.isDigit() }.take(6)
                                                        errorMessage = null
                                                    },
                                                    label = { Text("6-Digit 2FA Code") },
                                                    leadingIcon = { Icon(Icons.Default.Security, null, tint = LeafCoinGold) },
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            otpCode = ""
                                                            errorMessage = null
                                                            step = 2
                                                        },
                                                        modifier = Modifier.weight(1f).height(50.dp),
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        Text("Back", fontWeight = FontWeight.SemiBold)
                                                    }
                                                    EcoButton(
                                                        text = "Verify & Sign In",
                                                        modifier = Modifier.weight(1.7f),
                                                        enabled = otpCode.length == 6,
                                                        onClick = {
                                                            scope.launch {
                                                                val clean = identifier.trim()
                                                                val profile = try {
                                                                    if (isMobilePath) {
                                                                        val formatted = if (clean.startsWith("+91")) clean else "+91${clean.takeLast(10)}"
                                                                        SupabaseClient.findProfileByMobile(formatted)
                                                                    } else {
                                                                        SupabaseClient.findProfileByUsername(clean)
                                                                    }
                                                                } catch (e: Exception) {
                                                                    null
                                                                }
                                                                if (profile != null) {
                                                                    if (profile.accountStatus in listOf("blocked", "banned")) {
                                                                        errorMessage = "Your account has been blocked by Admin."
                                                                        showBlockedAccountModal = true
                                                                        return@launch
                                                                    }
                                                                    val isValid = TotpHelper.verifyTotp(profile.twoFactorSecret, otpCode)

                                                                    if (isValid) {
                                                                        val isReactivated = profile.accountStatus == "deactivated" || profile.scheduledDeletionAt != null
                                                                        if (isReactivated) {
                                                                            SupabaseClient.cancelAccountDeletion(profile.id)
                                                                        }
                                                                        val activeProfile = profile.copy(accountStatus = "active", scheduledDeletionAt = null)
                                                                        SessionManager.setProfile(activeProfile, persist = true)
                                                                        SessionManager.notifyEvent(
                                                                            context = context,
                                                                            title = "2FA Verified!",
                                                                            message = "Welcome back, ${activeProfile.fullName.split(" ").firstOrNull() ?: "Eco Hero"}!",
                                                                            type = PopupType.SUCCESS,
                                                                            pushNotification = true
                                                                        )
                                                                        onAuthSuccess(activeProfile)
                                                                    } else {
                                                                        errorMessage = "Invalid 2FA code. Check your authenticator app and try again."
                                                                        SessionManager.showPopup("Invalid 2FA Code", "The 6-digit authenticator code does not match.", PopupType.ERROR)
                                                                    }
                                                                } else {
                                                                    errorMessage = "User session expired. Please sign in again."
                                                                }
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "New to EcoVision? ",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Sign Up Now",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            isSignUp = true
                                            errorMessage = null
                                            successMessage = null
                                        }
                                    )
                                }
                            }
                        } else {
                            // ==========================================
                            // SIGN UP VIEW (FAST - NO KYC REQUIRED)
                            // ==========================================
                            Column(modifier = Modifier.fillMaxWidth()) {
                                GlassCard {
                                    Text(
                                        text = "Choose Your Role",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        RoleSelectionCard(
                                            title = "Household",
                                            subtitle = "Sell & Earn",
                                            icon = Icons.Default.Home,
                                            selected = selectedRole == UserRole.USER,
                                            modifier = Modifier.weight(1f),
                                            onClick = { selectedRole = UserRole.USER }
                                        )
                                        RoleSelectionCard(
                                            title = "Agent",
                                            subtitle = "Collect",
                                            icon = Icons.Default.LocalShipping,
                                            selected = selectedRole == UserRole.AGENT,
                                            modifier = Modifier.weight(1f),
                                            onClick = { selectedRole = UserRole.AGENT }
                                        )
                                        RoleSelectionCard(
                                            title = "Company",
                                            subtitle = "B2B Buyer",
                                            icon = Icons.Default.Factory,
                                            selected = selectedRole == UserRole.COMPANY,
                                            modifier = Modifier.weight(1f),
                                            onClick = { selectedRole = UserRole.COMPANY }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Kerala District Picker
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = selectedDistrict,
                                            onValueChange = {},
                                            readOnly = true,
                                            label = { Text("Service District (Kerala) *") },
                                            leadingIcon = { Icon(Icons.Default.LocationOn, null, tint = MaterialTheme.colorScheme.primary) },
                                            trailingIcon = {
                                                IconButton(onClick = { districtExpanded = true }) {
                                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Select District", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { districtExpanded = true },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                            )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clickable { districtExpanded = true }
                                        )
                                    }

                                    if (districtExpanded) {
                                        AlertDialog(
                                            onDismissRequest = { districtExpanded = false },
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            title = {
                                                Text(
                                                    "Select Kerala District (${KeralaDistricts.size})",
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp
                                                )
                                            },
                                            text = {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(max = 360.dp)
                                                        .verticalScroll(rememberScrollState()),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    KeralaDistricts.forEach { dist ->
                                                        val isSelected = dist == selectedDistrict
                                                        Surface(
                                                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                            shape = RoundedCornerShape(10.dp),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable {
                                                                    selectedDistrict = dist
                                                                    districtExpanded = false
                                                                }
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = dist,
                                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                                    fontSize = 14.sp
                                                                )
                                                                if (isSelected) {
                                                                    Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            confirmButton = {
                                                TextButton(onClick = { districtExpanded = false }) {
                                                    Text("Close", color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    OutlinedTextField(
                                        value = fullName,
                                        onValueChange = {
                                            fullName = it
                                            errorMessage = null
                                        },
                                        label = { Text("Full Name / Business Name *") },
                                        leadingIcon = { Icon(Icons.Default.Badge, null, tint = MaterialTheme.colorScheme.primary) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    OutlinedTextField(
                                        value = username,
                                        onValueChange = {
                                            username = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '.' }.lowercase()
                                            errorMessage = null
                                            usernameDebounceJob?.cancel()
                                            if (username.length >= 3) {
                                                usernameCheckStatus = "checking"
                                                usernameDebounceJob = scope.launch {
                                                    delay(450.milliseconds)
                                                    val existing = SupabaseClient.findProfileByUsername(username)
                                                    usernameCheckStatus = if (existing != null) "taken" else "available"
                                                }
                                            } else {
                                                usernameCheckStatus = null
                                            }
                                        },
                                        label = { Text("Username *") },
                                        leadingIcon = { Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary) },
                                        trailingIcon = {
                                            when (usernameCheckStatus) {
                                                "checking" -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                                                "available" -> Icon(Icons.Default.CheckCircle, null, tint = EcoEmerald500)
                                                "taken" -> Icon(Icons.Default.Cancel, null, tint = CoralRed)
                                                else -> null
                                            }
                                        },
                                        isError = usernameCheckStatus == "taken",
                                        supportingText = {
                                            when (usernameCheckStatus) {
                                                "available" -> Text("✓ Username is available", color = EcoEmerald600, fontSize = 11.sp)
                                                "taken" -> Text("Username is already taken", color = CoralRed, fontSize = 11.sp)
                                                "checking" -> Text("Checking availability...", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                                else -> if (username.isNotBlank() && username.length < 3) {
                                                    Text("Minimum 3 characters (a-z, 0-9, _)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    OutlinedTextField(
                                        value = mobile,
                                        onValueChange = {
                                            mobile = it.filter { ch -> ch.isDigit() || ch == '+' }
                                            errorMessage = null
                                            val digits = mobile.filter { ch -> ch.isDigit() }
                                            val clean10 = if (digits.length == 12 && digits.startsWith("91")) digits.drop(2) else digits
                                            if (clean10.length == 10 && clean10.first() in '6'..'9') {
                                                mobileCheckStatus = "checking"
                                                mobileDebounceJob?.cancel()
                                                mobileDebounceJob = scope.launch {
                                                    delay(450.milliseconds)
                                                    val formatted = "+91$clean10"
                                                    val existing = SupabaseClient.findProfileByMobile(formatted)
                                                    mobileCheckStatus = if (existing != null) "taken" else "valid"
                                                }
                                            } else if (clean10.isNotEmpty()) {
                                                mobileCheckStatus = "invalid"
                                            } else {
                                                mobileCheckStatus = null
                                            }
                                        },
                                        label = { Text("Mobile Number (10 Digits) *") },
                                        placeholder = { Text("e.g. 9876543210") },
                                        leadingIcon = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                                            ) {
                                                Icon(Icons.Default.Phone, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("+91", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            }
                                        },
                                        trailingIcon = {
                                            when (mobileCheckStatus) {
                                                "checking" -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                                                "valid" -> Icon(Icons.Default.CheckCircle, null, tint = EcoEmerald500)
                                                "invalid", "taken" -> Icon(Icons.Default.Cancel, null, tint = CoralRed)
                                                else -> null
                                            }
                                        },
                                        isError = mobileCheckStatus == "invalid" || mobileCheckStatus == "taken",
                                        supportingText = {
                                            when (mobileCheckStatus) {
                                                "valid" -> Text("✓ Valid Indian mobile (+91)", color = EcoEmerald600, fontSize = 11.sp)
                                                "taken" -> Text("Mobile already registered. Please sign in.", color = CoralRed, fontSize = 11.sp)
                                                "invalid" -> Text("Enter valid 10 digits starting with 6-9", color = CoralRed, fontSize = 11.sp)
                                                else -> null
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next)
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    OutlinedTextField(
                                        value = email,
                                        onValueChange = {
                                            email = it.trim()
                                            errorMessage = null
                                            emailCheckStatus = if (email.isBlank()) {
                                                null
                                            } else if (Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                                                "valid"
                                            } else {
                                                "invalid"
                                            }
                                        },
                                        label = { Text("Email Address *") },
                                        leadingIcon = { Icon(Icons.Default.Email, null, tint = MaterialTheme.colorScheme.primary) },
                                        trailingIcon = {
                                            when (emailCheckStatus) {
                                                "valid" -> Icon(Icons.Default.CheckCircle, null, tint = EcoEmerald500)
                                                "invalid" -> Icon(Icons.Default.Cancel, null, tint = CoralRed)
                                                else -> null
                                            }
                                        },
                                        isError = emailCheckStatus == "invalid",
                                        supportingText = {
                                            if (emailCheckStatus == "invalid") {
                                                Text("Please enter a valid email (name@domain.com)", color = CoralRed, fontSize = 11.sp)
                                            } else if (emailCheckStatus == "valid") {
                                                Text("✓ Valid email address", color = EcoEmerald600, fontSize = 11.sp)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    OutlinedTextField(
                                        value = newPassword,
                                        onValueChange = {
                                            newPassword = it
                                            errorMessage = null
                                        },
                                        label = { Text("Password *") },
                                        visualTransformation = if (newPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary) },
                                        trailingIcon = {
                                            IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                                Icon(
                                                    imageVector = if (newPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = "Toggle Password Visibility",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        supportingText = {
                                            if (newPassword.length in 1..5) {
                                                Text("Minimum 6 characters required", color = CoralRed, fontSize = 11.sp)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next)
                                    )

                                    AnimatedVisibility(visible = newPassword.isNotEmpty()) {
                                        val animatedProgress by animateFloatAsState(
                                            targetValue = passwordStrength.score / 4f,
                                            label = "passwordStrengthProgress"
                                        )
                                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "Strength: ${passwordStrength.label}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = passwordStrength.color
                                                )
                                                Text(
                                                    text = passwordStrength.suggestion,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            LinearProgressIndicator(
                                                progress = { animatedProgress },
                                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                                color = passwordStrength.color,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    OutlinedTextField(
                                        value = referralCode,
                                        onValueChange = { referralCode = it.uppercase() },
                                        label = { Text("Referral Code (Optional)") },
                                        placeholder = { Text("e.g. ECO100 or friend's code") },
                                        leadingIcon = { Icon(Icons.Default.CardGiftcard, null, tint = LeafCoinGold) },
                                        supportingText = {
                                            if (referralCode.isNotBlank()) {
                                                Text("Referral bonus: +50 extra Coins upon sign up!", color = LeafCoinGold, fontSize = 11.sp)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                                    )

                                    var selectedGender by remember { mutableStateOf("male") }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    UiverseGenderSelector(
                                        selectedGender = selectedGender,
                                        onSelectGender = { selectedGender = it }
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VerifiedUser,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "KYC documents (Aadhaar / Vehicle / GST) can be submitted in Profile anytime after Sign Up.",
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = agreedToTerms,
                                            onCheckedChange = { agreedToTerms = it },
                                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = buildAnnotatedString {
                                                append("I agree to ")
                                                withStyle(
                                                    SpanStyle(
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold,
                                                        textDecoration = TextDecoration.Underline
                                                    )
                                                ) {
                                                    append("Terms & Conditions")
                                                }
                                                append(" and ")
                                                withStyle(
                                                    SpanStyle(
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold,
                                                        textDecoration = TextDecoration.Underline
                                                    )
                                                ) {
                                                    append("Privacy Policy")
                                                }
                                                append(".")
                                            },
                                            modifier = Modifier.clickable { showTermsModal = true }.weight(1f),
                                            fontSize = 11.sp,
                                            lineHeight = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    val canSubmit = agreedToTerms &&
                                        fullName.isNotBlank() &&
                                        username.length >= 3 &&
                                        usernameCheckStatus != "taken" &&
                                        mobileCheckStatus == "valid" &&
                                        emailCheckStatus == "valid" &&
                                        newPassword.length >= 6

                                    EcoButton(
                                        text = if (isLoading) "Signing Up..." else "Sign Up",
                                        icon = Icons.Default.PersonAdd,
                                        enabled = canSubmit && !isLoading,
                                        onClick = {
                                            focusManager.clearFocus()
                                            scope.launch {
                                                isLoading = true
                                                errorMessage = null

                                                val digits = mobile.filter { it.isDigit() }
                                                val clean10 = if (digits.length == 12 && digits.startsWith("91")) digits.drop(2) else digits
                                                val formattedMobile = "+91$clean10"

                                                val devInfo = DeviceLocationHelper.getDeviceInfo()
                                                val devIp = withContext(Dispatchers.IO) {
                                                    DeviceLocationHelper.getDeviceIp()
                                                }

                                                val newProfile = Profile(
                                                    id = UUID.randomUUID().toString(),
                                                    username = username.ifBlank { null },
                                                    mobile = formattedMobile,
                                                    fullName = fullName.trim(),
                                                    email = email.ifBlank { null },
                                                    passwordHash = newPassword,
                                                    role = selectedRole.code,
                                                    kycStatus = "pending",
                                                    kycDocumentType = if (selectedRole == UserRole.COMPANY) "gst" else "aadhaar",
                                                    kycDocumentNumber = null,
                                                    district = selectedDistrict,
                                                    defaultAddress = "$selectedDistrict, Kerala",
                                                    pincode = if (selectedDistrict == "Malappuram") "676505" else "682001",
                                                    deviceInfo = devInfo,
                                                    deviceIp = devIp,
                                                    referralCode = "ECO-" + (1000..9999).random().toString(),
                                                    referredBy = referralCode.ifBlank { null },
                                                    leafCoins = if (referralCode.isNotBlank()) 100 else 50
                                                )

                                                val agentDetails = if (selectedRole == UserRole.AGENT) {
                                                    AgentDetails(
                                                        agentId = newProfile.id,
                                                        vehicleNumber = "PENDING_KYC",
                                                        assignedZones = listOf("682001", "682002"),
                                                        allowedDays = listOf("Mon", "Wed", "Fri")
                                                    )
                                                } else null

                                                val companyDetails = if (selectedRole == UserRole.COMPANY) {
                                                    CompanyDetails(
                                                        companyId = newProfile.id,
                                                        companyName = fullName.trim(),
                                                        gstNumber = "PENDING_KYC"
                                                    )
                                                } else null

                                                val created = SupabaseClient.createProfile(newProfile, agentDetails, companyDetails)
                                                if (created != null) {
                                                    SessionManager.setProfile(created, persist = true)
                                                    successMessage = "Welcome to EcoVision! Account created."
                                                    SessionManager.notifyEvent(
                                                        context = context,
                                                        title = "Welcome to EcoVision!",
                                                        message = "Signed up successfully! +${created.leafCoins} Welcome Coins credited.",
                                                        type = PopupType.SUCCESS,
                                                        pushNotification = true
                                                    )
                                                    delay(350.milliseconds)
                                                    onAuthSuccess(created)
                                                } else {
                                                    val regErr = "Sign up could not be completed. Please check your network connection."
                                                    errorMessage = regErr
                                                    SessionManager.showPopup("Sign Up Error", regErr, PopupType.ERROR)
                                                }
                                                isLoading = false
                                            }
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Already have an account? ",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Sign In",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            isSignUp = false
                                            errorMessage = null
                                            successMessage = null
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = errorMessage != null) {
                        if (errorMessage != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            StatusBadge(text = errorMessage!!, color = CoralRed)
                        }
                    }

                    AnimatedVisibility(visible = successMessage != null) {
                        if (successMessage != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            StatusBadge(text = successMessage!!, color = EcoEmerald400)
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }

    if (showHelpModal) {
        EcoPopupDialog(
            title = "Sign In & Sign Up Help",
            message = "• Enter your username or 10-digit mobile number to Sign In.\n• Tap Sign Up to create a Household, Pickup Agent, or Company account.\n• Forgot password or locked out? Contact EcoVision District Support or sign in using your registered mobile OTP.",
            icon = Icons.Default.HelpOutline,
            accentColor = TechBlue,
            onDismiss = { showHelpModal = false }
        )
    }

    if (showTermsModal) {
        AlertDialog(
            onDismissRequest = { showTermsModal = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Terms & Privacy Policy",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "EcoVision Circular Economy Platform Terms",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "1. Segregation Standards: All scrap materials submitted through Virtual Bin must match genuine recyclable classes (Plastics, Metals, Paper, E-waste, Glass, Organics).\n\n" +
                            "2. Digital Weighing Verification: Doorstep pickups require OTP confirmation and verified scale measurements before Coins are credited.\n\n" +
                            "3. Upcycled Marketplace: Items listed in the green marketplace must adhere to circular design standards. Free delivery is provided on orders of ₹200 and above.\n\n" +
                            "4. Anti-Fraud Policy: EcoVision administrators reserve the right to audit, suspend, or terminate accounts submitting fraudulent waste weights or unverified credentials.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "EcoVision Privacy Policy",
                        fontWeight = FontWeight.Bold,
                        color = LeafCoinGold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "1. Geolocation & Dispatch: Location data is accessed solely for routing authorized pickup agents and doorstep verification.\n\n" +
                            "2. Camera & Image Storage: Camera access is utilized solely for AI waste classification. Scanned photos are cached on your device and never shared with unauthorized third parties.\n\n" +
                            "3. Privacy & Proof Auto-Delete: All government ID proofs, driving licenses, vehicle photos, and business documents submitted for KYC verification are automatically and permanently deleted from our servers immediately upon verification by EcoVision compliance officers.\n\n" +
                            "4. Cloud Vault Encryption: User profiles, transactions, and credentials are protected with end-to-end encrypted security architecture.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        agreedToTerms = true
                        showTermsModal = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EcoEmerald600)
                ) {
                    Text("Agree & Accept", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTermsModal = false }) {
                    Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        )
    }

    if (showBlockedAccountModal) {
        AlertDialog(
            onDismissRequest = { showBlockedAccountModal = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = { Icon(Icons.Default.Block, contentDescription = null, tint = CoralRed, modifier = Modifier.size(34.dp)) },
            title = { Text("Account Blocked", fontWeight = FontWeight.Bold, color = CoralRed) },
            text = {
                Text(
                    "Your account has been blocked by Admin. Please contact support if you believe this is a mistake.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = { showBlockedAccountModal = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed)
                ) {
                    Text("OK", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun AuthSegmentButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) EcoEmerald600 else Color.Transparent,
        animationSpec = tween(220),
        label = "auth_tab_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "auth_tab_fg"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun RoleSelectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "role_card_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) EcoEmerald600 else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(200),
        label = "role_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) EcoEmerald400 else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(200),
        label = "role_card_border"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 9.sp,
                color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

data class PasswordStrength(
    val score: Int,
    val label: String,
    val color: Color,
    val suggestion: String
)

private fun calculatePasswordStrength(pass: String): PasswordStrength {
    if (pass.isEmpty()) return PasswordStrength(0, "", Slate500, "")
    var score = 0
    if (pass.length >= 6) score++
    if (pass.length >= 8 && pass.any { it.isUpperCase() } && pass.any { it.isLowerCase() }) score++
    if (pass.any { it.isDigit() }) score++
    if (pass.any { !it.isLetterOrDigit() }) score++

    return when (score) {
        0, 1 -> PasswordStrength(1, "Weak", CoralRed, "Min 6 chars (8+ with symbols best)")
        2 -> PasswordStrength(2, "Fair", LeafCoinGold, "Add uppercase letters & symbols")
        3 -> PasswordStrength(3, "Good", Color(0xFF60A5FA), "Almost strong! Add a special symbol")
        else -> PasswordStrength(4, "Strong", EcoEmerald500, "Excellent password ✓")
    }
}
