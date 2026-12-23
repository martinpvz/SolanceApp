package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction

/**
 * Conciliación visual de pagos contra compras.
 *
 * Un pago de tarjeta es un movimiento a nivel cuenta y no siempre referencia una
 * compra concreta. Para no mostrar como "pendientes" compras que ya quedaron
 * cubiertas por pagos generales, primero se respetan las asociaciones explícitas
 * y después se distribuye el resto contra las compras más antiguas (FIFO).
 *
 * Esta asignación no se persiste ni modifica el saldo bancario; solo explica de
 * forma determinista cómo el saldo global se reparte entre los movimientos.
 */
data class TransactionPaymentAllocation(
    val transactionId: Long,
    val purchaseAmount: Double,
    val linkedPaid: Double,
    val generalPaid: Double,
    val totalPaid: Double,
    val remainingAmount: Double,
    /** Parte de [linkedPaid] que no pagaste: te la devolvieron. */
    val refunded: Double = 0.0,
)

object PaymentAllocationCalculator {

    fun allocate(
        transactions: List<Transaction>,
        payments: List<Payment>,
        asOfMillis: Long = System.currentTimeMillis(),
    ): Map<Long, TransactionPaymentAllocation> {
        require(transactions.map { it.id }.distinct().size == transactions.size) {
            "No se pueden conciliar transacciones con identificadores duplicados"
        }

        val paymentsByCard = payments.groupBy { it.cardId }
        val results = mutableMapOf<Long, TransactionPaymentAllocation>()
        transactions.groupBy { it.cardId }.forEach { (cardId, cardTransactions) ->
            results += allocateCard(
                transactions = cardTransactions,
                payments = paymentsByCard[cardId].orEmpty(),
                asOfMillis = asOfMillis,
            )
        }
        return results
    }

    private fun allocateCard(
        transactions: List<Transaction>,
        payments: List<Payment>,
        asOfMillis: Long,
    ): Map<Long, TransactionPaymentAllocation> {
        val effectiveTransactions = transactions
            .filter { it.date <= asOfMillis }
            .sortedWith(compareBy<Transaction> { it.date }.thenBy { it.id })
        val effectiveById = effectiveTransactions.associateBy { it.id }
        val remainingMinor = transactions.associate { transaction ->
            transaction.id to MoneyMath.toMinor(transaction.amount)
        }.toMutableMap()
        val linkedMinor = transactions.associate { it.id to 0L }.toMutableMap()
        val refundedMinor = HashMap<Long, Long>()
        val generalMinor = transactions.associate { it.id to 0L }.toMutableMap()

        var generalPoolMinor = 0L
        payments.asSequence()
            .filter { it.date <= asOfMillis && MoneyMath.isValidPositiveMajor(it.amount) }
            // Lo devuelto va primero: es lo que la compra dejó de costar, y lo pagado de más cubre otras.
            .sortedWith(compareBy<Payment> { it.isPayment }.thenBy { it.date }.thenBy { it.id })
            .forEach { payment ->
                var paymentMinor = MoneyMath.toMinor(payment.amount)
                val target = payment.transactionId?.let(effectiveById::get)
                    ?.takeIf { it.cardId == payment.cardId }
                if (target != null) {
                    val applied = minOf(paymentMinor, remainingMinor.getValue(target.id))
                    remainingMinor[target.id] = remainingMinor.getValue(target.id) - applied
                    linkedMinor[target.id] = linkedMinor.getValue(target.id) + applied
                    if (!payment.isPayment) refundedMinor[target.id] = (refundedMinor[target.id] ?: 0L) + applied
                    paymentMinor -= applied
                }
                generalPoolMinor += paymentMinor
            }

        effectiveTransactions.forEach { transaction ->
            if (generalPoolMinor <= 0L) return@forEach
            val applied = minOf(generalPoolMinor, remainingMinor.getValue(transaction.id))
            remainingMinor[transaction.id] = remainingMinor.getValue(transaction.id) - applied
            generalMinor[transaction.id] = generalMinor.getValue(transaction.id) + applied
            generalPoolMinor -= applied
        }

        return transactions.associate { transaction ->
            val purchaseMinor = MoneyMath.toMinor(transaction.amount)
            val linked = linkedMinor.getValue(transaction.id)
            val general = generalMinor.getValue(transaction.id)
            val total = linked + general
            transaction.id to TransactionPaymentAllocation(
                transactionId = transaction.id,
                purchaseAmount = MoneyMath.fromMinor(purchaseMinor),
                linkedPaid = MoneyMath.fromMinor(linked),
                generalPaid = MoneyMath.fromMinor(general),
                totalPaid = MoneyMath.fromMinor(total),
                remainingAmount = MoneyMath.fromMinor(
                    (purchaseMinor - total).coerceAtLeast(0L)
                ),
                refunded = MoneyMath.fromMinor(refundedMinor[transaction.id] ?: 0L),
            )
        }
    }
}
