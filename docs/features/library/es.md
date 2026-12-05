# Organización de la biblioteca

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Usa categorías, etiquetas y puntuaciones locales para organizar mangas sin depender
de los metadatos de las fuentes.

## Categorías y ajustes independientes

Pulsa el título de la categoría para elegir otra visible. El selector respeta la
visibilidad y la agrupación actual; no expone categorías ocultas. Usa la pestaña
**Especial** de los ajustes de biblioteca para asignar filtros, orden, visualización,
columnas y agrupación propios. Las categorías sin ajustes guardados usan los globales.

`CategoryLibrarySettingsResolver` resuelve y captura estos ajustes. Se guardan como
JSON `CategoryLibrarySettings` en `category_library_settings` (migración `51.sqm`).
Las claves JSON desconocidas se ignoran y los valores predeterminados permiten leer
copias anteriores. El campo `1000` de `BackupCategory` transporta estos ajustes.
Borrar una categoría elimina su configuración. Algunos controles heredados, como
las insignias y los filtros de categorías incluidas/excluidas, siguen siendo globales.
Los contadores del título de biblioteca también pueden reflejar el filtro global.

## Etiquetas y puntuaciones

- Añade etiquetas locales desde el detalle o copia un género de la fuente. Borrar
  una etiqueta local no modifica la fuente. Las sugerencias excluyen etiquetas ya asignadas.
- Busca por texto o `namespace:tag`. Usa **Mis tags** para incluir o excluir etiquetas
  y agrupar entradas por ellas. Las entradas sin etiquetas tienen su propio grupo.
- Asigna una puntuación local de 1 a 5 o bórrala. Filtra entradas puntuadas/sin puntuar,
  ordénalas por puntuación local o agrúpalas por valor. Las puntuaciones del sitio y
  de los servicios de seguimiento son valores distintos.
- Las estrellas muestran la puntuación guardada en cuanto se abre el título (`ratingStars` la
  convierte en estrellas llenas). `MangaScreenModel` empieza las suscripciones de puntuación,
  etiquetas y tipos de marcador solo cuando la pantalla deja de cargar (`awaitSuccessState`): un
  valor que llegaba antes se descartaba y, tras `distinctUntilChanged`, no volvía a enviarse, así
  que una puntuación guardada se veía como estrellas vacías.
- Abrir un título encontrado con la búsqueda de la biblioteca cierra el teclado (`LibraryTab`,
  `onClickManga`).

`manga_tags` y `manga_ratings` se crean en `49.sqm`. Las etiquetas son únicas por manga
sin distinguir mayúsculas; `rename` utiliza `UPDATE OR REPLACE` ante colisiones.
Se muestran como `namespace:name` cuando tienen espacio de nombres. Un manga sin
puntuación no tiene fila, en lugar de guardar cero. `BackupManga` usa el campo `1000`
para etiquetas y `1001` para puntuación; la copia representa la ausencia de puntuación
con cero. Repositorios e interactores están en `domain/.../manga/` y `data/.../manga/`.

## Agrupar títulos parecidos

Selecciona **Títulos parecidos** como capa y ajusta el umbral entre 50 y 100%
(60% por defecto). No se combina con género ni títulos duplicados exactos.
La preferencia global es `library_title_similarity_threshold`; por categoría se usa
`CategoryLibrarySettings.titleSimilarityThreshold`.

`RuijiTitleClusterer` convierte a minúsculas con `Locale.ROOT`, conserva letras/dígitos
Unicode y calcula Sørensen–Dice sobre multiconjuntos de bigramas. Los títulos vacíos
nunca coinciden; los idénticos no vacíos puntúan 1. La unión por enlace simple conecta
pares coincidentes: dos títulos pueden compartir grupo mediante títulos intermedios.

`LibraryGroupingEngine.ruijiTitleBuckets` agrupa títulos normalizados distintos antes
de procesar cada entrada y guarda asignaciones en una caché LRU de 64 entradas.
El título más corto representa al grupo, con desempate determinista. El orden natural
coloca primero los grupos grandes y los títulos aislados en «Sin parecidos». Cambiar
el representante puede reiniciar el estado plegado. La precisión de coma flotante
puede afectar a coincidencias exactamente en el umbral.

## Diario de acciones y deshacer

Añadir títulos a la biblioteca, quitarlos y cambiar sus categorías muestra un snackbar
con la cantidad y el destino («15 añadidos a Leyendo», «12 añadidos a Leyendo; 3 ya
estaban», «10 movidos a Acción») y el botón **Deshacer**. Aparece en la biblioteca, el
catálogo, la búsqueda global, el feed de la fuente y los detalles del título. Una acción
nueva sustituye al snackbar visible. "Quitar de la biblioteca" en la biblioteca actúa al
instante con **Deshacer** (sin diálogo de confirmación); "Quitar y borrar descargas", en "Más",
es la única retirada que pregunta antes, porque las descargas borradas no vuelven. Cada
superficie de catálogo registra su propio origen (`ActionOrigin`: catálogo, feed de fuente y
pestaña Feed, búsqueda global, detalles), que Actividad muestra como "Desde la búsqueda global". **Añadir** en lote ya no cambia las categorías de los
títulos que ya están en tu biblioteca: los omite y lo dice.

