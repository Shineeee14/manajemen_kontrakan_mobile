package com.example.kontrakan.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.kontrakan.R
import com.example.kontrakan.data.local.AppDatabase
import com.example.kontrakan.util.Formatter

class NotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        val database = AppDatabase.getDatabase(applicationContext)
        val tenants = database.tenantDao().getAllTenantsList()

        for (tenant in tenants) {
            val daysRemaining = Formatter.calculateDaysRemaining(tenant.endDate)
            if (daysRemaining in 1..3) {
                sendNotification(tenant.name, daysRemaining)
            }
        }

        return androidx.work.ListenableWorker.Result.success()
    }

    private fun sendNotification(tenantName: String, daysRemaining: Int) {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "tenant_expiry_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Peringatan Sewa", NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Sewa Hampir Habis")
            .setContentText("Sewa $tenantName akan habis dalam $daysRemaining hari lagi!")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(tenantName.hashCode(), notification)
    }
}
