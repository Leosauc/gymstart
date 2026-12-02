package com.example.gymstart.workout.alarm

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.gymstart.R

/** El sistema lo despierta cuando termina el descanso; muestra la notificación. */
class RestAlarmReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission") // se comprueba abajo, antes de notificar
    override fun onReceive(context: Context, intent: Intent) {
        // Si la app está en pantalla, ya avisó la alerta interna (vibración + pitido).
        if (isAppInForeground()) return

        // Android 13+: sin permiso de notificaciones no podemos mostrar nada.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        ensureChannel(context)

        // Al tocar la notificación, vuelve a la app (a la misma pantalla en la que estaba).
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("¡Descanso terminado!")
            .setContentText("Toca para registrar tu siguiente serie.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun isAppInForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    companion object {
        const val CHANNEL_ID = "rest_timer"
        const val NOTIFICATION_ID = 1001

        /** Canal de notificaciones: el usuario puede ajustarlo en los ajustes del sistema. */
        fun ensureChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Temporizador de descanso", NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Avisa cuando termina el descanso entre series."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}