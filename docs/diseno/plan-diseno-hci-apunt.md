# Plan de Diseño — APUNT

Fecha: 2026-12-25 · Estado: MVP implementado (v1.0.0 en `main`, mejoras de calidad en `feature/filters-pdf-branding-docs`) · Idioma: ES

## 1. Usuario y contexto

- **Perfil / persona principal:** Estudiante universitario con un Android de gama media (2–4 GB de RAM). El docente solicita "escánelo y envíelo" por WhatsApp o correo con prisa, en el aula o en casa, con iluminación irregular y sosteniendo el teléfono con una mano.
- **Personas secundarias:**
  - Docente que digitaliza pruebas o guías en lote para archivar o compartir.
  - Persona que escanea recibos, facturas y trámites personales sin querer anuncios ni cuentas.
- **Tarea principal:** Fotografiar o importar varias hojas → corregir recorte/orientación/filtro → exportar un PDF nítido y liviano → compartir por WhatsApp en menos de 45 segundos (3 toques más las capturas).
- **Tareas secundarias:**
  - Buscar, renombrar, duplicar o recuperar documentos de la papelera de 30 días.
  - Ajustar manualmente las 4 esquinas de una hoja mal encuadrada.
  - Guardar el PDF en una carpeta local elegida mediante SAF.
- **Contexto de uso y nivel de experiencia:** Usuario habitual de Android (cámara, galería, WhatsApp) sin conocimientos técnicos de procesamiento de imágenes ni PDF (no debe ver términos como "ppp", "DCTDecode", "CLAHE" o "umbral adaptativo").

## 2. Modelo conceptual y metáfora

- **Metáfora elegida:** **La pila de hojas y la fotocopia.**
  - Conecta con un objeto físico universal en el ámbito académico: las hojas sobre el escritorio forman un expediente/pila editable; el PDF es la copia limpia que entregas al docente sin alterar las hojas originales.
- **Mapeo modelo conceptual ↔ modelo mental:**

| Modelo conceptual (sistema) | Modelo mental (usuario) | Manifestación en la interfaz |
| --- | --- | --- |
| `Document` con lista ordenada de `Page` | "Una pila de hojas en orden" | Cuadrícula de miniaturas numeradas y reordenables |
| Edición no destructiva (`CropQuad`, `Rotation`, `PageFilter`) | "Enderezo y limpio la hoja sin dañar la foto" | Recorte y filtro siempre reversibles; originales intactos en almacenamiento privado |
| PDF derivado (`JpegPdfStream` normalizado a A4) | "Saco una copia limpia lista para enviar" | Botón principal "Enviar PDF" con contador y peso estimado |
| `ExportProfile` (`Light`, `Balanced`, `High`) | "Qué tan liviana o nítida quiero la copia" | Ligero (WhatsApp), Equilibrado, Alta (imprimir), con peso en KB/MB |
| Papelera lógica con retención de 30 días | "La tiré, pero todavía puedo sacarla" | `Snackbar` con "Deshacer" y vista Papelera dedicada |

- **Estrategia de reducción de carga cognitiva:**
  - **Buenos valores por defecto:** filtro `Documento` (envolvente morfológica + curva suave), perfil `Equilibrado` y nombre automático ISO 8601 (`Escaneo AAAA-MM-DD HH.mm`).
  - **Cero formularios bloqueantes** en el flujo principal y cero pestañas de navegación innecesarias.
  - **Una sola acción primaria por pantalla**, destacada con el color de acento (`#2563EB` en claro / `#60A5FA` en oscuro).

## 3. Arquitectura de información

