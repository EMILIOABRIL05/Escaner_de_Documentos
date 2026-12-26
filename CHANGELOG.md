# Registro de cambios

Todos los cambios importantes de APUNT se anotan aquí, en lenguaje de usuario.
El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto usa
[versionado semántico](https://semver.org/lang/es/).

## [Sin publicar]

### Mejorado

- **Filtro `Original` por defecto:** al escanear o importar páginas nuevas se respeta el resultado en color sin aplicar escala de grises automática ni reprocesar lo que ML Kit ya entregó limpio.
- **Filtros de imagen estilo CamScanner (`Document`, `Grayscale`, `EnhancedColor`):** nuevo motor lineal $O(W \cdot H)$ con envolvente morfológica superior (deque monotónica), desenfoque gaussiano aproximado recursivo, estiramiento de niveles por histograma y curva `smoothstep`. El filtro **`Documento`** (*Magic Color*) ahora **conserva los colores** de bolígrafos, sellos y resaltadores, blanquea selectivamente solo el papel neutro (sensible al croma) y detecta automáticamente fotos oscuras u hojas ya limpias para no arruinarlas.
- **Exportación PDF normalizada a A4 (ISO 32000):** todas las páginas conservan tamaño físico A4 consistente respetando su relación de aspecto, añaden `/Interpolate true` para zoom nítido y metadatos `/Title`, `/Creator` y `/Producer`.
- **Orientación EXIF y nitidez nativa:** corrige automáticamente la orientación de fotos importadas y evita el reescalado borroso hacia arriba.
- **Calidad de perfiles ajustada:** Ligero (150 ppp, JPEG 70), Equilibrado (200 ppp, JPEG 82), Alta (300 ppp, JPEG 92).
- **Nuevo ícono e identidad visual** de APUNT sobre fondo obsidiana (`#0D1014`).
- **Accesibilidad (TalkBack):** `FolioPrimaryButton` ahora anuncia su estado de carga (`Procesando…` / `Processing…`).

### Documentación y gobernanza

- Documentación principal bilingüe (`README.md` y `README.en.md`), estándares de ingeniería (`docs/ENGINEERING_STANDARDS.md` ES/EN), resumen de plan en inglés (`docs/en/PROJECT_PLAN.md`), ADR-005 (ES/EN con análisis formal Kotlin vs Rust/JNI).
- Entregables HCI completos: plan de diseño (`docs/diseno/plan-diseno-hci-apunt.md`) y auditoría del MVP (`docs/diseno/auditoria-hci-mvp.md`).
- Plantillas bilingües de issues y Pull Requests en `.github/`, `CONTRIBUTING.md` y `SECURITY.md`.
- `.gitignore` reforzado para prevenir fugas de credenciales, APKs, archivos locales y borradores de agentes.

## [1.0.0] - 2026-10-13

### Añadido

- La app se llama APUNT y tiene su propio ícono.

- Escanea varias hojas seguidas: el escáner detecta los bordes, recorta y puede disparar solo. APUNT no pide permiso de cámara.
- Las páginas se guardan en el teléfono antes de confirmarlas: si la app se cierra, no se pierde ninguna.
- Cada escaneo recibe un nombre automático con la fecha, por ejemplo "Escaneo 2026-10-12 22.30".
- Ajusta a mano las 4 esquinas de una hoja, con una lupa para ser preciso, y deshaz o rehaz cada cambio. La foto original nunca se modifica.
- Con TalkBack, cada esquina se mueve con acciones de accesibilidad, sin necesidad de arrastrar.
- Biblioteca de documentos con búsqueda por título, renombrar, duplicar y papelera de 30 días con restaurar.
- Revisa tus páginas en una cuadrícula: gíralas, reordénalas arrastrando, elimínalas (con "Deshacer") y añade más.
- Filtros de un toque para todas las páginas: Original, Documento (blanco y negro sin sombras), Grises y Color.
- Envía el PDF por WhatsApp, compártelo o guárdalo en el teléfono, eligiendo la calidad (Ligero, Equilibrado o Alta) con su peso estimado.
- Importa fotos desde la galería, en el orden que elijas, sin dar permiso a todas tus fotos.
- Si el teléfono no tiene el escáner, puedes usar la cámara y recortar la hoja a mano.
- Si algo falla, APUNT explica la causa y cómo resolverla, por ejemplo cuando falta espacio o el teléfono no tiene el escáner.
- Diseño propio con tipografía Inter, en modo claro y oscuro, legible con la letra del sistema al 200 % y con TalkBack.
- Respeta el ajuste "Quitar animaciones" del sistema.
- Disponible en español e inglés.

### Seguridad

- APUNT bloquea los datos de uso que el escáner de Google intentaba enviar.
- APUNT no pide el identificador de publicidad, no envía tus datos a la copia en la nube y no permite conexiones sin cifrar.
