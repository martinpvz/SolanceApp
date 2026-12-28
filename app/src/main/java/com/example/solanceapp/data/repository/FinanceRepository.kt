package com.example.solanceapp.data.repository

import androidx.room.withTransaction
import com.example.solanceapp.data.dao.CreditCardDao
import com.example.solanceapp.data.dao.PaymentDao
import com.example.solanceapp.data.dao.TransactionDao
import com.example.solanceapp.data.dao.UserProfileDao
import com.example.solanceapp.data.dao.InstallmentPaymentDao
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.model.Cashback
import com.example.solanceapp.data.model.Reward
import com.example.solanceapp.data.model.RewardKind
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.CategoryBudget
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.StatementCheck
import com.example.solanceapp.data.model.Tags
import com.example.solanceapp.data.model.AdditionalCard
import com.example.solanceapp.data.model.Additionals
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.data.model.Receipt
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.utils.SharedPurchases
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.UserProfile
import com.example.solanceapp.data.model.InstallmentPayment
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.CardFinancialSnapshot
import com.example.solanceapp.utils.FinanceCalculator
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PaymentAllocationCalculator
import kotlinx.coroutines.flow.Flow

class FinanceRepository(
    private val database: AppDatabase,
    private val creditCardDao: CreditCardDao,
    private val transactionDao: TransactionDao,
    private val paymentDao: PaymentDao,
    private val userProfileDao: UserProfileDao,
    private val installmentPaymentDao: InstallmentPaymentDao
) {
    suspend fun <T> runInTransaction(block: suspend () -> T): T =
        database.withTransaction { block() }

    // Credit Card operations
    fun getAllCards(): Flow<List<CreditCard>> = creditCardDao.getAllCards()

    fun getCardById(cardId: Long): Flow<CreditCard?> = creditCardDao.getCardById(cardId)

    suspend fun insertCard(card: CreditCard): Long {
        require(card.id == 0L) { "Una tarjeta existente debe actualizarse, no insertarse" }
        return creditCardDao.insertCard(normalizeCard(card))
    }

    suspend fun updateCard(card: CreditCard) = database.withTransaction {
        val previous = creditCardDao.getCardByIdOnce(card.id)
        creditCardDao.updateCard(normalizeCard(card))
        // Las mensualidades se guardan con las fechas de cada corte: si cambian, se vuelven a repartir.
        if (previous != null && (previous.cutoffDay != card.cutoffDay || previous.paymentDueDay != card.paymentDueDay)) {
            rebuildInstallmentAllocationsForCard(card.id)
        }
    }

    suspend fun deleteCard(card: CreditCard) = creditCardDao.deleteCard(card)

    // Transaction operations
    fun getTransactionsByCard(cardId: Long): Flow<List<Transaction>> =
        transactionDao.getTransactionsByCard(cardId)

    fun getAllTransactions(): Flow<List<Transaction>> = transactionDao.getAllTransactions()

    fun getTransactionById(transactionId: Long): Flow<Transaction?> =
        transactionDao.getTransactionById(transactionId)

    suspend fun insertTransaction(transaction: Transaction): Long {
        require(transaction.id == 0L) { "Una transacción existente debe actualizarse, no insertarse" }
        return transactionDao.insertTransaction(normalizeTransaction(transaction))
    }

    /** El recordatorio se queda como esté: puede sonar y cambiar mientras se edita la compra. */
    suspend fun updateTransaction(transaction: Transaction) = database.withTransaction {
        val reminder = transactionDao.getReminder(transaction.id) ?: transaction.reminder
        transactionDao.updateTransaction(normalizeTransaction(transaction).copy(reminder = reminder))
    }

    fun getTransactionsWithReminder(): Flow<List<Transaction>> = transactionDao.getTransactionsWithReminder()

    suspend fun setReminder(transactionId: Long, reminder: Reminder?) = transactionDao.setReminder(transactionId, reminder?.format().orEmpty())

    suspend fun deleteTransaction(transaction: Transaction) = database.withTransaction {
        // Un pago es un movimiento real de la cuenta y transactionId solo es contexto.
        // La FK SET_NULL conserva esos pagos como movimientos generales de la tarjeta.
        // Una devolución, en cambio, no existe sin su compra: si quedara suelta, restaría de más.
        paymentDao.getPaymentsByTransactionOnce(transaction.id).filterNot { it.isPayment }.forEach { paymentDao.deletePaymentById(it.id) }
        transactionDao.deleteTransaction(transaction)
    }

    // Payment operations
    fun getAllPayments(): Flow<List<Payment>> = paymentDao.getAllPayments()

    fun getPaymentsByCard(cardId: Long): Flow<List<Payment>> =
        paymentDao.getPaymentsByCard(cardId)

    fun getPaymentsByTransaction(transactionId: Long): Flow<List<Payment>> =
        paymentDao.getPaymentsByTransaction(transactionId)

    fun getPaymentById(paymentId: Long): Flow<Payment?> =
        paymentDao.getPaymentById(paymentId)

    suspend fun insertPayment(payment: Payment): Long {
        require(payment.id == 0L) { "Un pago existente debe actualizarse, no insertarse" }
        return paymentDao.insertPayment(normalizePayment(payment))
    }

    suspend fun calculateCardFinancialSnapshot(
        cardId: Long,
        asOfMillis: Long = System.currentTimeMillis(),
    ): CardFinancialSnapshot = database.withTransaction {
        val card = requireNotNull(creditCardDao.getCardByIdOnce(cardId)) { "Tarjeta no encontrada" }
        FinanceCalculator.calculate(
            card = card,
            transactions = transactionDao.getTransactionsByCardOnce(cardId),
            payments = paymentDao.getPaymentsByCardOnce(cardId),
            asOfMillis = asOfMillis,
        )
    }

    /** Captura consistente para respaldo: todas las tablas se leen en la misma transacción. */
    suspend fun createBackupSnapshot(): FinanceBackupSnapshot = database.withTransaction {
        FinanceBackupSnapshot(
            userProfile = userProfileDao.getUserProfileOnce(),
            cards = creditCardDao.getAllCardsOnce().map { card ->
                CardBackupSnapshot(
                    card = card,
                    transactions = transactionDao.getTransactionsByCardOnce(card.id),
                    payments = paymentDao.getPaymentsByCardOnce(card.id),
                )
            },
            recurring = database.planningDao().recurringOnce(),
            budgets = database.planningDao().budgetsOnce(),
            merchantRules = database.planningDao().merchantRulesOnce(),
            statementChecks = database.planningDao().statementChecksOnce(),
        )
    }

    /** Suscripciones y presupuestos de un respaldo, con los ids de tarjeta que recibieron al importarse. */
    suspend fun restorePlanning(recurring: List<RecurringExpense>, budgets: List<CategoryBudget>,
        merchantRules: List<MerchantRule> = emptyList(), statementChecks: List<StatementCheck> = emptyList()) {
        database.planningDao().upsertMerchantRules(merchantRules)
        statementChecks.forEach { database.planningDao().upsertStatementCheck(it) }
        recurring.forEach { database.planningDao().upsertRecurring(
            it.copy(id = 0, lastTransactionId = null, description = it.description.trim(), amount = MoneyMath.normalize(it.amount)),
        ) }
        budgets.forEach { database.planningDao().upsertBudget(it.copy(monthlyLimit = MoneyMath.normalize(it.monthlyLimit))) }
    }

    /**
     * Guarda o edita un pago y reconstruye sus asignaciones MSI en una sola
     * transacción. El excedente de una compra se conserva como saldo a favor.
     */
    suspend fun savePaymentAtomic(payment: Payment): Long = database.withTransaction {
        val normalized = normalizePayment(payment)
        val existingPayment = normalized.id.takeIf { it > 0L }
            ?.let { paymentDao.getPaymentByIdOnce(it) }
        require(normalized.id <= 0L || existingPayment != null) {
            "El pago que intentas editar ya no existe"
        }
        require(existingPayment == null || existingPayment.cardId == normalized.cardId) {
            "No se puede mover un pago existente a otra tarjeta"
        }

        normalized.transactionId?.let { transactionId ->
            val transaction = requireNotNull(transactionDao.getTransactionByIdOnce(transactionId)) {
                "La transacción asociada ya no existe"
            }
            require(transaction.cardId == normalized.cardId) {
                "El pago y la transacción pertenecen a tarjetas diferentes"
            }
            require(!BillingPeriodUtils.isBeforeCalendarDay(normalized.date, transaction.date)) {
                "La fecha del pago no puede ser anterior a la compra"
            }
            if (!normalized.isPayment) {
                val returned = MoneyMath.sumMinor(paymentDao.getPaymentsByTransactionOnce(transactionId)
                    .filter { !it.isPayment && it.id != normalized.id }.map { it.amount })
                require(returned + MoneyMath.toMinor(normalized.amount) <= MoneyMath.toMinor(transaction.amount)) {
                    "No te pueden devolver más de lo que costó la compra"
                }
            }
        }

        // Se conserva un solo movimiento bancario. transactionId es contexto visual;
        // las asignaciones MSI se limitan al principal y el resto queda como saldo a favor.
        val paymentId = if (existingPayment != null) {
            paymentDao.updatePayment(normalized)
            normalized.id
        } else {
            paymentDao.insertPayment(normalized.copy(id = 0L))
        }

        listOfNotNull(existingPayment?.transactionId, normalized.transactionId)
            .distinct()
            .forEach { affectedTransactionId ->
                val transaction = transactionDao.getTransactionByIdOnce(affectedTransactionId)
                    ?: return@forEach
                if (transaction.isInstallment) {
                    val card = requireNotNull(creditCardDao.getCardByIdOnce(transaction.cardId)) {
                        "Tarjeta no encontrada"
                    }
                    rebuildInstallmentAllocations(transaction, card)
                } else {
                    val linkedPaidMinor = MoneyMath.sumMinor(
                        paymentDao.getPaymentsByTransactionOnce(transaction.id).map { it.amount }
                    )
                    if (transaction.markedAsPaid &&
                        linkedPaidMinor >= MoneyMath.toMinor(transaction.amount)
                    ) {
                        transactionDao.updateTransaction(
                            transaction.copy(markedAsPaid = false, markedAsPaidDate = null)
                        )
                    }
                }
            }

        paymentId
    }

    /**
     * Paga lo que falta de una compra. El monto se calcula aquí mismo, con los datos del momento:
     * repetir la acción no paga dos veces. Nulo si la compra ya no existe o ya no debe nada.
     */
    suspend fun settleTransaction(transactionId: Long): SettledExpense? = database.withTransaction {
        val transaction = transactionDao.getTransactionByIdOnce(transactionId) ?: return@withTransaction null
        val now = System.currentTimeMillis()
        // Una compra con fecha futura todavía no se debe, y un pago no puede ser anterior a su compra.
        if (BillingPeriodUtils.isBeforeCalendarDay(now, transaction.date)) return@withTransaction null
        val remaining = PaymentAllocationCalculator.allocate(
            transactionDao.getTransactionsByCardOnce(transaction.cardId), paymentDao.getPaymentsByCardOnce(transaction.cardId), now,
        ).getValue(transactionId).remainingAmount
        if (MoneyMath.toMinor(remaining) <= 0L) return@withTransaction null
        val payment = Payment(cardId = transaction.cardId, transactionId = transactionId, amount = remaining, date = now)
        SettledExpense(savePaymentAtomic(payment), transaction, remaining)
    }

    /** Si alguien más todavía debe parte de esa compra. */
    suspend fun isOwedByOthers(transactionId: Long): Boolean = database.withTransaction {
        val transaction = transactionDao.getTransactionByIdOnce(transactionId) ?: return@withTransaction false
        val allocation = PaymentAllocationCalculator.allocate(transactionDao.getTransactionsByCardOnce(transaction.cardId), paymentDao.getPaymentsByCardOnce(transaction.cardId))
        MoneyMath.toMinor(allocation[transactionId]?.owedByOthers ?: 0.0) > 0L
    }

    /**
     * Alguien te dio dinero a ti: baja lo que esa persona debe, no el saldo de la tarjeta. Sin [transactionId]
     * se reparte entre sus compras de la tarjeta, primero lo que ya vence. Devuelve cómo estaban, para deshacerlo.
     */
    suspend fun receiveFrom(person: String, cardId: Long, transactionId: Long?, amount: Double, date: Long): Map<Long, String> = database.withTransaction {
        val card = requireNotNull(creditCardDao.getCardByIdOnce(cardId)) { "Tarjeta no encontrada" }
        val now = System.currentTimeMillis()
        val transactions = transactionDao.getTransactionsByCardOnce(cardId)
        val allocations = PaymentAllocationCalculator.allocate(transactions, paymentDao.getPaymentsByCardOnce(cardId), now)
        // Cada compra con lo que ya vence y lo que falta en total.
        val pending = transactions.filter { (transactionId == null && it.date <= now) || it.id == transactionId }.sortedWith(compareBy({ it.date }, { it.id })).mapNotNull { purchase ->
            val allocation = allocations.getValue(purchase.id)
            val balance = allocation.people.firstOrNull { !it.isYou && Split.same(it.name, person) }?.takeUnless { it.settled } ?: return@mapNotNull null
            val due = if (purchase.isInstallment) SharedPurchases.plan(purchase, balance, allocation.refunded, SharedPurchases.billedMonths(purchase, card, now)).dueNow else balance.owes
            Triple(purchase, MoneyMath.toMinor(due), MoneyMath.toMinor(balance.owes))
        }
        var left = MoneyMath.toMinor(amount)
        require(left > 0L) { "El pago debe ser mayor a cero" }
        require(left <= pending.sumOf { it.third }) { "$person solo debe ${FormatUtils.formatCurrency(MoneyMath.fromMinor(pending.sumOf { it.third }))}" }
        val taken = LongArray(pending.size)
        listOf<(Triple<Transaction, Long, Long>) -> Long>({ it.second }, { it.third }).forEach { limit ->
            pending.forEachIndexed { index, item -> minOf(left, limit(item) - taken[index]).takeIf { it > 0L }?.let { taken[index] += it; left -= it } }
        }
        pending.mapIndexedNotNull { index, (purchase) ->
            if (taken[index] <= 0L) return@mapIndexedNotNull null
            transactionDao.updateTransaction(purchase.copy(split = Split.format(Split.parse(purchase.split).map {
                if (!it.isYou && Split.same(it.name, person)) it.copy(receipts = it.receipts + Receipt(taken[index], date)) else it
            })))
            purchase.id to purchase.split
        }.toMap()
    }

    /** Regresa los repartos a como estaban. */
    suspend fun restoreSplits(previous: Map<Long, String>) = database.withTransaction {
        previous.forEach { (id, split) -> transactionDao.getTransactionByIdOnce(id)?.let { transactionDao.updateTransaction(it.copy(split = split)) } }
    }

    /** Agrega o corrige una tarjeta adicional. Si cambia el nombre, cambia también en sus compras y pagos. */
    suspend fun saveAdditional(cardId: Long, previous: AdditionalCard?, additional: AdditionalCard) = database.withTransaction {
        val name = Split.cleanName(additional.name)
        val card = requireNotNull(creditCardDao.getCardByIdOnce(cardId)) { "Tarjeta no encontrada" }
        require(name.isNotEmpty()) { "Escribe de quién es" }
        require(additional.digits.length == 4 && additional.digits.all(Char::isDigit)) { "Escribe los últimos 4 dígitos" }
        val rest = card.additionalCards.filter { it != previous }
        require(additional.digits != card.lastFourDigits && rest.none { it.digits == additional.digits }) { "Esa terminación ya está en esta tarjeta" }
        creditCardDao.updateCard(normalizeCard(card.copy(additionals = Additionals.format(rest + additional.copy(name = name)))))
        if (previous != null && previous.name != name) renamePerson(previous.name, name)
    }

    suspend fun deleteAdditional(cardId: Long, additional: AdditionalCard) = database.withTransaction {
        creditCardDao.getCardByIdOnce(cardId)?.let { creditCardDao.updateCard(normalizeCard(it.copy(additionals = Additionals.format(it.additionalCards - additional)))) }
        Unit
    }

    private suspend fun renamePerson(from: String, to: String) {
        creditCardDao.getAllCardsOnce().forEach { card ->
            val additionals = Additionals.format(card.additionalCards.map { if (Split.same(it.name, from)) it.copy(name = to) else it })
            if (additionals != card.additionals) creditCardDao.updateCard(card.copy(additionals = additionals))
            transactionDao.getTransactionsByCardOnce(card.id).forEach { purchase ->
                val split = Split.rename(purchase.split, from, to)
                if (split != purchase.split) transactionDao.updateTransaction(purchase.copy(split = split))
            }
            paymentDao.getPaymentsByCardOnce(card.id).filter { it.person != null && Split.same(it.person, from) }
                .forEach { paymentDao.updatePayment(it.copy(person = to)) }
        }
    }

    /** Quita ese pago y devuelve la marca de "Apartada" que tenía la compra. */
    suspend fun undoSettle(settled: SettledExpense) = database.withTransaction {
        deletePaymentAndReconcile(settled.paymentId)
        if (settled.transaction.markedAsPaid) transactionDao.getTransactionByIdOnce(settled.transaction.id)?.let {
            transactionDao.updateTransaction(it.copy(markedAsPaid = true, markedAsPaidDate = settled.transaction.markedAsPaidDate))
        }
    }

    suspend fun deletePaymentAndReconcile(paymentId: Long) = database.withTransaction {
        val payment = paymentDao.getPaymentByIdOnce(paymentId) ?: return@withTransaction
        installmentPaymentDao.deleteInstallmentPaymentsByPayment(paymentId)
        paymentDao.deletePaymentById(paymentId)
        payment.transactionId?.let { transactionId ->
            transactionDao.getTransactionByIdOnce(transactionId)
                ?.takeIf { it.isInstallment }
                ?.let { transaction ->
                    creditCardDao.getCardByIdOnce(transaction.cardId)?.let { card ->
                        rebuildInstallmentAllocations(transaction, card)
                    }
                }
        }
    }

    // User Profile operations
    fun getUserProfile(): Flow<UserProfile?> = userProfileDao.getUserProfile()

    suspend fun upsertUserProfile(profile: UserProfile) =
        userProfileDao.upsertUserProfile(normalizeProfile(profile))
    
    // Installment Payment operations
    fun getInstallmentPaymentsByTransaction(transactionId: Long): Flow<List<InstallmentPayment>> =
        installmentPaymentDao.getInstallmentPaymentsByTransaction(transactionId)
    
    private suspend fun rebuildInstallmentAllocations(
        transaction: Transaction,
        card: CreditCard,
    ): Int {
        installmentPaymentDao.deleteInstallmentPaymentsByTransaction(transaction.id)
        val paidByMonth = mutableMapOf<Int, Long>()
        val records = mutableListOf<InstallmentPayment>()

        paymentDao.getPaymentsByTransactionOnce(transaction.id)
            // Lo devuelto va primero y desde el último mes: cancela lo que ya no se cobrará, no lo que sigue.
            .sortedWith(compareBy<Payment> { it.isPayment }.thenBy { it.date }.thenBy { it.id })
            .forEach { payment ->
                var remainingMinor = MoneyMath.toMinor(payment.amount)
                val period = BillingPeriodUtils.getCurrentBillingPeriodAt(
                    card.cutoffDay,
                    card.paymentDueDay,
                    payment.date,
                )
                val periodMonth = InstallmentManager.getInstallmentMonthForPeriod(
                    transaction,
                    period,
                    card.cutoffDay,
                    card.paymentDueDay,
                )

                val months = 1..transaction.installmentMonths
                for (month in if (payment.isPayment) months else months.reversed()) {
                    if (remainingMinor <= 0L) break
                    val targetMinor = MoneyMath.toMinor(
                        InstallmentManager.getInstallmentTargetAmount(transaction, month)
                    )
                    val alreadyPaid = paidByMonth[month] ?: 0L
                    val pendingMinor = (targetMinor - alreadyPaid).coerceAtLeast(0L)
                    if (pendingMinor == 0L) continue

                    val assigned = minOf(remainingMinor, pendingMinor)
                    records += InstallmentPayment(
                        transactionId = transaction.id,
                        paymentId = payment.id,
                        periodStartDate = period.startDate,
                        periodEndDate = period.endDate,
                        monthNumber = month,
                        amount = MoneyMath.fromMinor(assigned),
                        isPrepayment = payment.isPayment && periodMonth != null && month > periodMonth,
                    )
                    paidByMonth[month] = alreadyPaid + assigned
                    remainingMinor -= assigned
                }
            }

        if (records.isNotEmpty()) installmentPaymentDao.insertInstallmentPayments(records)

        val fullyPaidMonths = (1..transaction.installmentMonths).count { month ->
            val target = MoneyMath.toMinor(
                InstallmentManager.getInstallmentTargetAmount(transaction, month)
            )
            (paidByMonth[month] ?: 0L) >= target
        }
        val prepaidMonths = records.filter { it.isPrepayment }
            .map { it.monthNumber }
            .distinct()
            .count { month ->
                val target = MoneyMath.toMinor(
                    InstallmentManager.getInstallmentTargetAmount(transaction, month)
                )
                (paidByMonth[month] ?: 0L) >= target
            }
        val linkedPaidMinor = MoneyMath.sumMinor(
            paymentDao.getPaymentsByTransactionOnce(transaction.id).map { it.amount }
        )
        transactionDao.updateTransaction(
            transaction.copy(
                installmentsPaid = fullyPaidMonths,
                installmentsPrepaid = prepaidMonths,
                markedAsPaid = if (linkedPaidMinor >= MoneyMath.toMinor(transaction.amount)) {
                    false
                } else {
                    transaction.markedAsPaid
                },
                markedAsPaidDate = if (linkedPaidMinor >= MoneyMath.toMinor(transaction.amount)) {
                    null
                } else {
                    transaction.markedAsPaidDate
                },
            )
        )
        return records.size
    }

    suspend fun rebuildInstallmentAllocationsForCard(cardId: Long): Int = database.withTransaction {
        val card = creditCardDao.getCardByIdOnce(cardId) ?: return@withTransaction 0
        transactionDao.getTransactionsByCardOnce(cardId)
            .sumOf { transaction ->
                if (transaction.isInstallment) {
                    rebuildInstallmentAllocations(transaction, card)
                } else {
                    val linkedPaidMinor = MoneyMath.sumMinor(
                        paymentDao.getPaymentsByTransactionOnce(transaction.id).map { it.amount }
                    )
                    if (transaction.markedAsPaid &&
                        linkedPaidMinor >= MoneyMath.toMinor(transaction.amount)
                    ) {
                        transactionDao.updateTransaction(
                            transaction.copy(markedAsPaid = false, markedAsPaidDate = null)
                        )
                    }
                    0
                }
            }
    }

    suspend fun hasProfile(): Boolean = userProfileDao.hasProfile() > 0

    suspend fun clearAllData() = database.withTransaction {
        database.planningDao().run {
            deleteAllDetected()
            deleteAllRecurring()
            deleteAllBudgets()
            deleteAllMerchantRules()
            deleteAllStatementChecks()
        }
        installmentPaymentDao.deleteAllInstallments()
        paymentDao.deleteAllPayments()
        transactionDao.deleteAllTransactions()
        creditCardDao.deleteAllCards()
        userProfileDao.deleteAll()
    }

    private fun normalizeCard(card: CreditCard): CreditCard {
        val limit = MoneyMath.requireValidMajor(card.creditLimit, "límite de crédito")
        val nickname = card.cardNickname.trim()
        require(nickname.isNotEmpty()) { "El nombre de la tarjeta es obligatorio" }
        require(nickname.length <= 30) { "El nombre de la tarjeta es demasiado largo" }
        require(limit > 0.0) { "El límite de crédito debe ser mayor a cero" }
        require(card.cutoffDay in 1..31) { "El día de corte debe estar entre 1 y 31" }
        require(card.paymentDueDay in 1..31) { "El día de pago debe estar entre 1 y 31" }
        require(card.lastFourDigits.length == 4 && card.lastFourDigits.all(Char::isDigit)) {
            "Los últimos dígitos de la tarjeta no son válidos"
        }
        require(card.daysBeforeCutoff in 0..31 && card.daysBeforePayment in 0..31) {
            "Los días de anticipación de las alertas no son válidos"
        }
        require(card.annualFeeMonth == null || card.annualFeeMonth in 1..12) { "El mes de la anualidad no es válido" }
        val fee = MoneyMath.requireValidMajor(card.annualFee, "monto de la anualidad")
        val goal = MoneyMath.requireValidMajor(card.waiverSpend, "gasto para no pagarla")
        require(fee >= 0 && goal >= 0) { "La anualidad no puede ser negativa" }
        return card.copy(
            cardNickname = nickname, creditLimit = limit, annualFee = fee,
            // Sin anualidad no hay nada que perdonar.
            waiverSpend = if (fee > 0) goal else 0.0,
            annualFeeMonth = card.annualFeeMonth.takeIf { fee > 0 }, waiverPeriod = card.waiverPeriod.takeIf { fee > 0 && goal > 0 },
            // Una tarjeta que da millas o puntos no da también cashback.
            cashback = if (card.reward == null || card.reward?.kind == RewardKind.CASHBACK) Cashback.format(Cashback.parse(card.cashback)) else "",
            rewards = Reward.format(card.reward),
            additionals = Additionals.format(card.additionalCards.filter { it.digits != card.lastFourDigits }),
        )
    }

    private fun normalizeTransaction(transaction: Transaction): Transaction {
        val amount = MoneyMath.requireValidMajor(transaction.amount)
        val description = transaction.description.trim()
        require(description.isNotEmpty()) { "La descripción es obligatoria" }
        require(amount > 0.0) { "El monto debe ser mayor a cero" }
        if (transaction.isInstallment) {
            require(transaction.installmentMonths in 1..60) { "El plazo MSI debe estar entre 1 y 60 meses" }
            require(MoneyMath.toMinor(amount) >= transaction.installmentMonths) {
                "El monto MSI no alcanza para repartir al menos un centavo por mes"
            }
        }
        // El importe en otra moneda es informativo: si llega incompleto se omite, no se pierde la compra.
        val currency = transaction.originalCurrency?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val foreign = transaction.originalAmount?.takeIf { it.isFinite() && it > 0 && currency != null }
        return transaction.copy(
            originalAmount = foreign,
            originalCurrency = currency.takeIf { foreign != null },
            description = description,
            notes = transaction.notes.trim(),
            amount = amount,
            tags = Tags.join(transaction.tagList),
            split = Split.normalize(transaction.split),
            reminder = Reminder.normalize(transaction.reminder),
            installmentMonthlyAmount = if (transaction.isInstallment) {
                MoneyMath.installmentAmount(amount, transaction.installmentMonths, 1)
            } else {
                0.0
            },
            installmentMonths = if (transaction.isInstallment) transaction.installmentMonths else 0,
            installmentsPaid = if (transaction.isInstallment) transaction.installmentsPaid else 0,
            installmentsPrepaid = if (transaction.isInstallment) transaction.installmentsPrepaid else 0,
        )
    }

    private fun normalizePayment(payment: Payment): Payment {
        val amount = MoneyMath.requireValidMajor(payment.amount)
        require(amount > 0.0) { "El pago debe ser mayor a cero" }
        return payment.copy(amount = amount, notes = payment.notes.trim(), category = payment.category.takeUnless { payment.isPayment },
            person = payment.person?.takeIf { payment.isPayment }?.let(Split::cleanName)?.takeIf { it.isNotEmpty() })
    }

    private fun normalizeProfile(profile: UserProfile): UserProfile {
        val name = profile.nombre.trim()
        val lastName = profile.apellidos.trim()
        val email = profile.email.trim()
        val phone = profile.telefono.trim()
        require(name.length <= 80 && lastName.length <= 100) {
            "El nombre del perfil es demasiado largo"
        }
        require(email.length <= 254 && phone.length <= 30) {
            "Los datos de contacto son demasiado largos"
        }
        return profile.copy(
            id = 1L,
            nombre = name,
            apellidos = lastName,
            email = email,
            telefono = phone,
            monedaPreferida = "MXN",
        )
    }

}

/** Una compra recién pagada por completo; [transaction] es como estaba antes. */
data class SettledExpense(val paymentId: Long, val transaction: Transaction, val amount: Double)

data class FinanceBackupSnapshot(
    val userProfile: UserProfile?,
    val cards: List<CardBackupSnapshot>,
    val recurring: List<RecurringExpense> = emptyList(),
    val budgets: List<CategoryBudget> = emptyList(),
    val merchantRules: List<MerchantRule> = emptyList(),
    val statementChecks: List<StatementCheck> = emptyList(),
)

data class CardBackupSnapshot(
    val card: CreditCard,
    val transactions: List<Transaction>,
    val payments: List<Payment>,
)
