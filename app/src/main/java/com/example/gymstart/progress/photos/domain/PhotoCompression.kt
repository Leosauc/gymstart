package com.example.gymstart.progress.photos.domain

/**
 * Reglas de compresión de las fotos de progreso (sin Android, para poder probarlas).
 * Firestore admite documentos de hasta 1 MiB, así que cada foto debe quedar muy por debajo.
 */
object PhotoCompression {
    /** Lado mayor de la foto guardada, en píxeles. */
    const val MAX_SIDE = 1080
    /** Tamaño máximo del JPG: deja margen dentro del límite de 1 MiB por documento. */
    const val MAX_BYTES = 600_000
    /** Calidades JPEG a probar, de mejor a peor, hasta que quepa en [MAX_BYTES]. */
    val QUALITIES = listOf(85, 75, 65, 55, 45)

    /** Medidas finales conservando la proporción; nunca agranda la foto. */
    fun scaledSize(width: Int, height: Int, maxSide: Int = MAX_SIDE): Pair<Int, Int> {
        val longest = maxOf(width, height)
        if (longest <= maxSide) return width to height
        val ratio = maxSide.toDouble() / longest
        return (width * ratio).toInt().coerceAtLeast(1) to (height * ratio).toInt().coerceAtLeast(1)
    }

    /** Prueba calidades de mayor a menor y devuelve el primer resultado que cabe (o el más pequeño). */
    fun <T> compressToFit(encode: (quality: Int) -> T, sizeOf: (T) -> Int, maxBytes: Int = MAX_BYTES): T {
        var last: T? = null
        for (q in QUALITIES) {
            val result = encode(q)
            if (sizeOf(result) <= maxBytes) return result
            last = result
        }
        return checkNotNull(last)
    }
}
