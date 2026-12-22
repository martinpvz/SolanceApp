package com.example.solanceapp.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CreditCard::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["cardId"]),
        Index(value = ["date"]),  // Optimiza queries por fecha
        Index(value = ["cardId", "date"])  // Optimiza queries combinadas
    ]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cardId: Long,
    val description: String,
    val amount: Double,
    val category: String = "General",
    val date: Long = System.currentTimeMillis(),
    val notes: String = "",
    val markedAsPaid: Boolean = false,
    val markedAsPaidDate: Long? = null,
    
    // Meses Sin Intereses (MSI)
    val isInstallment: Boolean = false,
    val installmentMonths: Int = 0,
    val installmentMonthlyAmount: Double = 0.0,
    val installmentsPaid: Int = 0,
    val installmentsPrepaid: Int = 0
)

// Categorías predefinidas
object TransactionCategories {
    val categories = listOf(
        "Comida y Bebidas",
        "Supermercado",
        "Transporte",
        "Gasolina",
        "Entretenimiento",
        "Servicios",
        "Suscripciones",
        "Salud",
        "Ropa y Accesorios",
        "Educación",
        "Tecnología",
        "Viajes",
        "Hogar",
        "Belleza",
        "Deporte",
        "Mascotas",
        "Regalos",
        "General"
    )
}
