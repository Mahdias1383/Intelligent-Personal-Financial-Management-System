package com.example.data

import com.example.BuildConfig
import com.example.core.JalaliCalendarEngine
import com.example.domain.InstallmentScheduleEngine

object SeedDataEngine {

    /**
     * Populates realistic Persian test records into Room strictly when [allowSampleSeed] is `true`
     * (defaults to `BuildConfig.ENABLE_SAMPLE_DATA && BuildConfig.DEBUG`).
     * In production `release` builds this immediately returns `false` without touching SQLite.
     */
    suspend fun populateRealisticIranianSeedData(
        dao: TarazinoDao,
        allowSampleSeed: Boolean = BuildConfig.ENABLE_SAMPLE_DATA && BuildConfig.DEBUG
    ): Boolean {
        if (!allowSampleSeed) return false

        dao.clearAllEvents()
        dao.clearAllInstallments()
        dao.clearAllSubRecords()
        dao.clearAllObligations()
        dao.clearAllCounterparties()

        val todayStr = JalaliCalendarEngine.todayJalali()
        val today = JalaliCalendarEngine.parseJalali(todayStr)
        val currentMonthPrefix = "%04d/%02d".format(java.util.Locale.US, today.year, today.month)

        // 1. Hierarchical Counterparties / Sub-Categories
        // Category: BNPL_PLATFORM (خرید اقساطی -> اسنپ‌پی، دیجی‌پی)
        val snappPayId = dao.insertCounterparty(
            CounterpartyEntity(
                name = "اسنپ‌پی",
                category = EntityCategory.BNPL_PLATFORM.name,
                avatarColorHex = 0xFF4DA3B8,
                cardNumber = "6219861045127890",
                shebaNumber = "IR820560081180005544332211",
                phoneNumber = "021-96612000",
                trustPriority = TrustPriority.HIGH.name,
                description = "سرویس اعتباری خرید اقساطی ۴ قسطه بدون کارمزد",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -2)
            )
        )

