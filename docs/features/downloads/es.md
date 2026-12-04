# Controles de descarga

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Configura las restricciones en Ajustes → Descargas. Miko conserva las descargas solo
por Wi-Fi, la descarga anticipada, el borrado tras leer y la cola persistente ordenable.

## Carga y horario

Activa las descargas solo durante la carga o una franja horaria. Estas condiciones
restringen los inicios y las reanudaciones automáticas. **Iniciar ahora** omite ambas
para ese inicio; nunca omite la condición de Wi-Fi. Una pausa manual no programa reanudaciones.

La franja usa minutos desde la medianoche local: inicio inclusivo y fin exclusivo.
Si el fin es anterior al inicio, cruza medianoche; si coinciden, permite todo el día.
Un capítulo iniciado dentro de la franja puede terminar después. `DownloadJob`
programa la reanudación con una restricción de carga o un retraso.
`DownloadRestrictions` contiene las reglas puras de horario.

## Velocidad y almacenamiento

- La velocidad es un límite global que se elige de una lista: Sin límite, 256 o 512 KB/s,
  1, 2, 4 u 8 MB/s (se guarda en KiB/s, 0 = sin límite). La fila muestra solo el valor elegido.
  `DownloadThrottle` usa un único depósito de tokens con ráfaga de un segundo,
  compartido entre descargas. Los cambios se aplican al momento. Limita la copia
  de imágenes en bloques de 8 KiB, no el cliente OkHttp compartido, sin afectar al lector.
- Cuota de almacenamiento: el diálogo explica qué pasa al alcanzarla, muestra lo que ocupan
  ahora las descargas y ofrece Sin cuota, 1, 2, 5, 10, 20, 50 y 100 GB. Un tamaño menor que lo
  ocupado se ve pero no se puede elegir. Una cuota escrita antes de que existieran los valores
  conserva su propia fila, así que nadie la pierde. Se guarda en MiB
  (`download_storage_quota_mb`, 1 GB = 1024 MiB, 0 = sin cuota; `DownloadLimitChoices`, con la
  prueba `DownloadLimitChoicesTest`). Incluye directorios de capítulos y
  archivos CBZ. `DownloadCache` memoriza tamaños y los invalida al cambiar el índice.
- `DownloadQuotaEnforcer` selecciona las descargas más antiguas por modificación del
  archivo o fecha de obtención, con el ID de capítulo como desempate. Borra solo lo
  necesario mediante `DownloadManager.deleteChapters()`.
- Protege capítulos marcados, categorías excluidas, fuentes locales y capítulos en
  cola o descargándose. Si no puede cumplir la cuota, detiene las descargas.

La cuota se comprueba antes de iniciar un capítulo y tras completarlo, con un retardo
agrupado de cinco segundos. El borrado es asíncrono y la espera por el índice es
limitada. Cambiar la cuota no borra archivos por sí solo. La tarjeta de uso no sigue
el progreso en vivo.

## Descargar capítulos no leídos de la biblioteca

Abre el menú de la cola, elige descargar los capítulos no leídos de la biblioteca y
confirma la cantidad de series. Miko añade los capítulos sin leer y sin descargar,
incluyendo el tratamiento existente de fuentes combinadas.

## Mejorar imágenes al descargar

Con un modo de mejora activo y **Solo mejorar al descargar** encendido, cada página se mejora
dentro de la descarga y el capítulo se lee mejorado sin conexión. Ese trabajo ahora se ve:

- **Cola de descargas.** La fila de esa descarga dice en qué fase está: "Descargando 9 de 16
  páginas" mientras llegan y después "Mejorando 4 de 16 páginas" (con "· 2 fallaron" cuando falla
  alguna), con la misma barra. Todos los recuentos de aquí, del lector y del centro van en páginas
  de la fuente: una página alta que **Dividir las imágenes altas** cortó en partes cuenta una vez, y
  solo está mejorada cuando lo están todas sus partes. Las descargas sin mejora también dicen "Descargando 9 de 16 páginas" (R4.4).
- **Lista de capítulos.** Un capítulo con todas sus páginas mejoradas (o dejadas como estaban por
  ser demasiado grandes) muestra una marca ✦ junto al indicador de descargado, con el nombre
  "Mejorado al descargar".
