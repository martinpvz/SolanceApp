package com.example.solanceapp.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = CreditCard::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Transaction::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["cardId"]),
        Index(value = ["transactionId"]),
        Index(value = ["date"]),  // Optimiza queries por fecha
        Index(value = ["cardId", "date"])  // Optimiza queries de período
    ]
)
data class Payment(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cardId: Long,
    val transactionId: Long? = null,
    val amount: Double,
    val date: Long = System.currentTimeMillis(),
    val notes: String = "",
    /** Una devolución o bonificación baja el saldo igual que un pago, pero no es dinero que hayas pagado. */
    @ColumnInfo(defaultValue = "PAYMENT") val kind: PaymentKind = PaymentKind.PAYMENT,
    /** Categoría a la que se descuenta cuando no pertenece a una compra. */
    val category: String? = null,
    /** Quién puso el dinero, si no fuiste tú. */
    val person: String? = null,
) {
    val isPayment: Boolean get() = kind == PaymentKind.PAYMENT
}

enum class PaymentKind(val label: String) { PAYMENT("Pago"), REFUND("Devolución"), CASHBACK("Bonificación") }
