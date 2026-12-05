# Fuentes

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Miko lee desde extensiones instaladas y parsers Kotatsu integrados. La disponibilidad
y las funciones dependen de cada sitio; que una fuente aparezca no garantiza que funcione.

## Elegir y organizar fuentes

1. En **Ajustes → Explorar y fuentes → Fuentes y extensiones**, elige extensiones, parsers integrados o ambos.
2. Abre Fuentes. Usa sus ajustes de visualización para agrupar, ordenar o alternar entre lista y cuadrícula.
3. Mantén pulsada una fuente para configurarla, añadirla a un grupo de fuentes ("Añadir al grupo…") o consultar su información.
4. Activa un grupo de fuentes desde el menú de grupos. Desactívalo para recuperar todas las fuentes.

Un preset filtra Fuentes y la búsqueda global, no la biblioteca ni las descargas.
En la búsqueda global, **Ancladas** y **Todas** respetan el preset activo. Elegir
el chip de otro preset reemplaza esa restricción. Renombrar o borrar un preset
actualiza la selección guardada; un preset de búsqueda inexistente vuelve a Todas.

### Alcance de la búsqueda global

Mientras no elijas un chip, la búsqueda global abarca el preset activo o, si no hay
ninguno, tus fuentes ancladas. Solo busca en todas las fuentes cuando no tienes ni lo
uno ni lo otro, o cuando tocas **Todas**. El chip que tocas se recuerda; una elección
guardada por una versión anterior se conserva tal cual. Cambiar de chip durante una
búsqueda cambia la lista al instante: las fuentes que salen dejan de consultarse, las
que se quedan conservan sus resultados y solo se consultan las nuevas. **Reintentar
fallidas (N)** vuelve a consultar solo las fuentes que fallaron; es el primer chip de la
fila, así que se ve sin desplazarla. Los errores usan el
mismo texto claro que el resto de la app, y el teclado se cierra al enviar.

### Orden, plegado y fuentes para adultos

Fuentes muestra primero las **Ancladas**, después **Usado recientemente**,
luego los presets y al final el resto. Con la agrupación por tipo, la sección de
integradas empieza plegada y muestra su recuento; toca su encabezado para desplegarla.
La app recuerda qué grupos pliegas.

Los parsers integrados marcados como +18 no aparecen en Fuentes, la búsqueda global,
el diálogo para añadir fuentes al feed, el selector de fuentes de la migración ni el
filtro de fuentes. Si anclaste una fuente, la añadiste a un preset o la guardaste como
destino de migración, sigue visible. Para ver el resto, activa **Ajustes → Explorar y fuentes → Contenido +18 →
Mostrar fuentes integradas para adultos**. La casilla «Solo fuentes +18» de Fuentes (solo NSFW, en el
menú de la barra) también las muestra mientras está activa. Desactivar **Mostrar en la lista de fuentes y
extensiones** también las oculta. El nuevo interruptor no afecta a las extensiones
para adultos: las instalaste tú.

Al instalar una extensión con varios idiomas (MangaDex, por ejemplo) solo quedan
activados tus idiomas habilitados (por defecto "todos", inglés y el idioma del
dispositivo). Las actualizaciones no cambian esos interruptores.

### Mantener pulsado en catálogos

En el catálogo de una fuente, su feed y la búsqueda global, mantén pulsado un título para
empezar una selección; un segundo mantener pulsado toma el tramo, y la barra inferior ofrece
"Añadir a ‹Leyendo›", "Categoría…" y, para los guardados, "Quitar de la biblioteca" (ver la
página de la biblioteca). **Ajustes → Explorar y fuentes → Fuentes y extensiones → Mantener pulsado en catálogos** vuelve a
**Añadir rápido**, que añade o quita el título al momento con el snackbar de Deshacer; entonces
una entrada "Seleccionar" del menú de la barra inicia una selección (con "Seleccionar" la barra
no tiene icono de selección). Las instalaciones nuevas
empiezan en **Seleccionar**. Al actualizar se queda en **Añadir rápido** si nunca elegiste el
ajuste (`CatalogLongPressLegacyDefaultMigration`, versión 4, clave `pref_catalog_long_press`).
Lo mismo vale para la pestaña Portada, los títulos relacionados, las recomendaciones y los
seguidos de MangaDex. La primera selección muestra una vez, bajo el contador, "Mantén pulsado
otro título para seleccionar todo el tramo. Puedes volver a «Añadir rápido» en Ajustes.".

