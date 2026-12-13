package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.InstallmentEntity
import com.example.data.LoanCategoryEntity
import com.example.data.LoanCategoryIconKey
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import com.example.domain.LoanCustomCategoryEngine
import com.example.ui.theme.LocalTarazinoColors

fun loanCategoryIconVector(iconKey: LoanCategoryIconKey): ImageVector = when (iconKey) {
    LoanCategoryIconKey.MORTGAGE -> Icons.Default.Home
    LoanCategoryIconKey.PERSONAL_LOAN -> Icons.Default.AccountBalanceWallet
    LoanCategoryIconKey.CREDIT_CARD -> Icons.Default.CreditCard
    LoanCategoryIconKey.AUTO_LOAN -> Icons.Default.DirectionsCar
    LoanCategoryIconKey.BNPL -> Icons.Default.ShoppingBag
    LoanCategoryIconKey.QARZ_HASANEH -> Icons.Default.VolunteerActivism
    LoanCategoryIconKey.EDUCATION -> Icons.Default.School
    LoanCategoryIconKey.BUSINESS -> Icons.Default.Work
    LoanCategoryIconKey.MEDICAL -> Icons.Default.LocalHospital
    LoanCategoryIconKey.CUSTOM -> Icons.AutoMirrored.Filled.Label
}

/**
 * Compact, high-contrast color-labeled category pill rendered on loan & installment cards.
 */
