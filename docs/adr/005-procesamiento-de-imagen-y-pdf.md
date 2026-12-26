# ADR-005 · Rediseño del motor de filtros, exportación PDF y evaluación de Rust/JNI

- Estado: aceptado
- Fecha: 2026-12-25
- Referencias: ADR-001, ADR-004, `docs/plan.md` §7, RNF-02, RNF-03, RNF-04, RNF-14

## Contexto

Las pruebas reales con el MVP `v1.0.0` evidenciaron tres problemas graves en la calidad visual del PDF exportado:

1. **Binarización dura de 1 bit en `PageFilter.Document`:** dividir la luminancia por un downsample 16× y cortar en `0.85` producía letras huecas en encabezados gruesos, manchas negras sobre sombras pronunciadas, bordes dentados y artefactos fuertes (*mosquito ringing*) al comprimir con JPEG 60–75.
2. **Orientación y resolución en `BitmapPageRenderer`:** no se respetaba la etiqueta EXIF de fotos importadas desde la galería y se permitía el reescalado hacia arriba (*upscaling* borroso) cuando la foto original era menor que `maxSidePx`.
3. **Geometría y metadatos del PDF en `JpegPdfStream`:** el `MediaBox` dependía de los píxeles brutos y del `dpi` sin normalizar a tamaño estándar A4, no usaba `/Interpolate true`, no forzaba formato numérico `Locale.US` ni incluía metadatos `/Title`/`/Creator`/`/Producer`.

Adicionalmente, se evaluó si convenía introducir **Rust** mediante JNI/NDK para optimizar el procesamiento de imagen.

## Decisión

### 1. Arquitectura y patrones de diseño

- **Patrón Strategy interno (`PageFilterStrategy`):** cada filtro (`DocumentFilterStrategy`, `GrayscaleFilterStrategy`, `EnhancedColorFilterStrategy`) encapsula su pipeline puro sobre arreglos primitivos (`IntArray` / `FloatArray`), desacoplado de Android `Bitmap` para ser fácilmente verificable con pruebas unitarias JVM rápidas.
- **Inversión de dependencias preservada:** los módulos `:feature:*` siguen consumiendo únicamente la interfaz de dominio `PageRenderer`.

### 2. Estructuras de datos, recursividad y complejidad algorítmica

Todos los filtros operan en tiempo lineal $O(W \cdot H)$ evitando asignaciones dentro de bucles por píxel:

| Algoritmo / Estructura | Diseño | Complejidad | Propósito |
| --- | --- | --- | --- |
| `SeparableMaxEnvelope` | **Cola monotónica decreciente** (Van Herk / Lemire) sobre `IntArray` de capacidad fija | $O(W \cdot H)$ | Estima la envolvente superior del papel sin que encabezados gruesos o tablas oscurezcan el fondo |
| `SeparableBoxBlur` | **Recursividad acotada** (`applyBlurPasses(remaining)`) con caso base `remaining <= 0` y ventana deslizante separable | $O(W \cdot H)$ independiente del radio | 3 pasadas recursivas aproximan un filtro gaussiano (Teorema del Límite Central) |
| `HistogramLevels` | **Histograma de 256 cubetas** (`IntArray(256)`) | $O(W \cdot H)$ | Calcula percentiles 1 % y 98,5 % para auto-niveles en `Grayscale` sin quemar detalles |
| `UnsharpMask` | Realce suave `original + α * (original - blur)` | $O(W \cdot H)$ | Mantiene trazos finos legibles a 150–200 ppp |
| `smoothstep` | Interpolación cúbica de Hermite $t^2(3 - 2t)$ | $O(1)$ por píxel | Blanqueo selectivo sensible al croma y transiciones antialiasadas sin *ringing* JPEG |

### 2.1 Filtro por defecto `Original` y filtro `Documento` a color (estilo CamScanner *Magic Color*)

