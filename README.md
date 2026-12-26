<p align="center">
  <img src="docs/marca/apunt-icono-vista-previa.png" alt="Logo de APUNT" width="128" />
</p>

<h1 align="center">APUNT</h1>

<p align="center">
  Escáner de documentos nativo para Android: fotos de hojas → PDF limpio y liviano → compartir.<br />
  Sin anuncios · Sin cuentas · Sin rastreadores · 100 % offline-first.
</p>

<p align="center">
  <strong>Español</strong> · <a href="README.en.md">English</a>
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
  <img src="https://img.shields.io/badge/Licencia-Apache%202.0-blue" alt="Apache 2.0" />
</p>

> **Estado:** En desarrollo activo sobre `develop` (mejoras de filtros, exportación PDF, identidad visual y documentación). **No se ha publicado una nueva release** mientras se cierran las pruebas en dispositivo físico. La versión previa `v1.0.0` permanece únicamente en `main`.

---

## Inteligencia Artificial en APUNT

**APUNT** es un proyecto con un doble enfoque en **Inteligencia Artificial**:

1. **Desarrollo impulsado por IA:** la arquitectura, código, pruebas automáticas, auditorías HCI y documentación se desarrollan de forma integral con Inteligencia Artificial, validados mediante puertas de calidad automatizadas (`ktlint`, `detekt`, `Lint`, `Konsist`, `Kover`, `Roborazzi`) y estándares internacionales verificables.
2. **Aplicación impulsada por IA local (on-device):** toda la inteligencia se ejecuta **en el propio teléfono**, preservando la privacidad total de los documentos:
   - **Hoy (MVP):** detección automática de bordes, recorte de perspectiva y disparo inteligente mediante **ML Kit Document Scanner** (sin pedir permiso de cámara y con telemetría `cct` bloqueada).
   - **Siguiente fase (v1–v2):** OCR en el dispositivo, sugerencia automática de nombres de documento, PDF con capa de texto buscable, búsqueda de texto completo (FTS4) y motor libre opcional.

---

## Arquitectura y principios de diseño

APUNT implementa **Clean Architecture** con **flujo de datos unidireccional (UDF)** y módulos Gradle estrictamente aislados (verificados automáticamente con `Konsist`):

```mermaid
flowchart TD
    APP[":app (Hilt · Navigation Compose)"]
    FEAT[":feature:{library, capture, review, export, settings}"]
    DOM[":core:domain · :core:model (Kotlin puro)"]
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

- **Patrones:** MVVM + UDF (`StateFlow` + `Channel`), Repository, Use Case, **Strategy** (`DocumentScanner`, `PdfWriter`, `PageRenderer`, `PageFilterStrategy`) e Inversión de Dependencias.
- **Edición no destructiva:** la foto original jamás se modifica; recorte, rotación y filtro son parámetros reversibles.

---

## Motor de filtros, exportación PDF y evaluación de Rust

Para resolver bordes dentados, sombras oscuras, letras huecas y PDFs de tamaño inconsistente, el pipeline fue rediseñado ([ADR-005](docs/adr/005-procesamiento-de-imagen-y-pdf.md)):

- **`SeparableMaxEnvelope` — $O(W \cdot H)$:** cola monotónica decreciente (algoritmo Van Herk / Lemire) sobre `IntArray` de capacidad fija para estimar el brillo real del papel sin que encabezados gruesos oscurezcan el fondo.
- **`SeparableBoxBlur` — $O(W \cdot H)$ recursivo:** 3 pasadas recursivas de ventana deslizante (caso base explícito `passes <= 0`) que aproximan un desenfoque gaussiano en tiempo independiente del radio.
- **`HistogramLevels` — $O(W \cdot H)$:** histograma de 256 cubetas para estiramiento automático de niveles en *Grises*.
- **`Original` por defecto y `Documento` a color (estilo CamScanner *Magic Color*):** respeta los escaneos limpios de ML Kit sin pasarlos a grises; al elegir `Documento`, blanquea solo el papel neutro (sensible al croma), profundiza tinta/lápiz preservando el tono y detecta automáticamente fotos oscuras u hojas ya limpias.
- **`UnsharpMask` + curva cúbica `smoothstep`:** transiciones suaves y antialiasadas tinta↔papel que eliminan *mosquito ringing* en JPEG.
- **Orientación EXIF + anti-upscaling:** respeta la rotación de fotos importadas y evita inflar imágenes de menor resolución.
- **PDF normalizado a A4 (ISO 32000):** lado mayor `841.89 pt`, `/Interpolate true`, metadatos `/Title`, `/Creator (APUNT)`, `/Producer (APUNT)` y tabla `xref` exacta.
- **¿Por qué Kotlin optimizado y no Rust/JNI todavía?** Evaluado formalmente en [ADR-005](docs/adr/005-procesamiento-de-imagen-y-pdf.md): Kotlin con arreglos primitivos añade **0 KB** al APK (RNF-03 ≤ 20 MB), evita la complejidad multi-ABI/16 KB/FFI de NDK y se mantiene por debajo de 700 ms/página (RNF-02), dejando abierto el contrato `PageRenderer` para un backend nativo futuro en Rust/OpenCV.

---

## Estándares internacionales y flujo GitFlow

Seguimos estándares internacionales adecuados para desarrollo profesional de software: **ISO/IEC 29110**, **ISO/IEC/IEEE 12207**, **ISO/IEC/IEEE 29148**, **ISO/IEC 25010:2023**, **ISO/IEC 5055**, **ISO/IEC/IEEE 42010**, **ISO/IEC/IEEE 29119**, **ISO 9241-11/-110/-210**, **WCAG 2.2 AA**, **ISO 32000**, **ISO 8601** y **OWASP MASVS**.

```mermaid
gitGraph
    commit id: "v1.0.0"
    branch develop
    checkout develop
    commit id: "base"
    branch feature/filters-pdf-branding-docs
    checkout feature/filters-pdf-branding-docs
    commit id: "chore(repo): gitignore + cleanup"
    commit id: "feat(app): new logo"
    commit id: "feat(storage): filters + EXIF"
    commit id: "feat(pdf): A4 + metadata"
    commit id: "docs: ES/EN + HCI + ADR-005"
    checkout develop
    merge feature/filters-pdf-branding-docs tag: "PR"
