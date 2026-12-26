package io.github.emilioabril05.folio.core.storage.render

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val MAX_BYTE_INT = 255
private const val HISTOGRAM_BUCKETS = 256
private const val MIN_PERCENTILE_SPAN = 1
private const val SMOOTHSTEP_FACTOR = 3f
private const val SMOOTHSTEP_QUAD = 2f
private const val LUMA_RED = 0.299f
private const val LUMA_GREEN = 0.587f
private const val LUMA_BLUE = 0.114f
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val BYTE_MASK = 0xFF
private const val ALPHA_OPAQUE = 0xFF000000.toInt()
private const val MIN_BLUR_RADIUS = 1

/** Rejilla bidimensional de intensidades en coma flotante en el rango `[0, 255]`. */
internal class FloatPlane(
    val width: Int,
    val height: Int,
    val values: FloatArray = FloatArray(width * height),
) {
    /** Lee un valor recortado a los bordes de la rejilla. */
    fun clamped(
        x: Int,
        y: Int,
    ): Float {
        val cx = x.coerceIn(0, width - 1)
        val cy = y.coerceIn(0, height - 1)
        return values[cy * width + cx]
    }
}

/**
 * Filtro morfológico de envolvente superior separable en tiempo lineal `O(W * H)`.
 *
 * Implementa una cola monotónica decreciente (algoritmo de Van Herk / Lemire) sobre un arreglo
 * primitivo de capacidad fija (`IntArray`) para evitar asignaciones por píxel. Permite estimar
 * la iluminación local del papel incluso sobre encabezados gruesos, tablas o sellos oscuros.
 */
internal object SeparableMaxEnvelope {
    /** Calcula el máximo local en una ventana cuadrada de semiancho [radius]. */
    fun compute(
        plane: FloatPlane,
        radius: Int,
    ): FloatPlane {
        val safeRadius = radius.coerceAtLeast(MIN_BLUR_RADIUS)
        val horizontal = FloatPlane(plane.width, plane.height)
        val vertical = FloatPlane(plane.width, plane.height)
        maxHorizontal(plane, horizontal, safeRadius)
        maxVertical(horizontal, vertical, safeRadius)
        return vertical
    }

    private fun maxHorizontal(
        src: FloatPlane,
        dst: FloatPlane,
        radius: Int,
    ) {
        val deque = IntArray(src.width)
        val rowIn = FloatArray(src.width)
        val rowOut = FloatArray(src.width)
        for (y in 0 until src.height) {
            val rowOffset = y * src.width
            System.arraycopy(src.values, rowOffset, rowIn, 0, src.width)
            slidingMax1D(rowIn, rowOut, radius, deque)
            System.arraycopy(rowOut, 0, dst.values, rowOffset, src.width)
        }
    }

    private fun maxVertical(
        src: FloatPlane,
        dst: FloatPlane,
        radius: Int,
    ) {
        val deque = IntArray(src.height)
        val colIn = FloatArray(src.height)
        val colOut = FloatArray(src.height)
        for (x in 0 until src.width) {
            for (y in 0 until src.height) colIn[y] = src.values[y * src.width + x]
            slidingMax1D(colIn, colOut, radius, deque)
            for (y in 0 until src.height) dst.values[y * src.width + x] = colOut[y]
        }
    }

    /**
     * Máximo de ventana deslizante 1D con cola monotónica decreciente.
     * Cada índice entra y sale de la cola a lo sumo una vez, garantizando complejidad `O(N)`.
     */
    private fun slidingMax1D(
        input: FloatArray,
        output: FloatArray,
        radius: Int,
        deque: IntArray,
    ) {
        val n = input.size
        if (n == 0) return
        var head = 0
        var tail = 0
        var nextPush = 0
        for (i in 0 until n) {
            val windowEnd = min(n - 1, i + radius)
            while (nextPush <= windowEnd) {
                while (tail > head && input[deque[tail - 1]] <= input[nextPush]) tail--
                deque[tail++] = nextPush
                nextPush++
            }
            val windowStart = i - radius
            if (deque[head] < windowStart) head++
            output[i] = input[deque[head]]
        }
    }
}

/**
 * Desenfoque separable multipasada en tiempo lineal `O(W * H)` independiente del radio.
 *
 * Aplica [passes] pasadas **recursivas** de media móvil horizontal y vertical: por el Teorema del
 * Límite Central, 3 pasadas aproximan fielmente un filtro gaussiano sin coste cuadrático.
 */
