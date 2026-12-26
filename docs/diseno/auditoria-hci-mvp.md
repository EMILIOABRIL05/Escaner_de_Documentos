# Auditoría de Usabilidad (HCI) — MVP de APUNT (v1.0.0+)

Fecha: 2026-12-25 · Marco: `hci-usability-audit` (Nielsen, POUR / WCAG 2.2 AA, Gestalt, Fitts, ISO 9241-11)

## 1. Alcance y contexto

- **Objeto auditado:** Las 5 pantallas reales del MVP (`LibraryScreen.kt`, `CaptureScreen.kt`, `ReviewScreen.kt`, `CropEditorScreen.kt`, `ExportScreen.kt`), el componente base `FolioPrimaryButton.kt`, los tokens de color (`Color.kt`) y la salida de exportación PDF/filtros (`PageFilters.kt`, `JpegPdfStream.kt`).
- **Usuario:** Estudiante universitario con Android de gama media, con prisa y sosteniendo el teléfono con una mano.
- **Tarea principal:** Escanear o importar 1–N hojas, revisar/ajustar filtro o recorte y enviar un PDF legible y liviano por WhatsApp.
- **Supuesto:** La auditoría se realiza sobre el código fuente real y las pruebas existentes; las pruebas con 5 usuarios finales y lector TalkBack físico quedan planificadas para el cierre de la siguiente iteración (antes de una nueva release).

## 2. Resumen ejecutivo

- **Hallazgos:** 1 crítico (15–25), 3 altos (8–14), 3 medios (4–7) y 1 bajo (1–3).
  - *Nota:* El hallazgo crítico de calidad de PDF/filtros (H-1) y el hallazgo de anuncio de carga en `FolioPrimaryButton` (H-7) se corrigen directamente en esta misma rama `feature/filters-pdf-branding-docs`.
- **Veredicto general:** La arquitectura de interacción, los tokens de contraste, la jerarquía Fitts y la compatibilidad básica con TalkBack cumplen un estándar alto (WCAG 2.2 AA en pruebas automatizadas). Las debilidades principales estaban en la **calidad visual del PDF exportado**, la **ausencia de peso estimado visible ya en `ReviewScreen`**, la **edición de título desde revisión** y el **anuncio completo de estado/confirmación**.
- **3 acciones más urgentes:**
  1. Sustituir binarización dura 1-bit por envolvente morfológica + curva `smoothstep` + normalización A4 en PDF (**implementado en esta rama**).
  2. Mostrar el peso estimado del PDF y permitir renombrar el documento directamente desde `ReviewScreen`.
  3. Añadir barra de navegación atrás en `CaptureScreen` y confirmación visual al guardar PDF en carpeta local (`ExportRoute.kt`).

## 3. Tabla de cumplimiento

