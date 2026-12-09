package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.core.BiometricAuthResult
import com.example.core.BiometricPromptAuthenticator
import com.example.core.BiometricPromptSession
import com.example.core.PersianCurrencyEngine
import com.example.core.PinLockoutState
import com.example.core.SecurityVaultEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SecurityLockOverlay(
    pinLength: Int,
    hasPinConfigured: Boolean,
    biometricEnabled: Boolean,
    failedAttempts: Int,
    lockoutUntilEpochMs: Long,
    recoveryQuestion: String,
    hasRecoveryConfigured: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlock: () -> Unit,
    onVerifyRecoveryAnswer: (String) -> Boolean
) {
    // Intercept hardware/gesture Back so users cannot dismiss the lock screen without authenticating.
    BackHandler(enabled = true) {}

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showRecoveryModal by remember { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }
    var activeBiometricSession by remember { mutableStateOf<BiometricPromptSession?>(null) }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var biometricCapability by remember(context) {
        mutableStateOf(BiometricPromptAuthenticator.queryCapabilityInfo(context))
    }
    val biometricHardwareStatus = biometricCapability.status

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricCapability = BiometricPromptAuthenticator.queryCapabilityInfo(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val lockoutState = remember(failedAttempts, lockoutUntilEpochMs) {
        PinLockoutState(
            failedAttempts = failedAttempts,
            lockoutUntilEpochMs = lockoutUntilEpochMs
        )
    }

    // Live 1-second countdown ticker while brute-force cooldown is active.
    LaunchedEffect(lockoutUntilEpochMs) {
        nowEpochMs = System.currentTimeMillis()
        while (nowEpochMs < lockoutUntilEpochMs) {
            delay(1000L)
            nowEpochMs = System.currentTimeMillis()
        }
    }

    val remainingLockoutSeconds = SecurityVaultEngine.getRemainingLockoutSeconds(lockoutState, nowEpochMs)
    val isLockedOut = remainingLockoutSeconds > 0

    DisposableEffect(Unit) {
        onDispose {
            activeBiometricSession?.cancel()
            activeBiometricSession = null
        }
    }

    fun triggerNativeBiometricPrompt() {
        errorMessage = null
        activeBiometricSession?.cancel()
        activeBiometricSession = BiometricPromptAuthenticator.authenticateWithBiometricPrompt(
            context = context,
            allowDeviceCredentialFallback = !hasPinConfigured,
            onResult = { result ->
                activeBiometricSession = null
                when (result) {
                    is BiometricAuthResult.Success -> {
                        onBiometricUnlock()
                    }
                    is BiometricAuthResult.Unavailable -> {
                        errorMessage = result.reasonFa
                    }
                    is BiometricAuthResult.CancelledOrFailed -> {
                        errorMessage = result.errorMessageFa
                    }
                }
            }
        )
    }

    LaunchedEffect(biometricEnabled, hasPinConfigured, biometricHardwareStatus) {
        if (biometricEnabled && (biometricHardwareStatus.isReadyToAuthenticate || (!hasPinConfigured && biometricCapability.hasDeviceCredential))) {
            triggerNativeBiometricPrompt()
        }
    }

    val animationController = com.example.ui.animation.LocalAnimationController.current
    val shakeOffset = remember(animationController) {
        animationController.acquireFloatChannel(
            channelKey = "security_pin_shake",
            initialValue = 0f
        )
    }
    val scope = rememberCoroutineScope()

    fun handleDigitPress(digit: String) {
        if (!hasPinConfigured || isLockedOut) return
        if (enteredPin.length < pinLength) {
            val next = enteredPin + digit
            enteredPin = next
            errorMessage = null
            if (next.length == pinLength) {
                val ok = onVerifyPin(next)
                if (!ok) {
                    nowEpochMs = System.currentTimeMillis()
                    errorMessage = "رمز پین واردشده نادرست است. دوباره تلاش کنید."
                    enteredPin = ""
                    scope.launch {
                        animationController.animateFloat(
                            animatable = shakeOffset,
                            targetValue = 0f,
                            priority = com.example.ui.animation.AnimationPriority.PRIMARY,
                            springSpec = animationController.floatSpringSpec,
                            snapFrom = -22f
                        )
                    }
                }
            }
        }
    }

    val ext = LocalTarazinoColors.current
    val primaryAccent = MaterialTheme.colorScheme.primary
    val lockOnSurface = MaterialTheme.colorScheme.onSurface
    val lockOnMuted = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxSize()
            .tarazinoAmbientBackdrop(
                backgroundColor = ext.lockBackdropStart,
                auroraPrimary = ext.auroraPrimary.copy(alpha = 0.28f),
                auroraSecondary = ext.auroraSecondary.copy(alpha = 0.22f)
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("security_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            // Concentric Halo Vault Emblem Shield
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                (if (isLockedOut) ext.danger else primaryAccent).copy(alpha = 0.26f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    (if (isLockedOut) ext.danger else primaryAccent).copy(alpha = 0.22f),
                                    (if (isLockedOut) ext.danger else primaryAccent).copy(alpha = 0.08f)
                                )
                            )
                        )
                        .border(
                            1.5.dp,
                            (if (isLockedOut) ext.danger else primaryAccent).copy(alpha = 0.65f),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (biometricEnabled && !hasPinConfigured) Icons.Default.Fingerprint else Icons.Default.Lock,
                        contentDescription = "قفل خزانه امنیتی ترازینو",
                        tint = if (isLockedOut) ext.danger else primaryAccent,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            TarazinoAutoSizeText(
                text = "خزانه امنیتی ترازینو قفل است",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = lockOnSurface,
                maxLines = 1,
                minFontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            TarazinoAutoSizeText(
                text = if (hasPinConfigured) {
                    "لطفاً رمز پین ${PersianCurrencyEngine.toPersianDigits(pinLength.toString())} رقمی یا اثر انگشت خود را تایید نمایید"
                } else {
                    "برای دسترسی به اطلاعات مالی آفلاین، هویت بیومتریک دستگاه را تایید کنید"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = lockOnMuted,
                maxLines = 2,
                minFontSize = 10.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            // Brute-force Cooldown Banner
            if (isLockedOut) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.danger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("security_lockout_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "محدودیت زمانی تلاش ناموفق",
                            tint = ext.danger,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تلاش ناموفق بیش از حد — لطفاً ${PersianCurrencyEngine.toPersianDigits(remainingLockoutSeconds.toString())} ثانیه صبر کنید",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = ext.danger,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (hasPinConfigured) {
                Spacer(modifier = Modifier.height(22.dp))

                // Spring-Animated PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(24.dp)
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                ) {
                    for (i in 0 until pinLength) {
                        val filled = i < enteredPin.length
                        val dotScaleAnim = rememberSpringFloatAnimatable(
                            targetValue = if (filled) 1.26f else 1f,
                            initialValue = 1f,
                            springSpec = TarazinoMotionSpecs.fluidBouncySpring()
                        )
                        val dotColor = rememberSpringColorAnimatable(
                            targetColor = if (filled) primaryAccent else MaterialTheme.colorScheme.surfaceVariant
                        ).value
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .graphicsLayer {
                                    val s = dotScaleAnim.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(
                                    width = 1.5.dp,
                                    color = if (filled) primaryAccent else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                if (errorMessage != null && !isLockedOut) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val attemptsNote = if (failedAttempts > 0 && failedAttempts < SecurityVaultEngine.MAX_ATTEMPTS_BEFORE_LOCKOUT) {
                        val rem = SecurityVaultEngine.MAX_ATTEMPTS_BEFORE_LOCKOUT - failedAttempts
                        " (${PersianCurrencyEngine.toPersianDigits(rem.toString())} تلاش باقی‌مانده تا قفل موقت)"
                    } else {
                        ""
                    }
                    TarazinoStatusPill(
                        text = errorMessage!! + attemptsNote,
                        accentColor = ext.danger
                    )
                } else {
                    Spacer(modifier = Modifier.height(28.dp))
                }

                // Glassmorphic Persian Keypad (1..9, Biometric/0/Backspace)
                val rows = listOf(
                    listOf("۱" to "1", "۲" to "2", "۳" to "3"),
                    listOf("۴" to "4", "۵" to "5", "۶" to "6"),
                    listOf("۷" to "7", "۸" to "8", "۹" to "9")
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.alpha(if (isLockedOut) 0.42f else 1f)
                ) {
                    rows.forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            rowItems.forEach { (faDigit, enDigit) ->
                                KeypadCircleButton(
                                    label = faDigit,
                                    enabled = !isLockedOut,
                                    testTagName = "keypad_digit_$enDigit",
                                    onClick = { handleDigitPress(enDigit) }
                                )
                            }
                        }
                    }

                    // Bottom Row: Biometric | 0 | Backspace
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        val bioClickable = biometricEnabled && biometricHardwareStatus.isReadyToAuthenticate
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(66.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(
                                    if (bioClickable) primaryAccent.copy(alpha = 0.18f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                                .border(
                                    1.dp,
                                    if (bioClickable) primaryAccent.copy(alpha = 0.5f)
                                    else ext.cardBorderTop,
                                    CircleShape
                                )
                                .clickable(enabled = biometricEnabled) {
                                    triggerNativeBiometricPrompt()
                                }
                                .testTag("biometric_keypad_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "ورود بیومتریک اثر انگشت",
                                tint = if (bioClickable) primaryAccent else lockOnMuted.copy(alpha = 0.55f),
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        KeypadCircleButton(
                            label = "۰",
                            enabled = !isLockedOut,
                            testTagName = "keypad_digit_0",
                            onClick = { handleDigitPress("0") }
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(66.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(
                                    if (ext.isDark) Color.White.copy(alpha = 0.08f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(1.dp, ext.cardBorderTop, CircleShape)
                                .clickable(enabled = !isLockedOut) {
                                    if (enteredPin.isNotEmpty()) {
                                        enteredPin = enteredPin.dropLast(1)
                                    }
                                }
                                .testTag("keypad_backspace_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "پاک کردن رقم آخر",
                                tint = lockOnSurface,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            } else {
                // Biometric-only lock view (no app PIN configured)
                Spacer(modifier = Modifier.height(28.dp))
                Surface(
                    shape = CircleShape,
                    color = primaryAccent.copy(alpha = 0.15f),
                    border = BorderStroke(2.dp, primaryAccent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .size(104.dp)
                        .minimumInteractiveComponentSize()
                        .tarazinoPressScale(
                            scaleDown = 0.92f,
                            onClick = { triggerNativeBiometricPrompt() }
                        )
                        .testTag("biometric_only_unlock_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = "احراز هویت بیومتریک برای بازگشایی قفل",
                            tint = primaryAccent,
                            modifier = Modifier.size(50.dp)
                        )
                    }
                }
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    TarazinoStatusPill(
                        text = errorMessage!!,
                        accentColor = ext.danger
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (biometricEnabled) {
                OutlinedButton(
                    onClick = { triggerNativeBiometricPrompt() },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("biometric_prompt_unlock_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = primaryAccent
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    TarazinoAutoSizeText(
                        text = "بازگشایی با اثر انگشت یا تشخیص چهره",
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryAccent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        minFontSize = 9.5.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TarazinoStatusPill(
                    text = if (biometricCapability.hasStrongBiometric) {
                        "${biometricCapability.supportedModalitiesLabelFa} • کلید سخت‌افزاری Keystore"
                    } else {
                        "${biometricHardwareStatus.statusBadgeFa} • ${biometricCapability.supportedModalitiesLabelFa}"
                    },
                    accentColor = if (biometricHardwareStatus.isReadyToAuthenticate) ext.positive else MaterialTheme.colorScheme.secondary
                )
            }

            if (hasRecoveryConfigured) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = { showRecoveryModal = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("security_recovery_btn")
                ) {
                    TarazinoAutoSizeText(
                        text = "رمز پین را فراموش کرده‌اید؟ بازیابی با سوال امنیتی",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.warning,
                        maxLines = 1,
                        minFontSize = 9.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showRecoveryModal) {
        TarazinoRtlDialog(
            onDismissRequest = { showRecoveryModal = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            TarazinoGlassCard(
                cornerRadius = 26.dp,
                accentBorderColor = ext.warning,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 420.dp)
                    .imePadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp)
                ) {
                    TarazinoAutoSizeText(
                        text = "بازیابی امنیتی رمز عبور",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        minFontSize = 11.5.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = recoveryQuestion,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = recoveryInput,
                        onValueChange = { recoveryInput = it },
                        label = { Text("پاسخ سوال امنیتی", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_recovery_answer_input")
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showRecoveryModal = false },
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.weight(0.8f)
                        ) {
                            TarazinoAutoSizeText(
                                text = "انصراف",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                minFontSize = 9.5.sp
                            )
                        }
                        Button(
                            onClick = {
                                if (onVerifyRecoveryAnswer(recoveryInput)) {
                                    recoveryInput = ""
                                    showRecoveryModal = false
                                } else {
                                    errorMessage = "پاسخ سوال امنیتی صحیح نیست."
                                    showRecoveryModal = false
                                }
                            },
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("security_recovery_submit_btn")
                        ) {
                            TarazinoAutoSizeText(
                                text = "بازگشایی قفل",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                minFontSize = 9.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadCircleButton(
    label: String,
    enabled: Boolean,
    testTagName: String,
    onClick: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(66.dp)
            .minimumInteractiveComponentSize()
            .then(
                if (enabled) {
                    Modifier.tarazinoPressScale(scaleDown = 0.88f, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(
                if (ext.isDark) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                        )
                    )
                }
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(ext.cardBorderTop, ext.cardBorderBottom)
                ),
                shape = CircleShape
            )
            .testTag(testTagName)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
