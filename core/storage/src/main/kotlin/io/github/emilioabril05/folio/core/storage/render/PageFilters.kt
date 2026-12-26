package io.github.emilioabril05.folio.core.storage.render

import android.graphics.Bitmap
import io.github.emilioabril05.folio.core.model.PageFilter
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_BYTE_INT = 255
private const val MAX_BYTE_FLOAT = 255f
private const val MIN_ENVELOPE_LEVEL = 12f
private const val ENVELOPE_MAX_SIDE = 256
private const val ENVELOPE_RADIUS_FRACTION = 0.03f
private const val ENVELOPE_MIN_RADIUS = 3
private const val ENVELOPE_BLUR_PASSES = 3
private const val ENVELOPE_BLUR_RADIUS_FACTOR = 0.7f
private const val MIN_SMALL_SIDE = 8

// Parámetros del filtro Documento: papel blanco puro, tinta nítida y antialiasada sin huecos.
// Afinados tras inspección visual sobre foto real de cuaderno cuadriculado con lápiz.
private const val DOCUMENT_INK_FLOOR = 0.46f
private const val DOCUMENT_PAPER_CEIL = 0.86f
private const val DOCUMENT_INK_VALUE = 12f
private const val DOCUMENT_PAPER_VALUE = 255f
private const val DOCUMENT_SHARPEN_AMOUNT = 0.35f
private const val DOCUMENT_SHARPEN_RADIUS = 1

// Parámetros del filtro Grises: aplanado suave para conservar degradados y fotografías.
private const val GRAYSCALE_NORMALIZE_BLEND = 0.55f
private const val GRAYSCALE_ORIGINAL_BLEND = 0.45f
private const val GRAYSCALE_LOW_PERCENTILE = 0.01f
private const val GRAYSCALE_HIGH_PERCENTILE = 0.985f
private const val GRAYSCALE_SHARPEN_AMOUNT = 0.25f

// Parámetros del filtro Color: balance de blancos por canal + saturación leve.
private const val COLOR_WHITE_LEVEL = 248f
private const val COLOR_SATURATION_BOOST = 1.24f
private const val COLOR_SHARPEN_AMOUNT = 0.20f
private const val LUMA_RED = 0.299f
private const val LUMA_GREEN = 0.587f
private const val LUMA_BLUE = 0.114f
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val BYTE_MASK = 0xFF
private const val ALPHA_OPAQUE = 0xFF000000.toInt()

/** Contrato interno del patrón Strategy para los filtros de página no destructivos. */
internal interface PageFilterStrategy {
    /** Aplica el filtro sobre [pixels] de tamaño [width] × [height] y devuelve el arreglo procesado. */
    fun process(
        pixels: IntArray,
        width: Int,
        height: Int,
    ): IntArray
}

/** Devuelve el bitmap con [filter] aplicado y libera el recibido si se creó uno nuevo. */
internal fun Bitmap.applyFilter(filter: PageFilter): Bitmap {
    val strategy =
        when (filter) {
            PageFilter.Original -> return this
            PageFilter.Document -> DocumentFilterStrategy
            PageFilter.Grayscale -> GrayscaleFilterStrategy
            PageFilter.EnhancedColor -> EnhancedColorFilterStrategy
        }
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    val processed = strategy.process(pixels, width, height)
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    output.setPixels(processed, 0, width, 0, 0, width, height)
    recycle()
    return output
}

/**
 * Estima la envolvente local de iluminación del papel en rejilla reducida usando
 * envolvente morfológica superior (`SeparableMaxEnvelope`) + blur gaussiano aproximado recursivo.
 */
internal fun estimatePaperEnvelope(plane: FloatPlane): FloatArray {
    val longSide = max(plane.width, plane.height).toFloat()
    val scale = if (longSide > ENVELOPE_MAX_SIDE) ENVELOPE_MAX_SIDE / longSide else 1f
    val smallW = (plane.width * scale).roundToInt().coerceAtLeast(MIN_SMALL_SIDE.coerceAtMost(plane.width))
    val smallH = (plane.height * scale).roundToInt().coerceAtLeast(MIN_SMALL_SIDE.coerceAtMost(plane.height))
    val reduced = downsampleArea(plane, smallW, smallH)
    val envelopeRadius =
        (max(smallW, smallH) * ENVELOPE_RADIUS_FRACTION)
            .roundToInt()
            .coerceAtLeast(ENVELOPE_MIN_RADIUS)
    val maxEnvelope = SeparableMaxEnvelope.compute(reduced, envelopeRadius)
    val blurRadius = (envelopeRadius * ENVELOPE_BLUR_RADIUS_FACTOR).roundToInt().coerceAtLeast(1)
    val smooth = SeparableBoxBlur.applyBlurPasses(maxEnvelope, blurRadius, ENVELOPE_BLUR_PASSES)
    return bilinearUpsample(smooth, plane.width, plane.height)
}

/**
 * Filtro Documento: elimina sombras y fondo gris manteniendo trazos antialiasados,
 * encabezados rellenos y compresión JPEG limpia sin artefactos de halo (ringing).
 */
