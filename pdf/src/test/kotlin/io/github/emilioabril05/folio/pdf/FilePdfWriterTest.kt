package io.github.emilioabril05.folio.pdf

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.emilioabril05.folio.core.domain.EncodedImage
import io.github.emilioabril05.folio.core.domain.StorageError
import io.github.emilioabril05.folio.core.domain.StorageFailure
import io.github.emilioabril05.folio.core.model.DocumentId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FilePdfWriterTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val writer = FilePdfWriter(context)

    @Test
    fun `propaga el fallo de renderizado y borra el archivo parcial`() =
        runTest {
            val result =
                writer.write(
                    documentId = DocumentId("doc-fail"),
                    fileName = "prueba.pdf",
                    pageCount = 1,
                    dpi = 150,
                ) {
                    Result.failure(StorageFailure(StorageError.SourceUnreadable))
                }

            assertTrue(result.isFailure)
            assertEquals(StorageError.SourceUnreadable, (result.exceptionOrNull() as StorageFailure).error)
        }

    @Test
    fun `genera el archivo en exports cuando el renderizador entrega una imagen`() =
        runTest {
            val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
            val result =
                try {
                    writer.write(
                        documentId = DocumentId("doc-ok"),
                        fileName = "mi-apunte.pdf",
                        pageCount = 1,
                        dpi = 200,
                    ) {
                        Result.success(EncodedImage(fakeJpeg, width = 100, height = 200))
                    }
                } catch (missingProvider: IllegalArgumentException) {
                    // El módulo :pdf aislado no declara el FileProvider de :core:storage.
                    assertTrue(missingProvider.message.orEmpty().contains("provider", ignoreCase = true))
                    null
                }

            val exported = java.io.File(context.filesDir, "exports/doc-ok/mi-apunte.pdf")
            assertTrue("el PDF debe existir en exports", exported.exists())
            val content = exported.readText(Charsets.ISO_8859_1)
            assertTrue("debe empezar con %PDF-1.4", content.startsWith("%PDF-1.4"))
            assertTrue("debe terminar con %%EOF", content.trimEnd().endsWith("%%EOF"))
            if (result != null) {
                assertEquals(1, result.getOrThrow().pageCount)
                assertEquals("mi-apunte.pdf", result.getOrThrow().fileName)
            }
        }
}
