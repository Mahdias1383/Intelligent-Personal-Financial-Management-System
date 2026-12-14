package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.LoanContractOcrParserEngine
import com.example.domain.OcrFieldOrigin
import com.example.domain.SpatialOcrLine
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.roundToLong

/**
 * 3-KPI hero summary spotlighting the three core loan parameters automatically extracted
 * by ML Kit OCR: Principal, Annual Interest Rate (%), and Installment Count.
 */
@Composable
fun CoreLoanExtractionKpiStrip(
    principalToman: Long,
    annualInterestRatePercent: Double?,
    installmentCount: Int,
    principalOrigin: OcrFieldOrigin,
    interestRateOrigin: OcrFieldOrigin,
    installmentCountOrigin: OcrFieldOrigin,
    currencyUnit: CurrencyUnit,
    onApplyFormulaInstallment: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current

    val computedInterest = remember(principalToman, annualInterestRatePercent, installmentCount) {
        if (principalToman > 0L && annualInterestRatePercent != null && annualInterestRatePercent > 0.0 && installmentCount > 0) {
            LoanContractOcrParserEngine.computeAmortizedTotalInterest(
                principalToman = principalToman,
                annualInterestPercent = annualInterestRatePercent,
                installmentCount = installmentCount
            )
        } else {
            0L
        }
    }
    val formulaMonthlyInstallment = remember(principalToman, computedInterest, installmentCount) {
        if (principalToman > 0L && installmentCount > 0) {
            ((principalToman + computedInterest).toDouble() / installmentCount.toDouble()).roundToLong()
        } else {
            0L
        }
    }

    val rateDisplay = when {
        annualInterestRatePercent == null -> "نامشخص"
        annualInterestRatePercent % 1.0 == 0.0 -> "${PersianCurrencyEngine.toPersianDigits(annualInterestRatePercent.toInt().toString())}٪"
        else -> "${PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.1f", annualInterestRatePercent))}٪"
    }

    TarazinoGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scanner_core_kpi_strip")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "پارامترهای کلیدی استخراج‌شده (ML Kit OCR)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExtractedKpiMiniCard(
                    title = "مبلغ اصل وام",
                    value = if (principalToman > 0L) {
                        PersianCurrencyEngine.formatCompactAmount(principalToman, currencyUnit)
                    } else {
                        "ثبت نشده"
                    },
                    icon = Icons.Default.AccountBalanceWallet,
                    origin = if (principalToman > 0L) principalOrigin else OcrFieldOrigin.NOT_DETECTED,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1.15f)
                        .testTag("scanner_kpi_principal")
                )

                ExtractedKpiMiniCard(
                    title = "نرخ سود سالانه",
                    value = rateDisplay,
                    icon = Icons.Default.Percent,
                    origin = if (annualInterestRatePercent != null) interestRateOrigin else OcrFieldOrigin.NOT_DETECTED,
                    accentColor = ext.warning,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("scanner_kpi_interest_rate")
                )

                ExtractedKpiMiniCard(
                    title = "تعداد اقساط",
                    value = "${PersianCurrencyEngine.toPersianDigits(installmentCount.toString())} قسط",
                    icon = Icons.Default.DateRange,
                    origin = installmentCountOrigin,
                    accentColor = ext.positive,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("scanner_kpi_installment_count")
                )
            }

            if (formulaMonthlyInstallment > 0L) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "قسط ماهانه برآوردی از فرمول بانکی",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = PersianCurrencyEngine.formatAmount(formulaMonthlyInstallment, currencyUnit),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onApplyFormulaInstallment(formulaMonthlyInstallment, computedInterest)
                                }
                                .testTag("scanner_sync_formula_installment_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Calculate,
                                    contentDescription = "اعمال قسط محاسبه‌شده",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "اعمال در قسط",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractedKpiMiniCard(
    title: String,
    value: String,
    icon: ImageVector,
    origin: OcrFieldOrigin,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val badgeBg = when (origin) {
        OcrFieldOrigin.EXTRACTED_FROM_TEXT -> ext.positive.copy(alpha = 0.16f)
        OcrFieldOrigin.DERIVED_BY_FORMULA -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
        OcrFieldOrigin.NOT_DETECTED -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when (origin) {
        OcrFieldOrigin.EXTRACTED_FROM_TEXT -> ext.positive
        OcrFieldOrigin.DERIVED_BY_FORMULA -> MaterialTheme.colorScheme.secondary
        OcrFieldOrigin.NOT_DETECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val shortBadgeLabel = when (origin) {
        OcrFieldOrigin.EXTRACTED_FROM_TEXT -> "ML Kit"
        OcrFieldOrigin.DERIVED_BY_FORMULA -> "محاسبه‌ای"
        OcrFieldOrigin.NOT_DETECTED -> "ورود دستی"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (origin == OcrFieldOrigin.EXTRACTED_FROM_TEXT) {
                accentColor.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (origin == OcrFieldOrigin.EXTRACTED_FROM_TEXT) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                    Text(
                        text = shortBadgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Displays the scanned photo receipt thumbnail along with a toggleable Canvas overlay of the
 * exact text line bounding boxes detected by ML Kit on-device OCR.
 */
@Composable
fun ScannedReceiptPreviewCard(
    previewBitmap: Bitmap,
    lineBoxes: List<SpatialOcrLine>,
    sourceImageWidth: Int,
    sourceImageHeight: Int,
    usedEnhancedContrastPass: Boolean,
    modifier: Modifier = Modifier
) {
    if (previewBitmap.isRecycled) return
    val ext = LocalTarazinoColors.current
    var showOverlayBoxes by remember { mutableStateOf(true) }
    val imageBitmap = remember(previewBitmap) { previewBitmap.asImageBitmap() }
    val safeAspect = remember(previewBitmap) {
        (previewBitmap.width.toFloat() / previewBitmap.height.coerceAtLeast(1).toFloat())
            .coerceIn(0.65f, 2.2f)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("scanner_receipt_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "پیش‌نمایش تصویر رسید اسکن‌شده",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val detectedCountFa = PersianCurrencyEngine.toPersianDigits(lineBoxes.size.toString())
                    val subtitle = if (usedEnhancedContrastPass) {
                        "$detectedCountFa سطر متنی با تقویت کنتراست شناسایی شد"
                    } else {
                        "$detectedCountFa سطر متنی توسط ML Kit شناسایی شد"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (lineBoxes.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (showOverlayBoxes) {
                            ext.positive.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (showOverlayBoxes) ext.positive.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showOverlayBoxes = !showOverlayBoxes }
                            .testTag("scanner_toggle_ocr_boxes_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (showOverlayBoxes) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "نمایش یا مخفی‌سازی کادرهای OCR",
                                tint = if (showOverlayBoxes) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "کادر OCR",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (showOverlayBoxes) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 230.dp)
                    .aspectRatio(safeAspect)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "تصویر رسید قرارداد اسکن‌شده",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                if (showOverlayBoxes && lineBoxes.isNotEmpty()) {
                    val boxColor = ext.positive
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val srcW = sourceImageWidth.coerceAtLeast(1).toFloat()
                        val srcH = sourceImageHeight.coerceAtLeast(1).toFloat()
                        val scale = minOf(size.width / srcW, size.height / srcH)
                        val offsetX = (size.width - srcW * scale) / 2f
                        val offsetY = (size.height - srcH * scale) / 2f

                        lineBoxes.forEach { box ->
                            val left = offsetX + box.left * scale
                            val top = offsetY + box.top * scale
                            val width = ((box.right - box.left) * scale).coerceAtLeast(2f)
                            val height = ((box.bottom - box.top) * scale).coerceAtLeast(2f)
                            drawRoundRect(
                                color = boxColor.copy(alpha = 0.16f),
                                topLeft = Offset(left, top),
                                size = Size(width, height),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            drawRoundRect(
                                color = boxColor.copy(alpha = 0.85f),
                                topLeft = Offset(left, top),
                                size = Size(width, height),
                                cornerRadius = CornerRadius(4f, 4f),
                                style = Stroke(width = 1.6f)
                            )
                        }
                    }
                }
            }
        }
    }
}
