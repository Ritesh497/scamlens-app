package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object WelcomeMessageNotifier {

    private const val CHANNEL_ID = "scamlens_welcome_channel"
    private const val CHANNEL_NAME = "ScamLens Welcome & Security"
    private const val NOTIFICATION_ID = 19301

    fun canPostSystemNotification(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun showWelcomeNotification(
        context: Context,
        recipientTarget: String,
        displayName: String
    ) {
        if (!canPostSystemNotification(context)) return

        try {
            val appCtx = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "ScamLens sign-in confirmation and security greetings"
                }
                manager?.createNotificationChannel(channel)
            }

            val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appCtx,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val greetingPrefix = if (displayName.trim().isNotBlank()) "नमस्ते ${displayName.trim()}, " else "नमस्ते, "
            val body = "${greetingPrefix}आपने अपने नंबर/ID ($recipientTarget) से ScamLens में साइन इन किया है। सुरक्षित रहने के लिए धन्यवाद! — by Ritesh Technology"

            val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("ScamLens में स्वागत है")
                .setContentText("आपने ScamLens में साइन इन किया है। धन्यवाद! — by Ritesh Technology")
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(appCtx).notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w("WelcomeNotifier", "Notification permission missing: ${e.message}")
        } catch (e: Exception) {
            Log.w("WelcomeNotifier", "Unable to post welcome notification: ${e.message}")
        }
    }

    fun showScanVerdictNotification(
        context: Context,
        recipientTarget: String,
        categoryLabel: String,
        verdictLabel: String,
        riskScore: Int,
        summary: String
    ) {
        if (!canPostSystemNotification(context)) return

        try {
            val appCtx = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "ScamLens scan verdict & security alerts"
                }
                manager?.createNotificationChannel(channel)
            }

            val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appCtx,
                1,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = "ScamLens by Ritesh Technology • $verdictLabel ($riskScore/100)"
            val shortText = "$categoryLabel जाँच परिणाम ($recipientTarget): $verdictLabel"
            val fullText = "ScamLens by Ritesh Technology: आपके साइन-इन नंबर/ईमेल ($recipientTarget) के लिए $categoryLabel जाँच पूरी हुई — निर्णय: $verdictLabel (Risk $riskScore/100)। $summary"

            val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(shortText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(fullText))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(appCtx)
                .notify((System.currentTimeMillis() % 100000).toInt() + 20000, notification)
        } catch (e: SecurityException) {
            Log.w("WelcomeNotifier", "Notification permission missing: ${e.message}")
        } catch (e: Exception) {
            Log.w("WelcomeNotifier", "Unable to post verdict notification: ${e.message}")
        }
    }

    fun showInAppOtpNotification(
        context: Context,
        phoneNumber: String,
        otpCode: String
    ) {
        if (!canPostSystemNotification(context)) return

        try {
            val appCtx = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "ScamLens 6-digit OTP verification codes"
                }
                manager?.createNotificationChannel(channel)
            }

            val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appCtx,
                2,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val body = "ScamLens by Ritesh Technology: $phoneNumber के लिए आपका 6-अंकों का सत्यापन OTP है: $otpCode (5 मिनट तक मान्य)। इसे किसी के साथ साझा न करें।"

            val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("ScamLens OTP: $otpCode")
                .setContentText("ScamLens by Ritesh Technology • Mobile Sign-In Code")
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(appCtx).notify(19309, notification)
        } catch (e: SecurityException) {
            Log.w("WelcomeNotifier", "Notification permission missing: ${e.message}")
        } catch (e: Exception) {
            Log.w("WelcomeNotifier", "Unable to post OTP notification: ${e.message}")
        }
    }
}