internal object DocumentFilterStrategy : PageFilterStrategy {
    override fun process(
        pixels: IntArray,
        width: Int,
        height: Int,
    ): IntArray {
        val luma = extractLuma(pixels, width, height)
        val envelope = estimatePaperEnvelope(luma)
        val normalized = FloatArray(luma.values.size)
        for (i in normalized.indices) {
            val paper = max(envelope[i], MIN_ENVELOPE_LEVEL)
            normalized[i] = (luma.values[i] / paper * MAX_BYTE_FLOAT).coerceIn(0f, MAX_BYTE_FLOAT)
        }
        val sharpened =
            UnsharpMask.apply(
                FloatPlane(width, height, normalized),
                DOCUMENT_SHARPEN_RADIUS,
                DOCUMENT_SHARPEN_AMOUNT,
            )
        val inkRange = DOCUMENT_PAPER_VALUE - DOCUMENT_INK_VALUE
        for (i in sharpened.values.indices) {
            val ratio = sharpened.values[i] / MAX_BYTE_FLOAT
            val curve = smoothstep(DOCUMENT_INK_FLOOR, DOCUMENT_PAPER_CEIL, ratio)
            sharpened.values[i] = DOCUMENT_INK_VALUE + curve * inkRange
        }
        return grayToArgb(sharpened.values)
    }
}

/**
 * Filtro Grises: mezcla normalización de iluminación con la luminancia original
 * y ajusta niveles automáticamente mediante histograma de 256 cubetas.
 */
internal object GrayscaleFilterStrategy : PageFilterStrategy {
    override fun process(
        pixels: IntArray,
        width: Int,
        height: Int,
    ): IntArray {
        val luma = extractLuma(pixels, width, height)
        val envelope = estimatePaperEnvelope(luma)
        val blended = FloatArray(luma.values.size)
        for (i in blended.indices) {
            val paper = max(envelope[i], MIN_ENVELOPE_LEVEL)
            val flat = (luma.values[i] / paper * MAX_BYTE_FLOAT).coerceIn(0f, MAX_BYTE_FLOAT)
            blended[i] = flat * GRAYSCALE_NORMALIZE_BLEND + luma.values[i] * GRAYSCALE_ORIGINAL_BLEND
        }
        val range = HistogramLevels.computeRange(blended, GRAYSCALE_LOW_PERCENTILE, GRAYSCALE_HIGH_PERCENTILE)
        HistogramLevels.stretch(blended, range)
        val sharpened =
            UnsharpMask.apply(
                FloatPlane(width, height, blended),
                DOCUMENT_SHARPEN_RADIUS,
                GRAYSCALE_SHARPEN_AMOUNT,
            )
        return grayToArgb(sharpened.values)
    }
}

/**
 * Filtro Color: balance de blancos local por canal (convierte papel amarillento o gris en blanco)
 * preservando tinta de color, resaltadores y sellos, con realce moderado de saturación y nitidez.
 */
internal object EnhancedColorFilterStrategy : PageFilterStrategy {
    override fun process(
        pixels: IntArray,
        width: Int,
        height: Int,
    ): IntArray {
        val red = extractChannel(pixels, width, height, RED_SHIFT)
        val green = extractChannel(pixels, width, height, GREEN_SHIFT)
        val blue = extractChannel(pixels, width, height, 0)
        val rEnv = estimatePaperEnvelope(red)
        val gEnv = estimatePaperEnvelope(green)
        val bEnv = estimatePaperEnvelope(blue)
        val outRed = normalizeChannel(red.values, rEnv)
        val outGreen = normalizeChannel(green.values, gEnv)
        val outBlue = normalizeChannel(blue.values, bEnv)
        boostSaturation(outRed, outGreen, outBlue)
        val sharpR = sharpenChannel(outRed, width, height)
        val sharpG = sharpenChannel(outGreen, width, height)
        val sharpB = sharpenChannel(outBlue, width, height)
        return packArgb(sharpR, sharpG, sharpB)
    }

    private fun sharpenChannel(
        channel: FloatArray,
        width: Int,
        height: Int,
    ): FloatArray =
        UnsharpMask
            .apply(
                FloatPlane(width, height, channel),
                DOCUMENT_SHARPEN_RADIUS,
                COLOR_SHARPEN_AMOUNT,
            ).values

    private fun extractChannel(
        pixels: IntArray,
        width: Int,
        height: Int,
        shift: Int,
    ): FloatPlane {
        val values = FloatArray(pixels.size) { ((pixels[it] shr shift) and BYTE_MASK).toFloat() }
        return FloatPlane(width, height, values)
    }

    private fun normalizeChannel(
        channel: FloatArray,
        envelope: FloatArray,
    ): FloatArray =
        FloatArray(channel.size) { i ->
            val paper = max(envelope[i], MIN_ENVELOPE_LEVEL)
            (channel[i] / paper * COLOR_WHITE_LEVEL).coerceIn(0f, MAX_BYTE_FLOAT)
        }

    private fun boostSaturation(
        red: FloatArray,
        green: FloatArray,
        blue: FloatArray,
    ) {
        for (i in red.indices) {
            val luma = LUMA_RED * red[i] + LUMA_GREEN * green[i] + LUMA_BLUE * blue[i]
            red[i] = (luma + (red[i] - luma) * COLOR_SATURATION_BOOST).coerceIn(0f, MAX_BYTE_FLOAT)
            green[i] = (luma + (green[i] - luma) * COLOR_SATURATION_BOOST).coerceIn(0f, MAX_BYTE_FLOAT)
            blue[i] = (luma + (blue[i] - luma) * COLOR_SATURATION_BOOST).coerceIn(0f, MAX_BYTE_FLOAT)
        }
    }

    private fun packArgb(
        red: FloatArray,
        green: FloatArray,
        blue: FloatArray,
    ): IntArray =
        IntArray(red.size) { i ->
            val r = red[i].roundToInt().coerceIn(0, MAX_BYTE_INT)
            val g = green[i].roundToInt().coerceIn(0, MAX_BYTE_INT)
            val b = blue[i].roundToInt().coerceIn(0, MAX_BYTE_INT)
            ALPHA_OPAQUE or (r shl RED_SHIFT) or (g shl GREEN_SHIFT) or b
        }
}