- **Por defecto al escanear:** `PageFilter.Original`. Así se respeta íntegramente lo que ML Kit Document Scanner ya entrega recortado y limpio, sin imponer escala de grises ni reprocesar doble.
- **Filtro `Documento` (`DocumentFilterStrategy`):** replica el comportamiento clave de *Magic Color* en lugar de convertir a grises:
  1. **Clasificación automática de escena:** estima mediana y fracción brillante/limpia sobre la envolvente de luminancia para no blanquear fotografías oscuras ni sobre-procesar hojas ya limpias por ML Kit.
  2. **Normalización por canal (R, G, B):** quita sombras y tintes amarillos/grises del papel manteniendo colores reales.
  3. **Ganancia de tinta que preserva el tono (`L^gamma`):** oscurece trazos de lápiz y texto fino preservando el matiz de bolígrafos azules, rojos y sellos.
  4. **Blanqueo selectivo sensible al croma:** eleva a blanco puro únicamente píxeles claros y **neutros** (papel/cuadrícula tenue), dejando intactos resaltadores y tintas pastel.
  5. **Realce moderado de saturación + `UnsharpMask` suave.**

### 3. Corrección EXIF y anti-upscaling

- `BitmapPageRenderer` lee `ExifInterface.TAG_ORIENTATION` (nativo desde API 24, cero dependencias externas) y corrige rotación/espejo antes del recorte normalizado.
- El escalado usa `min(1f, maxSidePx / max(sheetWidth, sheetHeight))` para nunca inflar artificialmente imágenes de menor resolución.

### 4. Exportación PDF (ISO 32000) y perfiles

- `JpegPdfStream` normaliza todas las páginas a escala física estándar **A4** (`841.89 pt` en el lado mayor) respetando la relación de aspecto.
- Se añade `/Interpolate true`, formateo `Locale.US` y metadatos `/Title`, `/Creator (APUNT)` y `/Producer (APUNT)` con escape seguro de cadenas PDF.
- Perfiles actualizados: `Light` (150 ppp, JPEG 70), `Balanced` (200 ppp, JPEG 82), `High` (300 ppp, JPEG 92).

### 5. Evaluación formal: Kotlin/ART vs Rust/JNI

| Criterio | Kotlin/ART (`IntArray` + `FloatArray`) | Rust + JNI / NDK |
| --- | --- | --- |
| Disponibilidad en entorno / CI | Inmediata (cero toolchain extra) | Requiere `rustc`, `cargo`, `cargo-ndk` y Android NDK en Windows y Linux CI |
| Impacto en tamaño APK/AAB (RNF-03 ≤ 20 MB) | 0 KB adicionales | +1,5 a +4 MB por ABI (`arm64-v8a`, `armeabi-v7a`, `x86_64`) |
| Alineación a páginas de 16 KB (Google Play 2025+) | No aplica (bytecode JVM) | Obligatorio configurar flags de linker y auditar cada `.so` |
| Complejidad de depuración / mantenimiento | Un solo lenguaje, cobertura Kover directa | Frontera FFI `unsafe`, serialización JNI y doble pipeline de pruebas |
| Rendimiento en tiempo real (RNF-02 < 700 ms/pág) | ~120–250 ms/pág (envolvente en rejilla 256 px + pasadas lineales) | ~30–70 ms/pág (ganancia notable recién en lotes masivos o filtros 4K/RAW) |

**Decisión:** mantener el motor optimizado en **Kotlin puro sobre arreglos primitivos** para esta etapa. Gracias al contrato `PageRenderer` y `PageFilterStrategy`, en el futuro (Fase 3 / motor `libre`) un módulo opcional en Rust (o OpenCV) podrá implementarse como una estrategia alternativa sin modificar ninguna pantalla ni caso de uso.

## Consecuencias

- **Positivo:** calidad visual profesional de los PDFs (papel blanco uniforme, encabezados sólidos, cero *ringing* JPEG, tamaño A4 consistente), orientación EXIF correcta, cero aumento de peso del APK y 100 % verificable con pruebas unitarias JVM.
- **Compensación:** el tiempo de CPU es ~2–3× mayor que Rust nativo, pero permanece cómodamente dentro de RNF-02 (< 700 ms por página).
