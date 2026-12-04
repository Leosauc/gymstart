package com.example.gymstart.progress

import com.example.gymstart.progress.photos.domain.PhotoCompression
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoCompressionTest {

    @Test
    fun `reduce el lado mayor a 1080 conservando la proporcion`() {
        assertEquals(810 to 1080, PhotoCompression.scaledSize(3000, 4000))
        assertEquals(1080 to 607, PhotoCompression.scaledSize(1920, 1080))
    }

    @Test
    fun `no agranda fotos pequenas`() {
        assertEquals(640 to 480, PhotoCompression.scaledSize(640, 480))
    }

    @Test
    fun `baja la calidad hasta que cabe en el limite`() {
        // Simula un JPG de 10 KB por punto de calidad: 85 → 850 KB, 75 → 750 KB, 55 → 550 KB.
        val tried = mutableListOf<Int>()
        val size = PhotoCompression.compressToFit(encode = { q -> tried += q; q * 10_000 }, sizeOf = { it })
        assertEquals(550_000, size)
        assertEquals(listOf(85, 75, 65, 55), tried)
    }

    @Test
    fun `si nunca cabe devuelve la mas comprimida`() {
        val size = PhotoCompression.compressToFit(encode = { q -> q * 100_000 }, sizeOf = { it })
        assertEquals(4_500_000, size)
    }
}
