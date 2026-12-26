# APUNT — Project Plan (English Summary)

> Language: **English** · [Plan completo en español](../plan.md)

## 1. Executive Summary

**APUNT** is a native Android document scanner built in **Kotlin** and **Jetpack Compose**: free, ad-free, account-free, tracker-free, and offline-first. It turns photos of paper sheets into clean, lightweight, A4-normalized PDFs ready to share in **3 taps**.

- **AI-driven development:** engineered end-to-end with Artificial Intelligence under automated quality gates and international software engineering standards.
- **AI-powered vision:** leverages on-device AI (`ML Kit Document Scanner`) today, with a local-only roadmap for OCR, intelligent document naming, searchable PDFs, and full-text search (FTS4).

## 2. Core Architecture

Three-layer Clean Architecture (`UI → Domain ← Data`) with strict Gradle module isolation verified by `Konsist`:

- `:app` — composition root, Hilt DI, type-safe Navigation Compose
- `:core:model` & `:core:domain` — pure Kotlin entities, use cases, repository/engine ports
- `:core:data`, `:core:database`, `:core:storage` — Room (FTS4-ready), non-destructive file storage, image pipeline
- `:core:designsystem` — Material 3 theme, Inter typography, WCAG 2.2 AA contrast tokens, reusable components
- `:feature:{library,capture,review,export,settings}` — isolated UDF feature modules
- `:engine:{api,mlkit}` — Strategy contract for swappable scanning engines (`opencv` planned for v2)
- `:pdf` — ISO 32000 `JpegPdfStream` writer with A4 scaling, `/Interpolate true`, and metadata

## 3. Image Filtering & PDF Export Pipeline

Redesigned to eliminate harsh 1-bit binarization artifacts (see [ADR-005](adr/005-image-processing-and-pdf.md)):

- **Document filter:** $O(W \cdot H)$ separable max morphological envelope (Van Herk / Lemire monotonic deque) + 3-pass recursive box blur + gentle `UnsharpMask` + cubic `smoothstep` curve → pure white paper, solid bold headers, crisp antialiased strokes, zero JPEG mosquito ringing.
- **Grayscale filter:** blended illumination flattening + 256-bucket histogram auto-levels + light sharpening.
- **Enhanced Color filter:** per-channel local white-balance envelope + moderate saturation boost (+18%).
- **EXIF & anti-upscaling:** respects camera/gallery EXIF orientation tags and avoids inflating low-resolution images.
- **Export profiles:**
  - `Light` — 150 DPI, JPEG 70 (target ≤ 150 KB/page for WhatsApp)
  - `Balanced` — 200 DPI, JPEG 82 (default)
  - `High` — 300 DPI, JPEG 92 (archiving/printing)

## 4. UX, HCI & Accessibility

- **Metaphor:** *a stack of paper sheets and a clean photocopy*.
- **Target flow:** ≤ 3 taps + captures, ≤ 45 seconds for 3 pages.
- **Accessibility (WCAG 2.2 AA):** ≥ 4.5:1 text contrast, ≥ 48 dp touch targets, TalkBack announcements (`stateDescription`, `heading`, `liveRegion`), drag alternatives (`CustomAccessibilityAction`), 200% font scaling, light & dark modes, reduced motion support.
- Full Spanish HCI design plan and audit:
  - [Plan de Diseño HCI](../diseno/plan-diseno-hci-apunt.md)
  - [Auditoría HCI MVP](../diseno/auditoria-hci-mvp.md)

## 5. Standards & Roadmap

- Standards: ISO/IEC 29110, 12207, 29148, 25010:2023, 5055, 42010, 29119, ISO 9241-11/-110/-210, WCAG 2.2 AA, ISO 32000, OWASP MASVS.
- **Phase 0 (Done):** modular foundations, theme, CI quality gate.
- **Phase 1 (MVP v1.0.0 + current polish branch):** scanning, gallery import, manual crop with magnifier, page grid, redesigned filters & A4 PDF export, library & 30-day trash.
- **Phase 2 (v1):** on-device OCR, searchable PDF layer (PdfBox-Android), WorkManager, optional Google Drive (`drive.file`), Desktop Wi-Fi mode (Ktor + QR), Settings screen.
- **Phase 3 (v2):** optional `libre` flavor (CameraX + OpenCV / evaluated native backend), PDF/A-2b, AES-256 PDF password protection, signatures.
