# Estándares de Ingeniería — APUNT

> Idioma: **Español** · [English version](en/ENGINEERING_STANDARDS.md)

Este documento reemplaza las antiguas reglas internas de agente y establece el estándar técnico, arquitectónico, de calidad y de flujo de trabajo que rige el desarrollo de **APUNT** (tanto para colaboradores humanos como para agentes de IA).

---

## 1. Visión del proyecto: desarrollo y producto impulsados por IA

- **Desarrollo impulsado por IA:** APUNT se diseña, implementa, prueba y documenta utilizando **Inteligencia Artificial** bajo supervisión de ingeniería, puertas de calidad automatizadas y estándares internacionales verificables.
- **Aplicación orientada a IA on-device:** toda la inteligencia del producto se ejecuta localmente en el dispositivo del usuario (sin nube propia, sin cuentas, sin anuncios y sin telemetría):
  - **Actual (MVP):** ML Kit Document Scanner (detección neuronal de bordes, recorte y disparo automático).
  - **Hoja de ruta (v1–v2):** OCR local (ML Kit Text Recognition v2), sugerencia inteligente de títulos, PDF buscable (capa de texto invisible), búsqueda de texto completo (FTS4) y motor libre opcional (`CameraX + OpenCV` / backend nativo).

---

## 2. Normas y estándares internacionales aplicados

| Estándar | Alcance | Aplicación concreta en APUNT |
| --- | --- | --- |
| **ISO/IEC 29110** (Perfil Básico) | Ciclo de vida para equipos pequeños | Plan ligero (`docs/plan.md`), control de versiones, registro de cambios y revisiones por fase |
| **ISO/IEC/IEEE 12207:2017** | Procesos del ciclo de vida | Gestión de configuración con GitFlow y automatización CI |
| **ISO/IEC/IEEE 29148:2018** | Ingeniería de requisitos | Requisitos trazables `RF-xx` / `RNF-xx` en `docs/plan.md` |
| **ISO/IEC 25010:2023** | Calidad de producto | Metas medibles de desempeño, fiabilidad, seguridad, mantenibilidad e interacción |
| **ISO/IEC 5055:2021** | Calidad del código fuente | `detekt`, `ktlint`, Android Lint y reglas `Konsist` |
| **ISO/IEC/IEEE 42010:2022** | Descripción de arquitectura | Capas modulares + ADRs en `docs/adr/` |
| **ISO/IEC/IEEE 29119** | Pruebas de software | Pirámide unitarias (70 %), integración (20 %), UI/Roborazzi (10 %) |
| **ISO 9241-11 / -110 / -210** | Usabilidad y diseño centrado en el usuario | Documentación y auditorías en `docs/diseno/` |
| **WCAG 2.2 Nivel AA** | Accesibilidad | Contraste ≥ 4,5:1, objetivos ≥ 48 dp, TalkBack, fuente 200 %, acciones alternativas a gestos |
| **ISO 32000-2 / ISO 19005** | PDF / PDF-A | Escritor `JpegPdfStream` normalizado a A4; validación `PDF/A` en hoja de ruta |
| **ISO 8601** | Fechas | Nombres ordenables `AAAA-MM-DD HH.mm` |
| **OWASP MASVS** | Seguridad móvil | Sin `AD_ID`, sin backups en nube, sin tráfico en claro, telemetría ML Kit bloqueada |

---

## 3. Arquitectura de software y principios de diseño

APUNT sigue **Clean Architecture** + la guía oficial de arquitectura de Android con **flujo de datos unidireccional (UDF)**:

- `core:model` y `core:domain`: Kotlin puro (sin Android ni frameworks). Verificado por `Konsist`.
- `feature:*`: pantallas Jetpack Compose sin lógica de negocio + `ViewModel` que expone `StateFlow<UiState>`, recibe `onEvent(Event)` y emite efectos puntuales por `Channel`. Un `:feature` **nunca** importa a otro `:feature`.
- `core:data`, `core:database`, `core:storage`, `engine:*`, `pdf`: implementan puertos definidos por el dominio (**Inversión de Dependencias / DIP**).
- `app`: único módulo que conoce todos los demás y los une mediante Hilt y Navigation Compose tipado (`@Serializable`).

