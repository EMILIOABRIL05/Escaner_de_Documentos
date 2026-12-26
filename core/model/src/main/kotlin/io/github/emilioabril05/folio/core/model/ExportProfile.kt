package io.github.emilioabril05.folio.core.model

/**
 * Calidad del PDF (plan §2.3, regla 4). [maxSidePx] es el lado mayor de una hoja A4 a [dpi] puntos por pulgada.
 */
enum class ExportProfile(
    val dpi: Int,
    val maxSidePx: Int,
    val jpegQuality: Int,
) {
    /** Para WhatsApp y correo: 150 ppp, JPEG 70 (fondo blanco limpio bajo 150 KB por página). */
    Light(dpi = 150, maxSidePx = 1754, jpegQuality = 70),

    /** Por defecto: 200 ppp y JPEG 82 para texto nítido con peso moderado. */
    Balanced(dpi = 200, maxSidePx = 2339, jpegQuality = 82),

    /** Para archivar o imprimir: 300 ppp y JPEG 92. */
    High(dpi = 300, maxSidePx = 3508, jpegQuality = 92),
}