**Escrituras.** `LibraryMutations` (`domain/.../journal/interactor/`) hace una transacción
por acción, sea cual sea el número de títulos: lee el estado previo con consultas `IN (…)`
dentro de la transacción (nunca de la lista de la biblioteca en memoria), escribe favorito,
`date_added`, flags de capítulos y categorías, e inserta la entrada del diario con un ítem
por título. Un fallo en cualquier punto deshace el lote entero. Las tres rutas de añadido
(catálogo, lote y detalles) aplican los mismos flags de capítulos por defecto. Después de
confirmar, `LibraryActions` (app) enlaza los trackers mejorados y ejecuta la descarga
opcional de metadatos o capítulos al añadir, en un ámbito de toda la app y con dos títulos
como máximo a la vez por fuente, así que la insignia de la biblioteca nunca espera a la red.
El puerto es `LibraryMutationRepository`, implementado con SQLDelight en
`data/.../journal/LibraryMutationRepositoryImpl.kt`.

**Diario.** `action_journal` y `action_journal_item` (`action_journal.sq`, migración
`55.sqm`; el número se reasigna al fusionar la rama) guardan una cabecera por acción y, por
título, las instantáneas `before_json` y `after_json` (`MangaSnapshot`: favorito, fecha de
añadido, categorías como `(id, nombre)` y flags de capítulos). Un título se identifica por
`(source, url)`: `manga_id` es solo una pista, porque SQLite reutiliza ids. La categoría 0
del sistema nunca se guarda ni se restaura; «sin categorías» es una lista vacía. El diario
conserva 100 entradas o 14 días, lo que llegue antes (`ActionJournalConfig`), y se poda en
su propia transacción después de cada acción. No entra en las copias de seguridad.

**Deshacer.** `ActionJournal.revert` restaura por título el favorito, la fecha de añadido,
los flags de capítulos y las categorías exactos de antes, solo si el título sigue igual que
la instantánea `after` de la entrada y cada categoría anterior sigue existiendo con el mismo
id y nombre. Los títulos que cambiaron después no se tocan y se avisa («8 de 10 deshechos;
2 cambiaron después»). "Mover a…" se registra como `MOVE_CATEGORIES` con el **destino** en
`label_arg` (null para "Predeterminada"), así que el snackbar y la fila de Actividad dicen siempre
«1 movido a Original» o «10 movidos a Acción», sea cual sea el conjunto final de cada título; la
hoja de categorías sigue siendo `SET_CATEGORIES` («Categorías actualizadas en 10 títulos» salvo
que todos acaben en una sola categoría). Las dos se deshacen igual. Deshacer es a su vez una entrada (`REVERT`) que se puede deshacer. Las
portadas personalizadas borradas y las descargas eliminadas no vuelven; esas entradas quedan
como deshechas en parte. `BackupRestorer.restore` llama a `invalidateBefore` una sola vez, en
un `finally`, así que tras restaurar una copia o sincronizar todas las entradas anteriores
pasan a «no se puede deshacer». Marcar capítulos como leídos en Novedades e Historial todavía
no entra en el diario.

**Pantalla Actividad (R1.3).** Más › Actividad (la fila justo después de «Cola de descargas»)
y el menú de la biblioteca abren `ActivityScreen` (`ui/activity/`), la lista del diario
agrupada por día («Hoy», «Ayer» y luego la fecha; el día es el encabezado de sección, como en el
mockup 02). Cada fila de 72 dp muestra el icono de la
acción, el mismo texto que el snackbar («10 movidos a Acción», compartido con
`receiptCopyText`), «Desde Biblioteca · 22:24» y un botón de texto «Deshacer». Los demás
estados se dicen con texto y no solo con color: «Deshecho» (atenuado, con una etiqueta pequeña en lugar del botón), «Deshecho en
parte» con el motivo («2 cambiaron después», contado a partir de la entrada `REVERT`, o «las
descargas borradas no se recuperan») y «No se puede deshacer» con el motivo (restauración o
sincronización). Al tocar una fila se abre una hoja con cada título y su antes → después
(«Leyendo → Acción»); en una entrada deshecha en parte, los títulos que faltan en la entrada
de deshacer, comparados por (fuente, url), se marcan como no deshechos. Deshacer llama al mismo
`ActionJournal.revert` que el snackbar y muestra el resultado en el snackbar de la pantalla.
Con TalkBack cada fila es un solo nodo («10 movidos a Acción, hoy 22:24, Se puede deshacer»)
con «Deshacer» como acción personalizada. Las partes puras (`ActivityModels.kt`: agrupación por
día, título y estado de la fila, líneas del detalle) las cubre `ActivityModelsTest`. La lista
termina con la línea de retención «Se guardan las últimas 100 acciones durante 14 días.»
(de `ActionJournalConfig`, F-18).

