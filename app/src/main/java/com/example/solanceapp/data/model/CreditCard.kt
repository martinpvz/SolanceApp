package com.example.solanceapp.data.model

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
    val customGradientId: String? = null
)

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
