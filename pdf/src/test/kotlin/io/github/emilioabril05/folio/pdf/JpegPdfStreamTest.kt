package io.github.emilioabril05.folio.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class JpegPdfStreamTest {
    @Test
    fun `normaliza páginas verticales y horizontales a escala estándar A4`() {
        val (pw, ph) = normalizedPageSize(width = 1000, height = 2000)
        assertEquals(A4_LONG, ph, FLOAT_TOL)
        assertEquals(A4_LONG / 2f, pw, FLOAT_TOL)

        val (lw, lh) = normalizedPageSize(width = 2000, height = 1000)
        assertEquals(A4_LONG, lw, FLOAT_TOL)
        assertEquals(A4_LONG / 2f, lh, FLOAT_TOL)
    }

    @Test
    fun `escribe un PDF válido con interpolación, metadatos y offsets xref exactos`() {
        val fakeRgbJpeg =
            byteArrayOf(
                0xFF.toByte(),
                0xD8.toByte(),
                0xFF.toByte(),
                0xC0.toByte(),
                0x00,
                0x0B,
                0x08,
                0x00,
                0x10,
                0x00,
                0x10,
                0x03,
                0x01,
                0x11,
                0x00,
                0xFF.toByte(),
                0xD9.toByte(),
            )
        val out = ByteArrayOutputStream()
        val pdf = JpegPdfStream(out, pageCount = 2, title = "Apuntes (2026) \\ Test")
        pdf.addPage(fakeRgbJpeg, width = 1200, height = 1600, dpi = 200)
        pdf.addPage(fakeRgbJpeg, width = 1600, height = 1200, dpi = 200)
        pdf.finish()

        val bytes = out.toByteArray()
        val text = String(bytes, Charsets.ISO_8859_1)

        assertTrue("debe comenzar con cabecera PDF-1.4", text.startsWith("%PDF-1.4\n"))
        assertTrue("debe incluir Interpolate true", "/Interpolate true" in text)
        assertTrue("debe incluir espacio de color DeviceRGB", "/ColorSpace /DeviceRGB" in text)
        assertTrue("debe incluir MediaBox A4 vertical", "/MediaBox [ 0 0 631.42 841.89 ]" in text)
        assertTrue("debe incluir MediaBox A4 horizontal", "/MediaBox [ 0 0 841.89 631.42 ]" in text)
        assertTrue("debe escapar paréntesis y barras en título", "/Title (Apuntes \\(2026\\) \\\\ Test)" in text)
        assertTrue("debe incluir Creator y Producer APUNT", "/Creator (APUNT) /Producer (APUNT)" in text)
        assertTrue("debe terminar con %%EOF", text.trimEnd().endsWith("%%EOF"))

        // Validar que cada offset de la tabla xref apunta exactamente al objeto correspondiente.
        val xrefBlock = text.substringAfter("xref\n").substringBefore("trailer\n")
        val entries = xrefBlock.lines().drop(2).filter { it.endsWith("n ") }
        assertEquals(OBJECT_COUNT_FOR_TWO_PAGES, entries.size)
        entries.forEachIndexed { idx, line ->
            val offset = line.substringBefore(' ').toInt()
            val expectedHeader = "${idx + 1} 0 obj\n"
            val actual = String(bytes, offset, expectedHeader.length, Charsets.ISO_8859_1)
            assertEquals("offset incorrecto para objeto ${idx + 1}", expectedHeader, actual)
        }
    }

    @Test
    fun `detecta correctamente JPEG en escala de grises`() {
        val grayJpeg =
            byteArrayOf(
                0xFF.toByte(),
                0xD8.toByte(),
                0xFF.toByte(),
                0xC0.toByte(),
                0x00,
                0x0B,
                0x08,
                0x00,
                0x10,
                0x00,
                0x10,
                0x01,
                0x01,
                0x11,
                0x00,
                0xFF.toByte(),
                0xD9.toByte(),
            )
        assertEquals(1, jpegComponents(grayJpeg))
    }

    private companion object {
        const val A4_LONG = 841.89f
        const val FLOAT_TOL = 0.05f
        const val OBJECT_COUNT_FOR_TWO_PAGES = 9
    }
}
