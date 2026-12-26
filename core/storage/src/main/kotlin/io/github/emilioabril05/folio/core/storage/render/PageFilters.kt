package io.github.emilioabril05.folio.core.storage.render

import android.graphics.Bitmap
import io.github.emilioabril05.folio.core.model.PageFilter
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

private const val MAX_BYTE_INT = 255
private const val MAX_BYTE_FLOAT = 255f
private const val MIN_ENVELOPE_LEVEL = 12f
private const val MIN_COLOR_ENVELOPE_LEVEL = 24f
private const val ENVELOPE_MAX_SIDE = 256
private const val ENVELOPE_RADIUS_FRACTION = 0.03f
private const val ENVELOPE_MIN_RADIUS = 3
private const val ENVELOPE_BLUR_PASSES = 3
private const val ENVELOPE_BLUR_RADIUS_FACTOR = 0.7f
private const val MIN_SMALL_SIDE = 8

// Parámetros de clasificación de contenido (estilo CamScanner Magic Color).
private const val STATS_TARGET_SAMPLES = 2000
private const val DARK_MEDIAN_THRESHOLD = 115f
private const val BRIGHT_LUMA_THRESHOLD = 135f
private const val BRIGHT_MIN_FRACTION = 0.35f
private const val CLEAN_LUMA_THRESHOLD = 235f
private const val CLEAN_MIN_FRACTION = 0.75f
private const val INK_DARKEN_CEIL = 0.85f
private const val MIN_LUMA_FOR_SCALE = 0.0001f
private const val CHROMA_NEUTRAL_LOW = 0.08f
private const val CHROMA_NEUTRAL_HIGH = 0.18f

// Perfil Documento (hoja fotografiada con sombras o papel gris/amarillento).
private const val DOC_GAMMA = 1.38f
private const val DOC_PAPER_LOW = 0.78f
private const val DOC_PAPER_HIGH = 0.88f
private const val DOC_SATURATION = 1.28f
private const val DOC_SHARPEN_AMOUNT = 0.25f

// Perfil Documento suave (hoja ya blanqueada, p. ej. procesada previamente por ML Kit).
private const val CLEAN_GAMMA = 1.12f
private const val CLEAN_PAPER_LOW = 0.88f
private const val CLEAN_PAPER_HIGH = 0.96f
private const val CLEAN_SATURATION = 1.12f
private const val CLEAN_SHARPEN_AMOUNT = 0.15f

// Parámetros del filtro Grises: aplanado suave para conservar degradados y fotografías.
private const val GRAYSCALE_NORMALIZE_BLEND = 0.55f
private const val GRAYSCALE_ORIGINAL_BLEND = 0.45f
private const val GRAYSCALE_LOW_PERCENTILE = 0.01f
private const val GRAYSCALE_HIGH_PERCENTILE = 0.985f
private const val GRAYSCALE_SHARPEN_AMOUNT = 0.25f
private const val SHARPEN_RADIUS = 1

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

/** Perfil dinámico del filtro Documento según el tipo de contenido detectado. */
private data class MagicColorParams(
    val gamma: Float,
    val paperLow: Float,
    val paperHigh: Float,
    val saturation: Float,
    val sharpen: Float,
)

private val DocumentMagicParams =
    MagicColorParams(
        gamma = DOC_GAMMA,
        paperLow = DOC_PAPER_LOW,
        paperHigh = DOC_PAPER_HIGH,
        saturation = DOC_SATURATION,
        sharpen = DOC_SHARPEN_AMOUNT,
    )

private val AlreadyCleanMagicParams =
    MagicColorParams(
        gamma = CLEAN_GAMMA,
        paperLow = CLEAN_PAPER_LOW,
        paperHigh = CLEAN_PAPER_HIGH,
        saturation = CLEAN_SATURATION,
        sharpen = CLEAN_SHARPEN_AMOUNT,
    )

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
 * Filtro Documento (estilo CamScanner *Magic Color*):
 * - Clasifica la escena para no arruinar fotografías oscuras ni sobre-procesar hojas ya limpias.
 * - Normaliza la iluminación por canal (R, G, B) conservando tintas, sellos y resaltadores.
 * - Blanquea selectivamente píxeles claros y **neutros** (sensible al croma).
 * - Oscurece la tinta preservando el tono (`L^gamma`) y aplica nitidez suave.
 */
internal object DocumentFilterStrategy : PageFilterStrategy {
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
        val params = classifyDocument(rEnv, gEnv, bEnv) ?: return pixels.copyOf()