```

- `main`: únicamente releases etiquetadas (`vX.Y.Z`).
- `develop`: integración continua siempre en verde.
- `feature/*`, `release/*`, `hotfix/*`: trabajo aislado con Pull Requests y **Conventional Commits**.

---

## Documentación

| Documento | Descripción |
| --- | --- |
| [README.en.md](README.en.md) | Documentación principal en inglés |
| [docs/plan.md](docs/plan.md) · [English](docs/en/PROJECT_PLAN.md) | Plan maestro del proyecto, requisitos (`RF`/`RNF`) y roadmap |
| [docs/ENGINEERING_STANDARDS.md](docs/ENGINEERING_STANDARDS.md) · [English](docs/en/ENGINEERING_STANDARDS.md) | Estándares de ingeniería, arquitectura, GitFlow y calidad |
| [docs/adr/](docs/adr/) · [ADR-005 (EN)](docs/en/adr/005-image-processing-and-pdf.md) | Decisiones de arquitectura (incluye análisis Kotlin vs Rust) |
| [docs/diseno/plan-diseno-hci-apunt.md](docs/diseno/plan-diseno-hci-apunt.md) | Plan de diseño HCI (wireframes, metáfora, Gestalt, Fitts, POUR) |
| [docs/diseno/auditoria-hci-mvp.md](docs/diseno/auditoria-hci-mvp.md) | Auditoría de usabilidad HCI con matriz `Severidad × Frecuencia` e HUs |
| [docs/privacidad.md](docs/privacidad.md) · [SECURITY.md](SECURITY.md) | Privacidad, seguridad OWASP MASVS y reporte de vulnerabilidades |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Guía bilingüe para reportar errores y contribuir |
| [CHANGELOG.md](CHANGELOG.md) | Registro de cambios (Keep a Changelog + SemVer) |

---

## Requisitos y compilación

- **JDK 21** para ejecutar Gradle (bytecode generado: Java 17).
- **Android SDK** con `compileSdk 37` y `minSdk 26`.
- `local.properties` con `sdk.dir=<ruta del SDK>` (excluido por `.gitignore`).

### Puerta de calidad local

```bash
./gradlew ktlintCheck detekt lint testDebugUnitTest koverVerify
```

### Compilar APK debug

```bash
./gradlew :app:assembleDebug
```

---

## Contribuir y reportar problemas

Cualquier persona puede reportar errores o proponer mejoras mediante las plantillas bilingües de GitHub:

- [Reportar un error / Bug Report](.github/ISSUE_TEMPLATE/bug_report.yml)
- [Proponer una mejora / Feature Request](.github/ISSUE_TEMPLATE/feature_request.yml)
- Consulta [CONTRIBUTING.md](CONTRIBUTING.md) y [SECURITY.md](SECURITY.md).

## Licencia

Distribuido bajo licencia [Apache 2.0](LICENSE).