**Texto de las filas (lote G, mockup 02).** Las filas dicen «10 títulos movidos a Acción» / «1
título añadido a Acción» (`activity_titles_*`) y la línea de apoyo nombra de qué trata la entrada
(`ActivitySubject`, a partir de sus títulos, leídos una vez por entrada): el nombre de un título,
«Desde Leyendo» si todos salieron de una categoría, «Catálogo de Asura Scans» si se añadieron desde
un catálogo, y si no, la pantalla. El snackbar conserva su texto corto.

**En curso (F-04, §2.2.5 b–c).** Mientras corre un trabajo largo, Actividad empieza con la
sección «En curso»: icono, título, «1 de 2 títulos · K - Return of Kings», barra lineal y botones
con texto («Pausar»/«Reanudar», «Cancelar»), y después un divisor y el diario. `RunningJobs`
(`data/activity/`, singleton de Injekt) lee los trabajos que ya existen y no ejecuta ninguno: la
búsqueda de recomendaciones de la biblioteca (`RecommendationSearchHelper`, que `LibraryTab`
engancha; «Pausar» la detiene entre títulos), la actualización de la biblioteca
(`LibraryUpdateStatus` más el recuento que da su notificador; solo «Cancelar»), la cola de
descargas (recuento de la tanda actual, `DownloadRunCounter`; «Cancelar» pregunta antes) y la
mejora de capítulos descargados (sin botones: sigue a su descarga). Una búsqueda terminada se
queda como «Recomendaciones listas» con «Ver». El modal de recomendaciones desaparece: al empezar
una búsqueda sale un snackbar con «Ver» que abre Actividad; solo un error sigue siendo diálogo.
Mientras corre un trabajo, el icono de Más lleva un punto de estado de 6 dp
(`rememberStatusDotPainter` envuelve el icono de la pestaña, así que `HomeScreen` no cambia) y la
fila Actividad dice «1 trabajo en curso». Cada fila es un solo nodo de TalkBack con los botones
como acciones personalizadas. La búsqueda de recomendaciones tiene además notificación (lote E,
§2.2.5 d, `RunningJobsNotifier` en el canal de progreso de la biblioteca): título, «1 de 2 títulos ·
K - Return of Kings», barra y «Pausar»/«Reanudar» y «Cancelar» (`RunningJobsReceiver`, no
exportado); al tocarla abre Actividad (`ACTION_OPEN_ACTIVITY` en `MainActivity`) y, con resultados,
dice «Recomendaciones listas». La actualización y las descargas conservan su notificación. Falta:
los trabajos de metadatos por lotes y de migración de §2.2.1, que no existen como trabajos.

**Migraciones (F-19, §3.3 punto 5).** `MigrateMangaUseCase` registra cada migración terminada con
`ActionJournal.recordMigration`: una entrada `MIGRATE`, origen `MIGRATION`, que nace «No se puede
deshacer» y cuyo `label_arg` es un JSON `MigrationLabel` (nombres de destino y origen). La fila
dice «1 título migrado a MangaDex», «Desde Asura Scans · 21:58 · No se puede deshacer»; su
detalle, «Asura Scans → MangaDex». Un fallo del diario nunca hace fallar la migración.

### Capítulos: leído, no leído y marcador

Marcar capítulos como leídos o no leídos y ponerles o quitarles el marcador en los detalles y en
Novedades también muestra **Deshacer** ("8 capítulos marcados como leídos"). `ChapterActions`
(app) llama sin cambios a las escrituras heredadas (`SetReadStatus`, y el repositorio de
capítulos para el marcador) mediante `ChapterMutations`, en tres pasos: lee el estado de los
capítulos, ejecuta la escritura **fuera** de toda transacción (borrar descargas nunca retiene la
base de datos) y, en una sola transacción, vuelve a leer y registra un elemento por capítulo que
cambió. Un error del interactor no registra nada. Si "borrar tras marcar como leído a mano" elimina descargas, el
snackbar dice "descargas borradas" y la entrada queda "Deshecho en parte".

Los elementos de capítulo comparten `action_journal_item` con los de título: `before_json` /
`after_json` guardan un `ChapterSnapshot` marcado con `"level":"chapter"` (leído, marcador, última
página, url, nombre y número del capítulo). Un capítulo se identifica por (fuente, url del título,
url del capítulo); el id guardado es solo una pista. Deshacer compara capítulo por capítulo y deja
en paz el que cambió después (`RevertPlanner.planChapters`). El detalle de Actividad dice
"Cap. 12: no leído → leído". Historial no tiene hoy acciones de leído ni de marcador, así que no
registra ninguna.

## Selección, barra de acciones y hojas de categorías

