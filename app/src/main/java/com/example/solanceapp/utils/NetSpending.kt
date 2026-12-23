package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction

/** Un gasto real. [transaction] es nula en una bonificación suelta, que solo resta. */
data class Spend(val date: Long, val category: String, val amount: Double, val refunded: Double = 0.0, val transaction: Transaction? = null)

/**
 * Consumo neto. Una devolución se descuenta de su compra, en el mes en que se hizo; una
 * bonificación suelta se descuenta en su propia fecha y categoría.
 */
object NetSpending {
    fun entries(transactions: List<Transaction>, payments: List<Payment>, now: Long = System.currentTimeMillis()): List<Spend> {
        val refunds = payments.filter { !it.isPayment && it.date <= now }
        val byPurchase = refunds.filter { it.transactionId != null }.groupBy { it.transactionId }
        val known = HashSet<Long>()
        val purchases = transactions.filter { it.date <= now }.map { purchase ->
            known += purchase.id
            val back = MoneyMath.sumMinor(byPurchase[purchase.id].orEmpty().map { it.amount })
            Spend(purchase.date, purchase.category, MoneyMath.fromMinor(MoneyMath.toMinor(purchase.amount) - back), MoneyMath.fromMinor(back), purchase)
        }
        return purchases + refunds.filter { it.transactionId == null || it.transactionId !in known }
            .map { Spend(it.date, it.category ?: "General", -it.amount, it.amount) }
    }

    /** Lo que falta por cobrar de las compras que hizo la persona por alguien más. */
    fun receivable(spending: List<Spend>): Double =
        MoneyMath.sumMajor(spending.filter { it.transaction?.isReceivable == true }.map { it.amount.coerceAtLeast(0.0) })
}