        val digiPayId = dao.insertCounterparty(
            CounterpartyEntity(
                name = "دیجی‌پی",
                category = EntityCategory.BNPL_PLATFORM.name,
                avatarColorHex = 0xFF5E96AE,
                cardNumber = "6221061987654321",
                shebaNumber = "IR540540102580009876543210",
                phoneNumber = "021-61930400",
                trustPriority = TrustPriority.HIGH.name,
                description = "اعتبار خرید اقساطی دیجی‌کالا و فروشگاه‌های زنجیره‌ای",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -1)
            )
        )

        // Category: BANK (بانک‌ها -> بانک مهر ایران، بلوبانک)
        val bankMehrId = dao.insertCounterparty(
            CounterpartyEntity(
                name = "بانک قرض‌الحسنه مهر ایران",
                category = EntityCategory.BANK.name,
                avatarColorHex = 0xFF35B8AB,
                cardNumber = "6063731099884412",
                shebaNumber = "IR450600000001009988776655",
                phoneNumber = "021-85201000",
                trustPriority = TrustPriority.HIGH.name,
                description = "شعبه مرکزی ولیعصر — تسهیلات قرض‌الحسنه ۴ درصد",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -4)
            )
        )

        val bluBankId = dao.insertCounterparty(
            CounterpartyEntity(
                name = "بلوبانک (بانک سامان)",
                category = EntityCategory.BANK.name,
                avatarColorHex = 0xFF47B0C4,
                cardNumber = "6219861911223344",
                shebaNumber = "IR120560611828001122334455",
                phoneNumber = "021-87641",
                trustPriority = TrustPriority.HIGH.name,
                description = "وام فوری بلوبانک با بازپرداخت ماهانه خودکار",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -2)
            )
        )

        // Category: INSTITUTION (صندوق و موسسه -> صندوق امید، شرکت پارس)
        val sandoghOmidId = dao.insertCounterparty(
            CounterpartyEntity(
                name = "صندوق قرض‌الحسنه امید خانواده",
                category = EntityCategory.INSTITUTION.name,
                avatarColorHex = 0xFF689EB8,
                cardNumber = "5892101144556677",
                shebaNumber = "IR630150000000112233445566",
                phoneNumber = "09121112233",
                trustPriority = TrustPriority.HIGH.name,
                description = "صندوق وام خانوادگی با قرعه‌کشی ماهانه",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -3)
            )
        )

        val parsTechId = dao.insertCounterparty(
            CounterpartyEntity(
                name = "شرکت فناوری پارس (کارفرما)",
                category = EntityCategory.INSTITUTION.name,
                avatarColorHex = 0xFF53C9BD,
                cardNumber = "6274121190807060",
                shebaNumber = "IR340550011280004455667788",
                phoneNumber = "021-44228800",
                trustPriority = TrustPriority.NORMAL.name,
                description = "طلب قرارداد طراحی و بهینه‌سازی سامانه مالی",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -1)
            )
        )

        // Category: PERSON (اشخاص حقیقی -> رضا محمدی، حاج‌آقا کریمی)
        val rezaId = dao.insertCounterparty(
            CounterpartyEntity(
                name = "رضا محمدی (دوست و همکار)",
                category = EntityCategory.PERSON.name,
                avatarColorHex = 0xFFDAB978,
                cardNumber = "6221061233448899",
                shebaNumber = "IR190540102580001234567890",
                phoneNumber = "09123456789",
                trustPriority = TrustPriority.CRITICAL.name,
                description = "قرض دوستانه قول شرف و حساب دفتری مشترک خرید قطعات",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -1)
            )
        )

        val karimiLandlordId = dao.insertCounterparty(
            CounterpartyEntity(
                name = "حاج‌آقا کریمی (صاحب‌خانه)",
                category = EntityCategory.PERSON.name,
                avatarColorHex = 0xFFC99B68,
                cardNumber = "6104337811229900",
                shebaNumber = "IR910120000000009988771122",
                phoneNumber = "09129988776",
                trustPriority = TrustPriority.CRITICAL.name,
                description = "چک‌های صیادی اجاره‌بها و ودیعه مسکن",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -2)
            )
        )

        // 2. BNPL Obligations under SnappPay & DigiPay
        val snappStart = JalaliCalendarEngine.addJalaliMonths(todayStr, -2)
        val snappLaptopId = dao.insertObligation(
            ObligationEntity(
                counterpartyId = snappPayId,
                title = "خرید اقساطی لپ‌تاپ ایسوس \u2066Vivobook\u2069",
                category = ObligationCategory.BNPL_PURCHASE.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 38_000_000L,
                profitOrFeeToman = 0L,
                downPaymentToman = 8_000_000L,
                installmentCount = 4,
                paymentInterval = PaymentInterval.MONTHLY.name,
                firstDueDateJalali = snappStart,
                trustPriority = TrustPriority.HIGH.name,
                trackingOrCheckCode = "SNP-774120",
                notes = "خرید ۴ قسطه بدون سود از تکنولایف با اسنپ‌پی",
                createdAtJalali = snappStart
            )
        )
        dao.insertInstallments(
            InstallmentScheduleEngine.generateAutoInstallments(
                obligationId = snappLaptopId,
                titlePrefix = "قسط لپ‌تاپ (اسنپ‌پی)",
                netPayableToman = 30_000_000L,
                installmentCount = 4,
                firstDueDateJalali = snappStart,
                interval = PaymentInterval.MONTHLY,
                todayJalali = todayStr
            ).mapIndexed { idx, inst ->
                when (idx) {
                    0 -> inst.copy(
                        paidAmountToman = inst.amountToman,
                        status = InstallmentStatus.PAID.name,
                        paidDateJalali = inst.dueDateJalali,
                        trackingCode = "SNP-PAY-01"
                    )
                    1 -> inst.copy(
                        paidAmountToman = 4_000_000L,
                        status = InstallmentStatus.PARTIAL.name,
                        paidDateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, -15),
                        trackingCode = "SNP-PART-02",
                        note = "۴ میلیون پرداخت شد، ۳.۵ میلیون مانده"
                    )
                    2 -> inst.copy(
                        dueDateJalali = todayStr,
                        status = InstallmentStatus.PENDING.name,
                        note = "سررسید امروز در کیف پول اسنپ‌پی"
                    )
                    else -> inst
                }
            }
        )

        val digiStart = JalaliCalendarEngine.addJalaliMonths(todayStr, -1)
        val digiPhoneId = dao.insertObligation(
            ObligationEntity(
                counterpartyId = digiPayId,
                title = "خرید گوشی سامسونگ \u2066Galaxy A55\u2069",
                category = ObligationCategory.BNPL_PURCHASE.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 24_000_000L,
                profitOrFeeToman = 1_200_000L,
                downPaymentToman = 4_200_000L,
                installmentCount = 6,
                paymentInterval = PaymentInterval.MONTHLY.name,
                firstDueDateJalali = digiStart,
                trustPriority = TrustPriority.HIGH.name,
                trackingOrCheckCode = "DGP-90812",
                notes = "خرید ۶ قسطه با اعتبار دیجی‌پی از دیجی‌کالا",
                createdAtJalali = digiStart
            )
        )
        dao.insertInstallments(
            InstallmentScheduleEngine.generateAutoInstallments(
                obligationId = digiPhoneId,
                titlePrefix = "قسط گوشی سامسونگ (دیجی‌پی)",
                netPayableToman = 21_000_000L,
                installmentCount = 6,
                firstDueDateJalali = digiStart,
                interval = PaymentInterval.MONTHLY,
                todayJalali = todayStr
            ).mapIndexed { idx, inst ->
                if (idx == 0) {
                    inst.copy(
                        paidAmountToman = inst.amountToman,
                        status = InstallmentStatus.PAID.name,
                        paidDateJalali = inst.dueDateJalali,
                        trackingCode = "DGP-PAY-01"
                    )
                } else inst
            }
        )

        // 3. Bank Loans under Bank Mehr & BluBank
        val mehrStart = JalaliCalendarEngine.addJalaliMonths("$currentMonthPrefix/05", -3)
        val mehrLoanId = dao.insertObligation(
            ObligationEntity(
                counterpartyId = bankMehrId,
                title = "وام قرض‌الحسنه بانک مهر ایران",
                category = ObligationCategory.INSTALLMENT_LOAN.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 120_000_000L,
                profitOrFeeToman = 4_800_000L,
                downPaymentToman = 0L,
                installmentCount = 12,
                paymentInterval = PaymentInterval.MONTHLY.name,
                firstDueDateJalali = mehrStart,
                trustPriority = TrustPriority.HIGH.name,
                trackingOrCheckCode = "MEHR-405-8821",
                notes = "کارمزد ۴ درصد سالانه — پرداخت از طریق همراه بانک مهر",
                createdAtJalali = mehrStart
            )
        )
        dao.insertInstallments(
            InstallmentScheduleEngine.generateAutoInstallments(
                obligationId = mehrLoanId,
                titlePrefix = "قسط وام بانک مهر",
                netPayableToman = 124_800_000L,
                installmentCount = 12,
                firstDueDateJalali = mehrStart,
                interval = PaymentInterval.MONTHLY,
                todayJalali = todayStr
            ).mapIndexed { index, item ->
                if (index < 3) {
                    item.copy(
                        paidAmountToman = item.amountToman,
                        status = InstallmentStatus.PAID.name,
                        paidDateJalali = item.dueDateJalali,
                        trackingCode = "TRK-990${index + 1}"
                    )
                } else item
            }
        )

        val bluStart = JalaliCalendarEngine.addJalaliDays(todayStr, 8)
        val bluLoanId = dao.insertObligation(
            ObligationEntity(
                counterpartyId = bluBankId,
                title = "وام فوری بلوبانک (طرح اعتبار پلاس)",
                category = ObligationCategory.INSTALLMENT_LOAN.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 40_000_000L,
                profitOrFeeToman = 3_600_000L,
                downPaymentToman = 0L,
                installmentCount = 6,
                paymentInterval = PaymentInterval.MONTHLY.name,
                firstDueDateJalali = bluStart,
                trustPriority = TrustPriority.HIGH.name,
                trackingOrCheckCode = "BLU-44510",
                notes = "برداشت خودکار از حساب بلوبانک در سررسید",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -1)
            )
        )
        dao.insertInstallments(
            InstallmentScheduleEngine.generateAutoInstallments(
                obligationId = bluLoanId,
                titlePrefix = "قسط وام بلوبانک",
                netPayableToman = 43_600_000L,
                installmentCount = 6,
                firstDueDateJalali = bluStart,
                interval = PaymentInterval.MONTHLY,
                todayJalali = todayStr
            )
        )

        // 4. Personal Debt & Running Ledger under Reza Mohammadi
        val rezaDue = JalaliCalendarEngine.addJalaliDays(todayStr, -3)
        val rezaObligationId = dao.insertObligation(
            ObligationEntity(
                counterpartyId = rezaId,
                title = "حساب دفتری و قرض دستی رضا محمدی",
                category = ObligationCategory.PERSONAL_DEBT.name,
                scheduleMode = ScheduleMode.RUNNING_LEDGER.name,
                principalAmountToman = 18_500_000L,
                profitOrFeeToman = 0L,
                downPaymentToman = 0L,
                installmentCount = 2,
                paymentInterval = PaymentInterval.MONTHLY.name,
                firstDueDateJalali = rezaDue,
                trustPriority = TrustPriority.CRITICAL.name,
                trackingOrCheckCode = "PROMISE-REZA",
                notes = "قول شرف برای تسویه تا پایان هفته + خرید مشترک قطعات",
                createdAtJalali = JalaliCalendarEngine.addJalaliDays(todayStr, -25)
            )
        )
        dao.insertSubRecords(
            listOf(
                LedgerSubRecordEntity(
                    obligationId = rezaObligationId,
                    title = "قرض دستی اولیه (کارت‌به‌کارت)",
                    dateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, -25),
                    amountToman = 12_000_000L,
                    recordType = SubRecordType.CHARGE.name,
                    receiptCode = "CRD-1102"
                ),
                LedgerSubRecordEntity(
                    obligationId = rezaObligationId,
                    title = "خرید مشترک مانیتور ال‌جی",
                    dateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, -14),
                    amountToman = 6_500_000L,
                    recordType = SubRecordType.CHARGE.name,
                    receiptCode = "INV-448"
                ),
                LedgerSubRecordEntity(
                    obligationId = rezaObligationId,
                    title = "پرداخت علی‌الحساب مرحله اول",
                    dateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, -7),
                    amountToman = 5_000_000L,
                    recordType = SubRecordType.PAYMENT.name,
                    receiptCode = "PAY-8812"
                )
            )
        )
        dao.insertInstallments(
            listOf(
                InstallmentEntity(
                    obligationId = rezaObligationId,
                    installmentNumber = 1,
                    title = "پرداخت مرحله اول حساب دفتری رضا",
                    dueDateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, -7),
                    amountToman = 5_000_000L,
                    paidAmountToman = 5_000_000L,
                    status = InstallmentStatus.PAID.name,
                    paidDateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, -7),
                    trackingCode = "PAY-8812"
                ),
                InstallmentEntity(
                    obligationId = rezaObligationId,
                    installmentNumber = 2,
                    title = "تسویه مانده قول شرف رضا محمدی",
                    dueDateJalali = rezaDue,
                    amountToman = 13_500_000L,
                    paidAmountToman = 0L,
                    status = InstallmentStatus.OVERDUE.name,
                    note = "اولویت حیاتی — ۳ روز از تاریخ قول گذشته است"
                )
            )
        )

        // 5. Sayyadi Check for Rent under Karimi Landlord
        val checkDue = JalaliCalendarEngine.addJalaliDays(todayStr, 3)
        val checkObligationId = dao.insertObligation(
            ObligationEntity(
                counterpartyId = karimiLandlordId,
                title = "چک صیادی اجاره‌بهای فصل پاییز",
                category = ObligationCategory.CHECK_OR_BILL.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 24_000_000L,
                profitOrFeeToman = 0L,
                downPaymentToman = 0L,
                installmentCount = 2,
                paymentInterval = PaymentInterval.MONTHLY.name,
                firstDueDateJalali = checkDue,
                trustPriority = TrustPriority.CRITICAL.name,
                trackingOrCheckCode = "SAYYAD-1098443211009876",
                notes = "چک بنفش صیادی ثبت‌شده در سامانه صیاد",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -1)
            )
        )
        dao.insertInstallments(
            listOf(
                InstallmentEntity(
                    obligationId = checkObligationId,
                    installmentNumber = 1,
                    title = "چک صیادی اول اجاره‌بها (۱۰۹۸۴۴۳۲)",
                    dueDateJalali = checkDue,
                    amountToman = 12_000_000L,
                    paidAmountToman = 0L,
                    status = InstallmentStatus.PENDING.name
                ),
                InstallmentEntity(
                    obligationId = checkObligationId,
                    installmentNumber = 2,
                    title = "چک صیادی دوم اجاره‌بها (۱۰۹۸۴۴۳۳)",
                    dueDateJalali = JalaliCalendarEngine.addJalaliMonths(checkDue, 1),
                    amountToman = 12_000_000L,
                    paidAmountToman = 0L,
                    status = InstallmentStatus.PENDING.name
                )
            )
        )

        // 6. Sandogh Omid Loan
        val sandoghStart = JalaliCalendarEngine.addJalaliDays(todayStr, 6)
        val sandoghId = dao.insertObligation(
            ObligationEntity(
                counterpartyId = sandoghOmidId,
                title = "وام صندوق قرض‌الحسنه امید خانواده",
                category = ObligationCategory.INSTALLMENT_LOAN.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 30_000_000L,
                profitOrFeeToman = 600_000L,
                downPaymentToman = 0L,
                installmentCount = 6,
                paymentInterval = PaymentInterval.MONTHLY.name,
                firstDueDateJalali = sandoghStart,
                trustPriority = TrustPriority.HIGH.name,
                trackingOrCheckCode = "OMID-1405-09",
                notes = "کارمزد ۲٪ صندوق خانوادگی",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -1)
            )
        )
        dao.insertInstallments(
            InstallmentScheduleEngine.generateAutoInstallments(
                obligationId = sandoghId,
                titlePrefix = "قسط صندوق امید خانواده",
                netPayableToman = 30_600_000L,
                installmentCount = 6,
                firstDueDateJalali = sandoghStart,
                interval = PaymentInterval.MONTHLY,
                todayJalali = todayStr
            )
        )

        // 7. Receivable from Pars Tech
        val receivableDue = JalaliCalendarEngine.addJalaliDays(todayStr, 5)
        val receivableId = dao.insertObligation(
            ObligationEntity(
                counterpartyId = parsTechId,
                title = "طلب قرارداد طراحی سامانه مالی پارس",
                category = ObligationCategory.PERSONAL_RECEIVABLE.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 45_000_000L,
                profitOrFeeToman = 0L,
                downPaymentToman = 15_000_000L,
                installmentCount = 2,
                paymentInterval = PaymentInterval.MONTHLY.name,
                firstDueDateJalali = receivableDue,
                trustPriority = TrustPriority.HIGH.name,
                trackingOrCheckCode = "CNT-PARS-405",
                notes = "پیش‌پرداخت ۱۵ میلیون دریافت شد؛ دو قسط ۱۵ میلیونی باقی‌مانده",
                createdAtJalali = JalaliCalendarEngine.addJalaliDays(todayStr, -20)
            )
        )
        dao.insertInstallments(
            listOf(
                InstallmentEntity(
                    obligationId = receivableId,
                    installmentNumber = 1,
                    title = "دریافت قسط اول قرارداد پارس",
                    dueDateJalali = receivableDue,
                    amountToman = 15_000_000L,
                    paidAmountToman = 0L,
                    status = InstallmentStatus.PENDING.name
                ),
                InstallmentEntity(
                    obligationId = receivableId,
                    installmentNumber = 2,
                    title = "دریافت تسویه نهایی قرارداد پارس",
                    dueDateJalali = JalaliCalendarEngine.addJalaliMonths(receivableDue, 1),
                    amountToman = 15_000_000L,
                    paidAmountToman = 0L,
                    status = InstallmentStatus.PENDING.name
                )
            )
        )

        // 6. Seed Calendar Events (Loan Due Dates & Payment Milestones for Debug Builds Only)
        val seededCounterparties = dao.getAllCounterpartiesOnce().associateBy { it.id }
        val seededObligations = dao.getAllObligationsOnce().associateBy { it.id }
        val seededInstallments = dao.getAllInstallmentsOnce()
        val calendarEvents = mutableListOf<EventEntity>()

        for (inst in seededInstallments) {
            val ob = seededObligations[inst.obligationId] ?: continue
            val cpName = seededCounterparties[ob.counterpartyId]?.name.orEmpty()
            val eventType = if (ob.categoryEnum == ObligationCategory.CHECK_OR_BILL) {
                EventType.CHECK_MATURITY
            } else {
                EventType.LOAN_DUE_DATE
            }
            calendarEvents.add(
                EventEntity(
                    title = inst.title.ifBlank { ob.title },
                    eventType = eventType.name,
                    dateJalali = JalaliCalendarEngine.normalizeJalaliDate(inst.dueDateJalali),
                    amountToman = inst.effectiveTotalToman,
                    isCompleted = inst.statusEnum == InstallmentStatus.PAID,
                    obligationId = ob.id,
                    installmentId = inst.id,
                    counterpartyName = cpName,
                    notes = inst.note.ifBlank { ob.notes },
                    createdAtJalali = todayStr
                )
            )
        }

        // Add explicit payment milestones across the current and next Jalali months
        calendarEvents.add(
            EventEntity(
                title = "نقطه عطف: عبور از ۵۰٪ تسویه وام بانک مهر",
                eventType = EventType.PAYMENT_MILESTONE.name,
                dateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, 4),
                amountToman = 18_500_000L,
                isCompleted = false,
                counterpartyName = "بانک قرض‌الحسنه مهر ایران",
                notes = "با پرداخت این قسط نیمی از اصل وام مهر ایران تسویه می‌شود.",
                createdAtJalali = todayStr
            )
        )
        calendarEvents.add(
            EventEntity(
                title = "نقطه عطف: تسویه کامل خرید اقساطی اسنپ‌پی",
                eventType = EventType.PAYMENT_MILESTONE.name,
                dateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, 11),
                amountToman = 4_250_000L,
                isCompleted = false,
                counterpartyName = "اسنپ‌پی",
                notes = "آزادسازی کامل سقف اعتبار خرید اقساطی برای ماه آینده",
                createdAtJalali = todayStr
            )
        )
        calendarEvents.add(
            EventEntity(
                title = "یادآور بررسی موجودی حساب پیش از سررسید چک صیادی",
                eventType = EventType.REMINDER.name,
                dateJalali = JalaliCalendarEngine.addJalaliDays(todayStr, 7),
                amountToman = 0L,
                isCompleted = false,
                counterpartyName = "حساب جاری بانکی",
                notes = "اطمینان از موجودی کافی حداقل ۴۸ ساعت پیش از وصول چک",
                createdAtJalali = todayStr
            )
        )
        calendarEvents.add(
            EventEntity(
                title = "نقطه عطف ماهانه: تحقق هدف پس‌انداز اضطراری",
                eventType = EventType.PAYMENT_MILESTONE.name,
                dateJalali = JalaliCalendarEngine.endOfJalaliMonth(todayStr),
                amountToman = 8_000_000L,
                isCompleted = false,
                counterpartyName = "صندوق ذخیره شخصی",
                notes = "انتقال مبلغ پس‌انداز ماهانه پس از پرداخت اقساط اصلی",
                createdAtJalali = todayStr
            )
        )
        // Multi-month payment milestones for realistic debug trend visualization
        calendarEvents.add(
            EventEntity(
                title = "نقطه عطف: تسویه مرحله اول وام مهر و خرید دیجی‌پی",
                eventType = EventType.PAYMENT_MILESTONE.name,
                dateJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -2),
                amountToman = 14_200_000L,
                isCompleted = true,
                counterpartyName = "بانک قرض‌الحسنه مهر ایران",
                notes = "تکمیل مرحله اول بازپرداخت‌های فصلی با خوش‌حسابی کامل",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -2)
            )
        )
        calendarEvents.add(
            EventEntity(
                title = "نقطه عطف: کاهش ۳۰٪ بدهی خریدهای اقساطی",
                eventType = EventType.PAYMENT_MILESTONE.name,
                dateJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -1),
                amountToman = 19_600_000L,
                isCompleted = true,
                counterpartyName = "اسنپ‌پی و دیجی‌پی",
                notes = "پرداخت یکپارچه اقساط ماه گذشته",
                createdAtJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, -1)
            )
        )
        calendarEvents.add(
            EventEntity(
                title = "نقطه عطف: تسویه کامل قسط‌های خرید گوشی دیجی‌پی",
                eventType = EventType.PAYMENT_MILESTONE.name,
                dateJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, 1),
                amountToman = 15_500_000L,
                isCompleted = false,
                counterpartyName = "دیجی‌پی",
                notes = "آزادسازی کامل بودجه خرید کالا پس از پایان این مرحله",
                createdAtJalali = todayStr
            )
        )
        calendarEvents.add(
            EventEntity(
                title = "نقطه عطف: پایان نیمی از اقساط بلوبانک",
                eventType = EventType.PAYMENT_MILESTONE.name,
                dateJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, 2),
                amountToman = 12_800_000L,
                isCompleted = false,
                counterpartyName = "بلوبانک (بانک سامان)",
                notes = "عبور از نقطه میانی تسهیلات فوری بلوبانک",
                createdAtJalali = todayStr
            )
        )
        calendarEvents.add(
            EventEntity(
                title = "نقطه عطف: کاهش فشار اقساط به زیر ۲۰٪ درآمد",
                eventType = EventType.PAYMENT_MILESTONE.name,
                dateJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, 3),
                amountToman = 9_400_000L,
                isCompleted = false,
                counterpartyName = "برنامه آزادی مالی ترازینو",
                notes = "رسیدن به منطقه سبز پایداری مالی",
                createdAtJalali = todayStr
            )
        )
        dao.insertEvents(calendarEvents)

        // 7. Seed Monthly Budget Categories (Debug Builds Only)
        dao.clearAllBudgetCategories()
        dao.insertBudgetCategories(
            listOf(
                BudgetCategoryEntity(
                    name = "مسکن و اجاره",
                    iconKey = BudgetCategoryIconKey.HOUSING.name,
                    colorHex = BudgetCategoryIconKey.HOUSING.colorHex,
                    yearMonthJalali = currentMonthPrefix,
                    monthlyLimitToman = 18_000_000L,
                    actualSpentToman = 18_000_000L,
                    notes = "اجاره ماهانه و شارژ ساختمان",
                    createdAtJalali = todayStr
                ),
                BudgetCategoryEntity(
                    name = "خوراک و سوپرمارکت",
                    iconKey = BudgetCategoryIconKey.FOOD.name,
                    colorHex = BudgetCategoryIconKey.FOOD.colorHex,
                    yearMonthJalali = currentMonthPrefix,
                    monthlyLimitToman = 9_500_000L,
                    actualSpentToman = 6_750_000L,
                    notes = "خرید هفتگی میوه، پروتئین و اقلام ضروری",
                    createdAtJalali = todayStr
                ),
                BudgetCategoryEntity(
                    name = "حمل‌ونقل و سوخت",
                    iconKey = BudgetCategoryIconKey.TRANSPORT.name,
                    colorHex = BudgetCategoryIconKey.TRANSPORT.colorHex,
                    yearMonthJalali = currentMonthPrefix,
                    monthlyLimitToman = 3_200_000L,
                    actualSpentToman = 3_650_000L,
                    notes = "بنزین، تاکسی اینترنتی و سرویس دوره‌ای",
                    createdAtJalali = todayStr
                ),
                BudgetCategoryEntity(
                    name = "قبوض و اینترنت",
                    iconKey = BudgetCategoryIconKey.UTILITIES.name,
                    colorHex = BudgetCategoryIconKey.UTILITIES.colorHex,
                    yearMonthJalali = currentMonthPrefix,
                    monthlyLimitToman = 2_400_000L,
                    actualSpentToman = 1_350_000L,
                    notes = "برق، گاز، آب و اینترنت خانگی/همراه",
                    createdAtJalali = todayStr
                ),
                BudgetCategoryEntity(
                    name = "سلامت و ورزش",
                    iconKey = BudgetCategoryIconKey.HEALTH.name,
                    colorHex = BudgetCategoryIconKey.HEALTH.colorHex,
                    yearMonthJalali = currentMonthPrefix,
                    monthlyLimitToman = 3_000_000L,
                    actualSpentToman = 2_550_000L,
                    notes = "باشگاه، داروخانه و چکاپ ماهانه",
                    createdAtJalali = todayStr
                ),
                BudgetCategoryEntity(
                    name = "تفریح و کافه",
                    iconKey = BudgetCategoryIconKey.ENTERTAINMENT.name,
                    colorHex = BudgetCategoryIconKey.ENTERTAINMENT.colorHex,
                    yearMonthJalali = currentMonthPrefix,
                    monthlyLimitToman = 2_800_000L,
                    actualSpentToman = 1_100_000L,
                    notes = "رستوران، سینما و دورهمی دوستانه",
                    createdAtJalali = todayStr
                )
            )
        )

        // 8. Seed Custom Savings Goals (Debug Builds Only)
        dao.clearAllSavingsGoals()
        val seededBudgets = dao.getAllBudgetCategoriesOnce()
        val housingBudgetId = seededBudgets.firstOrNull { it.iconKey == BudgetCategoryIconKey.HOUSING.name }?.id
        val entertainmentBudgetId = seededBudgets.firstOrNull { it.iconKey == BudgetCategoryIconKey.ENTERTAINMENT.name }?.id
        dao.insertSavingsGoals(
            listOf(
                SavingsGoalEntity(
                    title = "صندوق اضطراری ۶ ماهه",
                    category = SavingsGoalCategory.EMERGENCY_FUND.name,
                    colorHex = SavingsGoalCategory.EMERGENCY_FUND.colorHex,
                    targetAmountToman = 120_000_000L,
                    savedAmountToman = 78_000_000L,
                    monthlyContributionTargetToman = 6_000_000L,
                    targetDateJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, 7),
                    linkedBudgetCategoryId = null,
                    notes = "ذخیره نقدشونده برای هزینه‌های غیرمنتظره",
                    createdAtJalali = todayStr
                ),
                SavingsGoalEntity(
                    title = "ذخیره سفر نوروزی",
                    category = SavingsGoalCategory.TRAVEL.name,
                    colorHex = SavingsGoalCategory.TRAVEL.colorHex,
                    targetAmountToman = 35_000_000L,
                    savedAmountToman = 21_500_000L,
                    monthlyContributionTargetToman = 3_000_000L,
                    targetDateJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, 5),
                    linkedBudgetCategoryId = entertainmentBudgetId,
                    notes = "تامین از صرفه‌جویی بودجه تفریح و کافه",
                    createdAtJalali = todayStr
                ),
                SavingsGoalEntity(
                    title = "افزایش ودیعه مسکن",
                    category = SavingsGoalCategory.HOME_DEPOSIT.name,
                    colorHex = SavingsGoalCategory.HOME_DEPOSIT.colorHex,
                    targetAmountToman = 200_000_000L,
                    savedAmountToman = 64_000_000L,
                    monthlyContributionTargetToman = 10_000_000L,
                    targetDateJalali = JalaliCalendarEngine.addJalaliMonths(todayStr, 12),
                    linkedBudgetCategoryId = housingBudgetId,
                    notes = "پس‌انداز بلندمدت تمدید قرارداد اجاره سال آینده",
                    createdAtJalali = todayStr
                )
            )
        )

        // 9. Seed Recurring Monthly Bills (Rent, Subscriptions, Fixed Utilities)
        dao.clearAllRecurringBills()
        dao.insertRecurringBills(
            listOf(
                RecurringBillEntity(
                    title = "اجاره‌بهای ماهانه آپارتمان",
                    category = RecurringBillCategory.RENT_HOUSING.name,
                    amountToman = 12_000_000L,
                    billingCycle = RecurringBillingCycle.MONTHLY.name,
                    dueDayOfMonth = 1,
                    isActive = true,
                    autoDeductFromBudget = true,
                    lastPaidYearMonthJalali = currentMonthPrefix,
                    notes = "واریز اول هر ماه به حساب صاحب‌خانه",
                    createdAtJalali = todayStr
                ),
                RecurringBillEntity(
                    title = "شارژ و نگهبانی ساختمان",
                    category = RecurringBillCategory.BUILDING_HOA.name,
                    amountToman = 950_000L,
                    billingCycle = RecurringBillingCycle.MONTHLY.name,
                    dueDayOfMonth = 5,
                    isActive = true,
                    autoDeductFromBudget = true,
                    lastPaidYearMonthJalali = currentMonthPrefix,
                    notes = "شارژ ثابت ماهانه مجتمع مسکونی",
                    createdAtJalali = todayStr
                ),
                RecurringBillEntity(
                    title = "اشتراک اینترنت فیبر نوری و موبایل",
                    category = RecurringBillCategory.UTILITIES_INTERNET.name,
                    amountToman = 680_000L,
                    billingCycle = RecurringBillingCycle.MONTHLY.name,
                    dueDayOfMonth = 10,
                    isActive = true,
                    autoDeductFromBudget = true,
                    lastPaidYearMonthJalali = "",
                    notes = "بسته اینترنت خانگی + قبض دائمی همراه",
                    createdAtJalali = todayStr
                ),
                RecurringBillEntity(
                    title = "اشتراک پلتفرم‌های فیلم و موسیقی",
                    category = RecurringBillCategory.SUBSCRIPTION.name,
                    amountToman = 1_350_000L,
                    billingCycle = RecurringBillingCycle.QUARTERLY.name,
                    dueDayOfMonth = 15,
                    isActive = true,
                    autoDeductFromBudget = true,
                    lastPaidYearMonthJalali = "",
                    notes = "تمدید ۳ ماهه فیلیمو و سرویس ابری (معادل ۴۵۰ هزار تومان در ماه)",
                    createdAtJalali = todayStr
                ),
                RecurringBillEntity(
                    title = "شهریه باشگاه ورزشی",
                    category = RecurringBillCategory.INSURANCE_EDUCATION.name,
                    amountToman = 1_400_000L,
                    billingCycle = RecurringBillingCycle.MONTHLY.name,
                    dueDayOfMonth = 3,
                    isActive = true,
                    autoDeductFromBudget = true,
                    lastPaidYearMonthJalali = currentMonthPrefix,
                    notes = "تمدید ماهانه دوره بدنسازی",
                    createdAtJalali = todayStr
                )
            )
        )

        return true
    }
}
