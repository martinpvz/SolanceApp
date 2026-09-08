package com.example.solanceapp.data.model

enum class CardType {
    VISA,
    MASTERCARD,
    AMERICAN_EXPRESS;

    fun getDisplayName(): String {
        return when (this) {
            VISA -> "Visa"
            MASTERCARD -> "Mastercard"
            AMERICAN_EXPRESS -> "American Express"
        }
    }

    fun getCardColor(): Long {
        return when (this) {
            VISA -> 0xFF1A1F71
            MASTERCARD -> 0xFFEB001B
            AMERICAN_EXPRESS -> 0xFF006FCF
        }
    }
}
