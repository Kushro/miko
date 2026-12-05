# Ajustes

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Ajustes tiene once entradas. Cada una reúne todo lo de un tema, así que no tienes que adivinar si
algo está en "Avanzado", "Explorar" o "Conexiones".

| Entrada | Qué encuentras |
|---|---|
| **Apariencia** | Tema, colores, idioma, formato de fecha, barra de navegación, estilos del botón «Añadir» y de la navegación (Botones y navegación) |
| **Biblioteca** | Categorías, agrupación, actualizaciones |
| **Lector** | Una portada con "Modo de lectura predeterminado" y seis páginas (ver [Lectura](../reader/es.md)) |
| **Mejora de imagen** | Modo, servidor, opciones en el dispositivo, caché y diagnóstico, con el estado actual en la fila |
| **Descargas** | Ubicación, reglas de wifi y carga, horario, límite de velocidad, cuota, borrado y descargas automáticas |
| **Explorar y fuentes** | Cinco páginas: **Fuentes y extensiones**, **Mejoras de fuentes**, **Sugerencias**, **Contenido +18** y, si E-Hentai o MangaDex están activos, **Fuentes con cuenta** |
| **Seguimiento y servicios** | Opciones de seguimiento, cuentas de rastreadores (cada fila dice "Conectado como …" o "Sin conectar") y Discord |
| **Datos y copias** | Crear y restaurar copias de seguridad, copias automáticas, espacio usado, exportar, sincronizar |
| **Seguridad** | Bloqueo de la app y opciones de privacidad |
| **Avanzado** | Registros, red, mantenimiento de caché e índices, ahorro de datos y, al final, la "Zona de riesgo" |
| **Acerca de** | Versión, actualizaciones, licencias |

De dónde viene cada cosa:

| Antes | Ahora |
|---|---|
| Datos y almacenamiento › Ubicación | Descargas (primera fila) |
| Conexiones (Discord) | Seguimiento y servicios |
| Keiyoushi, Proveedores embebidos | Explorar y fuentes › Mejoras de fuentes |
| Avanzado › Sistema de sugerencias; Explorar › títulos relacionados; Apariencia › "Recomendaciones en el menú" | Explorar y fuentes › Sugerencias |
| Explorar › Contenido para adultos; Avanzado › Herramientas de desarrollador › "Activar funciones de E-Hentai" | Explorar y fuentes › Contenido +18 |
| E-Hentai y MangaDex en la raíz | Explorar y fuentes › Fuentes con cuenta |

No se ha renombrado ni restablecido ningún ajuste: cada interruptor conserva su valor y su clave.