internal object SeparableBoxBlur {
    /** Aplica recursivamente [passes] pasadas de box blur con semiancho [radius]. */
    fun applyBlurPasses(
        plane: FloatPlane,
        radius: Int,
        passes: Int,
    ): FloatPlane {
        if (passes <= 0) return plane
        val safeRadius = radius.coerceAtLeast(MIN_BLUR_RADIUS)
        val scratch = FloatPlane(plane.width, plane.height)
        val next = FloatPlane(plane.width, plane.height)
        blurHorizontal(plane, scratch, safeRadius)
        blurVertical(scratch, next, safeRadius)
        return applyBlurPasses(next, safeRadius, passes - 1)
    }

    private fun blurHorizontal(
        src: FloatPlane,
        dst: FloatPlane,
        radius: Int,
    ) {
        val width = src.width
        val effectiveRadius = min(radius, max(width - 1, 0))
        val windowSize = (effectiveRadius * 2 + 1).toFloat()
        for (y in 0 until src.height) {
            val rowOffset = y * width
            var sum = 0f
            for (k in -effectiveRadius..effectiveRadius) {
                sum += src.values[rowOffset + k.coerceIn(0, width - 1)]
            }
            for (x in 0 until width) {
                dst.values[rowOffset + x] = sum / windowSize
                val removeIdx = (x - effectiveRadius).coerceIn(0, width - 1)
                val addIdx = (x + effectiveRadius + 1).coerceIn(0, width - 1)
                sum += src.values[rowOffset + addIdx] - src.values[rowOffset + removeIdx]
            }
        }
    }

    private fun blurVertical(
        src: FloatPlane,
        dst: FloatPlane,
        radius: Int,
    ) {
        val width = src.width
        val height = src.height
        val effectiveRadius = min(radius, max(height - 1, 0))
        val windowSize = (effectiveRadius * 2 + 1).toFloat()
        for (x in 0 until width) {
            var sum = 0f
            for (k in -effectiveRadius..effectiveRadius) {
                sum += src.values[k.coerceIn(0, height - 1) * width + x]
            }
            for (y in 0 until height) {
                dst.values[y * width + x] = sum / windowSize
                val removeIdx = (y - effectiveRadius).coerceIn(0, height - 1)
                val addIdx = (y + effectiveRadius + 1).coerceIn(0, height - 1)
                sum += src.values[addIdx * width + x] - src.values[removeIdx * width + x]
            }
        }
    }
}

/**
 * Histograma de 256 cubetas en `O(W * H)` para calcular percentiles de luminancia
 * y aplicar estiramiento automático de contraste sin quemar detalles finos.
 */
internal object HistogramLevels {
    /** Rango de entrada `[low, high]` calculado a partir de los percentiles del histograma. */
    data class Range(
        val low: Float,
        val high: Float,
    )

    /** Calcula los percentiles [lowFraction] y [highFraction] sobre [values] en `[0, 255]`. */
    fun computeRange(
        values: FloatArray,
        lowFraction: Float,
        highFraction: Float,
    ): Range {
        if (values.isEmpty()) return Range(0f, MAX_BYTE_INT.toFloat())
        val buckets = IntArray(HISTOGRAM_BUCKETS)
        for (value in values) {
            buckets[value.roundToInt().coerceIn(0, MAX_BYTE_INT)]++
        }
        val lowTarget = (values.size * lowFraction).toInt()
        val highTarget = (values.size * highFraction).toInt()
        val low = findPercentile(buckets, lowTarget)
        val high = findPercentile(buckets, highTarget).coerceAtLeast(low + MIN_PERCENTILE_SPAN)
        return Range(low.toFloat(), high.toFloat())
    }

    /** Estira linealmente los valores del rango `[range.low, range.high]` a `[0, 255]`. */
    fun stretch(
        values: FloatArray,
        range: Range,
    ) {
        val span = (range.high - range.low).coerceAtLeast(MIN_PERCENTILE_SPAN.toFloat())
        for (i in values.indices) {
            values[i] = ((values[i] - range.low) / span * MAX_BYTE_INT).coerceIn(0f, MAX_BYTE_INT.toFloat())
        }
    }

    private fun findPercentile(
        buckets: IntArray,
        targetCount: Int,
    ): Int {
        var cumulative = 0
        for (bucket in buckets.indices) {
            cumulative += buckets[bucket]
            if (cumulative >= targetCount) return bucket
        }
        return MAX_BYTE_INT
    }
}

