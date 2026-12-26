# Guía de Contribución / Contributing Guide

[Español](#español) · [English](#english)

---

## Español

¡Gracias por ayudar a mejorar **APUNT**! Cualquier persona puede reportar errores, sugerir mejoras o enviar Pull Requests.

### Reportar un problema o sugerir una mejora
1. Abre un issue usando las plantillas disponibles en GitHub:
   - [Reportar un error](.github/ISSUE_TEMPLATE/bug_report.yml)
   - [Proponer una mejora](.github/ISSUE_TEMPLATE/feature_request.yml)
2. Describe pasos claros para reproducir, modelo de teléfono, versión de Android y capturas (nunca subas documentos personales sensibles).

### Flujo de trabajo (GitFlow)
1. Asegúrate de partir desde `develop`.
2. Crea una rama siguiendo la convención:
   - `feature/RF-xx-descripcion-corta` para nuevas funcionalidades.
   - `fix/descripcion-corta` para correcciones.
   - `docs/descripcion-corta` para documentación.
3. Escribe commits atómicos siguiendo **Conventional Commits** (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `chore:`).
4. Antes de abrir el Pull Request hacia `develop`, ejecuta la puerta de calidad local:
   ```bash
   ./gradlew ktlintCheck detekt lint testDebugUnitTest koverVerify
   ```
5. Revisa [docs/ENGINEERING_STANDARDS.md](docs/ENGINEERING_STANDARDS.md) para respetar la arquitectura limpia, accesibilidad WCAG 2.2 AA y seguridad OWASP MASVS.

---

## English

Thank you for helping improve **APUNT**! Anyone is welcome to report bugs, propose features, or submit Pull Requests.

### Reporting Issues or Feature Requests
1. Open an issue using our GitHub templates:
   - [Bug Report](.github/ISSUE_TEMPLATE/bug_report.yml)
   - [Feature Request](.github/ISSUE_TEMPLATE/feature_request.yml)
2. Include clear reproduction steps, device model, Android version, and screenshots (never upload sensitive personal documents).

### Branching & Pull Requests (GitFlow)
1. Always branch off `develop`.
2. Use a descriptive branch name:
   - `feature/RF-xx-short-description` for new features.
   - `fix/short-description` for bug fixes.
   - `docs/short-description` for documentation.
3. Write atomic **Conventional Commits** (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `chore:`).
4. Run the local quality gate before opening your Pull Request targeting `develop`:
   ```bash
   ./gradlew ktlintCheck detekt lint testDebugUnitTest koverVerify
   ```
5. Follow [docs/en/ENGINEERING_STANDARDS.md](docs/en/ENGINEERING_STANDARDS.md) for Clean Architecture, WCAG 2.2 AA accessibility, and OWASP MASVS security.
