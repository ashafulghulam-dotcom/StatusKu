package com.example

import com.example.data.media.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeGeneratorTest {

    @Test
    fun normalizeQrPayload_prefixesBareDomains() {
        assertEquals("https://instagram.com/statusku", QrCodeGenerator.normalizeQrPayload("instagram.com/statusku"))
        assertEquals("https://wa.me/628123456789", QrCodeGenerator.normalizeQrPayload("  wa.me/628123456789  "))
    }

    @Test
    fun normalizeQrPayload_preservesSchemesAndPlainText() {
        assertEquals("https://example.com/a?b=1", QrCodeGenerator.normalizeQrPayload("https://example.com/a?b=1"))
        assertEquals("http://toko.id", QrCodeGenerator.normalizeQrPayload("http://toko.id"))
        assertEquals("mailto:halo@statusku.id", QrCodeGenerator.normalizeQrPayload("mailto:halo@statusku.id"))
        assertEquals("Halo Dunia", QrCodeGenerator.normalizeQrPayload("Halo Dunia"))
        assertEquals("", QrCodeGenerator.normalizeQrPayload("   "))
    }

    @Test
    fun encodeMatrix_generatesValidSquareMatrix() {
        val matrix = QrCodeGenerator.encodeMatrix("https://statusku.example/promo")
        assertTrue(matrix.width >= 21)
        assertEquals(matrix.width, matrix.height)
    }
}
