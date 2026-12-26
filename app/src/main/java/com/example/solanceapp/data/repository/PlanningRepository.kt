package com.example.solanceapp.data.repository

import androidx.room.withTransaction
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.model.CategoryBudget
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.DetectionStatus
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.data.model.PurchaseReport
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.StatementCheck
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.utils.BudgetCalculator
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.DetectedCardMatcher
import com.example.solanceapp.utils.MerchantCatalog
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PriceRise
import com.example.solanceapp.utils.PriceWatch
import com.example.solanceapp.utils.PurchaseMatcher
import com.example.solanceapp.utils.RecurringPlanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Resultado de leer un aviso. Solo [New] merece una notificación nueva. */
sealed interface DetectionOutcome {
    class New(val purchase: DetectedPurchase, val card: CreditCard?, val duplicateOf: Transaction?) : DetectionOutcome
    /** Se completó una compra ya conocida; si sigue pendiente, su notificación se actualiza. */
    class Merged(val purchase: DetectedPurchase, val card: CreditCard?, val duplicateOf: Transaction?) : DetectionOutcome
    data object Ignored : DetectionOutcome
}

class SavedPurchase(val transaction: Transaction, val card: CreditCard)

/** Compras detectadas, gastos recurrentes y presupuestos. */
@Singleton
class PlanningRepository @Inject constructor(
    private val database: AppDatabase,
    private val finance: FinanceRepository,
) {
    private val dao get() = database.planningDao()

    /** El banco y la cartera avisan casi a la vez: sin turno, ambos se creerían los primeros. */
    private val detectionLock = Mutex()

    // --- Compras detectadas

    val pending: Flow<List<DetectedPurchase>> get() = dao.pendingPurchases()

    /** Detecciones que ya son una compra registrada. */
    val savedDetections: Flow<List<DetectedPurchase>> get() = dao.savedDetections()

    suspend fun detected(id: Long): DetectedPurchase? = dao.detectedPurchase(id)

    suspend fun record(notice: PurchaseReport): DetectionOutcome = detectionLock.withLock {
        database.withTransaction {
            val rules = dao.merchantRulesOnce().associateBy { it.key }
            // El nombre aprendido se pone desde el principio: así dos avisos de la misma compra se siguen reconociendo.
            val rule = rules[ruleKey(MerchantCatalog.resolve(notice.merchant).name)]
            val report = if (rule == null) notice else notice.copy(merchant = rule.name)
            dao.pruneDetected(report.postedAt - RETENTION_MILLIS)
            val cards = database.creditCardDao().getAllCardsOnce()
            val known = dao.detectedSince(report.postedAt - RECENT_MILLIS)
            when (val match = PurchaseMatcher.match(report, known)) {
                is PurchaseMatcher.Match.Repeated -> DetectionOutcome.Ignored
                is PurchaseMatcher.Match.SamePurchase -> {
                    val merged = PurchaseMatcher.merge(match.purchase, report).let { joined ->
                        (rule ?: rules[ruleKey(joined.merchant)])?.let { joined.copy(merchant = it.name, category = it.category) } ?: joined
                    }.withCard(cards)
                    dao.updateDetected(merged)
                    if (merged.status == DetectionStatus.PENDING) {
                        DetectionOutcome.Merged(merged, cards.find { it.id == merged.cardId }, duplicateOf(merged))
                    } else DetectionOutcome.Ignored
                }
                PurchaseMatcher.Match.New -> {
                    val merchant = MerchantCatalog.resolve(report.merchant)
                    val purchase = DetectedPurchase(
                        amount = MoneyMath.normalize(report.amount),
                        currencyCode = report.currencyCode.uppercase(),
                        merchant = rule?.name ?: merchant.name,
                        category = rule?.category ?: merchant.category ?: "General",
                        cardLastDigits = report.cardLastDigits,
                        bankName = report.bankName,
                        installmentMonths = report.installmentMonths,
                        postedAt = report.postedAt,
                        reports = PurchaseMatcher.encode(report),
                    ).withCard(cards)
                    val charged = autoRegistered(purchase)
                    val stored = if (charged == null) purchase
                    else purchase.copy(status = DetectionStatus.SAVED, transactionId = charged.id)
                    val saved = stored.copy(id = dao.insertDetected(stored))
                    if (charged != null) DetectionOutcome.Ignored
                    else DetectionOutcome.New(saved, cards.find { it.id == saved.cardId }, duplicateOf(saved))
                }
            }
        }
    }

    private fun DetectedPurchase.withCard(cards: List<CreditCard>): DetectedPurchase =
        copy(cardId = DetectedCardMatcher.match(cards, cardLastDigits, bankName)?.id ?: cardId)

    /** La suscripción ya se registró sola y ahora llega el aviso del banco. */
    private suspend fun autoRegistered(purchase: DetectedPurchase): Transaction? {
        if (!purchase.isMxn) return null
        val day = Instant.ofEpochMilli(purchase.postedAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val expenses = dao.recurringOnce().filter { it.lastTransactionId != null && (purchase.cardId == null || purchase.cardId == it.cardId) }
        val charges = database.transactionDao().getTransactionsByIdsOnce(expenses.mapNotNull { it.lastTransactionId }).associateBy { it.id }
        return expenses.firstNotNullOfOrNull { expense ->
            charges[expense.lastTransactionId]
                ?.takeIf { PurchaseMatcher.isRecurringCharge(expense.cardId, purchase.merchant, purchase.amount, day, it) }
        }
    }

    suspend fun duplicateOf(purchase: DetectedPurchase): Transaction? =
        Instant.ofEpochMilli(purchase.postedAt).atZone(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneId.systemDefault()).let { day ->
            PurchaseMatcher.alreadyRegistered(
                purchase, database.transactionDao().getTransactionsBetweenOnce(day.toInstant().toEpochMilli(), day.plusDays(1).toInstant().toEpochMilli()),
                dao.savedDetectionsOnce(),
            )
        }

    /** Registra la compra detectada. Devuelve null si le falta la tarjeta o ya no está pendiente. */
    suspend fun savePending(id: Long): SavedPurchase? = database.withTransaction {
        val purchase = dao.detectedPurchase(id)?.takeIf { it.status == DetectionStatus.PENDING && it.isReadyToSave }
            ?: return@withTransaction null
        val card = database.creditCardDao().getCardByIdOnce(purchase.cardId!!) ?: return@withTransaction null
        val months = purchase.installmentMonths
        val transaction = Transaction(
            cardId = card.id, description = purchase.merchant, amount = purchase.amount, category = purchase.category,
            date = purchase.postedAt, isInstallment = months > 0, installmentMonths = months,
            split = Split.only(DetectedCardMatcher.holder(card, purchase.cardLastDigits)),
        )
        val transactionId = finance.insertTransaction(transaction)
        dao.updateDetected(purchase.copy(status = DetectionStatus.SAVED, transactionId = transactionId))
        SavedPurchase(transaction.copy(id = transactionId), card)
    }

    /** La persona la guardó desde el formulario, quizá con cambios. Falso si ya se había guardado, por ejemplo desde su aviso. */
    suspend fun saveReviewed(id: Long, transaction: Transaction, remember: Boolean = false): Boolean = database.withTransaction {
        val purchase = dao.detectedPurchase(id)
        if (purchase?.status == DetectionStatus.SAVED) return@withTransaction false
        val transactionId = finance.insertTransaction(transaction)
        if (purchase != null) {
            dao.updateDetected(purchase.copy(status = DetectionStatus.SAVED, transactionId = transactionId))
            if (remember) learn(purchase.merchant, transaction.description.trim(), transaction.category)
        }
        true
    }

    // --- Comercios aprendidos

    val merchantRules: Flow<List<MerchantRule>> get() = dao.merchantRules()

    suspend fun deleteRule(rule: MerchantRule) = dao.deleteMerchantRule(rule.key)

    private fun ruleKey(name: String) = MerchantCatalog.key(name)

    private suspend fun learn(detected: String, name: String, category: String) {
        val key = ruleKey(detected)
        if (key.isBlank() || key == "compra detectada" || name.isBlank()) return
        // Quien corrige un nombre ya aprendido corrige también las reglas que llevaban a él.
        val chained = dao.merchantRulesOnce().filter { ruleKey(it.name) == key }.map { it.copy(name = name, category = category) }
        dao.upsertMerchantRules((chained + MerchantRule(key, name, category)).associateBy { it.key }.values.toList())
    }

    // --- Estados de cuenta

    fun statementChecks(cardId: Long): Flow<List<StatementCheck>> = dao.statementChecks(cardId)

    suspend fun saveStatementCheck(check: StatementCheck) = dao.upsertStatementCheck(check)

    suspend fun dismiss(id: Long) = setStatus(id, DetectionStatus.DISMISSED)

    /** Regresa a Por revisar. Si se había guardado, quita la compra que creó. */
    suspend fun undo(id: Long) = database.withTransaction {
        val purchase = dao.detectedPurchase(id) ?: return@withTransaction
        purchase.transactionId?.let { transactionId ->
            val payments = database.paymentDao().getPaymentsByTransactionOnce(transactionId)
            // Una compra con pagos ya es parte del historial: se conserva.
            if (payments.isNotEmpty()) return@withTransaction
            database.transactionDao().getTransactionByIdOnce(transactionId)?.let { finance.deleteTransaction(it) }
        }
        dao.updateDetected(purchase.copy(status = DetectionStatus.PENDING, transactionId = null))
    }

    private suspend fun setStatus(id: Long, status: DetectionStatus) = database.withTransaction {
        dao.detectedPurchase(id)?.let { dao.updateDetected(it.copy(status = status)) }
        Unit
    }

    // --- Gastos recurrentes

    val recurring: Flow<List<RecurringExpense>> get() = dao.recurring()

    suspend fun recurringById(id: Long): RecurringExpense? = dao.recurringById(id)

    suspend fun saveRecurring(expense: RecurringExpense) {
        val description = expense.description.trim()
        require(description.isNotEmpty()) { "Escribe el nombre de la suscripción" }
        require(MoneyMath.isValidPositiveMajor(expense.amount)) { "Ingresa un monto válido" }
        dao.upsertRecurring(expense.copy(description = description, amount = MoneyMath.normalize(expense.amount)))
    }

    /**
     * La suscripción sube a su precio nuevo. Si ya se había registrado sola con el anterior, se corrige
     * esa compra y el aviso del banco queda unido a ella.
     */
    suspend fun acceptPrice(rise: PriceRise) = database.withTransaction {
        val expense = dao.recurringById(rise.expense.id) ?: return@withTransaction
        dao.upsertRecurring(expense.copy(amount = MoneyMath.normalize(rise.newAmount)))
        val notice = rise.detected?.let { dao.detectedPurchase(it.id) }?.takeIf { it.status == DetectionStatus.PENDING } ?: return@withTransaction
        val registered = expense.lastTransactionId?.let { database.transactionDao().getTransactionByIdOnce(it) } ?: return@withTransaction
        val same = MoneyMath.toMinor(registered.amount) == MoneyMath.toMinor(expense.amount) &&
            kotlin.math.abs(registered.date - notice.postedAt) <= (PurchaseMatcher.RECURRING_WINDOW_DAYS + 1) * DAY
        if (!same || database.paymentDao().getPaymentsByTransactionOnce(registered.id).isNotEmpty()) return@withTransaction
        finance.updateTransaction(registered.copy(amount = rise.newAmount))
        dao.updateDetected(notice.copy(status = DetectionStatus.SAVED, transactionId = registered.id))
    }

    /** La suscripción que ahora cobra más, si [purchase] es su cargo. */
    suspend fun priceRise(purchase: DetectedPurchase): PriceRise? {
        val around = (PurchaseMatcher.RECURRING_WINDOW_DAYS + 1) * 2 * DAY
        val transactions = database.transactionDao().getTransactionsBetweenOnce(purchase.postedAt - around, purchase.postedAt + around)
        return PriceWatch.find(dao.recurringOnce(), transactions, listOf(purchase), confirmed = confirmed()).firstOrNull { it.detected != null }
    }

    /** Compras que ya tienen su aviso del banco. */
    private suspend fun confirmed(): Set<Long> = dao.savedDetectionsOnce().mapNotNullTo(HashSet()) { it.transactionId }

    suspend fun deleteRecurring(expense: RecurringExpense) = dao.deleteRecurring(expense)

    /**
     * Registra los cargos que ya vencieron. Es seguro llamarla varias veces: la compra y la
     * fecha siguiente se guardan juntas. Devuelve lo que se registró y lo que quedó por revisar.
     */
    suspend fun processDue(today: LocalDate = LocalDate.now()): RecurringResult = detectionLock.withLock {
        database.withTransaction {
            val registered = mutableListOf<SavedPurchase>()
            val toReview = mutableListOf<DetectedPurchase>()
            val all = dao.recurringOnce()
            val confirmed = confirmed()
            dao.recurringDue(today.toEpochDay()).forEach { expense ->
                val card = database.creditCardDao().getCardByIdOnce(expense.cardId) ?: return@forEach
                val transactions = database.transactionDao().getTransactionsByCardOnce(expense.cardId)
                var date = LocalDate.ofEpochDay(expense.nextDate)
                var lastTransaction = expense.lastTransactionId
                while (date <= today) {
                    val noon = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        .coerceAtMost(System.currentTimeMillis())
                    val existing = transactions.firstOrNull {
                        PurchaseMatcher.isRecurringCharge(expense.cardId, expense.description, expense.amount, date.toEpochDay(), it)
                    }
                    val report = PurchaseReport(
                        source = PurchaseMatcher.RECURRING_SOURCE, notificationKey = "${expense.id}-$date", postedAt = noon,
                        amount = expense.amount, currencyCode = "MXN", merchant = expense.description,
                        cardLastDigits = card.lastFourDigits, bankName = card.bankType.getDisplayName(),
                    )
                    // El banco pudo avisar antes: esa compra ya está en Por revisar.
                    // Una descartada, o de otra tarjeta, no cuenta como este cargo.
                    val candidates = dao.detectedSince(noon - RECENT_MILLIS)
                        .filter { it.status != DetectionStatus.DISMISSED && (it.cardId == null || it.cardId == expense.cardId) }
                    val waiting = PurchaseMatcher.match(report, candidates) !is PurchaseMatcher.Match.New
                    when {
                        existing != null -> lastTransaction = existing.id
                        // Ya llegó, pero más caro: se avisa del aumento en vez de anotar otro cargo con el precio viejo.
                        PriceWatch.charge(expense, all, transactions, candidates.filter { it.status == DetectionStatus.PENDING }, date, confirmed = confirmed) != null -> Unit
                        waiting -> Unit
                        expense.autoRegister -> {
                            // Si la compartes, el cargo nuevo se reparte igual que el anterior.
                            val shared = transactions.firstOrNull { it.id == lastTransaction }?.split.orEmpty()
                            val transaction = Transaction(cardId = card.id, description = expense.description,
                                amount = expense.amount, category = expense.category, date = noon, split = Split.template(shared))
                            lastTransaction = finance.insertTransaction(transaction)
                            registered += SavedPurchase(transaction.copy(id = lastTransaction!!), card)
                        }
                        else -> {
                            val purchase = DetectedPurchase(amount = expense.amount, merchant = expense.description,
                                category = expense.category, cardLastDigits = card.lastFourDigits, cardId = card.id,
                                bankName = card.bankType.getDisplayName(), postedAt = noon, reports = PurchaseMatcher.encode(report))
                            toReview += purchase.copy(id = dao.insertDetected(purchase))
                        }
                    }
                    date = RecurringPlanner.next(date, expense.frequency, expense.anchorDay)
                }
                dao.upsertRecurring(expense.copy(nextDate = date.toEpochDay(), lastTransactionId = lastTransaction))
            }
            RecurringResult(registered, toReview)
        }
    }

    // --- Presupuestos

    val budgets: Flow<List<CategoryBudget>> get() = dao.budgets()

    /** Guarda el tope. Lo que ya se había rebasado al guardarlo no genera un aviso tardío. */
    suspend fun saveBudget(category: String, limit: Double) {
        require(MoneyMath.isValidPositiveMajor(limit)) { "Ingresa un monto válido" }
        val budget = CategoryBudget(category, MoneyMath.normalize(limit))
        val status = BudgetCalculator.statuses(listOf(budget), finance.getAllTransactions().first(), payments = finance.getAllPayments().first()).single()
        dao.upsertBudget(budget.copy(alertedMonth = YearMonth.now().toString(), alertedLevel = status.level))
    }

    suspend fun deleteBudget(category: String) = dao.deleteBudget(category)

    suspend fun markAlerted(status: BudgetStatus, month: YearMonth = YearMonth.now()) =
        dao.markBudgetAlerted(status.category, month.toString(), status.level)

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
        const val RECENT_MILLIS = 5 * DAY
        const val RETENTION_MILLIS = 60 * DAY
    }
}

class RecurringResult(val registered: List<SavedPurchase>, val toReview: List<DetectedPurchase>)
