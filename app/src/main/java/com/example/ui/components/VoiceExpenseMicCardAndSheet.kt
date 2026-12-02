package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.ParsedVoiceExpenseResult
import com.example.domain.VoiceExpenseAiParserEngine
import com.example.domain.VoiceExpenseAutoSavedRecord
import com.example.domain.VoiceExpenseUiState
import com.example.ui.theme.LocalTarazinoColors

enum class VoiceRecognitionLocale(val code: String, val labelFa: String) {
    PERSIAN("fa-IR", "فارسی (fa-IR)"),
    ENGLISH("en-US", "English (en-US)")
}

/**
 * Interactive Voice Expense Microphone Card + Firebase AI Logic (Gemini) Parser.
 * Allows users to tap the microphone to speak expenses (e.g., "Spent 500k on food"
 * or "۵۰۰ هزار تومان برای خوراک خرج کردم"), parses the amount and category via
 * Gemini structured JSON, and persists the expense directly into the Room database.
 */
@Composable
fun VoiceExpenseMicrophoneCard(
    yearMonthJalali: String,
    monthTitleFa: String,
    currencyUnit: CurrencyUnit,
    onParseAndAutoSaveVoiceExpense: (
        transcript: String,
        yearMonthJalali: String,
        onSaved: (VoiceExpenseAutoSavedRecord) -> Unit,
        onInvalidAmount: (ParsedVoiceExpenseResult) -> Unit
    ) -> Unit,
    voiceUiState: VoiceExpenseUiState = VoiceExpenseUiState.Idle,
    onResetVoiceState: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    var showVoiceModal by remember { mutableStateOf(false) }
    var lastSavedRecord by remember { mutableStateOf<VoiceExpenseAutoSavedRecord?>(null) }

    TarazinoGlassCard(
        cornerRadius = 22.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_expense_mic_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        ext.positive.copy(alpha = 0.25f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                    )
                                )
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "ثبت صوتی هزینه با میکروفون",
                            tint = ext.positive,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ثبت صوتی هزینه با هوش مصنوعی",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "بگویید: «Spent 500k on food» یا «۵۰۰ هزار تومان خوراک»",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = { showVoiceModal = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.positive,
                        contentColor = ext.onPositive
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_voice_expense_modal_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "شروع ضبط صوتی",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "گفتن هزینه",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Quick 1-Tap Voice Phrase Chips for instant verification and hands-free simulation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceExpenseAiParserEngine.samplePhrases.take(4).forEach { sample ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            0.8.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onParseAndAutoSaveVoiceExpense(
                                    sample.transcript,
                                    yearMonthJalali,
                                    { record -> lastSavedRecord = record },
                                    {}
                                )
                            }
                            .testTag("voice_quick_chip_${sample.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = ext.positive,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = sample.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Live AI Parsing / Error / Saved Status Banners on Card
            AnimatedVisibility(visible = voiceUiState is VoiceExpenseUiState.Parsing) {
                val parsing = voiceUiState as? VoiceExpenseUiState.Parsing
                if (parsing != null) {
                    VoiceAiParsingBanner(transcript = parsing.transcript)
                }
            }

            AnimatedVisibility(visible = voiceUiState is VoiceExpenseUiState.Error) {
                val err = voiceUiState as? VoiceExpenseUiState.Error
                if (err != null) {
                    VoiceAiErrorBanner(
                        messageFa = err.messageFa,
                        canRetry = err.lastTranscript.isNotBlank(),
                        onRetry = {
                            onParseAndAutoSaveVoiceExpense(
                                err.lastTranscript,
                                yearMonthJalali,
                                { rec -> lastSavedRecord = rec },
                                {}
                            )
                        },
                        onDismiss = onResetVoiceState
                    )
                }
            }

            // Latest Auto-Saved Voice Expense Summary Banner
            val effectiveSavedRecord = (voiceUiState as? VoiceExpenseUiState.Saved)?.record ?: lastSavedRecord
            AnimatedVisibility(visible = effectiveSavedRecord != null && voiceUiState !is VoiceExpenseUiState.Parsing) {
                effectiveSavedRecord?.let { record ->
                    VoiceExpenseSavedResultSummaryBox(
                        record = record,
                        currencyUnit = currencyUnit,
                        onDismiss = {
                            lastSavedRecord = null
                            onResetVoiceState()
                        }
                    )
                }
            }
        }
    }

    if (showVoiceModal) {
        VoiceExpenseMicrophoneDialog(
            yearMonthJalali = yearMonthJalali,
            monthTitleFa = monthTitleFa,
            currencyUnit = currencyUnit,
            voiceUiState = voiceUiState,
            onResetVoiceState = onResetVoiceState,
            onDismiss = { showVoiceModal = false },
            onParseAndAutoSave = { transcript, onSaved, onInvalid ->
                onParseAndAutoSaveVoiceExpense(
                    transcript,
                    yearMonthJalali,
                    { record ->
                        lastSavedRecord = record
                        onSaved(record)
                    },
                    onInvalid
                )
            }
        )
    }
}

