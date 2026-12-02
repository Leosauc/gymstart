package com.example.gymstart.workout.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Pide al sistema que despierte a [RestAlarmReceiver] cuando termine el descanso. */
@Singleton
class RestAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** ¿El usuario nos permite alarmas exactas? (Android 12+ puede negarlo.) */
    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun schedule(endsAt: Long) {
        // Quita una notificación vieja si quedó alguna del descanso anterior.
        NotificationManagerCompat.from(context).cancel(RestAlarmReceiver.NOTIFICATION_ID)
        val pi = pendingIntent()
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pi)
        } else {
            // Sin permiso: el sistema puede retrasarla un poco, pero llega.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pi)
        }
    }

    fun cancel() {
        alarmManager.cancel(pendingIntent())
        NotificationManagerCompat.from(context).cancel(RestAlarmReceiver.NOTIFICATION_ID)
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, RestAlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val REQUEST_CODE = 4201
    }
}