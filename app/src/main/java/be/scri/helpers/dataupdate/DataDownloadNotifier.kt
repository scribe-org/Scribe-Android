// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ForegroundInfo
import be.scri.R
import be.scri.activities.MainActivity
import be.scri.models.ScribeLanguage

/**
 * Builds the ongoing foreground notification shown during background data downloads
 * and posts quiet completion or failure notifications when a download finishes.
 */
object DataDownloadNotifier {
    private const val FOREGROUND_NOTIFICATION_ID_BASE = 2000
    private const val RESULT_NOTIFICATION_ID_OFFSET = 5000
    private const val TARGET_ID_STRIDE = 10000
    private const val LANGUAGE_ID_MASK = 0xFFF
    private const val TAG = "DataDownloadNotifier"

    fun createForegroundInfo(
        context: Context,
        target: DataDownloadTarget,
        langCode: String,
    ): ForegroundInfo {
        ensureChannel(context, target)
        val title = context.getString(R.string.i18n_app_download_menu_ui_download_data_downloading)
        val languageName = ScribeLanguage.localizedNameOrCode(langCode, context::getString)
        val notification =
            NotificationCompat
                .Builder(context, target.notificationChannelId())
                .setSmallIcon(R.drawable.ic_stat_data_update)
                .setContentTitle(title)
                .setContentText(languageName)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setProgress(0, 0, true)
                .setContentIntent(contentIntent(context, target))
                .build()
        val notificationId = foregroundNotificationId(target, langCode)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    fun showResult(
        context: Context,
        target: DataDownloadTarget,
        langCode: String,
        message: String,
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        ensureChannel(context, target)
        val title = context.getString(target.channelNameResId)
        val notification =
            NotificationCompat
                .Builder(context, target.notificationChannelId())
                .setSmallIcon(R.drawable.ic_stat_data_update)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setSilent(true)
                .setAutoCancel(true)
                .setContentIntent(contentIntent(context, target))
                .build()
        try {
            manager.notify(resultNotificationId(target, langCode), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission is missing", e)
        }
    }

    private fun ensureChannel(
        context: Context,
        target: DataDownloadTarget,
    ) {
        val manager = NotificationManagerCompat.from(context)
        val channel =
            NotificationChannel(
                target.notificationChannelId(),
                context.getString(target.channelNameResId),
                NotificationManager.IMPORTANCE_LOW,
            )
        manager.createNotificationChannel(channel)
    }

    private fun contentIntent(
        context: Context,
        target: DataDownloadTarget,
    ): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(DataUpdateNotifier.EXTRA_NAVIGATE_TO, target.notificationRoute)
            }
        return PendingIntent.getActivity(
            context,
            target.ordinal + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal fun foregroundNotificationId(
        target: DataDownloadTarget,
        langCode: String,
    ): Int =
        FOREGROUND_NOTIFICATION_ID_BASE +
            (target.ordinal * TARGET_ID_STRIDE) +
            (langCode.hashCode() and LANGUAGE_ID_MASK)

    internal fun resultNotificationId(
        target: DataDownloadTarget,
        langCode: String,
    ): Int = foregroundNotificationId(target, langCode) + RESULT_NOTIFICATION_ID_OFFSET
}
