package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

enum class LoanDurationUnit(val labelFa: String) {
    MONTHS("ماه"),
    YEARS("سال")
}

enum class LoanInterestCalculationMode(val labelFa: String, val subtitleFa: String) {
    REDUCING_BALANCE_ANNUITY(
        labelFa = "فرمول بانکی (کاهش مانده)",
        subtitleFa = "سود ماهانه بر اساس مانده اصل بدهی محاسبه می‌شود"
    ),
    FLAT_SIMPLE_INTEREST(
        labelFa = "سود ثابت سالانه (قرض‌الحسنه/بازاری)",
        subtitleFa = "کارمزد یا سود سالانه روی کل مبلغ اصل وام محاسبه می‌شود"
    )
}

data class LoanScheduleRow(
    val monthNumber: Int,
    val dueDateJalali: String,
    val monthlyPaymentToman: Long,
    val principalPartToman: Long,
    val interestPartToman: Long,
    val remainingBalanceToman: Long,
    val cumulativeInterestPaidToman: Long = 0L,
    val cumulativePrincipalPaidToman: Long = 0L,
    val beginningBalanceToman: Long = 0L,
    val extraPrincipalToman: Long = 0L,
    val principalPercentOfPayment: Float = 0f,
    val interestPercentOfPayment: Float = 0f,
    val jalaliYear: Int = 0,
    val isCrossoverMonth: Boolean = false
)

data class LoanYearlyAmortizationRow(
    val yearSequence: Int,
    val jalaliYear: Int,
    val monthsCount: Int,
    val beginningBalanceToman: Long,
    val totalPaymentToman: Long,
    val totalPrincipalToman: Long,
    val totalInterestToman: Long,
    val totalExtraPrincipalToman: Long,
    val endingBalanceToman: Long,
    val principalPercentOfYearPayment: Float
)

data class LoanRepaymentSummary(
    val isValid: Boolean,
    val validationErrorFa: String? = null,
    val principalAmountToman: Long = 0L,
    val annualInterestRatePercent: Double = 0.0,
    val totalMonths: Int = 0,
    val calculationMode: LoanInterestCalculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY,
    val startDateJalali: String = "",
    val monthlyRepaymentToman: Long = 0L,
    val totalRepaymentToman: Long = 0L,
    val totalInterestToman: Long = 0L,
    val averageMonthlyInterestToman: Long = 0L,
    val dailyInterestCostToman: Long = 0L,
    val interestToPrincipalPercent: Double = 0.0,
    val principalShareRatio: Float = 1f,
    val firstMonthPrincipalToman: Long = 0L,
    val firstMonthInterestToman: Long = 0L,
    val estimatedPayoffDateJalali: String = "",
    val schedule: List<LoanScheduleRow> = emptyList(),
    val extraMonthlyPaymentToman: Long = 0L,
    val baselineTotalMonths: Int = totalMonths,
    val baselineTotalInterestToman: Long = totalInterestToman,
    val monthsSavedWithExtra: Int = 0,
    val interestSavedWithExtraToman: Long = 0L,
    val crossoverMonthNumber: Int? = null,
    val yearlySummary: List<LoanYearlyAmortizationRow> = emptyList()
)

/**
 * Pure domain loan amortization schedule & repayment calculator supporting:
 * 1. Standard amortized reducing-balance bank installments (`REDUCING_BALANCE_ANNUITY`)
 * 2. Flat / simple annual interest & Qarz-al-Hasaneh fee loans (`FLAT_SIMPLE_INTEREST`)
 * 3. Zero-interest (0%) loans, optional extra monthly principal payments, exact monthly
 *    beginning/ending balances, principal vs. interest split ratios, crossover month detection,
 *    yearly Jalali rollups, and UTF-8 CSV schedule export.
 */
object LoanRepaymentCalculatorEngine {

    const val MAX_PRINCIPAL_TOMAN = 100_000_000_000L // 100 billion Toman cap
    const val MAX_ANNUAL_RATE_PERCENT = 100.0
    const val MAX_DURATION_MONTHS = 360