- **Lector.** En este modo el lector no mejora en vivo, así que su indicador no aparece. En su
  lugar, durante unos segundos al abrir el capítulo, una línea explica por qué las páginas son las
  originales: se descargó con la mejora desactivada, *n* de *m* páginas fallaron (con el motivo,
  por ejemplo que el servidor no respondía) o se lee desde la fuente (solo se mejoran las
  descargas). En una descarga, el botón **Mejorar ahora** (solo el botón: tocar el texto no hace
  nada) mejora en el sitio los archivos que aún no lo están y muestra "Mejorando 4 de 16 páginas"
  hasta terminar; vuelve a abrir el capítulo para ver el resultado. En un capítulo mejorado a
  medias, las páginas y partes ya mejoradas se quedan como están: antes una segunda pasada las
  volvía a ampliar (4× en vez de 2×, un CBZ dos veces y media más grande). La línea va arriba al
  centro, o abajo al centro por encima del
  número de página si el indicador está en una esquina de arriba, así que nunca tapa el número de
  página ni el indicador. No aparece si el indicador está desactivado.
- **Historial.** El historial de mejora muestra estas tandas con la etiqueta "Al descargar".
- **Centro de upscaling.** La tarjeta de progreso lista cada capítulo que se mejora en disco ("Al
  descargar · Cap. 12: Mejorando 4 de 16"), así que deja de decir "Inactivo" mientras tanto.

Un capítulo con alguna página fallida ya no se marca como mejorado en disco, así que si más
adelante vuelves a la mejora en vivo, sus páginas se mejoran. La marca y la insignia ✦ exigen que
todos los archivos de imagen del capítulo estén mejorados, o dejados como estaban por superar el
límite de tamaño. Antes solo se mejoraba la primera parte de una página dividida (con **Dividir
imágenes altas**, 24 de 41 archivos de un capítulo de prueba quedaron originales) y el capítulo
recibía la insignia igual. Los capítulos descargados antes de
esta versión conservan su marca y no muestran la insignia. Al borrar una descarga también se
olvida cómo fue su mejora, así que una descarga posterior del capítulo empieza de cero.

## La pantalla de la cola (R4.4)

- **Cada fila dice su estado** (`downloadRowStatus`, `DownloadQueueRules.kt`): "En espera" para un
  capítulo en cola, "Descargando 9 de 16 páginas", "En pausa · 3 de 16 páginas" mientras la cola
  está parada, "Falló". Las fases de mejora de R2.5 siguen teniendo prioridad en una descarga
  mejorada.
- **Banner de pausa.** Con la cola parada, "Descargas en pausa" con **Reanudar** aparece bajo la
  barra superior (el botón flotante también dice Reanudar).
- **Deshacer.** Cancelar un capítulo, una serie o toda la cola muestra "Descarga cancelada ·
  Deshacer" (en plural si son varias). Deshacer devuelve las descargas a su sitio
  (`restoreQueueOrder`): las que terminaron entretanto no vuelven, los capítulos añadidos después
  quedan al final y la cola se reanuda si estaba en marcha. Las páginas ya bajadas siguen en el
  disco, así que un capítulo devuelto continúa donde iba.
- **Un solo "mover al principio".** Las acciones de serie dicen "Mover toda la serie al principio /
  al final" (antes "Mover al primer puesto" parecía un segundo "Mover al principio").
- **Espacio para el botón flotante.** La lista termina 88 dp más abajo, así que el botón nunca tapa
  los iconos de la última fila.
- **Cola vacía.** El estado vacío común (R4.2) con **Descargar todos los capítulos no leídos de la
  biblioteca**.

- **Completadas hoy (F-29).** Los capítulos que termina el descargador salen de la cola como
  antes, pero una sección plegada "Completadas hoy (n)" encima de ella los conserva
  (`CompletedDownloads`, alimentado por una línea en `Downloader`; reglas puras en
  `recordCompletedDownload` / `completedToday`). Cada fila dice "Capítulo · Completada · 22:41"
  bajo el título y abre el título. El registro vive en memoria mientras dura el proceso de la app,
  empieza de nuevo cada día y guarda como mucho 300 capítulos; también aparece con la cola vacía.

## Referencia técnica

Las preferencias están en `DownloadPreferences` y viajan en sus copias de seguridad.
La implementación está en `app/.../data/download/`; la selección pura, en
`PurgeCandidate.kt`. `DownloadRestrictionsTest` y `DownloadQuotaPolicyTest` comprueban
límites de horario y protecciones. El orden de la cola determina la prioridad;
no hay un segundo campo de prioridad ni un planificador independiente.

Mejora al descargar (R2.5): `Downloader` llama a `DownloadUpscaleProgress.onDownloadStarted` en
cuanto conoce la lista de páginas; abre una entrada del almacén de progreso con
`UpscaleOrigin.DOWNLOAD` y observa `Download.statusFlow` para cerrarla.
`DownloadEnhancer.enhancePage(…, files, chapterId)` mejora todos los archivos de imagen de una
página (`DownloadUpscaleRules.pageFiles`: el archivo de la página o todas sus partes `__NNN` tras
dividirla) e informa un solo `UpscaleResult` por página (`pageResult`: fallida si falla alguna
parte, lo que además corta las partes restantes; omitida si alguna parte era demasiado grande;
hecha solo si lo están todas; el motivo remoto sale de `captureUpscaleFailure`). El almacén nunca rellena una entrada de descarga desde la
caché del lector, el lector no la expulsa, y los eventos de ajustes, caché o cola no la reinician.
Al terminar, `DownloadEnhancementLedger` guarda un `DownloadEnhancementRecord` (preferencia de
estado de la app, fuera de las copias, últimos 2000 capítulos); la insignia y el aviso del lector
lo leen. Va aparte de `upscale_history` (R2.4), que se recorta a 100 filas / 30 días; ese
historial igualmente recibe una fila con origen DOWNLOAD ("Al descargar") porque
`UpscaleHistoryRecorder` sigue todas las entradas del almacén. Una descarga sin mejora borra el registro del capítulo,
y también lo borra eliminar la descarga (`DownloadManager.deleteChapters` y la limpieza de capítulos leídos).

Cada archivo mejorado en disco se añade a `.miko_enhanced_files` (`DownloadEnhancer.ENHANCED_FILES`)
en la carpeta del capítulo, un nombre por línea, en cuanto se reescribe; viaja dentro del CBZ e
`isDownloadSuccessful` no lo cuenta (ni a la marca) como página. `enhancePage(…, alreadyEnhanced,
chapterDir)` da por hecho (`cacheHit`) un archivo de esa lista sin tocarlo, así que ni una descarga
reanudada ni "Mejorar ahora" amplían dos veces un archivo. `DownloadUpscaleRules.alreadyEnhanced`
decide qué está ya mejorado: la marca significa todos los archivos; si no, la lista; si no, sin
registro o con un registro sin nada hecho, ninguno; un registro mejorado entero, todos; y un
registro parcial de antes de que existiera la lista recurre al ancho (`enhancedByWidth`: un archivo
al menos 1,5 veces más ancho que el más estrecho, o ilegible, cuenta como mejorado, así que un
archivo dudoso se deja como está). La lista que sale de ahí se escribe para la siguiente pasada.
`DownloadReenhancer` es "Mejorar ahora": una carpeta se mejora en su sitio; un CBZ se extrae en la
caché de la app y se vuelve a empaquetar como `<nombre>_tmp` antes de reemplazar el original.
Agrupa los archivos en páginas con `groupByPage`, así que cuenta las mismas páginas que la
descarga (antes contaba archivos: 16 páginas al descargar, "0 de 40" después).
`readEnhancedConfigHash` ahora lee la marca dentro de un CBZ. Las reglas puras (fase, registro,
marca, aviso) están en `DownloadUpscaleRules` y las prueba `DownloadUpscaleRulesTest`.

### Lote K (auditoría visual 2)

Una fila de la cola lleva el título en la primera línea y el capítulo con su estado en la segunda,
"Cap. 329 · Mejorando 4 de 16" (`downloadRowSubtitle`); la vista de estado alineada a la derecha de
`download_item.xml` desaparece y los recuentos ya no dicen "páginas".
