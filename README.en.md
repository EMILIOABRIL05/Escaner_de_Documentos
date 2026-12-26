<p align="center">
  <img src="docs/marca/apunt-icono-vista-previa.png" alt="APUNT Logo" width="128" />
</p>

<h1 align="center">APUNT</h1>

<p align="center">
  Native Android document scanner: photos of paper sheets → clean, lightweight PDF → share.<br />
  No ads · No accounts · No trackers · 100% offline-first.
</p>

<p align="center">
  <a href="README.md">Español</a> · <strong>English</strong>
</p>

<p align="center">
  <a href="https://github.com/EMILIOABRIL05/Escaner_de_Documentos/actions/workflows/ci.yml">
    <img src="https://github.com/EMILIOABRIL05/Escaner_de_Documentos/actions/workflows/ci.yml/badge.svg?branch=develop" alt="CI" />
  </a>
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white" alt="Android API 26+" />
  <img src="https://img.shields.io/badge/AI-Built%20%26%20On--Device%20AI-F59E0B" alt="AI" />
  <img src="https://img.shields.io/badge/Workflow-GitFlow-0284C7" alt="GitFlow" />
  <img src="https://img.shields.io/badge/WCAG-2.2%20AA-2563EB" alt="WCAG 2.2 AA" />
  <img src="https://img.shields.io/badge/License-Apache%202.0-blue" alt="Apache 2.0" />
</p>

> **Status:** Active development on `develop` (filter quality, PDF export, branding, and bilingual documentation). **No new release has been published yet** while physical-device validation completes. The prior `v1.0.0` release remains on `main` only.

---

## Artificial Intelligence in APUNT

**APUNT** embraces **Artificial Intelligence** on two fronts:

1. **AI-driven software development:** architecture, implementation, automated testing, HCI usability audits, and documentation are crafted end-to-end with Artificial Intelligence under strict automated quality gates (`ktlint`, `detekt`, `Lint`, `Konsist`, `Kover`, `Roborazzi`) and international engineering standards.
2. **On-device AI product vision:** all intelligence runs **locally on the user's phone**, preserving complete privacy:
   - **Today (MVP):** automatic edge detection, perspective crop, and smart auto-capture via **ML Kit Document Scanner** (no camera permission required, `cct` telemetry backend stripped).
   - **Roadmap (v1–v2):** on-device OCR, smart document titling, searchable PDF text layers, full-text search (FTS4), and an optional libre engine.

---

## Architecture & Design Principles

APUNT follows **Clean Architecture** with **Unidirectional Data Flow (UDF)** and strictly isolated Gradle modules verified by `Konsist`:

```mermaid
flowchart TD
    APP[":app (Hilt · Navigation Compose)"]
    FEAT[":feature:{library, capture, review, export, settings}"]
    DOM[":core:domain · :core:model (Pure Kotlin)"]
    DATA[":core:data · :core:database · :core:storage"]
    ENG[":engine:api · :engine:mlkit"]
    PDF[":pdf (ISO 32000 A4)"]
    DS[":core:designsystem (Material 3 · WCAG 2.2 AA)"]

    APP --> FEAT
    APP --> DATA
    APP --> ENG
    APP --> PDF
    FEAT --> DOM
    FEAT --> DS
    DATA --> DOM
    ENG --> DOM
    PDF --> DOM
```

- **Patterns:** MVVM + UDF (`StateFlow` + `Channel`), Repository, Use Case, **Strategy** (`DocumentScanner`, `PdfWriter`, `PageRenderer`, `PageFilterStrategy`), and Dependency Inversion.
- **Non-destructive editing:** original photos are never modified; crop, rotation, and filters are stored as reversible parameters.

---

## Image Filtering, PDF Export & Rust Evaluation

To eliminate jagged edges, uneven shadows, hollow bold letters, and inconsistent PDF page dimensions, the rendering pipeline was redesigned ([ADR-005](docs/en/adr/005-image-processing-and-pdf.md)):