### Patrones aplicados
- **MVVM + UDF** en toda pantalla.
- **Repository** para persistencia en Room y disco.
- **Use Case** (`operator fun invoke`) para reglas de negocio.
- **Strategy** para componentes intercambiables: `DocumentScanner`, `PdfWriter`, `PageRenderer`, `PageFilterStrategy`.
- **Edición no destructiva:** la foto original nunca se sobreescribe; recorte, giro y filtro se guardan como parámetros.

---

## 4. Código limpio, estructuras de datos y algoritmos

- Formato oficial de Kotlin controlado por **ktlint 1.8.0**.
- Umbrales obligatorios de **detekt 1.23.8**:
  - Complejidad ciclomática ≤ 15.
  - Función ≤ 60 líneas.
  - Clase ≤ 600 líneas.
  - Máximo 6 parámetros por función/constructor.
  - Sin números mágicos (`MagicNumber`), sin `TODO` sin issue (`TODO(#123)`).
- Prohibido `!!` (validado con `Konsist`).
- Prohibidos nombres genéricos `*Manager`, `*Helper`, `*Utils`, `*Util`.
- **Estructuras de datos y eficiencia:** en procesamiento de imagen (`ImageAlgorithms.kt`) se priorizan arreglos primitivos (`IntArray`, `FloatArray`), colas monotónicas de capacidad fija ($O(W \cdot H)$), recursividad acotada con caso base explícito (`SeparableBoxBlur.applyBlurPasses`) e histogramas de 256 cubetas (`HistogramLevels`).
- **Errores como valores:** `Result` o `sealed interface`; nunca propagar excepciones crudas del dominio a la UI.
- **Seguridad y privacidad:** nunca registrar en logs rutas personales, contenido de documentos ni tokens.

---

## 5. Flujo Git: GitFlow y Conventional Commits

Ramas principales:
- `main`: únicamente versiones publicadas. Cada merge recibe tag `vX.Y.Z`.
- `develop`: rama de integración continua; siempre compila y pasa la puerta de calidad.
- `feature/<alcance-o-RF>-descripcion`: sale de `develop` y vuelve a `develop` mediante Pull Request.
- `release/X.Y.Z`: sale de `develop` al cerrar fase (solo versión, CHANGELOG y correcciones); se integra a `main` y `develop`.
- `hotfix/X.Y.Z`: sale de `main` para fallas críticas en producción; se integra a `main` y `develop`.

Reglas de commits (**Conventional Commits** + **Keep a Changelog** + **SemVer**):
```text
<tipo>(<alcance>): <descripción imperativa en minúsculas sin punto final>
```
Tipos permitidos: `feat`, `fix`, `refactor`, `test`, `docs`, `style`, `perf`, `build`, `ci`, `chore`.

---

## 6. Puerta de calidad (local y CI)

Antes de abrir o aprobar cualquier Pull Request:

```bash
./gradlew ktlintCheck detekt lint testDebugUnitTest koverVerify
```

En GitHub Actions se ejecuta además `verifyRoborazziDebug` y `assembleRelease`. Ninguna regla se desactiva ni se agrega `@Suppress` sin justificación técnica documentada.

---

## 7. Seguridad de repositorio y secretos

- Nunca subir al repositorio: `local.properties`, `*.jks`, `*.keystore`, `*.p12`, `*.pem`, `*.key`, `keystore.properties`, `google-services.json`, `.env*`, APKs/AABs ni capturas personales.
- La firma de release se lee exclusivamente desde `~/.apunt/keystore.properties` (fuera del repositorio).
- Reporta cualquier vulnerabilidad siguiendo [SECURITY.md](../SECURITY.md).