| Criterio | ¿Cumple? | Evidencia (elemento concreto) | Observación / recomendación breve |
| --- | --- | --- | --- |
| N1 · Visibilidad del estado | Parcial | `ExportScreen.kt:139` muestra peso estimado; `FolioPrimaryButton.kt` ahora anuncia `stateDescription = "Procesando…"`. | `ReviewScreen.kt:190` aún no muestra el peso estimado del PDF ni hay confirmación al terminar `Save` en `ExportRoute.kt:46`. |
| N2 · Correspondencia con el mundo real | Sí | `ExportScreen.kt` usa "Ligero / Equilibrado / Alta"; `ReviewScreen.kt` usa "Original / Documento / Grises / Color". | Lenguaje del usuario sin jerga técnica (ppp, JPEG). |
| N3 · Control y libertad del usuario | Parcial | `ReviewRoute.kt:48` ofrece "Deshacer" al borrar página; `CropEditorScreen.kt:79` ofrece Deshacer/Rehacer. | `CaptureScreen.kt` carece de botón atrás explícito en barra superior (solo gesto/botón del sistema) y `ReviewScreen` no permite editar el título allí mismo. |
| N4 · Consistencia y estándares | Sí | `FolioColors` (`Color.kt`), `FolioPrimaryButton`, `values/strings.xml` y `values-en/strings.xml`, `Intent.createChooser` nativo. | Ícono actualizado de APUNT alineado en todos los mipmaps y fondo `#0D1014`. |
| N5 · Prevención de errores | Parcial | `CropQuad.validate()`, confirmación `DeleteForeverDialog` en `LibraryScreen.kt:211`, edición no destructiva. | En `LibraryRows.kt:111`, deslizar a la izquierda manda a papelera sin animación de retorno si se cancela la acción fuera del umbral. |
| N6 · Reconocer antes que recordar | Sí | `ReviewScreen.kt:233` muestra miniatura + insignia de número; `ExportScreen.kt:140` muestra pista de uso bajo cada perfil. | Buena visibilidad sin memorización entre pantallas. |
| N7 · Flexibilidad y eficiencia | Parcial | `ReviewScreen.kt:175` aplica filtro a todas las páginas; `ExportScreen.kt:107` ofrece botón directo a WhatsApp. | Falta acceso rápido en `LibraryScreen` para compartir directamente desde una fila sin abrir `Review` y `Export`. |
| N8 · Estético y minimalista | Parcial | Una acción primaria por pantalla, mucho espacio en blanco, cero anuncios ni rastreadores. | Antes de esta rama, el PDF exportado resultaba visualmente pobre (binarización dura 1-bit + ringing JPEG + dimensiones sin normalizar a A4). |
| N9 · Recuperación de errores | Parcial | `CaptureScreen.kt:163`, `CropEditorScreen.kt:133` y `ExportScreen.kt:177` muestran causa y solución. | `ExportRoute.kt:94` (`Context.copy`) silencia errores de E/S al guardar en carpeta SAF; debería avisar al usuario. |
| N10 · Ayuda y documentación | Parcial | `CaptureScreen.kt:135` muestra consejo breve; pistas de uso en `ExportScreen.kt`. | Falta micro-guía contextual ("Ajustes / Acerca de") accesible desde la pantalla principal (`feature:settings` aún pendiente). |
| POUR · Perceptible (contraste, alt, no solo color) | Sí | `ContrastTest` verifica ≥ 4,5:1 texto y ≥ 3:1 acento en claro/oscuro; `contentDescription = null` en íconos decorativos. | Nuevo ícono con contraste elevado (dorado/blanco sobre `#0D1014`). |
| POUR · Operable (teclado 100%, foco visible, tamaño objetivo) | Sí | Botones ≥ 56 dp (`FolioPrimaryButton`, `ExportScreen`), chips ≥ 48 dp (`ReviewScreen.kt:182`), `CustomAccessibilityAction` en `ReviewScreen.kt:245` y `CropCanvas`. | Falta prueba manual con teclado físico y Switch Access en dispositivo real. |
| POUR · Comprensible (lenguaje, errores, predecible) | Sí | Textos ES/EN completos, verbos coherentes, mensajes de error con causa y solución. | — |
| POUR · Robusto (semántica, roles/estados, lector de pantalla) | Parcial | `heading()`, `liveRegion = LiveRegionMode.Polite`, `Role.RadioButton`, `stateDescription` agregado en `FolioPrimaryButton.kt`. | En `ReviewScreen.kt:269`, la insignia numérica usa `Text` independiente dentro del `Box` (se omite en TalkBack por `contentDescription` del padre, correcto), pero el `DropdownMenu` en `LibraryRows.kt` debería anunciar confirmación tras duplicar/renombrar. |
| Gestalt · Proximidad / Similitud / Región común | Sí | Tarjetas `Surface` en `ExportScreen`, agrupación por fecha en `LibraryRows`, borde uniforme por página en `ReviewScreen`. | Jerarquía clara entre controles primarios y secundarios. |
| Fitts · Tamaño y posición de objetivos clave | Sí | `Escanear` (`LibraryScreen.kt:107`), `Enviar PDF` (`ReviewScreen.kt:186`) y `Compartir` (`ExportScreen.kt:112`) abajo a ancho completo y ≥ 56 dp. | Eliminar queda separado del botón de envío en `ReviewScreen` y con confirmación en Papelera. |
| Modelo conceptual ↔ mental (metáfora, carga cognitiva) | Sí | Metáfora "pila de hojas y fotocopia" mantenida de punta a punta; edición no destructiva invisible al usuario. | — |

## 4. Matriz de hallazgos priorizada