@Composable
private fun VoiceAiParsingBanner(transcript: String) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_ai_parsing_indicator")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                strokeWidth = 2.5.dp,
                color = ext.positive,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "در حال تحلیل گفتار با هوش مصنوعی Gemini...",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (transcript.isNotBlank()) {
                    Text(
                        text = "«$transcript»",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceAiErrorBanner(
    messageFa: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ext.danger.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.40f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_ai_error_box")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "خطا در تحلیل صوتی",
                    tint = ext.danger,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = messageFa,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "بستن خطا",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            if (canRetry) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_ai_retry_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = ext.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تلاش مجدد با هوش مصنوعی",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.danger
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceExpenseSavedResultSummaryBox(
    record: VoiceExpenseAutoSavedRecord,
    currencyUnit: CurrencyUnit,
    onDismiss: (() -> Unit)? = null
) {
    val ext = LocalTarazinoColors.current
    val catColor = Color(record.updatedCategory.colorHex)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ext.positive.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_expense_saved_result_box")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = ext.positive,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (record.wasNewCategoryCreated) {
                            "دسته «${record.updatedCategory.name}» ایجاد و هزینه در دیتابیس ثبت شد"
                        } else {
                            "هزینه صوتی به دسته «${record.updatedCategory.name}» در دیتابیس اضافه شد"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "بستن پیام",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(catColor.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = budgetCategoryIconVector(record.parsed.categoryIconKey),
                            contentDescription = null,
                            tint = catColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "عبارت: «${record.parsed.rawTranscript}»",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "+ " + PersianCurrencyEngine.formatAmount(record.parsed.amountToman, currencyUnit),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.positive
                )
            }

            if (record.parsed.aiReasoningFa.isNotBlank() || record.parsed.aiEngineLabelFa.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("voice_expense_ai_reasoning_row")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    val confidenceBadge = if (record.parsed.confidenceScorePercent > 0) {
                        " (${PersianCurrencyEngine.toPersianDigits(record.parsed.confidenceScorePercent.toString())}٪ اطمینان)"
                    } else {
                        ""
                    }
                    val detailText = if (record.parsed.aiReasoningFa.isNotBlank()) {
                        "${record.parsed.aiEngineLabelFa}$confidenceBadge: ${record.parsed.aiReasoningFa}"
                    } else {
                        "${record.parsed.aiEngineLabelFa}$confidenceBadge"
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (record.parsed.isPlaceholderAiResponse && record.parsed.firebaseRequiredNoticeFa.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("voice_expense_firebase_notice")
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = record.parsed.firebaseRequiredNoticeFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Full interactive Microphone + AI Expense Parser Dialog.
 * Handles runtime RECORD_AUDIO permission request, Android SpeechRecognizer lifecycle,
 * bilingual fa-IR / en-US speech capture, live partial transcript preview, and instant Room persistence.
 */
@Composable
fun VoiceExpenseMicrophoneDialog(
    yearMonthJalali: String,
    monthTitleFa: String,
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onParseAndAutoSave: (
        transcript: String,
        onSaved: (VoiceExpenseAutoSavedRecord) -> Unit,
        onInvalidAmount: (ParsedVoiceExpenseResult) -> Unit
    ) -> Unit,
    voiceUiState: VoiceExpenseUiState = VoiceExpenseUiState.Idle,
    onResetVoiceState: () -> Unit = {}
) {
    val context = LocalContext.current
    val ext = LocalTarazinoColors.current

    var selectedLocale by remember { mutableStateOf(VoiceRecognitionLocale.PERSIAN) }
    var transcriptInput by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var rmsDbLevel by remember { mutableFloatStateOf(0f) }
    var statusMessageFa by remember {
        mutableStateOf("روی دکمه میکروفون بزنید و مبلغ و دسته هزینه را بیان کنید.")
    }
    var permissionDeniedNotice by remember { mutableStateOf(false) }
    var savedRecord by remember { mutableStateOf<VoiceExpenseAutoSavedRecord?>(null) }

    val isParsingWithAi = voiceUiState is VoiceExpenseUiState.Parsing

    // Live instant local hint while user is speaking/typing before Gemini AI parses & saves
    val livePreviewParsed = remember(transcriptInput) {
        if (transcriptInput.isBlank()) null
        else VoiceExpenseAiParserEngine.parseSpokenTranscript(
            transcript = transcriptInput,
            isPlaceholderAiResponse = false
        )
    }

    val currentOnParseAndAutoSave by rememberUpdatedState(onParseAndAutoSave)

    // System SpeechRecognizer instance managed safely across Compose lifecycle
    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else {
            null
        }
    }

    // Fallback system recognizer intent launcher if direct SpeechRecognizer service is unavailable
    val fallbackSpeechIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull()?.trim().orEmpty()
        if (spoken.isNotEmpty()) {
            transcriptInput = spoken
            statusMessageFa = "گفتار دریافت شد و در حال ثبت خودکار در پایگاه داده است..."
            currentOnParseAndAutoSave(
                spoken,
                { rec ->
                    savedRecord = rec
                    statusMessageFa = "هزینه صوتی با موفقیت در دسته «${rec.updatedCategory.name}» ذخیره شد."
                },
                {
                    statusMessageFa = "مبلغ در گفتار تشخیص داده نشد. می‌توانید متن را ویرایش و ثبت کنید."
                }
            )
        } else {
            statusMessageFa = "صدایی دریافت نشد؛ می‌توانید دوباره تلاش کنید یا از نمونه‌ها استفاده نمایید."
        }
    }

    fun startSpeechCapture(locale: VoiceRecognitionLocale) {
        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.code)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.code)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "مبلغ و دسته هزینه را بگویید...")
        }

        if (speechRecognizer != null) {
            runCatching {
                isListening = true
                statusMessageFa = "در حال شنیدن صدای شما (${locale.labelFa})..."
                speechRecognizer.startListening(recognizerIntent)
            }.onFailure {
                isListening = false
                runCatching {
                    fallbackSpeechIntentLauncher.launch(recognizerIntent)
                }.onFailure {
                    statusMessageFa = "سرویس تشخیص گفتار در این دستگاه در دسترس نیست؛ متن را وارد یا از نمونه‌ها انتخاب کنید."
                }
            }
        } else {
            runCatching {
                isListening = true
                fallbackSpeechIntentLauncher.launch(recognizerIntent)
            }.onFailure {
                isListening = false
                statusMessageFa = "میکروفون یا سرویس تشخیص گفتار در دسترس نیست؛ می‌توانید عبارت را تایپ یا از چیپ‌های نمونه انتخاب کنید."
            }
        }
    }

    fun stopSpeechCapture() {
        runCatching { speechRecognizer?.stopListening() }
        isListening = false
    }

    DisposableEffect(speechRecognizer) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusMessageFa = "میکروفون آماده است؛ لطفاً هزینه را بیان کنید..."
            }

            override fun onBeginningOfSpeech() {
                isListening = true
                statusMessageFa = "در حال دریافت گفتار..."
            }

            override fun onRmsChanged(rmsdB: Float) {
                rmsDbLevel = rmsdB.coerceIn(0f, 12f)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                isListening = false
                rmsDbLevel = 0f
                statusMessageFa = "در حال استخراج مبلغ و دسته‌بندی با هوش مصنوعی..."
            }

            override fun onError(error: Int) {
                isListening = false
                rmsDbLevel = 0f
                statusMessageFa = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "گفتاری تشخیص داده نشد؛ دوباره روی میکروفون بزنید یا نمونه را انتخاب کنید."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "مهلت صحبت به پایان رسید؛ دوباره تلاش کنید."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "مجوز میکروفون صادر نشده است."
                    else -> "ورودی صوتی دریافت نشد؛ می‌توانید از چیپ‌های نمونه یا کادر متنی زیر استفاده کنید."
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                rmsDbLevel = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val bestTranscript = matches?.firstOrNull()?.trim().orEmpty()
                if (bestTranscript.isNotEmpty()) {
                    transcriptInput = bestTranscript
                    currentOnParseAndAutoSave(
                        bestTranscript,
                        { rec ->
                            savedRecord = rec
                            statusMessageFa = "هزینه صوتی با موفقیت در دیتابیس (${rec.updatedCategory.name}) ثبت شد."
                        },
                        {
                            statusMessageFa = "مبلغ در عبارت صوتی یافت نشد؛ لطفاً مبلغ را بررسی و ثبت کنید."
                        }
                    )
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    transcriptInput = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }

        speechRecognizer?.setRecognitionListener(listener)

        onDispose {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNotice = false
            startSpeechCapture(selectedLocale)
        } else {
            permissionDeniedNotice = true
            statusMessageFa = "مجوز دسترسی به میکروفون رد شد. همچنان می‌توانید عبارت صوتی را در کادر زیر وارد یا انتخاب کنید."
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micPulseScale"
    )

    AlertDialog(
        onDismissRequest = {
            stopSpeechCapture()
            onDismiss()
        },
        modifier = Modifier.testTag("voice_expense_mic_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = ext.positive
                )
                Column {
                    Text(
                        text = "ثبت صوتی هزینه در بودجه $monthTitleFa",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "تشخیص هوشمند مبلغ و دسته‌بندی خودکار در دیتابیس Room",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Language selector (Persian fa-IR / English en-US)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoiceRecognitionLocale.entries.forEach { locale ->
                        val selected = selectedLocale == locale
                        FilterChip(
                            selected = selected,
                            onClick = { selectedLocale = locale },
                            label = {
                                Text(
                                    text = locale.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.positive.copy(alpha = 0.2f),
                                selectedLabelColor = ext.positive
                            ),
                            modifier = Modifier.testTag("voice_locale_chip_${locale.name.lowercase()}")
                        )
                    }
                }

                // Animated Microphone Capture Center
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        if (isListening) ext.positive else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .graphicsLayer {
                                    val dynamicScale = if (isListening) {
                                        pulseScale + (rmsDbLevel / 55f)
                                    } else {
                                        1f
                                    }
                                    scaleX = dynamicScale
                                    scaleY = dynamicScale
                                }
                                .clip(CircleShape)
                                .background(
                                    if (isListening) ext.danger else ext.positive
                                )
                                .clickable {
                                    if (isListening) {
                                        stopSpeechCapture()
                                    } else {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            permissionDeniedNotice = false
                                            startSpeechCapture(selectedLocale)
                                        } else {
                                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                }
                                .testTag("voice_mic_record_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (isListening) "توقف ضبط صوتی" else "شروع ضبط صوتی",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Text(
                            text = statusMessageFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isListening) ext.positive else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (permissionDeniedNotice) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.warning.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, ext.warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MicOff,
                                contentDescription = null,
                                tint = ext.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "دسترسی به میکروفون فعال نیست؛ می‌توانید مجوز را تایید کنید یا عبارت صوتی را از نمونه‌های زیر انتخاب نمایید.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Editable spoken transcript input + sample phrase chips
                OutlinedTextField(
                    value = transcriptInput,
                    onValueChange = { transcriptInput = it },
                    label = { Text("متن گفتار (فارسی یا انگلیسی)") },
                    placeholder = { Text("مثلاً: Spent 500k on food یا ۵۰۰ هزار تومان خوراک") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_transcript_input_field")
                )

                // Sample voice phrases row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceExpenseAiParserEngine.samplePhrases.forEach { preset ->
                        FilterChip(
                            selected = transcriptInput == preset.transcript,
                            onClick = {
                                transcriptInput = preset.transcript
                                currentOnParseAndAutoSave(
                                    preset.transcript,
                                    { rec ->
                                        savedRecord = rec
                                        statusMessageFa = "نمونه صوتی «${preset.labelFa}» تحلیل و در دیتابیس ثبت شد."
                                    },
                                    {}
                                )
                            },
                            label = {
                                Text(
                                    text = preset.labelFa,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("dialog_voice_sample_${preset.id}")
                        )
                    }
                }

                // Live quick hint while typing/speaking before Gemini confirms
                if (!isParsingWithAi && voiceUiState !is VoiceExpenseUiState.Error) {
                    livePreviewParsed?.let { preview ->
                        val previewColor = Color(preview.categoryIconKey.colorHex)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = previewColor.copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, previewColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_live_ai_parse_preview")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = budgetCategoryIconVector(preview.categoryIconKey),
                                            contentDescription = null,
                                            tint = previewColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "پیش‌نمایش دسته: ${preview.categoryNameFa}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = if (preview.isValidAmount) {
                                            PersianCurrencyEngine.formatAmount(preview.amountToman, currencyUnit)
                                        } else {
                                            "آماده تحلیل Gemini"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (preview.isValidAmount) ext.positive else MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Gemini AI Parsing Progress Indicator
                if (voiceUiState is VoiceExpenseUiState.Parsing) {
                    VoiceAiParsingBanner(transcript = voiceUiState.transcript)
                }

                // Transparent AI Error Surface with Retry Action
                if (voiceUiState is VoiceExpenseUiState.Error) {
                    VoiceAiErrorBanner(
                        messageFa = voiceUiState.messageFa,
                        canRetry = voiceUiState.lastTranscript.isNotBlank() || transcriptInput.isNotBlank(),
                        onRetry = {
                            val target = transcriptInput.ifBlank { voiceUiState.lastTranscript }
                            currentOnParseAndAutoSave(
                                target,
                                { rec ->
                                    savedRecord = rec
                                    statusMessageFa = "هزینه صوتی با موفقیت در دیتابیس ثبت شد."
                                },
                                {}
                            )
                        },
                        onDismiss = onResetVoiceState
                    )
                }

                // Auto-saved database confirmation box inside dialog
                val dialogSavedRecord = (voiceUiState as? VoiceExpenseUiState.Saved)?.record ?: savedRecord
                if (!isParsingWithAi && dialogSavedRecord != null) {
                    VoiceExpenseSavedResultSummaryBox(
                        record = dialogSavedRecord,
                        currencyUnit = currencyUnit
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    currentOnParseAndAutoSave(
                        transcriptInput,
                        { rec ->
                            savedRecord = rec
                            statusMessageFa = "هزینه صوتی با موفقیت در دیتابیس ثبت شد."
                        },
                        {}
                    )
                },
                enabled = transcriptInput.isNotBlank() && !isParsingWithAi,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.positive,
                    contentColor = ext.onPositive
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_dialog_parse_and_save_btn")
            ) {
                if (isParsingWithAi) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = ext.onPositive,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isParsingWithAi) "در حال تحلیل Gemini..." else "تحلیل با Gemini و ثبت در دیتابیس",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    stopSpeechCapture()
                    onDismiss()
                },
                modifier = Modifier.testTag("voice_dialog_close_btn")
            ) {
                Text("بستن")
            }
        }
    )
}