El resumen de cada fila dice su estado cuando lo tiene: **Apariencia** el tema y claro/oscuro
("Tema Original · claro"), **Lector** el modo de lectura predeterminado ("Tira vertical por
defecto"), **Mejora de imagen** el modo y, con servidor, su dirección o "sin conexión" si el lector
lo encontró caído, **Seguimiento y servicios** las cuentas conectadas ("Sin cuentas conectadas",
"2 cuentas conectadas"), **Datos y copias** la copia más reciente, manual o automática ("Última
copia: hoy, 22:28") y **Seguridad** si el bloqueo está activado. Las demás filas dicen qué hay
dentro. **Ajustes › Lector** lleva un icono en cada fila, una línea con lo que guarda cada página
y separadores alrededor de las seis páginas.

En **Seguridad › Días de bloqueo**, la semana empieza en el primer día de la semana de tu región
(lunes en España, domingo en EE. UU.), en la lista y en el resumen de la fila.

En la pestaña Más, **Ajustes** es el primer enlace bajo los dos interruptores y el encabezado es
más bajo, así que se ve sin desplazar. "Datos y almacenamiento" y "Acerca de" se abren desde Ajustes.

## Listas de opciones: tarjetas seleccionables

Toda lista en la que eliges una sola opción (tema, idioma, formato de fecha, cada ajuste de lista,
los selectores "Navegación" y "Botón Añadir", el modo de lectura y la rotación del lector, la
esquina del indicador en Mejora de imagen y los demás diálogos de elección única) muestra cada
opción como una tarjeta. La que eliges se rellena y lleva un borde de color, esquinas más redondas
y una marca, así que el color nunca va solo. Los selectores con vista previa la dibujan dentro de
la tarjeta.

**Ajustes › Apariencia › Listas de opciones › Estilo de las opciones** elige entre:

- **Tarjetas** (la predeterminada, también al actualizar): las tarjetas seleccionables de arriba.
- **Clásica**: las filas con botón redondo que Miko tenía antes, para quien las prefiera.

Cada tarjeta es una sola parada de TalkBack que lee su nombre, su descripción y "seleccionado";
mide al menos 48 dp y su texto se parte en varias líneas con letra grande. Con "Quitar
animaciones" la tarjeta cambia al instante. Las listas en las que eliges varias cosas conservan
sus casillas.

## Menús y paneles: abajo, a la izquierda o a la derecha

**Ajustes › Apariencia › Menús y paneles › Posición de menús y paneles** elige el borde desde el
que se abren los menús, las hojas y los paneles:

- **Automática** (la predeterminada, también al actualizar): abajo en ventanas estrechas y a la
  derecha desde 600 dp de ancho (tablets y teléfonos en horizontal), la misma regla que el riel de
  navegación.
- **Abajo**: desde el borde inferior, como antes.
- **Izquierda** / **Derecha**: pegados a ese borde, junto a la mano con la que sostienes el
  dispositivo. Un lado elegido se respeta también en un teléfono en vertical. Izquierda y derecha
  son bordes físicos y no se invierten en idiomas de derecha a izquierda.

El resumen de la fila dice dónde se abren los paneles en esta ventana. Con menos de 336 dp de
ancho no cabe un panel lateral, así que todo se abre desde abajo y el resumen lo indica.

**Alineación de los paneles laterales** (Centro, la predeterminada; Arriba; Abajo) coloca los
paneles laterales cortos. Los largos (comentarios, filtros, ajustes de la biblioteca, la hoja
rápida del lector, la lista de capítulos, el progreso de la mejora) siempre ocupan todo el alto.
La fila se desactiva, con el motivo, cuando en esta ventana los paneles se abren desde abajo.

Los dos ajustes se guardan en `UiPreferences` (`pref_sheet_placement`,
`pref_sheet_side_alignment`) y los resuelven las funciones puras `resolveSheetSide` /
`resolveSheetVerticalPosition` de `SheetPlacement.kt` en `presentation-core`; el grupo es
`screen/appearance/SheetPlacementGroup.kt`. La búsqueda encuentra el grupo con palabras como
"zurdo", "lateral" o "panel".

## Buscar en los ajustes

Toca la lupa en Ajustes y escribe parte de una palabra.

- Dan igual los acentos y las mayúsculas: "categorias" encuentra "Categorías".
- La palabra tiene que empezar por lo que escribes: "tema" encuentra "Tema" y no "Sistema".
- Las pantallas y las secciones también son resultados: "descargas" pone primero la pantalla
  Descargas y "tema" encuentra la sección del selector de tema.
- Una opción del lector abre su página (por ejemplo "Paginado") y hace parpadear la fila; un
  control de la mejora de imagen abre "Mejora de imagen" en su sección.
- Atrás vuelve a los resultados con tu búsqueda intacta.

## Referencia técnica y limitaciones

- **Tarjetas seleccionables.** `SelectableCard` / `SelectableCardContainer` /
  `SelectableCardGroup` (`presentation-core/.../components/SelectableCard.kt`): sin elegir,
  `surfaceContainerLow` con borde de 1 dp `outlineVariant` y esquinas de 12 dp; elegida,
  `secondaryContainer`, 2 dp `primary`, esquinas de 20 dp y una marca `primary`. Relleno, borde y
  esquinas se animan 200 ms con la curva estándar y la marca 100 ms (entrada enfatizada, salida
  con la curva de salida); con escala de animación 0 todo es un `snap()`. Semántica:
  `selectable(role = Role.RadioButton)` en la tarjeta (una sola parada), `selectableGroup()` en la
  lista y la vista previa bajo `clearAndSetSemantics {}`; las vistas previas no pueden ser
  pulsables. El estilo es `ChoiceStyle` (`pref_choice_style`, `UiPreferences.choiceStyle()`), que
  `ProvideMikoChoiceStyle` provee como `LocalChoiceStyle` dentro de `ProvideMikoColors`, así que
  los diálogos y el cromo oscuro del lector lo leen en vivo; cada punto de llamada se bifurca con
  `useSelectableCards()` y conserva su fila antigua para Clásica. `RadioItem` y la fila del diálogo
  de `ListPreferenceWidget` se bifurcan en una isla MIKO, así que todos los llamadores heredados
  la siguen. No hay migración heredada: quien nunca eligió recibe `CARDS`, también al
  actualizar. Quedan igual: los elementos de radio de los menús
  desplegables (son menús, no listas), `ConnectedChoiceRow` (dos o tres opciones son un grupo
  conectado) y las listas de casillas de selección múltiple.
- **Envolver, no mover.** Ninguna pantalla heredada se ha editado para el árbol. La tabla está en
  `screen/tree/SettingsTree.kt` (pura, con pruebas): `homeOf` da a cada antigua entrada raíz
  (`LegacySettingsEntry`) un solo hogar (`SettingsPage` + `Placement`: pantalla propia, fusionada o
  enlazada), `movedRows` lleva las pocas filas que cambian de sitio a su página por la clave
  guardada de la preferencia y `sourcesOf` fija el orden de dibujo de cada página fusionada. Las
  filas sin clave se enrutan por un id de título (`title:pref_storage_location`,
  `title:pref_recommendation_system`) que resuelve `SettingsTreeScreens.kt`; cualquier otra fila
  sin clave sigue a las filas de su grupo si todas van a la misma página, y si no, se queda en casa.
- **Las filas nuevas de upstream aparecen solas.** Una página concatena lo que devuelven las
  pantallas heredadas, repartido por `SettingsTree.partition`. Una fila que añada upstream se queda
  en la página hogar de su pantalla; un grupo conserva su título donde cae entero, y en su hogar si
  se reparte.
- **Pantallas.** `SettingsTreePageScreen` es la base de las páginas raíz (un objeto por raíz para
  que el diseño de dos paneles las distinga por clase) y de `SettingsBrowseSubpageScreen`;
  `SettingsBrowseTreeScreen` es la portada de "Explorar y fuentes". El segundo grupo de Explorar
  llamado "Fuentes" se muestra como "Extensiones y catálogo" (por la fila `source_mode`, C3-39).
  Los botones de ayuda de Seguimiento y Datos siguen en sus páginas.
- **Archivos de upstream tocados, cada uno con una isla `// MIKO`:** `SettingsMainScreen.kt` (el
  filtro SY recorre `mikoItems`, construido con `settingsRootEntries`; la lista heredada queda
  igual), `SettingsSearchScreen.kt` (índice y coincidencia, `push` en lugar de `replace`, por eso
  abrir un resultado ahora oculta el teclado por su cuenta, foco solo
  con la búsqueda vacía, `highlightKey` anulable), `SettingsScreen.kt` (enlaces profundos a Datos y
  Seguimiento, primera página en dos paneles), `MoreScreen.kt` (`MoreCompactHeader`, Ajustes
  primero, sin filas de Datos ni Acerca de) y `ExtensionsTab.kt` (el atajo de mejoras abre la
  página nueva) y `TrackingPreferenceWidget.kt` (la línea de la cuenta; `TrackerAccountName` oculta
  los id numéricos y el marcador "user" que algunos rastreadores guardan en lugar de un nombre,
  C3-45).
- **Búsqueda.** `settingsSearchIndex()` (`SettingsSearchIndex.kt`) recorre el árbol en el orden de
  la raíz: cada pantalla heredada fusionada se construye una vez y se reparte con la misma
  partición, la portada y las subpáginas del lector salen de `readerSettingsSearchScreens`, y
  "Mejora de imagen" añade un resultado por sección y por etiqueta de control
  (`UpscalingHubSections.searchLabels`) que abre `UpscalingHubScreen(section)` en esa sección (una
  sección que el modo actual oculta abre en el control de modo). `SettingsSearchMatcher` (pura,
  con pruebas) quita acentos (NFD), busca al inicio de palabra, ordena por título exacto, inicio del
  título, palabra del título, palabra del resumen, y luego pantalla antes que grupo antes que fila,
  y descarta un resultado con el mismo título y ruta que otro mejor (una fila de portada y la
  subpágina que abre). Unas palabras clave hacen que "upscaling" encuentre "Mejora de imagen" y "tema" el grupo
  del tema ("Esquema de colores"); una palabra clave cuenta como el inicio del título.
- **Pruebas:** `SettingsTreeTest` (cada antigua entrada raíz y cada clave movida tiene un hogar y
  las claves existen; lee `SettingsMainScreen.kt`, así que una fila raíz nueva de upstream falla
  hasta que tenga hogar), `SettingsSearchMatcherTest`, `TrackerAccountNameTest`, `SettingsSearchTreeTest` (toda clave del
  lector es alcanzable, ninguna página dos veces) y `UpscalingHubSectionsTest` (las claves de
  sección coinciden con el `LazyColumn` de la pantalla).
- **Filas que el árbol dibuja distinto (fase 4c).** `SettingsTreeRows.kt` asocia un id de fila
  (clave guardada, o un id de título para filas sin clave) a un reemplazo que se aplica en
  `settingsTreeSections`, así que las páginas y la búsqueda ven las mismas filas y las pantallas
  heredadas no se tocan:
  - Datos › Copia de seguridad: botones "Crear copia" (relleno) y "Restaurar" (tonal) en lugar de
    un botón segmentado (C3-26, `title:label_backup`; las comprobaciones de restaurar son las
    heredadas).
  - Datos › Sincronización: con WebDAV elegido, "Sincronizar ahora" sigue visible pero
    deshabilitado, con "Configura el servidor primero…" debajo, hasta que la dirección sea una URL
    `http`/`https` con servidor (C3-36, `title:pref_sync_now`, `isSyncNowBlocked` /
    `isUsableWebDavUrl`). La fila deshabilitada es un `SettingRow` con `disabledReason`, no
    `TextPreference(enabled = false)`: el `StatusWrapper` heredado oculta los elementos
    deshabilitados, y en la prueba en el teléfono la fila desaparecía.
  - Datos › Sincronización › WebDAV: dirección, usuario, contraseña y carpeta toman título y
    resumen de `MKMR.sync_webdav_*` (por clave `connection_webdav_url` / `_username` / `_folder`,
    y `title:pref_webdav_password`). Las cadenas heredadas de `KMR` no tenían resúmenes en español.
  - Apariencia: "Colores de la portada" y "Estilo de colores" para el interruptor del tema según la
    portada y su estilo, y "Estilo del tema personalizado" para la fila de estilo del tema
    personalizado, que repetía "Tema personalizado" (C3-40, por clave). El carrusel de temas llama
    "Personalizado" al tema personalizado, en dos líneas como mucho y con puntos suspensivos
    (`AppThemePreferenceWidget.kt`, isla).
  - Apariencia › Diseño de la barra de navegación: un diálogo de filas de opción con el nombre como
    título y las pestañas como texto de apoyo, separadas 8 dp (C3-41, `NavPresetPreferenceWidget`;
    `splitChoiceLabel` corta la etiqueta en " — "). El resumen de la fila es solo el nombre.
- **En otros sitios.** Las opciones de copia dicen "Búsquedas guardadas y novedades" (C3-35, una
  clave `MKMR` en `BackupOptions.kt`, `RestoreOptions.kt` y `BackupRestorer.kt`; la lista se
  desplaza por encima de la barra de Crear, no queda tapada). La lista de idiomas no lleva banderas
  (Català, Euskara y Español compartían una, y TalkBack leía el código) y tiene un campo de búsqueda
  que ignora acentos (`AppLanguageSearch.kt`, `languageMatches`); cada fila es una sola parada de
  opción (C3-42). Límites de descarga: ver [Descargas](../downloads/es.md#velocidad-y-almacenamiento)
  (C3-43). Las categorías de fuentes se llaman "Grupos de fuentes" (ver [Fuentes](../sources/es.md)).
- **Límites.** La página Descargas construye entera la pantalla heredada de Datos para tomar su
  primera fila, lo que cuesta una consulta de favoritos al abrirla.
- **Resúmenes de la raíz (F-26).** `SettingsRootSummaries.kt` (`tree/`) tiene los composables que
  llama la tabla de la raíz (`appearanceSummary`, `readerSummary`, `trackingSummary`,
  `dataSummary`, `securitySummary`); `BackupAge` (puro, `BackupAgeTest`) decide hoy / ayer /
  fecha. Solo leen preferencias que ya existían (`appTheme`, `themeMode`, `defaultReadingMode`,
  `lastAutoBackupTimestamp` + `MikoAppStatePreferences.lastManualBackupTimestamp`,
  `use_biometric_lock`) y `TrackerManager.loggedInTrackersFlow()`. La fila de mejora nunca dice
  "conectado": desde la raíz nadie prueba el servidor, así que muestra la dirección salvo que el
  almacén de progreso tenga `ServerState.Offline`. Las filas de la portada del Lector son
  `CustomPreference` que dibujan `TextPreferenceWidget` con icono y flecha (`TextPreference` no
  admite icono); el título sigue en el ítem, así que la búsqueda las indexa. Los separadores son
  `CustomPreference` sin título, que la búsqueda omite. Línea e icono por página:
  `ReaderSettingsPage.summaryRes` e `.icon`; "Otros ajustes" sigue listando sus primeras filas.
- **Días de bloqueo (F-28).** `LockDayOrder.kt`: `lockDaysInWeekOrder(firstDayOfWeek)` rota el
  enum heredado `DayOption` (domingo primero) hasta `WeekFields.of(locale).firstDayOfWeek`; el
  diálogo y el resumen de `SettingsSecurityScreen` lo llaman dentro de islas `// MIKO`. La máscara
  de bits guardada no cambia.

### Lote K (auditoría visual 2)

La raíz de Ajustes y la portada de Ajustes › Lector dibujan sus filas con `SettingsHubRow`: icono
neutro (`onSurfaceVariant`), título de 16 sp, resumen de 14 sp y unos 66 dp por fila (maquetas 18,
19). Las pantallas heredadas siguen con `TextPreferenceWidget`.