```text
APUNT (Inicio: LibraryDestination)
├── Biblioteca (Documentos agrupados: Hoy, Esta semana, Anteriores)
│   ├── Campo de búsqueda por título (RF-12)
│   ├── Menú por fila: Renombrar · Duplicar · Mover a papelera (RF-11)
│   ├── Papelera (LibraryDestination(trash = true))
│   │   ├── Restaurar documento
│   │   └── Eliminar para siempre (confirmación explícita)
│   └── Acción principal: Escanear (CaptureDestination)
├── Captura (CaptureDestination)
│   ├── Motor principal IA on-device: ML Kit Document Scanner (RF-01)
│   ├── Alternativa sin Play services: Cámara del sistema (TakePicture)
│   └── Acción secundaria: Importar fotos de la galería (PickMultipleVisualMedia, RF-03)
├── Revisión (ReviewDestination)
│   ├── Barra superior: Atrás · Título del documento
│   ├── Cuadrícula 2 columnas de páginas (girar, eliminar con Deshacer, arrastrar para reordenar, tocar para recortar)
│   ├── Celda final: Añadir páginas (RF-04)
│   ├── Chips de filtro para todas las páginas: Original · Documento · Grises · Color (RF-05)
│   └── Acción principal: Enviar PDF (ExportDestination)
├── Editor de recorte (CropEditorDestination)
│   ├── Barra superior: Deshacer · Rehacer
│   ├── Lienzo interactivo con 4 esquinas arrastrables + lupa (WCAG 2.5.7 con acciones de accesibilidad)
│   └── Barra inferior: Miniatura en vivo · Restablecer · Hecho
└── Enviar PDF (ExportDestination)
    ├── Selector de calidad: Ligero · Equilibrado · Alta (peso estimado ~KB/MB, RF-08)
    └── Destinos: Guardar en teléfono (SAF) · Enviar por WhatsApp (si instalada) · Compartir (RF-07, RF-09)
```

- **Mapa de navegación:** Navegación declarativa con Navigation Compose y rutas tipadas `@Serializable` (`FolioNavHost.kt`). Cada módulo `:feature:*` permanece aislado y solo `:app` conoce el grafo completo.

## 4. Flujos de usuario

### Flujo principal (happy path)
1. El usuario abre **APUNT** → ve la biblioteca y pulsa **Escanear** (toque 1).
2. ML Kit Document Scanner detecta bordes, recorta y captura 1..N hojas (disparo automático o manual) → guarda originales en disco **antes** de persistir en Room (RNF-06).
3. Navega automáticamente a **Revisión** (con todas las hojas ya recortadas). Opcionalmente cambia filtro o gira alguna hoja.
4. Pulsa **Enviar PDF** (toque 2) → ve los 3 perfiles con peso estimado real.
5. Pulsa **Enviar por WhatsApp** o **Compartir** (toque 3) → se genera el PDF A4 normalizado y se entrega por `FileProvider` (`content://`).

### Manejo de errores en el flujo principal
- **Teléfono sin Google Play services / ML Kit no disponible:** `CaptureScreen` explica causa y solución, manteniendo visible la acción primaria **Usar la cámara** (sin pedir permiso `CAMERA`) y **Importar fotos**.
- **Sin espacio en disco:** errores de dominio `StorageError.NotEnoughSpace` convertidos a mensajes claros que sugieren liberar espacio o usar el perfil **Ligero**.
- **Foto ilegible o borrada:** `StorageError.SourceUnreadable` muestra pantalla recuperable con botón **Volver** y sugerencia de volver a escanear.
- **Borrado accidental:** eliminar página o documento muestra `Snackbar` con **Deshacer**; borrar definitivamente en papelera exige confirmación modal (`AlertDialog`).

### Flujos secundarios
- **Importar fotos de galería:** selector nativo sin permiso de almacenamiento; 1 foto abre directamente `CropEditorDestination`, varias abren `ReviewDestination`.
- **Reordenar páginas:** pulsación larga + arrastre con vibración háptica, o acciones personalizadas de TalkBack (`Mover antes` / `Mover después`).
- **Ajustar recorte:** mover esquinas con lupa integrada en Canvas (compatible desde Android 8 / API 26) y pila `CropHistory` con deshacer/rehacer por arrastre completo.

