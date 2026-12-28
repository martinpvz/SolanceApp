package com.example.solanceapp.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters

@Entity(tableName = "credit_cards")
@TypeConverters(Converters::class)
data class CreditCard(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cardNickname: String,
    val cardType: CardType,
    val bankType: BankType,
    val lastFourDigits: String,
    val creditLimit: Double,
    val cutoffDay: Int, // Día de corte (1-31)
    val paymentDueDay: Int, // Día de pago (1-31)
    val createdAt: Long = System.currentTimeMillis(),
    
    // Configuración de notificaciones por tarjeta
    val notificationsEnabled: Boolean = true,
    val notifyBeforeCutoff: Boolean = true,
    val daysBeforeCutoff: Int = 3,
    val notifyBeforePayment: Boolean = true,
    val daysBeforePayment: Int = 3,
    
    // Colores personalizados (opcional, si es null usa colores por defecto del banco/tipo)
    val customGradientId: String? = null,

    /** Anualidad o comisión de la tarjeta. Sin [annualFeeMonth] se cobra cada mes. Cero = no cobra. */
    @ColumnInfo(defaultValue = "0") val annualFee: Double = 0.0,
    val annualFeeMonth: Int? = null,
    /** Cada cuánto hay que gastar [waiverSpend] para que no la cobren. */
    val waiverPeriod: WaiverPeriod? = null,
    @ColumnInfo(defaultValue = "0") val waiverSpend: Double = 0.0,
    /** Cashback por categoría, ver [Cashback]. */
    @ColumnInfo(defaultValue = "") val cashback: String = "",
    /** Tarjetas adicionales de la misma cuenta, ver [Additionals]. */
    @ColumnInfo(defaultValue = "") val additionals: String = "",
    /** Millas o puntos que da, ver [Reward]. */
    @ColumnInfo(defaultValue = "") val rewards: String = "",
) {
    /** Lo que da por comprar; nulo si nada. */
    val reward: Reward? get() = Reward.parse(rewards, cashback)
    val additionalCards: List<AdditionalCard> get() = Additionals.parse(additionals)
    fun hasEnding(digits: String): Boolean = lastFourDigits == digits || additionalCards.any { it.digits == digits }
}

enum class WaiverPeriod(val label: String) { MONTHLY("Cada mes"), YEARLY("En el año") }

/** Porcentajes de cashback guardados como "*=1;Supermercado=5": el asterisco es el de todas las compras. */
object Cashback {
    const val BASE = "*"

    /** [max] es 100 en porcentajes; en puntos hay bancos que dan más de cien por cada tantos pesos. */
    fun parse(stored: String, max: Double = 100.0): Map<String, Double> = stored.split(';').mapNotNull { rule ->
        val name = rule.substringBefore('=')
        rule.substringAfter('=', "").toDoubleOrNull()?.takeIf { name.isNotBlank() && it > 0 && it <= max }?.let { name to it }
    }.toMap()

    fun format(rules: Map<String, Double>): String = rules.filterValues { it > 0 }.entries
        .joinToString(";") { (name, percent) -> "$name=${percent.toBigDecimal().stripTrailingZeros().toPlainString()}" }

    fun percent(stored: String, category: String?): Double = parse(stored).let { it[category] ?: it[BASE] ?: 0.0 }
}

class Converters {
    @TypeConverter
    fun fromCardType(value: CardType): String {
        return value.name
    }

    @TypeConverter
    fun toCardType(value: String): CardType {
        return CardType.valueOf(value)
    }

    @TypeConverter
    fun fromBankType(value: BankType): String {
        return value.name
    }

    @TypeConverter
    fun toBankType(value: String): BankType {
        return BankType.valueOf(value)
    }
}