    fun calculate(
        principalAmountToman: Long,
        annualInterestRatePercent: Double,
        durationValue: Int,
        durationUnit: LoanDurationUnit = LoanDurationUnit.MONTHS,
        startDateJalali: String = JalaliCalendarEngine.todayJalali(),
        calculationMode: LoanInterestCalculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY,
        extraMonthlyPaymentToman: Long = 0L
    ): LoanRepaymentSummary {
        if (principalAmountToman <= 0L) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "لطفاً مبلغ اصل وام را بزرگ‌تر از صفر وارد کنید."
            )
        }
        if (principalAmountToman > MAX_PRINCIPAL_TOMAN) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "مبلغ واردشده بیش از سقف مجاز محاسبه‌گر است."
            )
        }
        if (annualInterestRatePercent.isNaN() || annualInterestRatePercent < 0.0 || annualInterestRatePercent > MAX_ANNUAL_RATE_PERCENT) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "نرخ سود سالانه باید بین ۰ تا ۱۰۰ درصد باشد."
            )
        }
        if (extraMonthlyPaymentToman < 0L || extraMonthlyPaymentToman > MAX_PRINCIPAL_TOMAN) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "مبلغ پرداخت مازاد ماهانه نامعتبر است."
            )
        }
        val scheduledTotalMonths = when (durationUnit) {
            LoanDurationUnit.MONTHS -> durationValue
            LoanDurationUnit.YEARS -> durationValue * 12
        }
        if (scheduledTotalMonths !in 1..MAX_DURATION_MONTHS) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "مدت بازپرداخت باید بین ۱ تا ۳۶۰ ماه (حداکثر ۳۰ سال) باشد."
            )
        }

        val normalizedStart = JalaliCalendarEngine.normalizeJalaliDate(startDateJalali)
        val anchorDay = JalaliCalendarEngine.parseJalali(normalizedStart).day

        val baselineSummary = if (extraMonthlyPaymentToman > 0L) {
            calculate(
                principalAmountToman = principalAmountToman,
                annualInterestRatePercent = annualInterestRatePercent,
                durationValue = durationValue,
                durationUnit = durationUnit,
                startDateJalali = normalizedStart,
                calculationMode = calculationMode,
                extraMonthlyPaymentToman = 0L
            )
        } else {
            null
        }

        val scheduleRows = ArrayList<LoanScheduleRow>(scheduledTotalMonths)
        var totalPaidAccum = 0L
        var totalInterestAccum = 0L
        var totalPrincipalAccum = 0L
        var crossoverMonth: Int? = null
        val monthlyPaymentRounded: Long

        if (annualInterestRatePercent <= 1e-6) {
            // 0% interest loan
            val basePrincipal = principalAmountToman / scheduledTotalMonths
            val remainder = principalAmountToman % scheduledTotalMonths
            var remaining = principalAmountToman
            monthlyPaymentRounded = basePrincipal.coerceAtLeast(1L)

            for (m in 1..scheduledTotalMonths) {
                if (remaining <= 0L) break
                val beginningBalance = remaining
                val isLastScheduledMonth = m == scheduledTotalMonths
                val baseMonthPrincipal = if (isLastScheduledMonth && extraMonthlyPaymentToman == 0L) {
                    basePrincipal + remainder
                } else {
                    basePrincipal.coerceAtLeast(1L)
                }
                val scheduledPrincipal = baseMonthPrincipal.coerceAtMost(remaining)
                val extraPrincipal = if (extraMonthlyPaymentToman > 0L) {
                    extraMonthlyPaymentToman.coerceAtMost((remaining - scheduledPrincipal).coerceAtLeast(0L))
                } else {
                    0L
                }
                val totalMonthPrincipal = scheduledPrincipal + extraPrincipal
                val paymentToman = totalMonthPrincipal
                remaining = (remaining - totalMonthPrincipal).coerceAtLeast(0L)

                totalPaidAccum += paymentToman
                totalPrincipalAccum += totalMonthPrincipal

                val dueDate = JalaliCalendarEngine.addJalaliMonths(
                    jalaliDateStr = normalizedStart,
                    monthsToAdd = m,
                    anchorDay = anchorDay
                )
                val jalaliYear = JalaliCalendarEngine.parseJalali(dueDate).year
                scheduleRows.add(
                    LoanScheduleRow(
                        monthNumber = m,
                        dueDateJalali = dueDate,
                        monthlyPaymentToman = paymentToman,
                        principalPartToman = scheduledPrincipal,
                        interestPartToman = 0L,
                        remainingBalanceToman = remaining,
                        cumulativeInterestPaidToman = 0L,
                        cumulativePrincipalPaidToman = totalPrincipalAccum,
                        beginningBalanceToman = beginningBalance,
                        extraPrincipalToman = extraPrincipal,
                        principalPercentOfPayment = 100f,
                        interestPercentOfPayment = 0f,
                        jalaliYear = jalaliYear,
                        isCrossoverMonth = false
                    )
                )
            }
        } else if (calculationMode == LoanInterestCalculationMode.FLAT_SIMPLE_INTEREST) {
            // Flat / simple interest across loan duration: Total Interest = P * (R / 100) * (months / 12)
            val rawTotalInterest = (principalAmountToman.toDouble() * (annualInterestRatePercent / 100.0) * (scheduledTotalMonths.toDouble() / 12.0))
                .roundToLong()
                .coerceAtLeast(0L)
            val basePrincipal = principalAmountToman / scheduledTotalMonths
            val principalRemainder = principalAmountToman % scheduledTotalMonths
            val baseInterest = rawTotalInterest / scheduledTotalMonths
            val interestRemainder = rawTotalInterest % scheduledTotalMonths
            var remaining = principalAmountToman
            monthlyPaymentRounded = (basePrincipal + baseInterest).coerceAtLeast(1L)

            for (m in 1..scheduledTotalMonths) {
                if (remaining <= 0L) break
                val beginningBalance = remaining
                val isLastScheduledMonth = m == scheduledTotalMonths
                val rawScheduledPrincipal = if (isLastScheduledMonth && extraMonthlyPaymentToman == 0L) {
                    basePrincipal + principalRemainder
                } else {
                    basePrincipal.coerceAtLeast(1L)
                }
                val scheduledPrincipal = rawScheduledPrincipal.coerceAtMost(remaining)
                val extraPrincipal = if (extraMonthlyPaymentToman > 0L) {
                    extraMonthlyPaymentToman.coerceAtMost((remaining - scheduledPrincipal).coerceAtLeast(0L))
                } else {
                    0L
                }
                val interestToman = if (isLastScheduledMonth && extraMonthlyPaymentToman == 0L) {
                    baseInterest + interestRemainder
                } else {
                    baseInterest
                }
                val totalMonthPrincipal = scheduledPrincipal + extraPrincipal
                val paymentToman = totalMonthPrincipal + interestToman
                remaining = (remaining - totalMonthPrincipal).coerceAtLeast(0L)

                totalPaidAccum += paymentToman
                totalInterestAccum += interestToman
                totalPrincipalAccum += totalMonthPrincipal

                val principalPct = if (paymentToman > 0L) {
                    ((totalMonthPrincipal.toDouble() / paymentToman.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
                } else {
                    100f
                }
                val interestPct = (100f - principalPct).coerceIn(0f, 100f)
                val isCross = if (crossoverMonth == null && totalMonthPrincipal >= interestToman && interestToman > 0L) {
                    crossoverMonth = m
                    true
                } else {
                    false
                }

                val dueDate = JalaliCalendarEngine.addJalaliMonths(
                    jalaliDateStr = normalizedStart,
                    monthsToAdd = m,
                    anchorDay = anchorDay
                )
                val jalaliYear = JalaliCalendarEngine.parseJalali(dueDate).year
                scheduleRows.add(
                    LoanScheduleRow(
                        monthNumber = m,
                        dueDateJalali = dueDate,
                        monthlyPaymentToman = paymentToman,
                        principalPartToman = scheduledPrincipal,
                        interestPartToman = interestToman,
                        remainingBalanceToman = remaining,
                        cumulativeInterestPaidToman = totalInterestAccum,
                        cumulativePrincipalPaidToman = totalPrincipalAccum,
                        beginningBalanceToman = beginningBalance,
                        extraPrincipalToman = extraPrincipal,
                        principalPercentOfPayment = principalPct,
                        interestPercentOfPayment = interestPct,
                        jalaliYear = jalaliYear,
                        isCrossoverMonth = isCross
                    )
                )
            }
        } else {
            // Standard Reducing-Balance Compound Annuity
            val monthlyRate = (annualInterestRatePercent / 100.0) / 12.0
            val factor = (1.0 + monthlyRate).pow(scheduledTotalMonths)
            val exactMonthlyPayment = principalAmountToman.toDouble() * (monthlyRate * factor) / (factor - 1.0)
            monthlyPaymentRounded = exactMonthlyPayment.roundToLong().coerceAtLeast(1L)

            var remaining = principalAmountToman.toDouble()

            for (m in 1..scheduledTotalMonths) {
                val beginningBalanceLong = remaining.roundToLong().coerceAtLeast(0L)
                if (beginningBalanceLong <= 0L) break

                val interestDouble = remaining * monthlyRate
                val interestToman = interestDouble.roundToLong().coerceAtLeast(0L)
                val isLastScheduledMonth = m == scheduledTotalMonths

                val scheduledPrincipalToman: Long
                val extraPrincipalToman: Long
                if (isLastScheduledMonth && extraMonthlyPaymentToman == 0L) {
                    scheduledPrincipalToman = beginningBalanceLong
                    extraPrincipalToman = 0L
                    remaining = 0.0
                } else {
                    val rawPrincipal = (monthlyPaymentRounded - interestToman).coerceAtLeast(0L)
                    scheduledPrincipalToman = if (isLastScheduledMonth) {
                        beginningBalanceLong
                    } else {
                        rawPrincipal.coerceAtMost(beginningBalanceLong)
                    }
                    val remainingAfterScheduled = (beginningBalanceLong - scheduledPrincipalToman).coerceAtLeast(0L)
                    extraPrincipalToman = if (extraMonthlyPaymentToman > 0L && remainingAfterScheduled > 0L) {
                        extraMonthlyPaymentToman.coerceAtMost(remainingAfterScheduled)
                    } else {
                        0L
                    }
                    remaining = (remaining - (scheduledPrincipalToman + extraPrincipalToman).toDouble()).coerceAtLeast(0.0)
                    if (remaining < 0.5) remaining = 0.0
                }

                val totalMonthPrincipal = scheduledPrincipalToman + extraPrincipalToman
                val paymentToman = totalMonthPrincipal + interestToman
                val endingBalanceLong = remaining.roundToLong().coerceAtLeast(0L)

                totalPaidAccum += paymentToman
                totalInterestAccum += interestToman
                totalPrincipalAccum += totalMonthPrincipal

                val principalPct = if (paymentToman > 0L) {
                    ((totalMonthPrincipal.toDouble() / paymentToman.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
                } else {
                    100f
                }
                val interestPct = (100f - principalPct).coerceIn(0f, 100f)
                val isCross = if (crossoverMonth == null && totalMonthPrincipal >= interestToman && interestToman > 0L) {
                    crossoverMonth = m
                    true
                } else {
                    false
                }

                val dueDate = JalaliCalendarEngine.addJalaliMonths(
                    jalaliDateStr = normalizedStart,
                    monthsToAdd = m,
                    anchorDay = anchorDay
                )
                val jalaliYear = JalaliCalendarEngine.parseJalali(dueDate).year
                scheduleRows.add(
                    LoanScheduleRow(
                        monthNumber = m,
                        dueDateJalali = dueDate,
                        monthlyPaymentToman = paymentToman,
                        principalPartToman = scheduledPrincipalToman,
                        interestPartToman = interestToman,
                        remainingBalanceToman = endingBalanceLong,
                        cumulativeInterestPaidToman = totalInterestAccum,
                        cumulativePrincipalPaidToman = totalPrincipalAccum,
                        beginningBalanceToman = beginningBalanceLong,
                        extraPrincipalToman = extraPrincipalToman,
                        principalPercentOfPayment = principalPct,
                        interestPercentOfPayment = interestPct,
                        jalaliYear = jalaliYear,
                        isCrossoverMonth = isCross
                    )
                )
            }
        }

        val actualMonths = scheduleRows.size
        val totalRepayment = totalPaidAccum.coerceAtLeast(principalAmountToman)
        val totalInterest = (totalRepayment - principalAmountToman).coerceAtLeast(0L)
        val avgMonthlyInterest = if (actualMonths > 0) (totalInterest / actualMonths) else 0L
        val dailyInterestCost = if (actualMonths > 0) (totalInterest / (actualMonths * 30L).coerceAtLeast(1L)) else 0L
        val principalShare = if (totalRepayment > 0L) {
            (principalAmountToman.toDouble() / totalRepayment.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            1f
        }
        val interestRatioPct = if (principalAmountToman > 0L) {
            (totalInterest.toDouble() / principalAmountToman.toDouble()) * 100.0
        } else {
            0.0
        }
        val firstRow = scheduleRows.firstOrNull()
        val lastRow = scheduleRows.lastOrNull()

        val resolvedBaselineMonths = baselineSummary?.totalMonths ?: actualMonths
        val resolvedBaselineInterest = baselineSummary?.totalInterestToman ?: totalInterest
        val monthsSaved = (resolvedBaselineMonths - actualMonths).coerceAtLeast(0)
        val interestSaved = (resolvedBaselineInterest - totalInterest).coerceAtLeast(0L)

        val yearlySummary = buildYearlyRollup(scheduleRows)

        return LoanRepaymentSummary(
            isValid = true,
            validationErrorFa = null,
            principalAmountToman = principalAmountToman,
            annualInterestRatePercent = annualInterestRatePercent,
            totalMonths = actualMonths,
            calculationMode = calculationMode,
            startDateJalali = normalizedStart,
            monthlyRepaymentToman = monthlyPaymentRounded,
            totalRepaymentToman = totalRepayment,
            totalInterestToman = totalInterest,
            averageMonthlyInterestToman = avgMonthlyInterest,
            dailyInterestCostToman = dailyInterestCost,
            interestToPrincipalPercent = interestRatioPct,
            principalShareRatio = principalShare,
            firstMonthPrincipalToman = (firstRow?.principalPartToman ?: 0L) + (firstRow?.extraPrincipalToman ?: 0L),
            firstMonthInterestToman = firstRow?.interestPartToman ?: 0L,
            estimatedPayoffDateJalali = lastRow?.dueDateJalali ?: normalizedStart,
            schedule = scheduleRows,
            extraMonthlyPaymentToman = extraMonthlyPaymentToman,
            baselineTotalMonths = resolvedBaselineMonths,
            baselineTotalInterestToman = resolvedBaselineInterest,
            monthsSavedWithExtra = monthsSaved,
            interestSavedWithExtraToman = interestSaved,
            crossoverMonthNumber = crossoverMonth,
            yearlySummary = yearlySummary
        )
    }

    private fun buildYearlyRollup(rows: List<LoanScheduleRow>): List<LoanYearlyAmortizationRow> {
        if (rows.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<Int, MutableList<LoanScheduleRow>>()
        rows.forEach { row ->
            grouped.getOrPut(row.jalaliYear) { mutableListOf() }.add(row)
        }
        return grouped.entries.mapIndexed { idx, (year, yearRows) ->
            val totalPayment = yearRows.sumOf { it.monthlyPaymentToman }
            val totalPrincipal = yearRows.sumOf { it.principalPartToman + it.extraPrincipalToman }
            val totalInterest = yearRows.sumOf { it.interestPartToman }
            val totalExtra = yearRows.sumOf { it.extraPrincipalToman }
            val principalPct = if (totalPayment > 0L) {
                ((totalPrincipal.toDouble() / totalPayment.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
            } else {
                100f
            }
            LoanYearlyAmortizationRow(
                yearSequence = idx + 1,
                jalaliYear = year,
                monthsCount = yearRows.size,
                beginningBalanceToman = yearRows.first().beginningBalanceToman,
                totalPaymentToman = totalPayment,
                totalPrincipalToman = totalPrincipal,
                totalInterestToman = totalInterest,
                totalExtraPrincipalToman = totalExtra,
                endingBalanceToman = yearRows.last().remainingBalanceToman,
                principalPercentOfYearPayment = principalPct
            )
        }
    }

    /**
     * Formats the calculated loan amortization summary and monthly payment schedule into a clean Persian shareable report.
     */
    fun formatScheduleSummaryForShare(
        summary: LoanRepaymentSummary,
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN
    ): String {
        if (!summary.isValid) return ""
        val sb = StringBuilder()
        val rateFa = PersianCurrencyEngine.toPersianDigits(
            if (summary.annualInterestRatePercent % 1.0 == 0.0) {
                summary.annualInterestRatePercent.toInt().toString()
            } else {
                String.format(Locale.US, "%.1f", summary.annualInterestRatePercent)
            }
        )
        val monthsFa = PersianCurrencyEngine.toPersianDigits(summary.totalMonths.toString())
        val surchargeFa = PersianCurrencyEngine.toPersianDigits(
            String.format(Locale.US, "%.1f", summary.interestToPrincipalPercent)
        )

        sb.appendLine("📊 گزارش کامل جدول استهلاک و اقساط وام — ترازینو")
        sb.appendLine("────────────────────────────")
        sb.appendLine("• مبلغ اصل وام: ${PersianCurrencyEngine.formatAmount(summary.principalAmountToman, currencyUnit)}")
        sb.appendLine("• نرخ سود سالانه: $rateFa٪ (${summary.calculationMode.labelFa})")
        sb.appendLine("• مدت بازپرداخت واقعی: $monthsFa ماه")
        sb.appendLine("• مبلغ قسط پایه ماهانه: ${PersianCurrencyEngine.formatAmount(summary.monthlyRepaymentToman, currencyUnit)}")
        if (summary.extraMonthlyPaymentToman > 0L) {
            val savedMonthsFa = PersianCurrencyEngine.toPersianDigits(summary.monthsSavedWithExtra.toString())
            sb.appendLine("• پرداخت مازاد ماهانه روی اصل: ${PersianCurrencyEngine.formatAmount(summary.extraMonthlyPaymentToman, currencyUnit)}")
            sb.appendLine("• صرفه‌جویی کل: $savedMonthsFa ماه زودتر | ${PersianCurrencyEngine.formatAmount(summary.interestSavedWithExtraToman, currencyUnit)} سود کمتر")
        }
        sb.appendLine("• کل سود پرداختی: ${PersianCurrencyEngine.formatAmount(summary.totalInterestToman, currencyUnit)} ($surchargeFa٪ اصل وام)")
        sb.appendLine("• جمع کل بازپرداخت: ${PersianCurrencyEngine.formatAmount(summary.totalRepaymentToman, currencyUnit)}")
        sb.appendLine("• تاریخ تسویه نهایی: ${JalaliCalendarEngine.formatJalaliShortText(summary.estimatedPayoffDateJalali)}")
        sb.appendLine("────────────────────────────")
        sb.appendLine("📅 جدول زمان‌بندی پرداخت ماهانه:")
        summary.schedule.forEach { row ->
            val mFa = PersianCurrencyEngine.toPersianDigits(row.monthNumber.toString())
            val totalRowPrincipal = row.principalPartToman + row.extraPrincipalToman
            val pctFa = PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.0f", row.principalPercentOfPayment))
            sb.appendLine(
                "قسط $mFa (${row.dueDateJalali}): مانده اول ${PersianCurrencyEngine.formatAmount(row.beginningBalanceToman, currencyUnit)} | " +
                    "قسط ${PersianCurrencyEngine.formatAmount(row.monthlyPaymentToman, currencyUnit)} | " +
                    "اصل: ${PersianCurrencyEngine.formatAmount(totalRowPrincipal, currencyUnit)} ($pctFa٪) | " +
                    "سود: ${PersianCurrencyEngine.formatAmount(row.interestPartToman, currencyUnit)} | " +
                    "مانده پایان: ${PersianCurrencyEngine.formatAmount(row.remainingBalanceToman, currencyUnit)}"
            )
        }
        return sb.toString().trim()
    }

    /**
     * Generates a UTF-8 CSV table of the detailed monthly amortization schedule for spreadsheet auditing.
     * Sanitizes text cells against spreadsheet formula injection (`=`, `+`, `-`, `@`).
     */
    fun exportScheduleToCsvText(summary: LoanRepaymentSummary): String {
        if (!summary.isValid) return ""
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(
            "شماره قسط,تاریخ سررسید شمسی,مانده ابتدای دوره (تومان),مبلغ کل پرداخت (تومان),سهم اصل پایه (تومان),پرداخت مازاد اصل (تومان),سهم سود ماه (تومان),سهم اصل از قسط (٪),سهم سود از قسط (٪),اصل تجمعی پرداختی (تومان),سود تجمعی پرداختی (تومان),مانده پایان دوره (تومان)"
        )
        summary.schedule.forEach { row ->
            val safeDate = sanitizeCsvCell(row.dueDateJalali)
            val principalPct = String.format(Locale.US, "%.1f", row.principalPercentOfPayment)
            val interestPct = String.format(Locale.US, "%.1f", row.interestPercentOfPayment)
            sb.appendLine(
                "${row.monthNumber},$safeDate,${row.beginningBalanceToman},${row.monthlyPaymentToman},${row.principalPartToman},${row.extraPrincipalToman},${row.interestPartToman},$principalPct,$interestPct,${row.cumulativePrincipalPaidToman},${row.cumulativeInterestPaidToman},${row.remainingBalanceToman}"
            )
        }
        return sb.toString().trimEnd()
    }

    private fun sanitizeCsvCell(raw: String): String {
        val trimmed = raw.trim()
        val needsGuard = trimmed.startsWith("=") || trimmed.startsWith("+") || trimmed.startsWith("-") || trimmed.startsWith("@")
        val guarded = if (needsGuard) "'$trimmed" else trimmed
        return if (guarded.contains(",") || guarded.contains("\"") || guarded.contains("\n")) {
            "\"${guarded.replace("\"", "\"\"")}\""
        } else {
            guarded
        }
    }
}