Un solo gesto selecciona en toda lista de títulos o capítulos: mantener pulsado selecciona,
tocar alterna mientras seleccionas y un segundo mantener pulsado toma el tramo desde el último
elemento mantenido pulsado o tocado (`anchorAfterToggle`: una selección empezada desde la entrada
"Seleccionar" del menú toma el tramo desde el último título tocado) (catálogo, feed de fuente, búsqueda global, biblioteca, capítulos, Novedades,
Historial). Una portada seleccionada lleva una insignia de verificación de 24 dp en la esquina
superior **final**, un marco `primary` de 2 dp y un velo del 12 %; las filas llevan la insignia
al final. Todo elemento seleccionado expone `selected = true`.

Mientras seleccionas, la barra superior muestra "✕", "15 seleccionados" (y "12 nuevos · 3 ya en
tu biblioteca" en selecciones mixtas del catálogo), el icono "Seleccionar todo" e "Invertir
selección" en su menú; la biblioteca, la lista de capítulos de detalles y Novedades usan el mismo
`SelectionTopBar` (F-20; antes detalles y Novedades mostraban solo el número e "Invertir" como
icono). La pista única del tramo en la primera selección del catálogo es una línea que se ajusta
bajo la barra, no el subtítulo, y dice cómo volver: "…seleccionar todo el tramo. Puedes volver a
«Añadir rápido» en Ajustes." (F-21).
Atrás cierra primero la selección. La barra inferior es
`SelectionActionBar` (`presentation/components/SelectionActionBar.kt`): cada acción lleva icono
y etiqueta, se ven como mucho cuatro (tres si la escala de fuente pasa de 1,15 en una barra de
menos de `WIDE_SELECTION_BAR_DP`, 600 dp, así que en tableta "Descargar" sigue a la vista) y el
resto queda en "Más".

| Superficie | Visibles | En "Más" |
|---|---|---|
| Catálogos | **Añadir a ‹Leyendo›** (FAB extendido) · Categoría… | Quitar de la biblioteca (solo con guardados) |
| Biblioteca | Mover · Categorías · Leído · Descargar | No leído, Actualizar, Migrar, Fusionar, Quitar de la biblioteca, Quitar y borrar descargas (sin títulos locales) y las acciones condicionales de SY |
| Capítulos | Leído · Descargar · Marcador | No leído, Marcar anteriores como leídos, Tipo de marcador, Borrar descarga |
| Novedades | Leído · Descargar · Marcador | No leído, Borrar descarga |
| Historial | Quitar del historial | Añadir a la biblioteca |

"Añadir a ‹Leyendo›" usa `defaultCategory`; si no está fijada, las categorías confirmadas por
última vez en la hoja (`miko_last_used_categories`, estado de la app); si tampoco hay, se llama
"Añadir…" y abre la hoja. Añadir nunca toca los títulos que ya están en la biblioteca. En el FAB extendido solo se corta
con puntos suspensivos el nombre de la categoría («Añadir a «Ley…»»), el icono desaparece con una
escala de fuente mayor que 1,15 y su nombre accesible es siempre el texto completo. La fila
"Sugerencias" de los detalles también sigue "Mantener pulsado en catálogos": con "Seleccionar"
abre la pantalla de relacionados con ese título seleccionado.
"Categoría…" añade los nuevos y recategoriza los guardados (dos entradas en el diario).

La **hoja de categorías** (`CategorySheet.kt`) sustituye al diálogo "Asignar categorías" en el
catálogo, el añadido masivo, la búsqueda global, los detalles, la biblioteca, el Historial y los
seguidos de MangaDex (lote J). El título nombra
el sujeto, "Predeterminada" es la primera fila, las filas son tri-estado en selecciones mixtas
(una sola fila conmutable con `Role.Checkbox`), aparece un buscador con más de 8 categorías,
"+ Nueva categoría" crea una en línea (al tocarla enfoca el campo y abre el teclado) y la deja
marcada, y "No volver a preguntar; usar siempre
«X»" escribe `defaultCategory`.

**Mover a…** (`MoveToCategorySheet.kt`) es una lista de elección única: tocar una fila mueve al
instante y el snackbar con Deshacer lo confirma. La categoría actual lleva la marca, dice "Está
aquí" o "Están aquí" (plural `move_sheet_here`) y no se puede tocar. Las dos hojas miden lo que
sus filas, hasta `sheetMaxHeight()` (70 % de la pantalla, toda si es compacta); a partir de ahí la
lista se desplaza y los botones siempre van justo después. Semántica (`moveAssignment`, con `C` la pestaña activa y `T` el
destino): por categorías, `(antes − {C}) ∪ {T}`; desde Predeterminada, `{T}`; hacia
Predeterminada, `antes − {C}`; agrupada por otro criterio o buscando, `{T}` (la hoja avisa
"Sustituye todas sus categorías"). Cada movimiento es una sola llamada a
`LibraryMutations.moveToCategory`.

Las reglas puras (tramo, tri-estado, resultado de la hoja, destino del añadido rápido, mover,
acciones por superficie y escala de fuente) están en `eu.kanade.domain.selection.SelectionLogic`
y las cubre `SelectionLogicTest`.

### Estilos del botón «Añadir» (petición 1 del anexo)

Ajustes › Apariencia › **Botones y navegación** › **Botón Añadir** (`pref_add_button_style`,
`AddButtonStyle`) elige cómo nombra su destino la acción principal del catálogo. La fila y cada
opción de su selector muestran el botón real como vista previa en vivo
(`AddButtonStyleSettings.kt`). Las instalaciones nuevas reciben **1e Botón partido**;
`AddButtonStyleLegacyMigration` (versión 5) escribe **Clásica** en las actualizaciones que nunca
eligieron, así que su botón sigue exactamente como se describe arriba.

Todos los estilos menos Clásica comparten una base:

- **Destino**: `miko_add_destination` (estado de la app, ids del más reciente al más antiguo,
  `"0"` = Predeterminada), lo escribe `LibraryActions.add` tras cualquier añadido desde un
  catálogo, el feed de una fuente, la búsqueda global o la ficha de un título
  (`nextAddDestination`: las categorías recién marcadas primero; el valor es exactamente el último
  conjunto, así que las borradas desaparecen). `resolveAddDestination` lo cruza con las categorías
  que siguen existiendo, luego `defaultCategory` y, si no, «Añadir a…».
- **Tocar** añade ahí los títulos nuevos de la selección; los guardados no se tocan.
- **Mantener 500 ms** (se encoge un 5 %, muelle con esquinas de 28 dp y halo, vibración) abre la
  hoja «¿A dónde añade el botón?» con el destino marcado; «Usar N categorías» guarda sin añadir.
  TalkBack recibe en su lugar la acción personalizada «Cambiar destino».
- **Primer uso** («Añadir a…»): el toque abre «¿A qué categorías los añades?» sin nada marcado;
  «Añadir 12 a Xianxia» añade y recuerda.
- **Snackbar**: un añadido cuyos títulos acaban todos en las mismas 2+ categorías las registra
  como etiqueta de lista (`JournalCodec.encodeCategoryList`), que se lee «12 títulos añadidos a
  Xianxia y Chinese» o «… Xianxia, Chinese y 1 más», con el «Deshacer» de siempre.
- **El texto hablado** nunca se abrevia: «Añadir 12 títulos a Xianxia, Chinese y Murim».

| Estilo | Qué se lee (tres categorías) | Movimiento |
|---|---|---|
| Clásica | Añadir a ‹Leyendo› (reglas de arriba) | ninguno |
| 1a Primer nombre y contador | Añadir a Xianxia **+2** | ninguno |
| 1b Teleprónter | Añadir a Xianxia → Chinese → Murim, marcas de posición | cada 1,5 s; se detiene tras dos vueltas, al pulsar el botón o al cambiar la selección; «Quitar animaciones» muestra 1a |
| 1c Recuento de categorías | Añadir a 3 categorías | ninguno |
| 1d Nombre y puntos de color | Añadir a Xianxia ● ● ● | ninguno |
| 1e Botón partido | Añadir a Xianxia +2 │ ⌄ | la flecha gira al pulsarla o con la hoja abierta |
| 1f Iniciales apiladas | Añadir a (X)(C)(M); si dos categorías comparten inicial llevan un segundo carácter, (QA)(QB) | se abre en abanico una vez al empezar la selección |

1d: las categorías no tienen color propio; `categoryColorIndex` deriva uno fijo del id (renombrar
no lo cambia) entre seis colores tonales, con un juego más oscuro sobre un botón claro. Cada punto
lleva un anillo de 2 dp del color del texto del botón, así que mantiene 3:1 contra el botón. 1e es
`SplitButtonLayout` (estable en material3 1.5.0-alpha22, sin opt-in): dos paradas de TalkBack, la
flecha de al menos 48 dp, y «Categoría…» pasa a «Más» (`catalogActionOrder`). Las reglas puras
están en `AddButtonLogic.kt` (`AddButtonLogicTest`).

### Lista de comprobación de merge

`MangaBottomActionMenu.kt` (con `LibraryBottomActionMenu`), `BulkSelectionToolbar.kt` y el
diálogo "Asignar categorías" de `CategoryDialogs.kt` quedan como código heredado sin tocar. En
cada merge de Komikku, compáralos con `SurfaceSelectionBars.kt`, `CatalogSelection.kt` y
`CategorySheet.kt`: una acción que upstream añada ahí (selección de biblioteca, capítulos o
Novedades, una acción masiva del catálogo, una opción del diálogo de categorías) no llega sola a
Miko. Funciones heredadas que quedan sin uso: `LibraryScreenModel.setMangaCategoriesJournaled`,
`HistoryScreen.HistorySelectionToolbar`, `CommonMangaItem.selectedOutline`.

## Estados vacíos y de error, categorías y detalles del título (fase 4a)

### Un solo estado vacío y de error (R4.2)

`EmptyState` (`presentation-core/.../screens/EmptyState.kt`) es el patrón de una pantalla vacía,
con error o sin conexión: una cara neutra, un mensaje, la causa si se conoce, una acción principal
y el detalle técnico tras **Detalles**. Las caras salen de un conjunto seguro para la fuente
(`EMPTY_STATE_FACES`, `ERROR_STATE_FACES`) y se eligen a partir del mensaje, así que cada pantalla
muestra siempre la misma; ninguna enfadada o llorando, y ninguna que se dibuje a medias. El
`EmptyScreen` heredado conserva su firma y solo toma la cara de `emptyStateFace`, así que todas las
pantallas vacías antiguas cambian también.

- **Biblioteca vacía** (`LibraryEmptyState`): "Explorar fuentes" abre la pestaña Explorar; la
  guía de introducción queda como segunda acción.
- **Categorías, etiquetas de orden, horarios de bloqueo, presets de fuentes**: el texto nombra el
  botón real **Añadir**.
- **WebView e inicio de sesión de Discord** (`WebLoadingBar`): la barra bajo la barra superior es
  indeterminada hasta que la página pasa del 10 %, así que se mueve desde el primer momento.
- **Búsquedas guardadas**: una búsqueda recién guardada se desplaza a la vista en la fila de chips
  del catálogo (`ScrollToNewSavedSearch`); el encabezado de la hoja de filtros es solo "Búsquedas
  guardadas"; cada chip tiene una "×" visible con su propio objetivo de 48 dp y nombre ("Borrar
  «Nombre»", `SavedSearchChip`, F-22), mantener pulsado el chip sigue funcionando y la línea
  "Mantén pulsada una búsqueda para borrarla" desaparece; el diálogo de borrado
  pregunta por una búsqueda, con **Borrar** en color de error en el lado de confirmar.
- **Bloqueo de la app** (`LockedScreen`): cancelar el aviso del sistema deja una pantalla de
  bloqueo con **Desbloquear** y **Cerrar** (Atrás también cierra) en vez de volver a mostrar el
  aviso al instante.
- **Horarios de bloqueo** usan `MikoTimePickerDialog`, el selector de Compose, de 12 o 24 horas
  según el dispositivo.

### Categorías (R4.6)

- **Añadir categoría**: **Hecho** en el teclado añade; **Añadir otra** añade, vacía el campo y
  deja el diálogo abierto (los modelos de las pantallas de categorías, etiquetas de orden y presets
  conservan el diálogo abierto cuando su lista cambia). El campo conserva su pista ("Un nombre por
  línea para añadir varias" donde se acepta una lista); "Escribe un nombre" es un error que solo
  aparece al enviar el campo vacío. El diálogo de renombrar (categorías, presets de fuentes) sigue
  la misma regla: sin la pista "*necesaria", **Hecho** con el campo vacío muestra "Escribe un
  nombre" y un nombre en blanco no se guarda (`renameFieldMessage`); en Biblioteca › Categorías una lista pegada (un nombre por línea) añade todos los
  nombres, en orden (`parseCategoryNames`, `CategoryScreenModel.createCategories`). Los nombres que
  ya existen se omiten y se cuentan.
- **Borrar**: el diálogo de la biblioteca dice qué pasa con los títulos ("Los 21 títulos de
  «Leyendo» pasarán a Predeterminada."), contados por `categoryDeleteImpact`; todos los diálogos
  de borrado de esta familia dicen **Borrar** en color de error en vez de Aceptar.
- **Ocultar / mostrar**: el botón del ojo se llama "Mostrar categoría" mientras está oculta.
- **Vocabulario**: la categoría predeterminada es `MKMR.category_default_name` ("Predeterminada";
  la traducción heredada decía "Original"); los filtros de capítulos y el menú de descarga dicen
  "Con marcador" en vez de "Favoritos".

### Detalles del título (R4.3) y objetivos táctiles (R4.8)

- La lista de capítulos termina `MangaFabClearance` (80 dp) más abajo, así que el botón "Empezar"
  nunca tapa el último capítulo. Con dos paneles el botón además se separa
  `MangaFabDownloadClearance` (40 dp) del borde final, a la izquierda de los botones de descarga,
  y el indicador de actualizar se centra sobre el panel de capítulos (`twoPanelStartWidth`), no
  sobre el divisor.
- **Las líneas de autor y artista** son un solo texto cada una con el icono como contenido en
  línea delante de la primera palabra (`MangaCreditLine.kt`, L19). Con fuente 1,3 un nombre largo
  se parte y el icono sigue en la primera línea; el `Row(Icon, Text)` heredado lo dejaba solo en el
  borde del bloque centrado. Tocar y mantener pulsado funcionan como antes; TalkBack lee solo el
  nombre. La línea de estado y fuente es una sola línea con puntos suspensivos y conserva su fila.
- **Cuando la fuente falla** y el título no tiene ningún capítulo guardado, la lista muestra el
  error con palabras (`humanizeError`) bajo la cabecera en vez de un "0 capítulos" a secas, con
  **Abrir en WebView** primero para Cloudflare y rechazos HTTP y **Reintentar** primero en lo demás
  (`ChapterFetchError.kt`, `chapterFetchPrimaryAction`). El snackbar sigue como upstream; el error
  vive en `State.Success.fetchError` y se borra con la siguiente carga correcta.
- El menú "⋮" se reagrupa con `groupMangaOverflow` (`MangaOverflowMenu.kt`): Gestionar, Compartir
  y fuente, **Más opciones** (actualizar, unir, relacionados, recomendaciones, abrir carpeta y
  cualquier entrada que no reconozca) y al final **Borrar datos del título** en color de error;
  nueve entradas como máximo. `MangaToolbar` sigue construyendo su lista como upstream; las
  entradas se reconocen por su título, así que un cambio de nombre upstream acaba en **Más
  opciones** en vez de desaparecer.
- **Seguimiento** sin ningún servicio con sesión abre `TrackerSignInDialog` antes de ir a Ajustes.
- **Comentarios**: la fila de orden queda bajo la barra superior.
- **Mejora de portada**: **Mejorar** es un botón con etiqueta sobre la portada; el diálogo
  preselecciona el modo del lector (`enhanceCoverRemoteSelected`), Atrás cancela el progreso y el
  resultado muestra tamaño y píxeles antes y después con **Conservar** o **Volver a la original**
  (se restaura la portada personalizada anterior, o ninguna). El botón se nombra ante TalkBack
  (Material3 borra la semántica del texto de un FAB extendido). Un resultado en blanco o ilegible
  nunca se guarda (ver [Lector › Mejorar una portada](../reader/es.md#mejorar-una-portada)).
- **Objetivos de 48 dp**: las estrellas son segmentos de 48 dp que TalkBack lee como un control
  ajustable ("Mi puntuación, 3 de 5"): un solo nodo SeekBar enfocable con esa descripción y ese
  estado; la etiqueta visible "Mi puntuación" se oculta a TalkBack para no leerla dos veces (el
  volcado XML de uiautomator no tiene campo de descripción de estado: el valor se comprueba con
  TalkBack); los botones de formato de las notas, el menú de cada fila
  de la cola de descargas y los chips de mejora de imagen miden 48 dp. Las filas con deslizador
  (`BaseSliderItem`) son un solo nodo SeekBar de 48 dp cuya descripción lleva el valor ("Títulos
  por fila, 4"), con su rango y su acción de fijar el progreso (ver
  [Lector › Filas con deslizador](../reader/es.md)).

Pruebas: `EmptyStateTest` (también `sliderValueForProgress`), `CategoryNamesTest`,
`TitleDetailsPolishTest`, `WebLoadingBarTest`, `EnhancedImageCheckTest`, `ChapterFetchErrorTest`.

La lista de Actividad se queda en `ReadableContentMaxWidth` (840 dp, centrada,
`readableContentWidth()` en `presentation-core`) en pantallas anchas. Historial y Explorar son
pantallas de upstream y siguen estirándose.

## La hoja de ajustes de la biblioteca (R4.5)

La hoja (`LibrarySettingsDialog`) la dibuja `MikoTabbedSheet` mediante el parámetro opcional
`TabbedDialog(mikoSheet = MikoTabbedSheetSpec(...))`; las otras cinco hojas con pestañas conservan
el aspecto heredado porque el parámetro vale null por defecto.

- **Una sola altura.** `fixedSheetHeightDp`: 70 % de la ventana (token `sheet-library`,
  `LIBRARY_SHEET_HEIGHT_FRACTION`) en todas las pestañas, y la ventana entera por debajo de 480 dp
  de alto.
- **Cerrar.** Solo el asa arrastra la hoja para cerrarla (un toque en ella también la cierra y
  TalkBack la lee como "Cerrar"); desplazar una página ya no la cierra. Tocar fuera y Atrás siguen
  cerrándola.
- **Pestañas.** Etiquetas cortas: Filtros, Orden, Vista, Grupos, Especial
  (`MKMR.library_sheet_tab_*`). Las etiquetas se miden con la escala de fuente actual; si caben
  (`sheetTabsFit`: etiqueta más 8 dp a cada lado) las pestañas se reparten la fila en proporción
  a su etiqueta, así que ninguna queda cortada en un borde (con escala 1,3 la fila desplazable de
  Material, con 90 dp mínimos y 16 dp de margen por pestaña, cortaba "Especial" y "Filtros"). Solo
  si las etiquetas no caben de ninguna forma la fila pasa a desplazarse.
- **Alcance.** En una categoría "especial" cada página empieza con "Editando: Leyendo (ajustes
  propios)" y la pestaña Especial lleva un glifo que se lee "Categoría con ajustes propios". La
  página Vista avisa de que las insignias y las pestañas se aplican a todas las categorías.
- **Filtros.** Una leyenda bajo las pestañas ("Toca una vez para incluir, dos para excluir"); las
  filas son `TriStateItem` (`SettingRow`) y anuncian Incluido / Excluido / No (`stateDescription`).
  Antes de API 36 Android solo tiene un `checked` booleano, así que Excluido y No salen ambos como
  `checked=false` en un volcado; la fila expone además `tristate_included` / `tristate_excluded`
  / `tristate_off` como id de recurso (`triStateRowTag`, `testTagsAsResourceId`), que uiautomator
  imprime y TalkBack ignora. La fila del filtro de
  categorías también es un `SettingRow`.
- **Recuentos.** "Mostrar el número de elementos" está activo por defecto, sea cual sea el número
  de categorías (lote I, mockup 05), solo mientras la preferencia no se haya tocado nunca
  (`LibrarySheetRules.effectiveShowItemCount`, que usan la hoja y `LibraryScreenModel`). Un valor
  guardado no se reescribe nunca.
- **Insignias.** En cada página de la biblioteca se quitan la insignia de fuente y la de tipo
  cuando todas las portadas vienen de una sola fuente, y la de idioma cuando comparten idioma
  (`LibrarySheetRules.badgeVisibility`, aplicada en `LibraryPager`). No leídos, descargas y local
  se quedan.
- **Grupos.** Los 17 chips pasan a una lista de elección única: Ninguno, cinco criterios
  (categoría, fuente, estado, progreso de lectura, títulos parecidos) y **Más criterios** plegado
  (`LibrarySheetRules.splitGroupTypes`); un criterio elegido de la parte plegada aparece en la
  lista corta. "Duplicados" y "Títulos parecidos" dicen cómo comparan. El deslizador de similitud
  rotula sus extremos ("50 %: laxo · 100 %: idéntico"). El encabezado de un grupo de parecidos
  muestra un solo recuento: el sufijo "(+4 parecidos)" ya no está.
- **Quitar títulos.** "Quitar y borrar descargas" dice **Quitar y borrar** en color de error;
  quitar sin más actúa al momento con **Deshacer** (fase 2).

El código de Miko vive en `MikoTabbedSheet.kt`, `LibrarySheetParts.kt` y `LibrarySheetRules.kt`;
los archivos heredados llevan las llamadas dentro de islas `// MIKO`. Pruebas:
`LibrarySheetRulesTest`, `MikoTabbedSheetTest`.

## Verificación

Las pruebas del algoritmo cubren Unicode, similitud, vacíos, transitividad y
determinismo. Las de categorías cubren serialización y resolución de ajustes.
Ejecuta la comprobación SQL desde la raíz del repositorio:

```bash
python3 scripts/checks/category-settings.py data/src/main/sqldelight/tachiyomi/migrations/51.sqm data/src/main/sqldelight/tachiyomi/data/category_library_settings.sq
```

Las pruebas del diario (`domain/src/test/.../journal/`) cubren una ida y vuelta por tipo de
acción, un fallo a mitad de lote, la lectura del estado previo dentro de la transacción, la
categoría 0, los ids reutilizados, los conflictos y la retención. Ejecuta la comprobación SQL
del diario desde la raíz del repositorio:

```bash
python3 scripts/checks/action-journal.py data/src/main/sqldelight/tachiyomi/migrations/55.sqm data/src/main/sqldelight/tachiyomi/data/action_journal.sq
```

### Segunda revisión en tableta (lote H)

- Las pestañas de categoría muestran su recuento («Leyendo 21») por defecto
  (`display_number_of_items` pasa a activado por defecto; una elección guardada se respeta), como
  los mockups 05/06.
- La línea de un movimiento nombra la categoría de la que salieron los títulos, también para un
  solo título y para la predeterminada («Desde Predeterminada»).
- La hoja de añadir dice «Los 3 que ya están en tu biblioteca no cambian.» y «No volver a
  preguntar» sobre «Usar siempre «Leyendo» al añadir»; «Nueva categoría» va en el color primario.
- El diálogo de borrar de Momentos confirma con «Borrar» en rojo.

### Lote K (auditoría visual 2)

Actividad ya no muestra los deshacer (`ActionKind.REVERT`) como filas propias; la entrada que
deshicieron lleva una píldora neutra "Deshecho". El estado vacío empieza con el icono `history`. El
snackbar de un deshacer parcial ofrece "Ver", que abre Actividad. La pista de "Mover…" es un plural
("moverlo" para un título). El FAB de la selección del catálogo es primary relleno y dice "Añadir a
Leyendo", sin comillas; el chip "Recientes" usa el reloj.

Lote K, resto: los títulos ya guardados se atenúan a 0,8 en los catálogos (0,34 los dejaba
blanquecinos), las celdas de la barra de selección del catálogo se agrupan al inicio junto al FAB, y
una selección solo de títulos guardados lo dice bajo el recuento ("Los 3 ya están en tu biblioteca:
no hay nada que añadir").