| # | Hallazgo | Criterio afectado | Severidad | Frecuencia | Prioridad | Recomendación |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | PDF exportado con letras huecas, sombras negras, bordes dentados y tamaño de hoja inconsistente (binarización dura 1-bit + JPEG 60 + sin A4) | N8 · Estético, Efectividad PDF | 5 | 5 | 25 | **Resuelto en esta rama:** envolvente morfológica + blur recursivo + `smoothstep` + `UnsharpMask` + EXIF + normalización A4 + `/Interpolate true`. |
| 2 | `ExportRoute.kt` no muestra confirmación ni error visible al guardar el PDF en carpeta SAF | N1 · Visibilidad, N9 · Recuperación | 4 | 3 | 12 | Mostrar `Snackbar` con "PDF guardado" o mensaje de error con causa/reintento si `copy()` falla. |
| 3 | `ReviewScreen.kt` no muestra peso estimado ni permite renombrar el documento desde la barra superior | N1 · Visibilidad, N3 · Control | 3 | 4 | 12 | Mostrar el peso estimado para el perfil por defecto en el subtítulo de `Enviar PDF` y hacer tocable el título para abrir el diálogo de renombrar. |
| 4 | `CaptureScreen.kt` no tiene barra superior con botón explícito "Volver" | N3 · Control y libertad | 3 | 3 | 9 | Agregar `IconButton` atrás en `CaptureScreen` para usuarios que no descubren el gesto atrás del sistema. |
| 5 | Falta acción directa "Compartir" desde cada fila de `LibraryScreen` (requiere 2 pantallas extra para reenviar algo ya escaneado) | N7 · Flexibilidad y eficiencia | 2 | 3 | 6 | Agregar opción `Enviar PDF` en el menú `⋮` de `LibraryRows.kt`. |
| 6 | Falta sección accesible de Ajustes / Acerca de / Ayuda (`feature:settings` vacío) | N10 · Ayuda y documentación | 2 | 3 | 6 | Implementar `feature:settings` en la siguiente fase con perfil por defecto, tema y licencias. |
| 7 | `FolioPrimaryButton` no anunciaba el estado de carga a TalkBack | POUR · Robusto | 2 | 2 | 4 | **Resuelto en esta rama:** agregado `stateDescription` localizado (`Procesando…` / `Processing…`) cuando `loading = true`. |
| 8 | Sin `Snackbar` de confirmación al duplicar o renombrar documento en `LibraryScreen` | N1 · Visibilidad | 1 | 2 | 2 | Emitir aviso breve de confirmación tras completar la operación. |

## 5. Historias de Usuario

### HU-1 (Hallazgo #1 — Calidad de filtros y PDF)
Como estudiante, quiero que el PDF exportado se vea limpio, con fondo blanco y texto nítido incluso con sombras en la foto, para entregar mis trabajos de forma profesional sin volver a escanear.

- **Criterios de aceptación:**
  - [x] El filtro `Documento` elimina sombras usando envolvente morfológica + blur recursivo sin dejar huecos en letras gruesas.
  - [x] Todas las páginas exportadas se normalizan a escala física A4 (lado mayor `841.89 pt`) conservando la proporción.
  - [x] Los perfiles `Ligero`, `Equilibrado` y `Alta` generan PDFs válidos según ISO 32000 con `/Interpolate true` y metadatos `/Title`, `/Creator`, `/Producer`.
- **Hallazgo que resuelve:** #1
- **Métrica ISO 9241-11:** Satisfacción y Efectividad
- **Cómo se mide:** Inspección visual de PDFs generados sobre fotos reales + tasa de documentos aceptados sin re-escaneo + peso `Ligero` ≤ 150 KB/página.

### HU-2 (Hallazgo #2 — Feedback al guardar PDF en el teléfono)
Como usuario que guarda un PDF en Descargas o en su carpeta, quiero ver una confirmación clara o un error accionable si falla el guardado para estar seguro de que mi archivo existe.

- **Criterios de aceptación:**
  - [ ] Tras completar `CreateDocument`, se muestra un `Snackbar` confirmando el guardado (o `Snackbar` de error si `copy()` devuelve fallo).
  - [ ] Los errores de E/S no se tragan silenciosamente.
- **Hallazgo que resuelve:** #2
- **Métrica ISO 9241-11:** Efectividad y Satisfacción
- **Cómo se mide:** % de usuarios que verifican manualmente su carpeta tras guardar (meta: reducir a < 10 %) y SUS.

