package com.example.gymstart.workout.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Vibra dos veces y suena un pitido corto para avisar que terminó el descanso. */
fun alertRestFinished(context: Context) {
    // Vibración: dos pulsos (espera 0 ms, vibra 300, pausa 150, vibra 300)
    val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))

    // Pitido: usa el volumen de notificaciones del teléfono
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
        // Libera el generador cuando termina el sonido
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 600)
    }
}