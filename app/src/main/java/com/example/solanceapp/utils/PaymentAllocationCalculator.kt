package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Conciliación visual de pagos contra compras.
 *
 * Un pago de tarjeta es un movimiento a nivel cuenta y no siempre referencia una
 * compra concreta. Para no mostrar como "pendientes" compras que ya quedaron
 * cubiertas por pagos generales, primero se respetan las asociaciones explícitas
 * y después se distribuye el resto contra las compras más antiguas (FIFO).
 * Si una compra se reparte entre personas, tu pago general cubre primero lo tuyo y
 * el de otra persona cubre primero lo suyo.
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
    /** Lo que toca a cada quien, tú primero. Vacío si la compra es solo tuya. */
    val people: List<PersonBalance> = emptyList(),
) {
    /** Lo que falta que paguen los demás, a la tarjeta o a ti. */
    val owedByOthers: Double get() = MoneyMath.sumMajor(people.filterNot { it.isYou }.map { it.owes })
}

object PaymentAllocationCalculator {

    /** Mensualidades que con seguridad ya se cobraron, aunque aquí no se conozca el corte. Una compra normal se cobra completa. */
    private fun fullMonthsSince(transaction: Transaction, now: Long): Int? {
        if (!transaction.isInstallment) return null
        val zone = ZoneId.systemDefault()
        fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        return ChronoUnit.MONTHS.between(day(transaction.date), day(now)).toInt().coerceIn(1, transaction.installmentMonths.coerceAtLeast(1))
    }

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
        val sharing = transactions.filter { it.isShared }.associate { it.id to SharedPurchase(it, asOfMillis) }
        val personPools = LinkedHashMap<String, Long>()
        // Cada quien cubre primero lo suyo, sin importar cómo escribió su nombre.
        fun toPool(person: String, amount: Long) {
            val key = personPools.keys.firstOrNull { Split.same(it, person) } ?: person
            personPools[key] = (personPools[key] ?: 0L) + amount
        }
        payments.asSequence()
            .filter { it.date <= asOfMillis && MoneyMath.isValidPositiveMajor(it.amount) }
            // Lo devuelto va primero: es lo que la compra dejó de costar, y lo pagado de más cubre otras.
            .sortedWith(compareBy<Payment> { it.isPayment }.thenBy { it.date }.thenBy { it.id })
            .forEach { payment ->
                var paymentMinor = MoneyMath.toMinor(payment.amount)
                val target = payment.transactionId?.let(effectiveById::get)
                    ?.takeIf { it.cardId == payment.cardId }
                val person = payment.person?.takeIf { payment.isPayment }
                if (person != null && target == null) {
                    toPool(person, paymentMinor)
                    return@forEach
                }
                // Las devoluciones ya se restaron: esto es lo que de verdad le falta aquí.
                val shared = sharing[target?.id]
                val surplus = if (person == null) 0L else (paymentMinor - (shared?.owes(person, null) ?: 0L)).coerceAtLeast(0L)
                if (person != null) shared?.paid(person, paymentMinor)
                if (target != null) {
                    val applied = minOf(paymentMinor, remainingMinor.getValue(target.id))
                    remainingMinor[target.id] = remainingMinor.getValue(target.id) - applied
                    linkedMinor[target.id] = linkedMinor.getValue(target.id) + applied
                    if (!payment.isPayment) refundedMinor[target.id] = (refundedMinor[target.id] ?: 0L) + applied.also { shared?.refunded((refundedMinor[target.id] ?: 0L) + it) }
                    paymentMinor -= applied
                }
                // Lo que puso de más y no cupo en esta compra sigue siendo suyo: va a lo demás que deba.
                val his = minOf(paymentMinor, surplus)
                if (person != null && his > 0L) {
                    shared?.paid(person, -his)
                    toPool(person, his)
                    paymentMinor -= his
                }
                generalPoolMinor += paymentMinor
            }

        fun cover(id: Long, limit: Long, pool: Long): Long {
            val applied = minOf(pool, limit, remainingMinor.getValue(id)).coerceAtLeast(0L)
            remainingMinor[id] = remainingMinor.getValue(id) - applied
            generalMinor[id] = generalMinor.getValue(id) + applied
            return applied
        }

        personPools.forEach { (person, total) ->
            var pool = total
            // Primero lo que ya vence: un pago del mes no debe irse completo a adelantar una compra a meses.
            listOf(false, true).forEach { ahead ->
                effectiveTransactions.forEach { transaction ->
                    val shared = sharing[transaction.id]
                    if (shared != null && pool > 0L) {
                        val owes = shared.owes(person, if (ahead) null else fullMonthsSince(transaction, asOfMillis))
                        val taken = minOf(pool, owes)
                        shared.paid(person, taken)
                        // Si tú ya habías pagado su parte, su dinero queda para lo demás de la tarjeta.
                        generalPoolMinor += taken - cover(transaction.id, taken, taken)
                        pool -= taken
                    }
                }
            }
            generalPoolMinor += pool
        }

        // Lo tuyo va antes que lo de los demás; sin compras repartidas es el orden de siempre.
        listOf(false, true).forEach { everything ->
            effectiveTransactions.forEach { transaction ->
                val mine = if (everything) Long.MAX_VALUE else remainingMinor.getValue(transaction.id) - (sharing[transaction.id]?.owedByOthers() ?: 0L)
                if (generalPoolMinor > 0L) generalPoolMinor -= cover(transaction.id, mine, generalPoolMinor)
            }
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
                people = sharing[transaction.id]?.balances(purchaseMinor - total).orEmpty(),
            )
        }
    }
}