@Composable
fun LoanCategoryColorBadge(
    category: LoanCategoryEntity,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalTarazinoColors.current
    val accent = Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(category.colorHex))
    val bgAlpha = if (ext.isDark) 0.22f else 0.13f
    val borderAlpha = if (ext.isDark) 0.52f else 0.36f

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = bgAlpha),
        border = BorderStroke(0.9.dp, accent.copy(alpha = borderAlpha)),
        modifier = modifier.then(
            if (onClick != null) {
                Modifier.tarazinoPressScale(scaleDown = 0.95f, onClick = onClick)
            } else {
                Modifier
            }
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp
            )
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 7.dp else 8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Icon(
                imageVector = loanCategoryIconVector(category.iconKeyEnum),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = category.name,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (ext.isDark) Color.White.copy(alpha = 0.94f) else accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Horizontal selector row of custom loan/installment categories + inline "+ دسته جدید" action.
 */
@Composable
fun LoanCategoryPickerRow(
    categories: List<LoanCategoryEntity>,
    selectedCategoryId: Long?,
    onSelectCategory: (LoanCategoryEntity) -> Unit,
    onOpenCreateCustomCategory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        categories.forEach { cat ->
            val isSelected = selectedCategoryId == cat.id
            val accent = Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(cat.colorHex))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) {
                    accent.copy(alpha = if (ext.isDark) 0.28f else 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                border = BorderStroke(
                    width = if (isSelected) 1.6.dp else 0.85.dp,
                    color = if (isSelected) accent else ext.cardBorderTop
                ),
                modifier = Modifier
                    .tarazinoPressScale(scaleDown = 0.94f, onClick = { onSelectCategory(cat) })
                    .testTag("loan_category_pick_chip_${cat.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Icon(
                        imageVector = loanCategoryIconVector(cat.iconKeyEnum),
                        contentDescription = null,
                        tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = cat.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSelected) {
                            if (ext.isDark) Color.White else accent
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .tarazinoPressScale(scaleDown = 0.94f, onClick = onOpenCreateCustomCategory)
                .testTag("loan_category_add_inline_btn")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "افزودن دسته‌بندی سفارشی",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "دسته جدید",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Interactive color-label filter strip for the Portfolio screen ("همه" + each category with
 * live count + quick button to open the category manager).
 */
@Composable
fun LoanCategoryPortfolioFilterStrip(
    categories: List<LoanCategoryEntity>,
    obligations: List<ObligationEntity>,
    selectedCategoryId: Long?,
    onSelectFilterCategory: (Long?) -> Unit,
    onOpenCategoryManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val countsByCatId = remember(obligations, categories) {
        obligations.groupingBy { ob ->
            LoanCustomCategoryEngine.resolveCategoryForObligation(ob, categories).id
        }.eachCount()
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("loan_category_filter_strip")
    ) {
        // "All" pill
        val allSelected = selectedCategoryId == null
        Surface(
            shape = RoundedCornerShape(13.dp),
            color = if (allSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            },
            border = BorderStroke(
                width = if (allSelected) 1.3.dp else 0.8.dp,
                color = if (allSelected) MaterialTheme.colorScheme.primary else ext.cardBorderTop
            ),
            modifier = Modifier
                .tarazinoPressScale(scaleDown = 0.95f, onClick = { onSelectFilterCategory(null) })
                .testTag("loan_category_filter_all")
        ) {
            Text(
                text = "همه (${PersianCurrencyEngine.toPersianDigits(obligations.size.toString())})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (allSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (allSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        categories.forEach { cat ->
            val count = countsByCatId[cat.id] ?: 0
            val isSelected = selectedCategoryId == cat.id
            val accent = Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(cat.colorHex))
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = if (isSelected) {
                    accent.copy(alpha = if (ext.isDark) 0.30f else 0.18f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = if (ext.isDark) 0.82f else 0.96f)
                },
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 0.85.dp,
                    color = if (isSelected) accent else accent.copy(alpha = 0.32f)
                ),
                modifier = Modifier
                    .tarazinoPressScale(
                        scaleDown = 0.95f,
                        onClick = { onSelectFilterCategory(if (isSelected) null else cat.id) }
                    )
                    .testTag("loan_category_filter_chip_${cat.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = cat.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSelected) {
                            if (ext.isDark) Color.White else accent
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1
                    )
                    if (count > 0) {
                        Text(
                            text = PersianCurrencyEngine.toPersianDigits(count.toString()),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }
            }
        }

        // Manage Categories button
        Surface(
            shape = RoundedCornerShape(13.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
            modifier = Modifier
                .tarazinoPressScale(scaleDown = 0.95f, onClick = onOpenCategoryManager)
                .testTag("open_loan_category_manager_btn")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "مدیریت دسته‌بندی‌ها",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "مدیریت دسته‌ها",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Full management card listing all built-in and custom loan/installment categories with color
 * labels, active loan counts, remaining balances, edit/delete actions, and "+ افزودن دسته جدید".
 */
@Composable
fun LoanCategoryManagerCard(
    categories: List<LoanCategoryEntity>,
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onCreateCategory: () -> Unit,
    onEditCategory: (LoanCategoryEntity) -> Unit,
    onDeleteOrResetCategory: (LoanCategoryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val summaries = remember(categories, obligations, installments) {
        LoanCustomCategoryEngine.summarizePortfolioByCategory(
            obligations = obligations,
            installments = installments,
            effectiveCategories = categories
        )
    }

    TarazinoGlassCard(
        cornerRadius = 22.dp,
        modifier = modifier.testTag("loan_category_manager_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TarazinoIconBadge(
                        icon = Icons.Default.Palette,
                        accentColor = MaterialTheme.colorScheme.primary,
                        size = 40.dp,
                        iconSize = 20.dp,
                        cornerRadius = 13.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "دسته‌بندی‌ها و برچسب‌های رنگی وام و اقساط",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ساخت دسته سفارشی (مسکن، شخصی، کارت اعتباری...) با رنگ اختصاصی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                summaries.forEach { summary ->
                    val cat = summary.category
                    val accent = Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(cat.colorHex))
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.35f else 0.48f),
                        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.34f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loan_category_manager_row_${cat.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LoanCategoryColorBadge(category = cat, compact = true)
                                    if (!cat.isBuiltIn) {
                                        Text(
                                            text = "سفارشی",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(PersianCurrencyEngine.toPersianDigits(summary.obligationsCount.toString()))
                                        append(" پرونده")
                                        if (summary.remainingToman > 0L) {
                                            append(" • مانده ")
                                            append(
                                                PersianCurrencyEngine.formatAmount(
                                                    summary.remainingToman,
                                                    currencyUnit,
                                                    privacyMasked = privacyMasked
                                                )
                                            )
                                            if (summary.sharePercent > 0) {
                                                append(" (${PersianCurrencyEngine.toPersianDigits(summary.sharePercent.toString())}٪)")
                                            }
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onEditCategory(cat) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("loan_category_edit_btn_${cat.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "ویرایش دسته‌بندی ${cat.name}",
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteOrResetCategory(cat) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("loan_category_delete_btn_${cat.id}")
                                ) {
                                    Icon(
                                        imageVector = if (cat.isBuiltIn) Icons.Default.Refresh else Icons.Default.DeleteOutline,
                                        contentDescription = if (cat.isBuiltIn) {
                                            "بازیابی پیش‌فرض ${cat.name}"
                                        } else {
                                            "حذف دسته‌بندی ${cat.name}"
                                        },
                                        tint = if (cat.isBuiltIn) MaterialTheme.colorScheme.onSurfaceVariant else ext.danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onCreateCategory,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_category_create_new_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "افزودن دسته‌بندی و برچسب رنگی جدید",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Modal dialog to create a new custom loan/installment category or edit an existing one
 * (name, color swatch, icon, and base obligation accounting type).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoanCategoryEditorDialog(
    initialCategory: LoanCategoryEntity? = null,
    existingCategories: List<LoanCategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (
        draftId: Long,
        name: String,
        colorHex: Long,
        iconKey: LoanCategoryIconKey,
        baseObligationCategory: ObligationCategory
    ) -> Unit,
    onDeleteOrReset: ((LoanCategoryEntity) -> Unit)? = null
) {
    val ext = LocalTarazinoColors.current
    var name by remember(initialCategory) { mutableStateOf(initialCategory?.name.orEmpty()) }
    var selectedColorHex by remember(initialCategory) {
        mutableLongStateOf(
            initialCategory?.colorHex ?: LoanCustomCategoryEngine.COLOR_SWATCHES.first().colorHex
        )
    }
    var selectedIconKey by remember(initialCategory) {
        mutableStateOf(initialCategory?.iconKeyEnum ?: LoanCategoryIconKey.CUSTOM)
    }
    var selectedBaseCategory by remember(initialCategory) {
        mutableStateOf(initialCategory?.baseCategoryEnum ?: ObligationCategory.INSTALLMENT_LOAN)
    }
    var inlineError by remember { mutableStateOf<String?>(null) }

    val previewEntity = LoanCategoryEntity(
        id = initialCategory?.id ?: 0L,
        name = name.trim().ifBlank { "نام دسته‌بندی..." },
        colorHex = selectedColorHex,
        iconKey = selectedIconKey.name,
        baseObligationCategory = selectedBaseCategory.name,
        isBuiltIn = initialCategory?.isBuiltIn ?: false
    )

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = Color(selectedColorHex).copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 460.dp)
                .imePadding()
                .padding(vertical = 12.dp)
                .testTag("loan_category_editor_dialog")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "loan_category_editor_body") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (initialCategory == null) {
                                "ساخت دسته‌بندی و برچسب رنگی جدید"
                            } else {
                                "ویرایش برچسب «${initialCategory.name}»"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )

                        // Live badge preview
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "پیش‌نمایش برچسب:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LoanCategoryColorBadge(category = previewEntity)
                            }
                        }

                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it.take(LoanCustomCategoryEngine.MAX_CATEGORY_NAME_LENGTH)
                                inlineError = null
                            },
                            label = { Text("نام دسته‌بندی") },
                            placeholder = { Text("مثلاً وام مسکن، وام خودرو، کارت اعتباری، وام تحصیل...") },
                            singleLine = true,
                            isError = inlineError != null,
                            supportingText = inlineError?.let { err ->
                                { Text(err, color = ext.danger) }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("loan_category_name_input")
                        )

                        // Color swatch picker
                        val activeSwatchLabel = LoanCustomCategoryEngine.COLOR_SWATCHES
                            .firstOrNull { it.colorHex == selectedColorHex }
                            ?.labelFa ?: "سفارشی"
                        Text(
                            text = "رنگ برچسب ($activeSwatchLabel):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LoanCustomCategoryEngine.COLOR_SWATCHES.forEach { swatch ->
                                val isPicked = swatch.colorHex == selectedColorHex
                                val swatchColor = Color(swatch.colorHex)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (isPicked) 3.dp else 1.dp,
                                            color = if (isPicked) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                Color.White.copy(alpha = 0.35f)
                                            },
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColorHex = swatch.colorHex }
                                        .testTag("loan_category_color_swatch_${swatch.id}")
                                ) {
                                    if (isPicked) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = swatch.labelFa,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Icon picker
                        Text(
                            text = "آیکون دسته‌بندی:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            LoanCategoryIconKey.entries.forEach { iconKey ->
                                val isPicked = selectedIconKey == iconKey
                                val accent = Color(selectedColorHex)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isPicked) accent.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        width = if (isPicked) 1.5.dp else 0.8.dp,
                                        color = if (isPicked) accent else ext.cardBorderTop
                                    ),
                                    modifier = Modifier.tarazinoPressScale(
                                        scaleDown = 0.94f,
                                        onClick = { selectedIconKey = iconKey }
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = loanCategoryIconVector(iconKey),
                                            contentDescription = iconKey.labelFa,
                                            tint = if (isPicked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = iconKey.labelFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        // Base accounting type mapping
                        Text(
                            text = "نوع پایه حسابداری:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val selectableBaseCategories = listOf(
                            ObligationCategory.INSTALLMENT_LOAN,
                            ObligationCategory.BNPL_PURCHASE,
                            ObligationCategory.PERSONAL_DEBT,
                            ObligationCategory.CHECK_OR_BILL
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            selectableBaseCategories.forEach { baseCat ->
                                val isPicked = selectedBaseCategory == baseCat
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isPicked) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        width = if (isPicked) 1.3.dp else 0.8.dp,
                                        color = if (isPicked) MaterialTheme.colorScheme.primary else ext.cardBorderTop
                                    ),
                                    modifier = Modifier.tarazinoPressScale(
                                        scaleDown = 0.95f,
                                        onClick = { selectedBaseCategory = baseCat }
                                    )
                                ) {
                                    Text(
                                        text = baseCat.shortLabelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.weight(0.85f)
                            ) {
                                Text("انصراف", fontSize = 12.sp)
                            }
                            if (initialCategory != null && onDeleteOrReset != null) {
                                OutlinedButton(
                                    onClick = {
                                        onDeleteOrReset(initialCategory)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(13.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = if (initialCategory.isBuiltIn) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            ext.danger
                                        }
                                    ),
                                    modifier = Modifier.weight(0.85f)
                                ) {
                                    Text(
                                        text = if (initialCategory.isBuiltIn) "پیش‌فرض" else "حذف",
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val draftId = initialCategory?.id ?: 0L
                                    when (
                                        val check = LoanCustomCategoryEngine.validateCategoryDraft(
                                            draftId = draftId,
                                            rawName = name,
                                            colorHex = selectedColorHex,
                                            iconKey = selectedIconKey,
                                            baseObligationCategory = selectedBaseCategory,
                                            existingCategories = existingCategories
                                        )
                                    ) {
                                        is com.example.domain.LoanCategoryValidationResult.Invalid -> {
                                            inlineError = check.reasonFa
                                        }
                                        is com.example.domain.LoanCategoryValidationResult.Valid -> {
                                            onSave(
                                                draftId,
                                                check.sanitized.name,
                                                check.sanitized.colorHex,
                                                selectedIconKey,
                                                selectedBaseCategory
                                            )
                                            onDismiss()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("loan_category_save_btn")
                            ) {
                                Text("ذخیره برچسب", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen/sheet modal wrapper around [LoanCategoryManagerCard] for launching directly
 * from the Portfolio screen's category filter strip.
 */
@Composable
fun LoanCategoryManagerDialog(
    categories: List<LoanCategoryEntity>,
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onSaveCategory: (
        draftId: Long,
        name: String,
        colorHex: Long,
        iconKey: LoanCategoryIconKey,
        baseObligationCategory: ObligationCategory
    ) -> Unit,
    onDeleteOrResetCategory: (LoanCategoryEntity) -> Unit
) {
    var editingCategory by remember { mutableStateOf<LoanCategoryEntity?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 500.dp)
                .heightIn(max = 640.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "manager_dialog_card") {
                LoanCategoryManagerCard(
                    categories = categories,
                    obligations = obligations,
                    installments = installments,
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    onCreateCategory = { isCreatingNew = true },
                    onEditCategory = { editingCategory = it },
                    onDeleteOrResetCategory = onDeleteOrResetCategory
                )
            }
            item(key = "manager_dialog_close") {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("بستن")
                }
            }
        }
    }

    if (isCreatingNew || editingCategory != null) {
        LoanCategoryEditorDialog(
            initialCategory = editingCategory,
            existingCategories = categories,
            onDismiss = {
                isCreatingNew = false
                editingCategory = null
            },
            onSave = onSaveCategory,
            onDeleteOrReset = onDeleteOrResetCategory
        )
    }
}
