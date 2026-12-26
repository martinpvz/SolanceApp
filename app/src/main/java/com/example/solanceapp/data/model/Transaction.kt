package com.example.solanceapp.data.model

import androidx.room.ColumnInfo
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
    val installmentsPrepaid: Int = 0,

    /** Lo que costó en su moneda, si no fue en pesos. Es informativo: las cuentas usan [amount]. */
    val originalAmount: Double? = null,
    val originalCurrency: String? = null,
    /** Etiquetas separadas por espacios, sin "#". Ver [tagList]. */
    @ColumnInfo(defaultValue = "") val tags: String = "",
    /** Hasta la 2.5 marcaban lo que alguien te iba a pagar. Ahora eso vive en [split]; solo se leen de respaldos viejos. */
    @ColumnInfo(defaultValue = "0") val reimbursable: Boolean = false,
    val reimbursedAt: Long? = null,
    /** Ya se revisó que no es un cargo repetido. */
    @ColumnInfo(defaultValue = "0") val duplicateReviewed: Boolean = false,
    /** De quién es, ver [Split]. Vacío = toda tuya. */
    @ColumnInfo(defaultValue = "") val split: String = "",
    /** Cuándo recordarla, ver [Reminder]. Solo lo cambia FinanceRepository.setReminder. */
    @ColumnInfo(defaultValue = "") val reminder: String = "",
) {
    val tagList: List<String> get() = Tags.parse(tags)
    val isShared: Boolean get() = split.isNotEmpty()
}

/** "Viaje Oaxaca, #trabajo" se guarda como "viaje-oaxaca trabajo". */
object Tags {
    const val MAX = 8
    private val invalid = Regex("[^\\p{L}\\p{N}_-]+")

    fun clean(raw: String): String = raw.trim().trimStart('#').trim().lowercase(java.util.Locale.ROOT)
        .replace(invalid, "-").trim('-').take(30)

    fun parse(stored: String): List<String> = stored.split(' ').filter { it.isNotBlank() }

    fun join(tags: List<String>): String = tags.map(::clean).filter { it.isNotEmpty() }.distinct().take(MAX).joinToString(" ")
}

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
