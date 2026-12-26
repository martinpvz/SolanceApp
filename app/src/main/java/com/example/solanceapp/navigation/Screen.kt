package com.example.solanceapp.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object AllTransactions : Screen("all_transactions?autoFocus={autoFocus}&query={query}") {
        /** Con [query] se abre como pantalla propia, ya filtrada. */
        fun createRoute(autoFocus: Boolean = false, query: String = "") = "all_transactions?autoFocus=$autoFocus&query=${Uri.encode(query)}"
    }
    object Analysis : Screen("analysis")
    object Settings : Screen("settings")
    object ProfileSettings : Screen("profile_settings")
    object ThemeSettings : Screen("theme_settings")
    object NotificationSettings : Screen("notification_settings")
    object AddCard : Screen("add_card")
    /** [detectedId] mayor que cero abre el formulario con una compra de Por revisar. */
    object AddTransactionFromHome : Screen("add_transaction_from_home?detectedId={detectedId}") {
        fun createRoute(detectedId: Long = 0) = "add_transaction_from_home?detectedId=$detectedId"
    }
    /** Pago sin tarjeta elegida: se escoge dentro del formulario, igual que en una compra. */
    object AddPaymentFromHome : Screen("add_payment_from_home?refund={refund}") {
        fun createRoute(refund: Boolean = false) = "add_payment_from_home?refund=$refund"
    }
    object Future : Screen("future")
    /** Lo que te debe alguien en todas las tarjetas. */
    object Person : Screen("person/{name}") {
        fun createRoute(name: String) = "person/${Uri.encode(name)}"
    }
    object ActiveExpenses : Screen("active_expenses")
    object Merchants : Screen("merchants")
    object Statement : Screen("statement/{cardId}") {
        fun createRoute(cardId: Long) = "statement/$cardId"
    }
    object Inbox : Screen("inbox")
    object Subscriptions : Screen("subscriptions")
    object EditSubscription : Screen("subscription?id={id}") {
        fun createRoute(id: Long = 0) = "subscription?id=$id"
    }
    object Budgets : Screen("budgets")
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
    object AddPayment : Screen("add_payment/{cardId}?person={person}") {
        fun createRoute(cardId: Long, person: String = "") = "add_payment/$cardId?person=${Uri.encode(person)}"
    }
    object AddPaymentForTransaction : Screen("add_payment_transaction/{cardId}/{transactionId}?refund={refund}&person={person}") {
        /** Con [person] se abre como pago de esa persona. */
        fun createRoute(cardId: Long, transactionId: Long, refund: Boolean = false, person: String = "") =
            "add_payment_transaction/$cardId/$transactionId?refund=$refund&person=${Uri.encode(person)}"
    }
    object EditPayment : Screen("edit_payment/{cardId}/{paymentId}") {
        fun createRoute(cardId: Long, paymentId: Long) = "edit_payment/$cardId/$paymentId"
    }
    object PaymentHistory : Screen("payment_history/{cardId}/{start}/{end}") {
        fun createRoute(cardId: Long, start: Long, end: Long) = "payment_history/$cardId/$start/$end"
    }
    object TransactionDetail : Screen("transaction_detail/{cardId}/{transactionId}?send={send}") {
        /** Con [send] se abre listo para mandar el recordatorio a quien debe. */
        fun createRoute(cardId: Long, transactionId: Long, send: Boolean = false) = "transaction_detail/$cardId/$transactionId?send=$send"
    }
}