/** Realce suave de nitidez (`Unsharp Mask`) para preservar trazos finos en baja y media resolución. */
internal object UnsharpMask {
    /** Suma una fracción [amount] del detalle de alta frecuencia (`original - blur`). */
    fun apply(
        plane: FloatPlane,
        radius: Int,
        amount: Float,
    ): FloatPlane {
        val blurred = SeparableBoxBlur.applyBlurPasses(plane, radius, passes = 2)
        val result = FloatArray(plane.values.size)
        for (i in result.indices) {
            val sharpened = plane.values[i] + amount * (plane.values[i] - blurred.values[i])
            result[i] = sharpened.coerceIn(0f, MAX_BYTE_INT.toFloat())
        }
        return FloatPlane(plane.width, plane.height, result)
    }
}

/** Interpolación cúbica de Hermite (`smoothstep`) entre [edge0] y [edge1]. */
internal fun smoothstep(
    edge0: Float,
    edge1: Float,
    x: Float,
): Float {
    val span = (edge1 - edge0).coerceAtLeast(Float.MIN_VALUE)
    val t = ((x - edge0) / span).coerceIn(0f, 1f)
    return t * t * (SMOOTHSTEP_FACTOR - SMOOTHSTEP_QUAD * t)
}

/** Reescala bilinealmente [source] a un arreglo lineal de tamaño `targetWidth * targetHeight`. */
internal fun bilinearUpsample(
    source: FloatPlane,
    targetWidth: Int,
    targetHeight: Int,
): FloatArray {
    val out = FloatArray(targetWidth * targetHeight)
    val xScale = if (targetWidth > 1) (source.width - 1).toFloat() / (targetWidth - 1) else 0f
    val yScale = if (targetHeight > 1) (source.height - 1).toFloat() / (targetHeight - 1) else 0f
    for (y in 0 until targetHeight) {
        val sy = y * yScale
        val y0 = sy.toInt()
        val y1 = min(y0 + 1, source.height - 1)
        val fy = sy - y0
        val rowOut = y * targetWidth
        for (x in 0 until targetWidth) {
            val sx = x * xScale
            val x0 = sx.toInt()
            val x1 = min(x0 + 1, source.width - 1)
            val fx = sx - x0
            val top = source.values[y0 * source.width + x0] * (1f - fx) + source.values[y0 * source.width + x1] * fx
            val bottom = source.values[y1 * source.width + x0] * (1f - fx) + source.values[y1 * source.width + x1] * fx
            out[rowOut + x] = top * (1f - fy) + bottom * fy
        }
    }
    return out
}

/** Reduce una rejilla a `(targetWidth, targetHeight)` mediante muestreo promediado de bloques. */
internal fun downsampleArea(
    source: FloatPlane,
    targetWidth: Int,
    targetHeight: Int,
): FloatPlane {
    val dst = FloatPlane(targetWidth, targetHeight)
    val xRatio = source.width.toFloat() / targetWidth
    val yRatio = source.height.toFloat() / targetHeight
    for (y in 0 until targetHeight) {
        val yStart = (y * yRatio).toInt()
        val yEnd = max(yStart + 1, ((y + 1) * yRatio).toInt()).coerceAtMost(source.height)
        for (x in 0 until targetWidth) {
            val xStart = (x * xRatio).toInt()
            val xEnd = max(xStart + 1, ((x + 1) * xRatio).toInt()).coerceAtMost(source.width)
            dst.values[y * targetWidth + x] = averageBlock(source, xStart until xEnd, yStart until yEnd)
        }
    }
    return dst
}

private fun averageBlock(
    source: FloatPlane,
    xs: IntRange,
    ys: IntRange,
): Float {
    var sum = 0f
    var count = 0
    for (sy in ys) {
        val row = sy * source.width
        for (sx in xs) {
            sum += source.values[row + sx]
            count++
        }
    }
    return sum / count.coerceAtLeast(1)
}

/** Extrae el canal de luminancia (Rec. 601) de un arreglo ARGB. */
internal fun extractLuma(
    pixels: IntArray,
    width: Int,
    height: Int,
): FloatPlane {
    val values = FloatArray(pixels.size)
    for (i in pixels.indices) {
        val p = pixels[i]
        val r = (p shr RED_SHIFT) and BYTE_MASK
        val g = (p shr GREEN_SHIFT) and BYTE_MASK
        val b = p and BYTE_MASK
        values[i] = LUMA_RED * r + LUMA_GREEN * g + LUMA_BLUE * b
    }
    return FloatPlane(width, height, values)
}

/** Convierte una rejilla de grises `[0, 255]` en píxeles ARGB opacos. */
internal fun grayToArgb(values: FloatArray): IntArray =
    IntArray(values.size) { index ->
        val gray = values[index].roundToInt().coerceIn(0, MAX_BYTE_INT)
        ALPHA_OPAQUE or (gray shl RED_SHIFT) or (gray shl GREEN_SHIFT) or gray
    }