- **`SeparableMaxEnvelope` — $O(W \cdot H)$:** fixed-capacity monotonic decreasing deque (Van Herk / Lemire) backed by `IntArray` to estimate paper brightness even across bold headers and dark tables.
- **`SeparableBoxBlur` — recursive $O(W \cdot H)$:** 3 recursive sliding-window passes (explicit base case `passes <= 0`) approximating a Gaussian blur in radius-independent linear time.
- **`HistogramLevels` — $O(W \cdot H)$:** 256-bucket histogram computing auto-levels percentiles for *Grayscale*.
- **`Original` default & color-preserving `Document` (CamScanner *Magic Color* style):** keeps ML Kit's clean output untouched instead of forcing grayscale; choosing `Document` selectively whitens neutral paper (chroma-aware), deepens pencil/ink preserving hue, and auto-detects dark photos or already-clean sheets.
- **`UnsharpMask` + cubic `smoothstep`:** continuous antialiased ink↔paper transition removing JPEG *mosquito ringing*.
- **EXIF orientation + anti-upscaling:** respects camera/gallery EXIF orientation tags and prevents blurry upscaling of small images.
- **A4-normalized PDF (ISO 32000):** `841.89 pt` long side, `/Interpolate true`, `/Title`, `/Creator (APUNT)`, `/Producer (APUNT)` metadata, and verified byte-accurate `xref` offsets.
- **Why optimized Kotlin instead of Rust/JNI right now?** Formally evaluated in [ADR-005](docs/en/adr/005-image-processing-and-pdf.md): primitive-array Kotlin adds **0 KB** to the APK (RNF-03 ≤ 20 MB), avoids multi-ABI/16 KB/FFI NDK complexity, and stays comfortably under 700 ms/page (RNF-02). A future Rust/OpenCV backend can still plug cleanly behind `PageRenderer`.

---

## International Standards & GitFlow

APUNT adheres to **ISO/IEC 29110**, **ISO/IEC/IEEE 12207**, **ISO/IEC/IEEE 29148**, **ISO/IEC 25010:2023**, **ISO/IEC 5055**, **ISO/IEC/IEEE 42010**, **ISO/IEC/IEEE 29119**, **ISO 9241-11/-110/-210**, **WCAG 2.2 AA**, **ISO 32000**, **ISO 8601**, and **OWASP MASVS**.

- `main`: released versions only (tagged `vX.Y.Z`).
- `develop`: continuous integration branch.
- `feature/*`, `release/*`, `hotfix/*`: isolated branches merged via Pull Requests with **Conventional Commits**.

---

## Documentation Index

| Document | Description |
| --- | --- |
| [README.md](README.md) | Main documentation in Spanish |
| [docs/en/PROJECT_PLAN.md](docs/en/PROJECT_PLAN.md) · [Plan completo (ES)](docs/plan.md) | Project plan, requirements, UX, and roadmap |
| [docs/en/ENGINEERING_STANDARDS.md](docs/en/ENGINEERING_STANDARDS.md) · [ES](docs/ENGINEERING_STANDARDS.md) | Engineering standards, architecture, GitFlow, and quality gate |
| [docs/en/adr/005-image-processing-and-pdf.md](docs/en/adr/005-image-processing-and-pdf.md) · [All ADRs (ES)](docs/adr/) | Architecture Decision Records (including Kotlin vs Rust analysis) |
| [docs/diseno/plan-diseno-hci-apunt.md](docs/diseno/plan-diseno-hci-apunt.md) | HCI design plan (Spanish) |
| [docs/diseno/auditoria-hci-mvp.md](docs/diseno/auditoria-hci-mvp.md) | HCI usability audit with prioritized matrix & user stories (Spanish) |
| [SECURITY.md](SECURITY.md) · [docs/privacidad.md](docs/privacidad.md) | Privacy commitments, OWASP MASVS & vulnerability reporting |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Bilingual contribution & bug-reporting guide |
| [CHANGELOG.md](CHANGELOG.md) | Changelog (Keep a Changelog + SemVer) |

---

## Build & Quality Gate

- **JDK 21** (targets Java 17 bytecode)
- **Android SDK** (`compileSdk 37`, `minSdk 26`)
- `local.properties` containing `sdk.dir=<SDK path>` (gitignored)

```bash
# Run full local quality gate
./gradlew ktlintCheck detekt lint testDebugUnitTest koverVerify

# Build debug APK
./gradlew :app:assembleDebug
```

## Contributing & Reporting Issues

Anyone is welcome to open issues or Pull Requests:

- [Bug Report](.github/ISSUE_TEMPLATE/bug_report.yml)
- [Feature Request](.github/ISSUE_TEMPLATE/feature_request.yml)
- Read [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md).

## License

Licensed under the [Apache License 2.0](LICENSE).
