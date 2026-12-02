package com.example.gymstart.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

const val KG_TO_LB = 2.20462

fun Double.kgToLb(): Double = this * KG_TO_LB
fun Double.lbToKg(): Double = this / KG_TO_LB

/** Redondea al incremento de disco más cercano (por defecto 2.5 kg). */
fun Double.roundToPlate(step: Double = 2.5): Double = (this / step).roundToInt() * step

fun Long.toDateString(pattern: String = "dd/MM/yyyy"): String =
    SimpleDateFormat(pattern, Locale.getDefault()).format(Date(this))

fun now(): Long = System.currentTimeMillis()