### HU-3 (Hallazgo #3 — Peso estimado y título editable en Revisión)
Como estudiante con límite de tamaño de envío, quiero ver el peso aproximado del PDF y poder renombrar el escaneo desde la pantalla de revisión para evitar idas y vueltas innecesarias.

- **Criterios de aceptación:**
  - [ ] El subtítulo del botón `Enviar PDF` incluye el número de páginas y el peso estimado (ej. `3 páginas · ~320 KB`).
  - [ ] Al tocar el título en `ReviewScreen`, se abre el diálogo de renombrar reutilizando la validación de `LibraryScreen`.
- **Hallazgo que resuelve:** #3
- **Métrica ISO 9241-11:** Eficiencia
- **Cómo se mide:** Reducción de navegaciones ida/vuelta entre `Review` y `Export` / `Library`.

### HU-4 (Hallazgo #4 — Salida visible en Captura)
Como usuario nuevo, quiero un botón visible "Volver" en la pantalla de captura para regresar a mis documentos sin depender únicamente del gesto del sistema.

- **Criterios de aceptación:**
  - [ ] `CaptureScreen` incluye un `IconButton` atrás ≥ 48 dp con `contentDescription` localizada (ES/EN).
  - [ ] Funciona igual con TalkBack y tamaño de letra al 200 %.
- **Hallazgo que resuelve:** #4
- **Métrica ISO 9241-11:** Satisfacción y Efectividad
- **Cómo se mide:** Tiempo para abandonar la pantalla de captura en pruebas moderadas con 5 usuarios.

### HU-5 (Hallazgo #7 — Anuncio de carga para TalkBack)
Como usuario de TalkBack, quiero escuchar que la app está procesando al pulsar un botón primario en estado de carga para no intentar pulsarlo repetidamente.

- **Criterios de aceptación:**
  - [x] `FolioPrimaryButton` expone `stateDescription = "Procesando…"` (es) / `"Processing…"` (en) cuando `loading = true`.
  - [x] Cubierto por prueba unitaria `el botón cargando anuncia su estado a TalkBack`.
- **Hallazgo que resuelve:** #7
- **Métrica ISO 9241-11:** Efectividad (accesibilidad)
- **Cómo se mide:** Tasa de éxito de tarea en pruebas con TalkBack activado.

## 6. Revisión de código (Compose / Frontend Android)

| Práctica | ¿Cumple? | Evidencia |
| --- | --- | --- |
| Semántica jerárquica (`heading()`, `selectableGroup()`, listas) | Sí | `LibraryScreen.kt:132`, `ReviewScreen.kt:107`, `ExportScreen.kt:71` |
| Roles, nombres y estados accesibles (`Role`, `stateDescription`, `customActions`) | Sí | `ExportScreen.kt:137`, `ReviewScreen.kt:245`, `FolioPrimaryButton.kt` |
| Foco lógico y objetivos táctiles ≥ 48 dp | Sí | `MinChipHeight = 48.dp`, `MinTouch = 56.dp`, `FolioPrimaryButtonTest` |
| Contraste en tokens (sin colores hardcodeados ad hoc) | Sí | `Color.kt` + `ContrastTest.kt`; ningún color literal en pantallas |
| Textos alternativos y etiquetas localizadas ES/EN | Sí | `values/strings.xml` y `values-en/strings.xml` en todos los módulos |
| Manejo de errores visible con solución | Parcial | Completo en `Capture`/`CropEditor`/`ExportViewModel`; falta feedback de `Context.copy` en `ExportRoute.kt:94` |
| Estados de carga y vacío contemplados | Sí | `Loading`/`Empty`/`Missing` en `LibraryScreen`, `ReviewScreen`, `CropEditorScreen`, `CaptureScreen` |
| Componentes consistentes y reutilizables | Sí | `FolioPrimaryButton`, `FolioCard`, `FolioEmptyState` en `:core:designsystem` |
| Sin valores mágicos que rompan la jerarquía | Sí | `FolioSpacing`, `detekt` (`MagicNumber` activo) |
| Legibilidad, límites y reglas de arquitectura | Sí | `ktlintCheck` + `detekt` + `Konsist` (sin `!!`, sin `*Utils/*Helper/*Manager`, sin imports cruzados entre features) |