## 5. Wireframes (spec por pantalla)

### Pantalla 1: Biblioteca (`LibraryScreen`)
- **Propósito:** Retomar documentos recientes, buscar, gestionar papelera o iniciar un nuevo escaneo.
- **Regiones y jerarquía:** Cabecera con título grande (`headlineLarge`, `heading()`) e ícono de papelera → `OutlinedTextField` de búsqueda → `LazyColumn` agrupada por fecha (`Hoy`, `Esta semana`, `Anteriores`) → botón fijo `FolioPrimaryButton` **Escanear** abajo (zona del pulgar, 56 dp).
- **Estados:** Carga (`CircularProgressIndicator`), Vacío (`Escanea tu primera hoja`), Sin resultados de búsqueda, Lista poblada, Modo Papelera (con aviso de retención de 30 días).
- **Elementos interactivos:** Fila tocable (`72 dp` mín.), deslizamiento lateral a la papelera, menú `⋮` (`Renombrar`, `Duplicar`, `Mover a papelera`), diálogos `AlertDialog` para renombrar y eliminar para siempre.

### Pantalla 2: Captura (`CaptureScreen`)
- **Propósito:** Iniciar el escáner con IA on-device, importar fotos o guiar al usuario ante errores recuperables.
- **Regiones y jerarquía:** Área central desplazable con ícono de 64 dp, título (`heading()` + `liveRegion = Polite`) y mensaje de consejo/solución → botón secundario `Importar fotos` → botón primario inferior (`Escanear` / `Usar la cámara` / `Reintentar`).
- **Estados:** `Idle`, `Saving(pageCount)`, `Saved(pageCount)`, `Failed(ScannerUnavailable | NotEnoughSpace | UnreadablePage | Unknown)`.

### Pantalla 3: Revisión (`ReviewScreen`)
- **Propósito:** Verificar calidad, orden, orientación y filtro de todas las hojas antes de exportar.
- **Regiones y jerarquía:** Barra superior (atrás + título hasta 2 líneas) → cuadrícula `LazyVerticalGrid` de 2 columnas (cada celda tiene miniatura 3:4, insignia numérica circular, girar y eliminar) + celda final `Añadir páginas` → barra inferior fija con chips de filtro desplazables horizontalmente (mín. 48 dp de alto) y `FolioPrimaryButton` **Enviar PDF** con subtítulo pluralizado (`N páginas`).
- **Estados:** `Loading`, `Missing`, `Ready` (incluye indicador `editFailed` con `liveRegion = Polite` y `Snackbar` de Deshacer borrado).

### Pantalla 4: Editor de recorte (`CropEditorScreen`)
- **Propósito:** Ajustar manualmente las 4 esquinas de la hoja con precisión y vista previa corregida.
- **Regiones y jerarquía:** Barra superior derecha (`Deshacer`, `Rehacer`) → `CropCanvas` central ocupando todo el espacio libre con 4 manijas táctiles ≥ 48 dp y lupa al arrastrar → fila inferior con miniatura corregida (56 dp), botón `Restablecer` y `FolioPrimaryButton` **Hecho**.
- **Estados:** `Loading`, `Failed`, `Editing` (incluye `saving` y `saveFailed`).

### Pantalla 5: Enviar PDF (`ExportScreen`)
- **Propósito:** Elegir calidad con peso estimado y entregar el PDF al destino adecuado.
- **Regiones y jerarquía:** Barra superior (`Cerrar` + título) → lista `selectableGroup` de 3 tarjetas con borde destacado (`2 dp` primario seleccionado / `1 dp` inactivo) mostrando nombre, pista de uso y peso `~XXX KB` → acciones inferiores (56 dp mín.): `Guardar en el teléfono`, `Enviar por WhatsApp` (condicional a instalación) y `FolioPrimaryButton` **Compartir**.
- **Estados:** Calculando estimaciones (`Calculando…`), estimaciones listas, exportando (`loading = true` con `stateDescription`), error visible con `liveRegion = Polite`.

