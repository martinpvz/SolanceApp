package com.example.solanceapp.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object AllTransactions : Screen("all_transactions?autoFocus={autoFocus}") {
        fun createRoute(autoFocus: Boolean = false) = "all_transactions?autoFocus=$autoFocus"
    }
    object Analysis : Screen("analysis")
    object Settings : Screen("settings")
    object ProfileSettings : Screen("profile_settings")
    object ThemeSettings : Screen("theme_settings")
    object NotificationSettings : Screen("notification_settings")
    object AddCard : Screen("add_card")
    object AddTransactionFromHome : Screen("add_transaction_from_home")
    object EditCard : Screen("edit_card/{cardId}") {
        fun createRoute(cardId: Long) = "edit_card/$cardId"
    }
    object CardDetail : Screen("card_detail/{cardId}") {
        fun createRoute(cardId: Long) = "card_detail/$cardId"
    }
    object AddTransaction : Screen("add_transaction/{cardId}") {
        fun createRoute(cardId: Long) = "add_transaction/$cardId"
    }
    object EditTransaction : Screen("edit_transaction/{cardId}/{transactionId}") {
        fun createRoute(cardId: Long, transactionId: Long) = "edit_transaction/$cardId/$transactionId"
    }
    object AddPayment : Screen("add_payment/{cardId}") {
        fun createRoute(cardId: Long) = "add_payment/$cardId"
    }
    object AddPaymentForTransaction : Screen("add_payment_transaction/{cardId}/{transactionId}") {
        fun createRoute(cardId: Long, transactionId: Long) = "add_payment_transaction/$cardId/$transactionId"
    }
    object EditPayment : Screen("edit_payment/{cardId}/{paymentId}") {
        fun createRoute(cardId: Long, paymentId: Long) = "edit_payment/$cardId/$paymentId"
    }
    object PaymentHistory : Screen("payment_history/{cardId}/{start}/{end}") {
        fun createRoute(cardId: Long, start: Long, end: Long) = "payment_history/$cardId/$start/$end"
    }
    object TransactionDetail : Screen("transaction_detail/{cardId}/{transactionId}") {
        fun createRoute(cardId: Long, transactionId: Long) = "transaction_detail/$cardId/$transactionId"
    }
}
