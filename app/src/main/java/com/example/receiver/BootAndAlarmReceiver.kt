package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ZenLockApp
import com.example.vpn.ZenDnsVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? ZenLockApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        val settings = app.container.preferences.getSettingsOnce()
                        app.container.repository.reconcileExpiredLocks()
                        app.container.repository.reapplyActiveLocks()
                        if (app.container.deviceOwnerManager.isDeviceOwner()) {
                            val custom = app.container.database.zenLockDao()
                                .getEnabledCustomDomainsOnce()
                                .map { it.domain }
                            app.container.deviceOwnerManager.applyAllAntiBypass(settings, custom)
                        }
                        if (settings.vpnShieldEnabled) {
                            runCatching { ZenDnsVpnService.start(context) }
                        }
                    }

                    ACTION_CHECK_LOCK_EXPIRATION -> {
                        val unlocked = app.container.repository.reconcileExpiredLocks()
                        if (unlocked > 0) {
                            postUnlockNotification(context, unlocked)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postUnlockNotification(context: Context, count: Int) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channelId = "zenlock_lock_schedule"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                context.getString(R.string.lock_notification_channel),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }
        val pi = PendingIntent.getActivity(
            context,
            100,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.lock_notification_expired_title))
            .setContentText("Đã mở khóa $count ứng dụng theo đúng lịch hẹn. Chúc bạn luôn tỉnh thức!")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        manager.notify(3012, notification)
    }

    companion object {
        const val ACTION_CHECK_LOCK_EXPIRATION = "com.example.action.CHECK_LOCK_EXPIRATION"
    }
}
