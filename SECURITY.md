# Política de Seguridad / Security Policy

[Español](#español) · [English](#english)

---

## Español

### Compromisos de privacidad y seguridad (OWASP MASVS)
- **Procesamiento local:** las fotos y los PDFs se procesan en el dispositivo y permanecen en el almacenamiento privado de la app.
- **Sin rastreadores ni anuncios:** se elimina explícitamente `AD_ID` y se bloquea el backend de telemetría `cct` que ML Kit registra por defecto (`AppManifestTest`).
- **Sin tráfico sin cifrar:** `cleartextTrafficPermitted="false"`.
- **Sin copia automática en la nube:** `android:allowBackup="false"`.
- **Cero secretos en el repositorio:** la firma de release se lee fuera del repo (`~/.apunt/keystore.properties`).

### Cómo reportar una vulnerabilidad
Si encuentras una vulnerabilidad de seguridad o privacidad, **no la publiques en un issue abierto**. Abre un reporte privado mediante **GitHub Security Advisories** en la pestaña *Security* del repositorio o contacta directamente al mantenedor indicando:
- Descripción del problema y vector de ataque.
- Pasos para reproducirlo (versión de APUNT y Android).
- Impacto estimado.

Responderemos con un plan de mitigación y, cuando sea posible, una prueba de regresión en una rama `hotfix/`.

---

## English

### Privacy & Security Commitments (OWASP MASVS)
- **On-device processing:** photos and exported PDFs are processed locally inside private app storage.
- **Zero ads or trackers:** `AD_ID` is explicitly removed and ML Kit's default `cct` telemetry backend is stripped (`AppManifestTest`).
- **No cleartext traffic:** `cleartextTrafficPermitted="false"`.
- **No automatic cloud backups:** `android:allowBackup="false"`.
- **Zero secrets in Git:** release signing keys are loaded from outside the repository (`~/.apunt/keystore.properties`).

### Reporting a Vulnerability
Please **do not** disclose security or privacy vulnerabilities in public issues. Use **GitHub Security Advisories** in the repository's *Security* tab with:
- Description of the issue and potential impact.
- Reproduction steps (APUNT version and Android version).

Fixes are delivered via dedicated `hotfix/` branches with regression tests.
