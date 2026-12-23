package com.example.solanceapp.service

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.DetectionStatus
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.DetectionOutcome
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.notification.PurchaseNotifier
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.Notice
import com.example.solanceapp.utils.NoticeReader
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Del aviso ajeno a la compra por revisar y su notificación. */
@Singleton
class PurchaseDetector @Inject constructor(
    private val planning: PlanningRepository,
    private val finance: FinanceRepository,
    private val notifier: PurchaseNotifier,
    private val preferences: UserPreferencesRepository,
) {
    suspend fun process(notice: Notice) = NoticeReader.read(notice).forEach { report ->
        when (val outcome = planning.record(report)) {
            is DetectionOutcome.New -> show(outcome.purchase, outcome.card, outcome.duplicateOf)
            // El segundo aviso completa la notificación que ya está en pantalla. Si ya se quitó, no regresa.
            is DetectionOutcome.Merged -> if (notifier.isShowing(outcome.purchase.id)) show(outcome.purchase, outcome.card, outcome.duplicateOf)
            DetectionOutcome.Ignored -> Unit
        }
    }

    /** [silent] cuando solo se repone un aviso que la persona ya había visto. */
    suspend fun show(id: Long, silent: Boolean) {
        val purchase = planning.detected(id)?.takeIf { it.status == DetectionStatus.PENDING } ?: return
        val card = purchase.cardId?.let { finance.getCardById(it).first() }
        show(purchase, card, planning.duplicateOf(purchase), silent)
    }

    private suspend fun show(purchase: DetectedPurchase, card: CreditCard?, duplicateOf: Transaction?, silent: Boolean = false) {
        val rise = if (duplicateOf == null) planning.priceRise(purchase)?.takeIf { it.key !in preferences.dismissedAlertsFlow.first() } else null
        if (rise != null) return notifier.showPriceRise(purchase, card, rise, silent, preferences.hidesAmounts())
        val creditAfter = card?.takeIf { purchase.isMxn && duplicateOf == null && !preferences.hidesAmounts() }?.let {
            MoneyMath.normalize(finance.calculateCardFinancialSnapshot(it.id).creditLeft - purchase.amount)
        }
        notifier.showDetected(purchase, card, creditAfter, duplicateOf, silent)
    }
}
