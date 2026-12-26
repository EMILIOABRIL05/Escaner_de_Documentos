# Engineering Standards — APUNT

> Language: **English** · [Versión en español](../ENGINEERING_STANDARDS.md)

This document establishes the technical, architectural, quality, accessibility, and workflow standards governing **APUNT** for both human contributors and AI engineering agents.

---

## 1. Project Vision: AI-Built & AI-Powered

- **AI-driven development:** APUNT is designed, implemented, tested, and documented with **Artificial Intelligence** under strict engineering oversight, automated quality gates, and verifiable international standards.
- **On-device AI product roadmap:** all intelligence runs locally on the user's device—zero cloud backend, zero accounts, zero ads, and zero trackers:
  - **Current (MVP):** ML Kit Document Scanner (on-device ML edge detection, perspective crop, auto-capture).
  - **Roadmap (v1–v2):** on-device OCR (ML Kit Text Recognition v2), smart document naming, searchable PDFs (invisible text layer), full-text search (FTS4), and optional libre engine (`CameraX + OpenCV` / native backend).

---

## 2. International Standards Applied

| Standard | Scope | Concrete Application in APUNT |
| --- | --- | --- |
| **ISO/IEC 29110** (Basic Profile) | Lifecycle for very small entities | Lightweight project plan, configuration management, changelog, phase reviews |
| **ISO/IEC/IEEE 12207:2017** | Software lifecycle processes | GitFlow branching and automated CI pipelines |
| **ISO/IEC/IEEE 29148:2018** | Requirements engineering | Traceable `RF-xx` / `RNF-xx` requirements |
| **ISO/IEC 25010:2023** | Product quality model | Measurable performance, reliability, security, maintainability, and interaction targets |
| **ISO/IEC 5055:2021** | Source code quality | `detekt`, `ktlint`, Android Lint, and `Konsist` architecture checks |
| **ISO/IEC/IEEE 42010:2022** | Architecture description | Layered Gradle modules + ADRs under `docs/adr/` and `docs/en/adr/` |
| **ISO/IEC/IEEE 29119** | Software testing | Testing pyramid: unit (70%), integration (20%), UI/Roborazzi (10%) |
| **ISO 9241-11 / -110 / -210** | Usability & human-centered design | Design specs and heuristic audits under `docs/diseno/` |
| **WCAG 2.2 Level AA** | Accessibility | ≥ 4.5:1 contrast, ≥ 48 dp touch targets, TalkBack, 200% font scale, drag alternatives |
| **ISO 32000-2 / ISO 19005** | PDF / PDF-A | A4-normalized `JpegPdfStream` writer; `PDF/A` validation on roadmap |
| **ISO 8601** | Date formats | Sortable filenames `YYYY-MM-DD HH.mm` |
| **OWASP MASVS** | Mobile security | `AD_ID` removed, backups disabled, cleartext blocked, ML Kit telemetry stripped |

---

## 3. Software Architecture & Design Principles

APUNT follows **Clean Architecture** and the official Android Architecture Guide with **Unidirectional Data Flow (UDF)**:

- `core:model` & `core:domain`: pure Kotlin (zero Android imports). Enforced by `Konsist`.
- `feature:*`: stateless Jetpack Compose screens + `ViewModel` exposing `StateFlow<UiState>`, accepting `onEvent(Event)`, emitting one-off effects via `Channel`. Features **never** import other features.
- `core:data`, `core:database`, `core:storage`, `engine:*`, `pdf`: implement domain interfaces (**Dependency Inversion Principle**).
- `app`: composition root wiring Hilt and type-safe Navigation Compose (`@Serializable`).

### Patterns Used
- **MVVM + UDF** per screen.
- **Repository** for Room and file storage.
- **Use Case** (`operator fun invoke`) for business rules.
- **Strategy** for swappable engines: `DocumentScanner`, `PdfWriter`, `PageRenderer`, `PageFilterStrategy`.
- **Non-destructive editing:** original photos are never modified; crop, rotation, and filter remain parameters.

---

## 4. Clean Code, Data Structures & Algorithms

- Kotlin official formatting enforced by **ktlint 1.8.0**.
- **detekt 1.23.8** thresholds:
  - Cyclomatic complexity ≤ 15.
  - Function length ≤ 60 lines.
  - Class length ≤ 600 lines.
  - Max 6 parameters per function/constructor.
  - No magic numbers; every `TODO` must reference an issue (`TODO(#123)`).
- `!!` (not-null assertion) is forbidden and enforced by `Konsist`.
- Generic class suffixes (`*Manager`, `*Helper`, `*Utils`, `*Util`) are forbidden.
- **Data structures & algorithmic efficiency:** `ImageAlgorithms.kt` uses primitive arrays (`IntArray`, `FloatArray`), a fixed-capacity monotonic deque ($O(W \cdot H)$), bounded recursion with an explicit base case (`SeparableBoxBlur.applyBlurPasses`), and a 256-bucket histogram (`HistogramLevels`).
- **Errors as values:** `Result` or `sealed interface`; raw exceptions do not cross from domain to UI.
- **Privacy in logs:** never log user document contents, private file paths, or tokens.

---

## 5. Git Workflow: GitFlow & Conventional Commits

- `main`: released versions only (tagged `vX.Y.Z`).
- `develop`: continuous integration branch; must always build and pass quality gates.
- `feature/<scope-or-req>-short-description`: branches off `develop` and merges back via Pull Request.
- `release/X.Y.Z`: branches off `develop` for release hardening, version bump, and CHANGELOG; merges to both `main` and `develop`.
- `hotfix/X.Y.Z`: branches off `main` for critical production fixes; merges to both `main` and `develop`.

Commit format (**Conventional Commits** + **Keep a Changelog** + **SemVer**):
```text
<type>(<scope>): <imperative lowercase description without trailing period>
```
Allowed types: `feat`, `fix`, `refactor`, `test`, `docs`, `style`, `perf`, `build`, `ci`, `chore`.

---

## 6. Quality Gate (Local & CI)

Run before every Pull Request:

```bash
./gradlew ktlintCheck detekt lint testDebugUnitTest koverVerify
```

GitHub Actions additionally runs `verifyRoborazziDebug` and `assembleRelease`.

---

## 7. Repository Security & Secrets

- Never commit: `local.properties`, `*.jks`, `*.keystore`, `*.p12`, `*.pem`, `*.key`, `keystore.properties`, `google-services.json`, `.env*`, APKs/AABs, or personal scan samples.
- Release signing reads exclusively from `~/.apunt/keystore.properties` (outside the repository).
- See [SECURITY.md](../../SECURITY.md) for privacy guarantees and vulnerability reporting.
