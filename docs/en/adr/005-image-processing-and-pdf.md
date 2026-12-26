# ADR-005 · Image Filtering Engine Redesign, PDF Export & Rust/JNI Evaluation

- Status: accepted
- Date: 2026-12-25
- References: ADR-001, ADR-004, `docs/en/PROJECT_PLAN.md`, RNF-02, RNF-03, RNF-04, RNF-14

## Context

Real-world testing of MVP `v1.0.0` surfaced three major visual quality defects in exported PDFs:

1. **Hard 1-bit binarization in `PageFilter.Document`:** dividing luma by a naive 16× downsample and cutting at `0.85` produced hollow thick letters, dark blotches across uneven shadows, jagged strokes, and noticeable JPEG *mosquito ringing* at quality 60–75.
2. **Orientation and upscaling in `BitmapPageRenderer`:** EXIF orientation tags on gallery photos were ignored, and images smaller than `maxSidePx` were upscaled before filtering.
3. **PDF geometry and metadata in `JpegPdfStream`:** `MediaBox` derived directly from pixel count and DPI without standard A4 scaling, omitted `/Interpolate true`, did not enforce `Locale.US` decimal formatting, and lacked `/Title`/`/Creator`/`/Producer` metadata.

In addition, introducing **Rust** via JNI/NDK was formally evaluated as a performance optimization.

## Decision

### 1. Architecture & Design Patterns

- **Internal Strategy pattern (`PageFilterStrategy`):** each filter (`DocumentFilterStrategy`, `GrayscaleFilterStrategy`, `EnhancedColorFilterStrategy`) operates purely on primitive arrays (`IntArray` / `FloatArray`), decoupled from Android `Bitmap` for fast JVM unit testing.
- **Dependency inversion preserved:** `:feature:*` modules continue depending only on the domain `PageRenderer` interface.

### 2. Data Structures, Recursion & Algorithmic Complexity

Every filter runs in linear $O(W \cdot H)$ time with zero per-pixel heap allocations:

| Algorithm / Structure | Design | Complexity | Purpose |
| --- | --- | --- | --- |
| `SeparableMaxEnvelope` | **Monotonic decreasing deque** (Van Herk / Lemire) backed by a fixed `IntArray` | $O(W \cdot H)$ | Estimates local paper illumination without dark headers or tables darkening the background |
| `SeparableBoxBlur` | **Bounded recursion** (`applyBlurPasses(remaining)`) with base case `remaining <= 0` and sliding window | $O(W \cdot H)$ radius-independent | 3 recursive passes approximate a Gaussian blur (Central Limit Theorem) |
| `HistogramLevels` | **256-bucket histogram** (`IntArray(256)`) | $O(W \cdot H)$ | Computes 1% and 98.5% percentiles for auto-levels in `Grayscale` |
| `UnsharpMask` | Gentle detail boost `original + α * (original - blur)` | $O(W \cdot H)$ | Keeps fine ink/pencil strokes crisp at 150–200 DPI |
| `smoothstep` | Cubic Hermite curve $t^2(3 - 2t)$ | $O(1)$ per pixel | Chroma-aware selective paper whitening & antialiased transitions without JPEG ringing |

### 2.1 `Original` Default & Color-Preserving `Document` Filter (CamScanner *Magic Color* style)

- **Default on capture:** `PageFilter.Original` preserves ML Kit's already-clean color scan without forcing grayscale or double-processing.
- **`Document` filter (`DocumentFilterStrategy`):** preserves ink, stamps, and highlighter colors instead of turning pages gray:
  1. **Smart content classification:** inspects luminance envelope median & bright/clean ratios to avoid bleaching dark photos or over-processing already-clean ML Kit pages.
  2. **Per-channel illumination normalization (R, G, B):** removes shadows and yellow/gray casts while keeping real ink colors intact.
  3. **Hue-preserving ink darkening (`L^gamma`):** deepens pencil and fine text while keeping blue/red pens vibrant.
  4. **Chroma-aware selective paper whitening:** whitens only bright **neutral** pixels (paper/faint grid), leaving highlighters and pastel inks untouched.
  5. **Moderate saturation boost + gentle `UnsharpMask`.**

### 3. EXIF Orientation & Anti-Upscaling

- `BitmapPageRenderer` reads `ExifInterface.TAG_ORIENTATION` (built into Android API 24+, zero extra dependencies) and applies rotation/flip prior to normalized cropping.
- Perspective warp scales using `min(1f, maxSidePx / max(sheetWidth, sheetHeight))` so smaller images keep their native crispness.

### 4. PDF Export (ISO 32000) & Quality Profiles

- `JpegPdfStream` normalizes all pages to standard **A4** physical scale (`841.89 pt` on the long side) preserving aspect ratio.
- Adds `/Interpolate true`, `Locale.US` formatting, and `/Title`, `/Creator (APUNT)`, `/Producer (APUNT)` with proper PDF literal string escaping.
- Updated profiles: `Light` (150 DPI, JPEG 70), `Balanced` (200 DPI, JPEG 82), `High` (300 DPI, JPEG 92).

### 5. Formal Evaluation: Kotlin/ART vs Rust/JNI

| Criterion | Kotlin/ART (`IntArray` + `FloatArray`) | Rust + JNI / NDK |
| --- | --- | --- |
| Toolchain / CI readiness | Zero extra setup | Requires `rustc`, `cargo`, `cargo-ndk`, and Android NDK on Windows & Linux CI |
| APK/AAB size impact (RNF-03 ≤ 20 MB) | 0 KB overhead | +1.5 to +4 MB across ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`) |
| 16 KB page alignment (Google Play 2025+) | Not applicable (JVM bytecode) | Requires custom linker flags and `.so` alignment audits |
| Maintainability | Single language, unified Kover coverage | `unsafe` FFI boundary, JNI marshaling, dual test suites |
| Runtime performance (RNF-02 < 700 ms/page) | ~120–250 ms/page (256 px envelope grid + linear passes) | ~30–70 ms/page (meaningful primarily for heavy RAW/4K batches) |

**Decision:** keep the optimized **pure Kotlin primitive-array pipeline** for this stage. Behind the `PageRenderer` / `PageFilterStrategy` boundary, an optional Rust (or OpenCV) backend can be plugged in later without touching any screen or use case.

## Consequences

- **Positive:** clean print-like PDFs (uniform white paper, solid bold headers, zero JPEG ringing, consistent A4 dimensions), accurate EXIF orientation, zero APK size growth, and fast JVM unit testability.
- **Trade-off:** ~2–3× slower CPU time than native Rust, yet comfortably within RNF-02 (< 700 ms per page).
