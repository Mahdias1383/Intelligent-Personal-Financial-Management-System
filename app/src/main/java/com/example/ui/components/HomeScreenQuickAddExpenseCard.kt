package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AppShortcut
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.ui.theme.LocalTarazinoColors
import com.example.widget.QuickLogWidgetEngine
import com.example.widget.TarazinoQuickAddExpenseButtonWidgetProvider

/**
 * Home Screen Quick-Add Expense Button & Launcher Card.
 * Enables users to:
 * 1. Tap "+ ثبت سریع هزینه" to open the lightweight translucent floating expense overlay
 *    ([com.example.widget.QuickLogWidgetActivity]) without opening full multi-screen forms.
 * 2. Tap any 1-tap category preset chip (e.g., سوپرمارکت, تاکسی و سوخت, کافه و غذا, قبض و اینترنت)
 *    to prefill and record an expense in seconds.
 * 3. Pin a dedicated 1x1 "+ ثبت هزینه" Shortcut Button or Compact Quick-Add Button Widget directly
 *    onto their Android Launcher Home Screen so they can record expenses anytime without opening the full app.
 */
@Composable
fun HomeScreenQuickAddExpenseCard(
    currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
    privacyMasked: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalTarazinoColors.current
    val goldAccent = MaterialTheme.colorScheme.secondary
    val emeraldAccent = ext.positive

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.1.dp,
            Brush.horizontalGradient(
                listOf(
                    goldAccent.copy(alpha = 0.65f),
                    emeraldAccent.copy(alpha = 0.50f)
                )
            )
        ),
        shadowElevation = if (ext.isDark) 0.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_screen_quick_add_expense_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            goldAccent.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                            emeraldAccent.copy(alpha = if (ext.isDark) 0.10f else 0.05f)
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Top Row: Title + Primary Quick-Add Floating Button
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
                    TarazinoIconBadge(
                        icon = Icons.Default.Bolt,
                        accentColor = goldAccent,
                        size = 42.dp,
                        iconSize = 21.dp,
                        cornerRadius = 13.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "دکمه ثبت سریع هزینه (شناور)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = emeraldAccent.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "تک‌کلیکی",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = emeraldAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = "ثبت آنی هزینه در بودجه ماهانه بدون باز کردن فرم‌های کامل برنامه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        TarazinoQuickAddExpenseButtonWidgetProvider.launchQuickAddExpenseOverlay(
                            context = context
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = goldAccent,
                        contentColor = Color(0xFF10130C)
                    ),
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("home_quick_add_expense_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircle,
                        contentDescription = "ثبت سریع هزینه جدید",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "ثبت سریع هزینه",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }

            // Middle Row: 1-Tap Category Presets (Opens Floating Overlay Prefilled)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickLogWidgetEngine.QUICK_EXPENSE_PRESETS.forEach { preset ->
                    val catColor = Color(preset.budgetCategory.colorHex)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = catColor.copy(alpha = if (ext.isDark) 0.16f else 0.11f),
                        border = BorderStroke(0.8.dp, catColor.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                TarazinoQuickAddExpenseButtonWidgetProvider.launchQuickAddExpenseOverlay(
                                    context = context,
                                    presetTitle = preset.titleFa,
                                    presetAmountToman = preset.defaultAmountToman,
                                    presetCategory = preset.budgetCategory
                                )
                            }
                            .testTag("home_quick_preset_${preset.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.22f))
                            ) {
                                Icon(
                                    imageVector = budgetCategoryIconVector(preset.budgetCategory),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = "+ ${preset.shortBadgeFa} (${
                                    PersianCurrencyEngine.formatAmount(
                                        preset.defaultAmountToman,
                                        currencyUnit,
                                        privacyMasked = privacyMasked
                                    )
                                })",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Bottom Row: Pin 1x1 Home Screen Quick-Add Button Shortcut | Pin Compact Quick-Add Button Widget
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val pinned = TarazinoQuickAddExpenseButtonWidgetProvider
                            .requestPinQuickAddLauncherShortcut(context)
                        val msg = if (pinned) {
                            "دکمه میانبر «+ ثبت هزینه» به صفحه اصلی گوشی اضافه شد."
                        } else {
                            "می‌توانید روی آیکون ترازینو در صفحه اصلی گوشی نگه دارید و «+ ثبت هزینه» را به صفحه اصلی بکشید."
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.9.dp, emeraldAccent.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pin_home_screen_quick_add_shortcut_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.AppShortcut,
                        contentDescription = null,
                        tint = emeraldAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    TarazinoAutoSizeText(
                        text = "نصب دکمه در صفحه اصلی گوشی",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = emeraldAccent,
                        maxLines = 1,
                        minFontSize = 8.5.sp
                    )
                }

                OutlinedButton(
                    onClick = {
                        val pinned = TarazinoQuickAddExpenseButtonWidgetProvider
                            .requestPinQuickAddWidget(context)
                        val msg = if (pinned) {
                            "درخواست افزودن ویجت دکمه ثبت سریع هزینه به صفحه اصلی ارسال شد."
                        } else {
                            "از بخش ویجت‌های صفحه اصلی گوشی، «ترازینو • دکمه ثبت سریع هزینه» را انتخاب کنید."
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.9.dp, goldAccent.copy(alpha = 0.48f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pin_home_screen_quick_add_widget_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Widgets,
                        contentDescription = null,
                        tint = goldAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    TarazinoAutoSizeText(
                        text = "افزودن ویجت ثبت سریع",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = goldAccent,
                        maxLines = 1,
                        minFontSize = 8.5.sp
                    )
                }
            }
        }
    }
}
