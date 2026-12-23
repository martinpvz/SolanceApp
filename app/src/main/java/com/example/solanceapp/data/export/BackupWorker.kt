package com.example.solanceapp.data.export

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Cifrar toda la base y escribirla en la carpeta puede tardar más de lo que Android le da a un aviso
 * en segundo plano. Aquí tiene su tiempo, y si se corta se vuelve a intentar.
 */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun autoBackup(): AutoBackup
    }

    override suspend fun doWork(): Result = try {
        EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java).autoBackup().runIfDue()
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        // Mañana vuelve a tocar; mientras, Ajustes dice que no se pudo.
        Log.e("BackupWorker", "No fue posible guardar el respaldo automático", error)
        Result.success()
    }
}

/** Una revisión diaria: guarda solo si ya pasó una semana o si la última copia falló. */
class BackupSchedule @Inject constructor(@ApplicationContext private val context: Context) {
    fun start() {
        val request = PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun stop() { WorkManager.getInstance(context).cancelUniqueWork(NAME) }

    private companion object {
        const val NAME = "auto_backup"
    }
}