        val outR = FloatArray(pixels.size)
        val outG = FloatArray(pixels.size)
        val outB = FloatArray(pixels.size)
        for (i in pixels.indices) {
            val rn = normalizeColorSample(red.values[i], rEnv[i])
            val gn = normalizeColorSample(green.values[i], gEnv[i])
            val bn = normalizeColorSample(blue.values[i], bEnv[i])
            val rgb = enhanceMagicColorPixel(rn, gn, bn, params)
            outR[i] = rgb.first
            outG[i] = rgb.second
            outB[i] = rgb.third
        }
        return packArgb(
            sharpenChannel(outR, width, height, params.sharpen),
            sharpenChannel(outG, width, height, params.sharpen),
            sharpenChannel(outB, width, height, params.sharpen),
        )
    }

    private fun normalizeColorSample(
        value: Float,
        envelope: Float,
    ): Float = (value / max(envelope, MIN_COLOR_ENVELOPE_LEVEL) * MAX_BYTE_FLOAT).coerceIn(0f, MAX_BYTE_FLOAT)

    // Devuelve `null` si la escena es una foto oscura sin papel claro predominante.
    private fun classifyDocument(
        rEnv: FloatArray,
        gEnv: FloatArray,
        bEnv: FloatArray,
    ): MagicColorParams? {
        val step = max(1, rEnv.size / STATS_TARGET_SAMPLES)
        val sampleCount = (rEnv.size + step - 1) / step
        val samples = FloatArray(sampleCount)
        var bright = 0
        var clean = 0
        var outIndex = 0
        var i = 0
        while (i < rEnv.size) {
            val luma = LUMA_RED * rEnv[i] + LUMA_GREEN * gEnv[i] + LUMA_BLUE * bEnv[i]
            samples[outIndex++] = luma
            if (luma >= BRIGHT_LUMA_THRESHOLD) bright++
            if (luma >= CLEAN_LUMA_THRESHOLD) clean++
            i += step
        }
        samples.sort()
        val median = samples[samples.size / 2]
        val brightFraction = bright.toFloat() / samples.size
        val cleanFraction = clean.toFloat() / samples.size
        return when {
            median < DARK_MEDIAN_THRESHOLD || brightFraction < BRIGHT_MIN_FRACTION -> null
            cleanFraction > CLEAN_MIN_FRACTION -> AlreadyCleanMagicParams
            else -> DocumentMagicParams
        }
    }

    private fun enhanceMagicColorPixel(
        rn: Float,
        gn: Float,
        bn: Float,
        params: MagicColorParams,
    ): Triple<Float, Float, Float> {
        val luma = (LUMA_RED * rn + LUMA_GREEN * gn + LUMA_BLUE * bn) / MAX_BYTE_FLOAT
        val chroma = (max(rn, max(gn, bn)) - min(rn, min(gn, bn))) / MAX_BYTE_FLOAT
        val darkened = applyHuePreservingGamma(rn, gn, bn, luma, params.gamma)
        val neutralMask = 1f - smoothstep(CHROMA_NEUTRAL_LOW, CHROMA_NEUTRAL_HIGH, chroma)
        val whiteMix = smoothstep(params.paperLow, params.paperHigh, luma) * neutralMask
        val wr = darkened.first + (MAX_BYTE_FLOAT - darkened.first) * whiteMix
        val wg = darkened.second + (MAX_BYTE_FLOAT - darkened.second) * whiteMix
        val wb = darkened.third + (MAX_BYTE_FLOAT - darkened.third) * whiteMix
        val l2 = LUMA_RED * wr + LUMA_GREEN * wg + LUMA_BLUE * wb
        return Triple(
            (l2 + (wr - l2) * params.saturation).coerceIn(0f, MAX_BYTE_FLOAT),
            (l2 + (wg - l2) * params.saturation).coerceIn(0f, MAX_BYTE_FLOAT),
            (l2 + (wb - l2) * params.saturation).coerceIn(0f, MAX_BYTE_FLOAT),
        )
    }

    private fun applyHuePreservingGamma(
        r: Float,
        g: Float,
        b: Float,
        luma: Float,
        gamma: Float,
    ): Triple<Float, Float, Float> {
        if (luma <= MIN_LUMA_FOR_SCALE || luma >= INK_DARKEN_CEIL) return Triple(r, g, b)
        val target = luma.pow(gamma)
        val scale = target / luma
        return Triple(
            (r * scale).coerceIn(0f, MAX_BYTE_FLOAT),
            (g * scale).coerceIn(0f, MAX_BYTE_FLOAT),
            (b * scale).coerceIn(0f, MAX_BYTE_FLOAT),
        )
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
                SHARPEN_RADIUS,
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
        return packArgb(
            sharpenChannel(outRed, width, height, COLOR_SHARPEN_AMOUNT),
            sharpenChannel(outGreen, width, height, COLOR_SHARPEN_AMOUNT),
            sharpenChannel(outBlue, width, height, COLOR_SHARPEN_AMOUNT),
        )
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
}

private fun extractChannel(
    pixels: IntArray,
    width: Int,
    height: Int,
    shift: Int,
): FloatPlane {
    val values = FloatArray(pixels.size) { ((pixels[it] shr shift) and BYTE_MASK).toFloat() }
    return FloatPlane(width, height, values)
}

private fun sharpenChannel(
    channel: FloatArray,
    width: Int,
    height: Int,
    amount: Float,
): FloatArray =
    UnsharpMask
        .apply(
            FloatPlane(width, height, channel),
            SHARPEN_RADIUS,
            amount,
        ).values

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