Desde la fase 4c los presets se llaman **grupos de fuentes** en pantalla (propuesta §3.11):
"Grupos de fuentes", "Nuevo grupo", "Añadir al grupo…", "Grupo: …" (`MKMR.source_presets`,
`source_preset_*`, `source_group_add_to`, plural `num_source_groups`). Los diálogos de crear y
renombrar dicen "Ya hay un grupo con este nombre" (`source_preset_exists`, por `alreadyExistsError`,
que `CategoryRenameDialog` también acepta desde F-32) y un nombre no válido muestra
`source_preset_invalid_name`, así que "categoría" ya no aparece en la pantalla de grupos. El diálogo
"Añadir a un grupo nuevo…" del menú de Fuentes (`SourcesTab.kt`) también lo pasa.
El botón de la pantalla de
grupos también dice "Nuevo grupo" (`CategoryFloatingActionButton(text = …)`; las categorías de la
biblioteca siguen con "Añadir"), y las cabeceras de Fuentes cuentan con el plural
`sources_header_count` ("1 fuente", "2 fuentes"). El código, las claves y la
preferencia guardada (`active_source_preset`) conservan la palabra "preset"; este texto los
sigue llamando presets más abajo. Búsquedas
guardadas: ver [Biblioteca › Estados vacíos y de error](../library/es.md#un-solo-estado-vacío-y-de-error-r42).

## Tipos y capacidades

| Tipo | Significado |
|---|---|
| `LOCAL` | Archivos de la fuente local. |
| `BUILT_IN` | Un parser integrado. |
| `BUILT_IN_DEDICATED` | Una fuente propia de la app o un parser integrado con una mejora asociada. |
| `EXTENSION` | Una fuente de extensión. |
| `EXTENSION_ENHANCED` | Una extensión con un delegado o una mejora asociada. |
| `NOT_INSTALLED` | Una fuente ausente o provisional. |

Las insignias aparecen al explorar, en portadas, búsquedas, detalles y migraciones. Sus
colores siguen [Tema y colores](../theme/es.md): ningún tipo usa el rojo de la marca ni el de
error, y NOT_INSTALLED lleva un icono de aviso ámbar.
Las capacidades describen operaciones como búsqueda, etiquetas, inicio de sesión,
dominios alternativos y comentarios. Se detectan mediante interfaces, metadatos y
filtros, sin probar el sitio. La clasificación prioriza los identificadores locales
y propios, las fuentes ausentes y los parsers integrados antes que las extensiones.

En las listas una fuente muestra como mucho tres glifos de capacidad y «+n» para el resto (F-23,
`SourceFeatureIcons`, `splitInlineFeatures`). Los glifos son un solo objetivo; en una fila de
fuente es un hueco al final de al menos 48 × 48 dp, tan alto como el contenido de la fila, con los
glifos centrados (lote J: lo que sobresalía de la fila quedaba recortado). Abre la leyenda
(`SourceFeatureLegendDialog`: cada
glifo con su nombre; los que la fuente no tiene, atenuados y marcados «no disponible»). TalkBack lo
lee como un botón que nombra todas las capacidades. Un toque y no un tooltip: el tooltip se abre
manteniendo pulsado, y mantener pulsada una fila de fuente ya abre su menú. El encabezado de la
lista también la abre (§3.2 punto 7): un chip «Iconos» al final de los chips de tipo muestra la misma
leyenda con todos los glifos (lote E); la fila aparece siempre que los iconos de capacidad estén
activos, aunque haya un solo tipo.

## Barra de Explorar (F-07)

La pestaña Fuentes muestra dos acciones con nombre, **Búsqueda global** y **Filtrar**; «Solo
fuentes +18» (una casilla), «Grupos de fuentes» (con el nombre del grupo activo si lo hay; abre ahí
mismo el menú de grupos) y «Vista de fuentes» van como texto en el menú «⋮» (`SourcesOverflowMenu`).
Las pestañas de Explorar se desplazan cuando una etiqueta no cabe entera en una parte igual del
ancho (`MikoScreenTabRow`, `scrollableTabs` opcional de `TabbedScreen`, medido con la escala de
fuente actual); si caben, como en tableta, siguen siendo la fila fija.

## Posibles duplicados (F-24)

Al añadir un título se busca en la biblioteca como antes (el mismo nombre contenido, o la misma
entrada de un tracker) y además por parecido del título: `GetDuplicateLibraryManga` añade hasta
cinco títulos de la biblioteca cuyo título normalizado llega al 80 % de similitud de Dice
(`PossibleDuplicates`, la medida de `RuijiTitleClusterer`; la agrupación «Títulos parecidos» de la
biblioteca usa el 60 %, demasiado laxo para interrumpir un añadido). El diálogo de duplicados los
marca con la etiqueta «Posible duplicado» sobre la portada.

## Mejoras por sitio y confianza de extensiones

**Ajustes → Explorar y fuentes → Mejoras de fuentes** (Keiyoushi y proveedores embebidos en una
sola página) ofrece interruptores por sitio,
activados por defecto. Asura Scans aporta puntuaciones y comentarios de series y
capítulos. Comix aporta comentarios con paginación por cursor, respuestas aplanadas
y conversión de HTML. Usa Comentarios en el detalle o el botón de chat del lector
cuando esté disponible. Desactivar un grupo elimina sus capacidades adicionales,
puntuación y acciones de comentarios e invalida la caché de capacidades.

**Confiar en todas**, en Extensiones, procesa las extensiones pendientes mediante
la operación de confianza individual existente. Es una acción puntual, no una
preferencia que confíe automáticamente en instalaciones futuras.

## Referencia técnica

- `source-kotatsu/` adapta `kotatsu-parsers-redo` mediante `KotatsuParserSource : HttpSource`.
  `AndroidSourceManager` registra fuentes según `SourcePreferences.sourceMode()`.
  `KotatsuLoaderContext` proporciona red, cookies, configuración y utilidades WebView.
- Conserva los identificadores de parsers: la biblioteca y las copias de seguridad
  los utilizan. Conserva los paquetes de la dependencia y `libs.kotatsuParsers`.
- El mapeo conserva URLs originales. La conversión base a `SManga` no conserva títulos
  alternativos, clasificación de contenido por manga ni puntuaciones; las ramas de
  capítulos pasan a grupos de traducción y los volúmenes al nombre del capítulo.
  Completado y publicación finalizada comparten estado. Las puntuaciones se consultan aparte.
- Las descripciones con etiquetas HTML (Weeb Central envía `<div><p>…</p></div>`) pasan a texto
  en `descriptionToPlainText` (`mapping/KotatsuDescription.kt`): una línea en blanco entre
  párrafos, un salto por cada `<br>`, "• " por elemento de lista y entidades decodificadas. El
  texto sin etiquetas queda igual. Una descripción ya guardada cambia al actualizar el título.
- `KotatsuDedicatedParsers` selecciona las fábricas de adaptadores dedicados. Registra
  un `SourceEnhancement` asociado cuando corresponda mostrar una insignia dedicada.
- `classifySourceKind` es pura. Resuelve `SourceCapabilities` mediante
  `SourceCapabilitiesCache` fuera de la composición; no detectes capacidades desde un composable.
- `SourceEnhancementRegistry` expone `RemoteRatingProvider` y `SourceCommentsProvider`.
  `EnhancementPreferences.groupEnabled()` controla las consultas aplicables del registro.
- Los presets reutilizan `sources_tab_categories` y `sources_tab_source_categories`.
  `active_source_preset` guarda la selección; `global_search_pinned_toggle_state`
  guarda `SourceFilter`, incluido `Preset(name)`.
- El alcance de la búsqueda global (R1.8) está en `GlobalSearchScope.kt`:
  `resolveSourceFilter` elige el filtro (valor guardado, si no el preset activo, si no
  `PinnedOnly`, si no `All`) y solo usa el valor por defecto mientras
  `global_search_pinned_toggle_state.isSet()` es falso. `shouldPinnedSourcesHidden` ya
  no escribe `All` en una preferencia sin valor, y buscar en una sola extensión usa un
  filtro de pantalla que no se guarda. `planSearchScope` decide qué trabajos por fuente
  cancela y lanza `SearchScreenModel`; los resultados se combinan dentro de
  `mutableState.update` y se descarta un resultado tardío de una fuente que ya salió
  del alcance.
- `AdultSourceFilter` (regla pura `isAdultSourceHidden`) se aplica en
  `SourcesScreenModel`, `SearchScreenModel`, `FeedScreenModel`,
  `MigrationConfigScreen` y `SourcesFilterScreenModel`. La preferencia es
  `show_adult_built_in_sources` (por defecto `false`). El grupo plegado por defecto
  es `SOURCES_DEFAULT_COLLAPSED_GROUPS`, valor por defecto de
  `sources_tab_collapsed_groups`. Solo cuenta mientras esa preferencia no se haya
  escrito nunca. Si el plegado está desactivado, ningún grupo queda plegado.
- `sourcesToDisableOnInstall` se ejecuta desde el receptor de instalación de
  `ExtensionManager` (no en actualizaciones) y añade las fuentes de los demás idiomas
  a `hidden_catalogues`.
- Las pruebas cubren clasificación, capacidades, agrupación, presets, interruptores
  y respuestas de sitios en `app/src/test/` y `source-kotatsu/src/test/`.

### Rendimiento del catálogo

R1.7, primera mitad. Un catálogo (y los seguidos de MangaDex, las recomendaciones y la
búsqueda por fuente de la migración, que reutilizan `BrowseSourceScreenModel`) ya no
abre una suscripción a la base de datos por título. `PagingData` guarda instantáneas
planas `Pair<Manga, RaisedSearchMetadata?>`; los metadatos guardados se leen una vez
por título al cargar su página, sin vigilarlos. Si un título está en la biblioteca lo
dice `favoriteIds`, un `StateFlow<Set<Long>?>` por pantalla construido con
`GetFavorites.subscribe(sourceId)` (una consulta por fuente listada en cada escritura
de la biblioteca, sin importar cuántas páginas haya cargadas). No metas ese conjunto
dentro de `PagingData`: volver a mapear un `PagingData` cacheado lo recolecta dos
veces, y Paging lo prohíbe.

- Toda decisión de "en biblioteca" pasa por `CatalogLibraryState.kt`
  (`isInLibrary`, `withLibraryState`): las celdas, el añadido rápido
  (`isInLibraryNow`), "Seleccionar todo", "Invertir", el rango y la selección en curso,
  que `BulkFavoriteScreenModel.syncLibraryState` mantiene al día para la barra de
  acciones, "Categoría…" y "Quitar". Leer `manga.favorite` de una página desharía un
  añadido hecho después de cargarla. Hasta la primera lectura del conjunto se usa la
  instantánea.
- Cada listado pagina en su propio ámbito, que se cancela cuando una búsqueda, los
  filtros o Popular/Reciente crean un `Pager` nuevo.
- Las rejillas y listas usan `key = itemKey { it.first.id }` y un `contentType`. Las
  fuentes paginadas descartan URL repetidas, así que los ids no se repiten en un
  listado.
- Portadas, títulos y miniaturas quedan como se cargaron hasta que el listado se
  recarga. El composable de portada no cambia hasta que una traza separe su coste. Las
  tarjetas del Feed y de la búsqueda global siguen vigilando cada tarjeta visible y la
  sueltan al salir de pantalla.

### Tabletas (L19)

En una tableta horizontal, la vista de lista de Fuentes, Extensiones y Migrar detienen sus filas
en 840 dp, centradas: `ReadableFastScrollLazyColumn` (presentation-core) es `FastScrollLazyColumn`
con un margen lateral (`readableSideGutter`) en el relleno del contenido, así que la lista sigue
ocupando la pantalla para desplazarse, tirar para actualizar y el control de desplazamiento
rápido. Los cuadros de búsqueda flotantes y la cabecera de Migrar toman el mismo ancho.

F-33 lo completa: la vista de cuadrícula de Fuentes se detiene en los mismos 840 dp (el margen va
al relleno de la cuadrícula, que añade columnas hasta ese ancho y deja el control de desplazamiento
en el borde), cada fila de Portada se centra a ese ancho (`readableContentWidth`) y la fila de chips
de tipo de fuente ya no se corta a media palabra en el borde de la columna ("Por…"): empieza
alineada con las filas, se extiende sobre el margen (`bleedHorizontally`) y se desplaza hasta el
borde de la pantalla.

### Variantes de un mismo sitio (F-25)

En la lista y en la cuadrícula, las variantes de un sitio (mismo nombre y mismo `SourceKind`, por ejemplo
cinco "MangaDex") comparten una fila dentro de cada grupo (`mergeSourceVariants`,
`SourceVariants.kt`). La fila abre la variante en el idioma del dispositivo, después "all" y
después inglés (`pickSourceVariant`; un código exacto gana a uno regional), y un botón "+4" con el
icono de traducir muestra todos los idiomas y abre el elegido. Las cabeceras de grupo siguen
contando todas las fuentes. Las fuentes con el mismo nombre y el mismo idioma no se agrupan y las
agrupaciones por idioma no cambian (cada variante está en su grupo).

Lote E (propuesta §3.2 (1)):
- **Primer uso.** Al abrir por primera vez un sitio agrupado se pregunta su idioma
  (`SourceVariantLanguageDialog`, «Abrir»); la respuesta se guarda en `source_variant_choices`
  («clave del sitio=id de fuente», `parseVariantChoices`/`withVariantChoice`) y desde entonces la
  fila abre ese. Abrir otro idioma desde «+4» pasa a ser la elección. No se reescribe nada: un sitio
  sin entrada solo pregunta una vez.
- **Todos los idiomas.** Fijar, desactivar, ahorro de datos, «Añadir al grupo…» y «Añadir a un grupo
  nuevo…» actúan sobre todos los idiomas del sitio; el menú de pulsación larga lo dice («…se aplican
  a sus 4 idiomas») y tiene «Idioma: Español» para cambiar la elección.
- **Cuadrícula.** También agrupa; la casilla dice «EN · +4» y el menú de pulsación larga cambia el
  idioma.
- **Búsqueda global**: pregunta a cada sitio una vez, en el idioma que abre su fila
  (`collapseVariantsBy`); una búsqueda dentro de una extensión sigue preguntando todos sus idiomas.
- **Selector de migración.** Una fila por sitio con el mismo selector «+4», que cambia el idioma de
  la fila y conserva su selección; un idioma ya seleccionado conserva su propia fila
  (`keepSelectedVariants`).

## Limitaciones

Algunos parsers requieren interceptores WebView no compatibles. La integración no
incluye el solucionador automático de Cloudflare de Kotatsu. Los iconos son compartidos
y falta medir en dispositivos el rendimiento de listas grandes. La pertenencia a un
preset se actualiza al buscar, no continuamente en una búsqueda abierta. Los cambios
de API de un sitio pueden romper sus mejoras independientemente de la extensión.
Instalar una extensión multilingüe no se acota más allá de los idiomas activos. Solo empieza plegada la sección de integradas de la agrupación por
tipo, no sus grupos por idioma.

### Lote N

- **Las extensiones cargan fuera del hilo principal.** `ExtensionManager` carga las extensiones
  instaladas en IO al arrancar, varias a la vez (`limitedParallelism` de los núcleos), en vez de una
  a una en `Application.onCreate` (11,8 s en una tablet con ~90 extensiones). `AndroidSourceManager`
  solo marca `isInitialized` cuando ya están (o en modo solo analizadores); la biblioteca, el lector,
  la caché de descargas, los enlaces y `SourceCapabilitiesCache` lo esperan, y Fuentes y Extensiones
  se completan cuando se actualizan los flujos. `CrashLogUtil` resuelve el gestor de forma perezosa.
- **Autores de toda la página.** Algunos analizadores leen los autores de cada elemento de la lista
  en la página entera (Weeb Central). `toListSMangas` descarta los autores de una página donde al
  menos tres elementos comparten el mismo conjunto de varios autores; el refresco de detalles guarda
  luego el autor real y corrige las filas guardadas antes.
