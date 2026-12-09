package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanAmortizationScheduleTest {

    @Test
    fun reducingBalanceSchedule_maintainsExactMonthlyLedgerInvariants() {
        val summary = LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 100_000_000L,
            annualInterestRatePercent = 18.0,
            durationValue = 24,
            durationUnit = LoanDurationUnit.MONTHS,
            startDateJalali = "1405/08/01",
            calculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY
        )

        assertTrue(summary.isValid)
        assertEquals(24, summary.schedule.size)
        assertEquals(100_000_000L, summary.schedule.first().beginningBalanceToman)
        assertEquals(0L, summary.schedule.last().remainingBalanceToman)

        var expectedBeginning = 100_000_000L
        var runningPrincipal = 0L
        var runningInterest = 0L

        summary.schedule.forEachIndexed { idx, row ->
            assertEquals(idx + 1, row.monthNumber)
            assertEquals(expectedBeginning, row.beginningBalanceToman)
            assertEquals(
                row.principalPartToman + row.extraPrincipalToman + row.interestPartToman,
                row.monthlyPaymentToman
            )
            assertEquals(
                row.beginningBalanceToman - (row.principalPartToman + row.extraPrincipalToman),
                row.remainingBalanceToman
            )
            assertEquals(100f, row.principalPercentOfPayment + row.interestPercentOfPayment, 0.05f)

            runningPrincipal += row.principalPartToman + row.extraPrincipalToman
            runningInterest += row.interestPartToman
            assertEquals(runningPrincipal, row.cumulativePrincipalPaidToman)
            assertEquals(runningInterest, row.cumulativeInterestPaidToman)

            if (idx > 0 && idx < summary.schedule.lastIndex) {
                val prev = summary.schedule[idx - 1]
                assertTrue(
                    "Principal portion must grow each month in reducing-balance amortization",
                    row.principalPartToman >= prev.principalPartToman
                )
                assertTrue(
                    "Interest portion must decline each month in reducing-balance amortization",
                    row.interestPartToman <= prev.interestPartToman
                )
            }
            expectedBeginning = row.remainingBalanceToman
        }

        assertEquals(summary.principalAmountToman, runningPrincipal)
        assertEquals(summary.totalInterestToman, runningInterest)
        assertEquals(summary.totalRepaymentToman, runningPrincipal + runningInterest)
    }

    @Test
    fun longTermLoan_detectsExactCrossoverMonthWherePrincipalExceedsInterest() {
        // 200M Toman at 24% annual over 10 years (120 months) starts heavily interest-weighted
        val summary = LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 200_000_000L,
            annualInterestRatePercent = 24.0,
            durationValue = 10,
            durationUnit = LoanDurationUnit.YEARS,
            startDateJalali = "1405/01/01",
            calculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY
        )

        assertTrue(summary.isValid)
        val firstMonth = summary.schedule.first()
        assertTrue(firstMonth.interestPartToman > firstMonth.principalPartToman)

        val crossover = summary.crossoverMonthNumber
        assertNotNull(crossover)
        assertTrue("Crossover month should occur strictly after month 1", crossover!! > 1)

        val crossoverRow = summary.schedule[crossover - 1]
        val priorRow = summary.schedule[crossover - 2]
        assertTrue(crossoverRow.isCrossoverMonth)
        assertTrue(crossoverRow.principalPartToman >= crossoverRow.interestPartToman)
        assertTrue(priorRow.principalPartToman < priorRow.interestPartToman)
        assertEquals(1, summary.schedule.count { it.isCrossoverMonth })
    }

    @Test
    fun extraMonthlyPrincipalPayment_acceleratesPayoffAndSavesInterest() {
        val baseline = LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 120_000_000L,
            annualInterestRatePercent = 20.0,
            durationValue = 36,
            durationUnit = LoanDurationUnit.MONTHS,
            startDateJalali = "1405/04/10",
            calculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY
        )

        val accelerated = LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 120_000_000L,
            annualInterestRatePercent = 20.0,
            durationValue = 36,
            durationUnit = LoanDurationUnit.MONTHS,
            startDateJalali = "1405/04/10",
            calculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY,
            extraMonthlyPaymentToman = 2_000_000L
        )

        assertTrue(accelerated.isValid)
        assertTrue(accelerated.totalMonths < baseline.totalMonths)
        assertEquals(baseline.totalMonths - accelerated.totalMonths, accelerated.monthsSavedWithExtra)
        assertTrue(accelerated.monthsSavedWithExtra >= 10)
        assertEquals(baseline.totalInterestToman - accelerated.totalInterestToman, accelerated.interestSavedWithExtraToman)
        assertTrue(accelerated.interestSavedWithExtraToman > 10_000_000L)
        assertEquals(0L, accelerated.schedule.last().remainingBalanceToman)
        assertEquals(
            120_000_000L,
            accelerated.schedule.sumOf { it.principalPartToman + it.extraPrincipalToman }
        )
    }

    @Test
    fun yearlyRollupAndCsvExport_matchScheduleTotalsExactly() {
        val summary = LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 150_000_000L,
            annualInterestRatePercent = 18.0,
            durationValue = 36,
            durationUnit = LoanDurationUnit.MONTHS,
            startDateJalali = "1405/06/15",
            calculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY,
            extraMonthlyPaymentToman = 1_000_000L
        )

        assertTrue(summary.isValid)
        assertTrue(summary.yearlySummary.size >= 2)
        assertEquals(summary.totalMonths, summary.yearlySummary.sumOf { it.monthsCount })
        assertEquals(summary.principalAmountToman, summary.yearlySummary.sumOf { it.totalPrincipalToman })
        assertEquals(summary.totalInterestToman, summary.yearlySummary.sumOf { it.totalInterestToman })
        assertEquals(summary.totalRepaymentToman, summary.yearlySummary.sumOf { it.totalPaymentToman })
        assertEquals(summary.principalAmountToman, summary.yearlySummary.first().beginningBalanceToman)
        assertEquals(0L, summary.yearlySummary.last().endingBalanceToman)

        val csv = LoanRepaymentCalculatorEngine.exportScheduleToCsvText(summary)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("شماره قسط,تاریخ سررسید شمسی,مانده ابتدای دوره (تومان)"))
        assertTrue(csv.contains("پرداخت مازاد اصل (تومان)"))
        assertEquals(summary.schedule.size + 1, csv.lines().size)
    }

    @Test
    fun negativeExtraPayment_isRejectedGracefully() {
        val invalid = LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 50_000_000L,
            annualInterestRatePercent = 18.0,
            durationValue = 12,
            extraMonthlyPaymentToman = -500_000L
        )
        assertFalse(invalid.isValid)
        assertNotNull(invalid.validationErrorFa)
    }
}
