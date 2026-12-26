package io.github.emilioabril05.folio.core.storage.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ImageAlgorithmsTest {
    @Test
    fun `la envolvente morfológica preserva el brillo del papel bajo texto grueso`() {
        val width = 40
        val height = 40
        val values = FloatArray(width * height) { PAPER_BRIGHTNESS }
        // Trazo oscuro grueso de 6x6 en el centro.
        for (y in STROKE_START until STROKE_END) {
            for (x in STROKE_START until STROKE_END) {
                values[y * width + x] = INK_DARKNESS
            }
        }
        val envelope = SeparableMaxEnvelope.compute(FloatPlane(width, height, values), radius = ENVELOPE_RADIUS)

        val center = envelope.values[(height / 2) * width + (width / 2)]
        assertEquals(PAPER_BRIGHTNESS, center, FLOAT_TOLERANCE)
    }

    @Test
    fun `el desenfoque recursivo con cero pasadas devuelve el plano intacto`() {
        val plane = FloatPlane(4, 4, FloatArray(16) { it.toFloat() })

        val result = SeparableBoxBlur.applyBlurPasses(plane, radius = 2, passes = 0)

        assertEquals(plane, result)
    }

    @Test
    fun `el desenfoque recursivo suaviza un pico aislado`() {
        val size = 11
        val values = FloatArray(size * size)
        values[(size / 2) * size + (size / 2)] = PEAK_VALUE
        val result = SeparableBoxBlur.applyBlurPasses(FloatPlane(size, size, values), radius = 2, passes = 3)

        val center = result.values[(size / 2) * size + (size / 2)]
        val neighbor = result.values[(size / 2) * size + (size / 2 + 1)]
        assertTrue("el pico ($center) debe bajar drásticamente", center < PEAK_VALUE / 4f)
        assertTrue("el vecino ($neighbor) debe recibir energía", neighbor > 0f)
    }

    @Test
    fun `el histograma calcula percentiles y estira el contraste`() {
        val values = FloatArray(SAMPLE_COUNT) { i -> HIST_MIN + (i.toFloat() / SAMPLE_COUNT) * HIST_SPAN }
        val range = HistogramLevels.computeRange(values, LOW_FRACTION, HIGH_FRACTION)

        assertTrue("rango bajo ${range.low}", range.low >= HIST_MIN && range.low < HIST_MIN + 10f)
        assertTrue(
            "rango alto ${range.high}",
            range.high <= HIST_MIN + HIST_SPAN &&
                range.high > HIST_MIN + HIST_SPAN - 10f,
        )

        HistogramLevels.stretch(values, range)
        assertEquals(0f, values.first(), 1f)
        assertEquals(MAX_BYTE, values.last(), 1f)
    }

    @Test
    fun `smoothstep entrega cero en el borde inferior uno en el superior y medio en el centro`() {
        assertEquals(0f, smoothstep(EDGE_LOW, EDGE_HIGH, 0.1f), FLOAT_TOLERANCE)
        assertEquals(0f, smoothstep(EDGE_LOW, EDGE_HIGH, EDGE_LOW), FLOAT_TOLERANCE)
        assertEquals(HALF, smoothstep(EDGE_LOW, EDGE_HIGH, (EDGE_LOW + EDGE_HIGH) / 2f), FLOAT_TOLERANCE)
        assertEquals(1f, smoothstep(EDGE_LOW, EDGE_HIGH, EDGE_HIGH), FLOAT_TOLERANCE)
        assertEquals(1f, smoothstep(EDGE_LOW, EDGE_HIGH, 0.99f), FLOAT_TOLERANCE)
    }

    @Test
    fun `el filtro documento limpia sombras sin dejar huecos en letras gruesas`() {
        val width = 120
        val height = 120
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            // Gradiente de sombra fuerte de izquierda (140) a derecha (245).
            val bg = (SHADOW_LEFT + (y.toFloat() / height) * SHADOW_SPAN).toInt()
            for (x in 0 until width) {
                val insideBoldBlock = x in BOLD_START until BOLD_END && y in BOLD_START until BOLD_END
                val level = if (insideBoldBlock) STROKE_LEVEL else bg
                pixels[y * width + x] = opaqueGray(level)
            }
        }

        val out = DocumentFilterStrategy.process(pixels, width, height)
        val cornerPaper = out[CORNER_Y * width + CORNER_X] and BYTE_MASK
        val blockCenter = out[(height / 2) * width + (width / 2)] and BYTE_MASK
        val blockEdge = out[BOLD_START * width + (width / 2)] and BYTE_MASK

        assertTrue("el papel en sombra debe quedar blanco ($cornerPaper)", cornerPaper >= WHITE_THRESHOLD)
        assertTrue("el interior de letra gruesa debe seguir oscuro ($blockCenter)", blockCenter <= DARK_THRESHOLD)
        assertTrue("el borde del trazo debe ser oscuro ($blockEdge)", blockEdge <= DARK_THRESHOLD)
    }

    @Test
    fun `el filtro documento preserva tintas de color y resaltadores mientras blanquea el papel`() {
        val width = 120
        val height = 120
        val pixels = IntArray(width * height) { YELLOW_PAPER }
        for (y in 35 until 50) {
            for (x in 35 until 50) pixels[y * width + x] = BLUE_INK
        }
        for (y in 65 until 80) {
            for (x in 65 until 80) pixels[y * width + x] = HIGHLIGHTER_YELLOW
        }

        val out = DocumentFilterStrategy.process(pixels, width, height)
        val paper = out[CORNER_Y * width + CORNER_X]
        val blue = out[42 * width + 42]
        val yellow = out[72 * width + 72]

        val paperR = (paper shr RED_SHIFT) and BYTE_MASK
        val paperG = (paper shr GREEN_SHIFT) and BYTE_MASK
        val paperB = paper and BYTE_MASK
        assertTrue(
            "papel blanqueado: R=$paperR G=$paperG B=$paperB",
            paperR >= WHITE_THRESHOLD && paperB >= WHITE_THRESHOLD,
        )

        val blueR = (blue shr RED_SHIFT) and BYTE_MASK
        val blueB = blue and BYTE_MASK
        assertTrue("tinta azul preservada: R=$blueR B=$blueB", blueB > blueR + BLUE_DOMINANCE)

        val yellowR = (yellow shr RED_SHIFT) and BYTE_MASK
        val yellowB = yellow and BYTE_MASK
        assertTrue("resaltador amarillo preservado: R=$yellowR B=$yellowB", yellowR > yellowB + HIGHLIGHTER_DOMINANCE)
    }

    @Test
    fun `el filtro documento no blanquea escenas fotográficas oscuras`() {
        val width = 60
        val height = 60
        val darkScene = IntArray(width * height) { DARK_SCENE_PIXEL }

        val out = DocumentFilterStrategy.process(darkScene, width, height)

        assertEquals(DARK_SCENE_PIXEL, out[width * (height / 2) + width / 2])
    }

    @Test
    fun `el filtro color blanquea papel amarillento manteniendo tinta azul`() {
        val width = 80
        val height = 80
        val pixels = IntArray(width * height) { YELLOW_PAPER }
        for (y in 35 until 45) {
            for (x in 35 until 45) {
                pixels[y * width + x] = BLUE_INK
            }
        }

        val out = EnhancedColorFilterStrategy.process(pixels, width, height)
        val paper = out[5 * width + 5]
        val ink = out[40 * width + 40]
        val paperBlue = paper and BYTE_MASK
        val paperRed = (paper shr RED_SHIFT) and BYTE_MASK
        val inkBlue = ink and BYTE_MASK
        val inkRed = (ink shr RED_SHIFT) and BYTE_MASK

        assertTrue("papel balanceado: R=$paperRed B=$paperBlue", abs(paperRed - paperBlue) < PAPER_BALANCE_TOLERANCE)
        assertTrue("tinta azul preservada: R=$inkRed B=$inkBlue", inkBlue > inkRed + BLUE_DOMINANCE)
    }

    private fun opaqueGray(level: Int): Int = ALPHA_OPAQUE or (level shl RED_SHIFT) or (level shl GREEN_SHIFT) or level

    private companion object {
        const val PAPER_BRIGHTNESS = 230f
        const val INK_DARKNESS = 25f
        const val STROKE_START = 17
        const val STROKE_END = 23
        const val ENVELOPE_RADIUS = 6
        const val FLOAT_TOLERANCE = 0.001f
        const val PEAK_VALUE = 255f
        const val SAMPLE_COUNT = 200
        const val HIST_MIN = 50f
        const val HIST_SPAN = 120f
        const val LOW_FRACTION = 0.01f
        const val HIGH_FRACTION = 0.99f
        const val MAX_BYTE = 255f
        const val EDGE_LOW = 0.4f
        const val EDGE_HIGH = 0.9f
        const val HALF = 0.5f
        const val SHADOW_LEFT = 140f
        const val SHADOW_SPAN = 105f
        const val BOLD_START = 52
        const val BOLD_END = 68
        const val STROKE_LEVEL = 25
        const val CORNER_X = 6
        const val CORNER_Y = 6
        const val WHITE_THRESHOLD = 248
        const val DARK_THRESHOLD = 60
        const val BYTE_MASK = 0xFF
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8
        const val ALPHA_OPAQUE = 0xFF000000.toInt()
        const val YELLOW_PAPER = 0xFFE6DCA8.toInt()
        const val BLUE_INK = 0xFF1D4ED8.toInt()
        const val HIGHLIGHTER_YELLOW = 0xFFFFEE58.toInt()
        const val DARK_SCENE_PIXEL = 0xFF324152.toInt()
        const val PAPER_BALANCE_TOLERANCE = 20
        const val BLUE_DOMINANCE = 80
        const val HIGHLIGHTER_DOMINANCE = 60
    }
}