## 6. Justificación HCI

- **Heurísticas de Nielsen aplicadas:**
  - *N1 (Visibilidad):* contador de páginas, peso estimado antes de exportar, `CircularProgressIndicator`, `stateDescription` en botón cargando.
  - *N2 (Mundo real):* "Ligero / Equilibrado / Alta" en lugar de parámetros JPEG/DPI técnicos; metáfora de pila y copia.
  - *N3 (Control y libertad):* deshacer en borrado de páginas y documentos, deshacer/rehacer en recorte, botón atrás predictivo.
  - *N4 (Consistencia):* `FolioTheme` + Material 3 + hoja nativa de compartir de Android + textos sincronizados ES/EN.
  - *N5 (Prevención de errores):* validación geométrica `CropQuad.validate()`, confirmación para borrado permanente, filtros no destructivos.
  - *N6 (Reconocer antes que recordar):* miniaturas visibles con insignia numérica y chips de filtro rotulados.
  - *N7 (Flexibilidad):* filtro masivo "Aplicar a todas", importación múltiple, acceso directo a WhatsApp.
  - *N8 (Minimalista):* sin anuncios, banners ni pantallas intermedias.
  - *N9 (Recuperación de errores):* cada `StorageError` y `ScanError` presenta causa y acción concreta.
  - *N10 (Ayuda):* consejos breves integrados en `CaptureScreen` y pistas de uso en cada perfil de exportación.
- **Leyes de Gestalt:** *Proximidad* y *región común* agrupan opciones de calidad en tarjetas y herramientas de página dentro de su celda; *similitud* unifica botones secundarios (`OutlinedButton`) frente a la única acción primaria azul; *figura-fondo* resalta la hoja blanca sobre superficies neutras.
- **Ley de Fitts:** Acciones principales (`Escanear`, `Enviar PDF`, `Compartir`) de ancho completo y ≥ 56 dp en el borde inferior (zona natural del pulgar). Acciones destructivas (`Eliminar para siempre`) separadas en papelera y protegidas con confirmación.
- **POUR / WCAG 2.2 AA:**
  - *Perceptible:* `ContrastTest` garantiza ≥ 4,5:1 en texto y ≥ 3:1 en acentos tanto en claro (`#2563EB`) como en oscuro (`#60A5FA`); ningún estado depende solo del color.
  - *Operable:* objetivos ≥ 48 dp; acciones de accesibilidad alternativas para gestos de arrastre (WCAG 2.5.7).
  - *Comprensible:* lenguaje claro, bilingüe ES/EN, tamaños en `sp` compatibles con escala de fuente 200 %.
  - *Robusto:* `heading()`, `liveRegion = Polite`, `Role.RadioButton`, `contentDescription` y `stateDescription`.
- **Métricas ISO 9241-11 objetivo:**
  - *Efectividad:* ≥ 95 % de tareas de escaneo + envío completadas sin ayuda.
  - *Eficiencia:* ≤ 45 s para 3 hojas y 3 toques desde inicio hasta compartir; PDF Ligero ≤ 150 KB/página (RNF-03) y renderizado < 700 ms/página (RNF-02).
  - *Satisfacción:* puntuación SUS ≥ 80 en pruebas con 5 usuarios por iteración.

## 7. Handoff

- **Para prototipado visual (Figma / revisión de diseño):** validar las 5 pantallas especificadas en modo claro, modo oscuro y fuente al 200 %, junto con el nuevo ícono oscuro/dorado de APUNT (`docs/marca/apunt-icono-vista-previa.png`).
- **Listo para implementación:** el diseño ya está materializado en los módulos `:core:designsystem`, `:feature:library`, `:feature:capture`, `:feature:review` y `:feature:export`. Las mejoras pendientes identificadas por auditoría se listan en [auditoria-hci-mvp.md](auditoria-hci-mvp.md) (secciones 4 y 5).
