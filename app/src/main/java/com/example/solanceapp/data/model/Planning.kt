package com.example.solanceapp.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class DetectionStatus { PENDING, SAVED, DISMISSED }

/**
 * Compra leída de un aviso, guardada hasta que la persona decide qué hacer con ella.
 *
 * [reports] lista los avisos que hablan de esta compra, uno por renglón (ver [PurchaseReport]).
 * Así el aviso del banco y el de Google Wallet terminan en una sola compra.
 */
@Entity(tableName = "detected_purchases", indices = [Index("status"), Index("postedAt"), Index("transactionId")])
data class DetectedPurchase(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val currencyCode: String = "MXN",
    val merchant: String,
    val category: String = "General",
    val cardLastDigits: String? = null,
    /** Tarjeta de la app que corresponde sin ambigüedad. Puede haberse borrado después. */
    val cardId: Long? = null,
    val bankName: String,
    val installmentMonths: Int = 0,
    val postedAt: Long,
    val reports: String = "",
    val status: DetectionStatus = DetectionStatus.PENDING,
    val transactionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val isMxn: Boolean get() = currencyCode.equals("MXN", ignoreCase = true)

    /** Se puede guardar de un toque solo cuando no queda nada que elegir. */
    val isReadyToSave: Boolean get() = cardId != null && isMxn
}

/** Un aviso concreto: de qué app vino, qué dice y cuándo se publicó. */
data class PurchaseReport(
    val source: String,
    val notificationKey: String,
    val postedAt: Long,
    val amount: Double,
    val currencyCode: String,
    val merchant: String,
    val cardLastDigits: String?,
    val bankName: String,
    val installmentMonths: Int = 0,
    /** Google Wallet y similares: su terminación puede ser la virtual, no la del plástico. */
    val isWallet: Boolean = false,
    /** Aviso que agrupa varias compras y vuelve a publicarse completo con cada una. */
    val isDigest: Boolean = false,
)

enum class RecurringFrequency(val label: String) {
    WEEKLY("Cada semana"),
    MONTHLY("Cada mes"),
    BIMONTHLY("Cada 2 meses"),
    YEARLY("Cada año"),
}

/** Suscripción o gasto que se repite. Las fechas son días del calendario, sin hora. */
@Entity(
    tableName = "recurring_expenses",
    foreignKeys = [ForeignKey(
        entity = CreditCard::class, parentColumns = ["id"], childColumns = ["cardId"], onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("cardId"), Index("nextDate")],
)
data class RecurringExpense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    val description: String,
    val amount: Double,
    val category: String = "Suscripciones",
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    /** Día epoch del próximo cargo. */
    val nextDate: Long,
    /** Día del mes elegido: un cargo del 31 vuelve al 31 después de febrero. */
    val anchorDay: Int = LocalDate.ofEpochDay(nextDate).dayOfMonth,
    /** Se registra sola; si no, llega a Por revisar para confirmarla. */
    val autoRegister: Boolean = true,
    val active: Boolean = true,
    val lastTransactionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    /** Lo que cuesta en un mes promedio, para poder sumar frecuencias distintas. */
    val monthlyCost: Double
        get() = when (frequency) {
            RecurringFrequency.WEEKLY -> amount * 52 / 12
            RecurringFrequency.MONTHLY -> amount
            RecurringFrequency.BIMONTHLY -> amount / 2
            RecurringFrequency.YEARLY -> amount / 12
        }
}

/** Tope mensual de una categoría. [alertedMonth] y [alertedLevel] evitan repetir el mismo aviso. */
@Entity(tableName = "category_budgets")
data class CategoryBudget(
    @PrimaryKey val category: String,
    val monthlyLimit: Double,
    val alertedMonth: String = "",
    val alertedLevel: Int = 0,
)

/** Cómo quiere la persona que se llame y clasifique un comercio en los siguientes avisos. [key] es el nombre que se detectó. */
@Entity(tableName = "merchant_rules")
data class MerchantRule(
    @PrimaryKey val key: String,
    val name: String,
    val category: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Revisión de un estado de cuenta contra el del banco. */
@Entity(
    tableName = "statement_checks",
    primaryKeys = ["cardId", "cutoffDate"],
    foreignKeys = [ForeignKey(
        entity = CreditCard::class, parentColumns = ["id"], childColumns = ["cardId"], onDelete = ForeignKey.CASCADE,
    )],
)
data class StatementCheck(
    val cardId: Long,
    /** Día epoch del corte. */
    val cutoffDate: Long,
    /** "Pago para no generar intereses" que dice el banco. */
    val bankTotal: Double? = null,
    /** Movimientos ya palomeados: "t12" es una compra y "p4" un pago, separados por espacios. */
    val checked: String = "",
    val finishedAt: Long? = null,
) {
    val checkedKeys: Set<String> get() = checked.split(' ').filterTo(LinkedHashSet()) { it.isNotBlank() }
}
