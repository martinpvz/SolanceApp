package com.example.solanceapp.data.model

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
    val notes: String = ""
)
