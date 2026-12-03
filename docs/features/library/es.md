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
nueva sustituye al snackbar visible. **Añadir** en lote ya no cambia las categorías de los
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
2 cambiaron después»). Deshacer es a su vez una entrada (`REVERT`) que se puede deshacer. Las
portadas personalizadas borradas y las descargas eliminadas no vuelven; esas entradas quedan
como deshechas en parte. `BackupRestorer.restore` llama a `invalidateBefore` una sola vez, en
un `finally`, así que tras restaurar una copia o sincronizar todas las entradas anteriores
pasan a «no se puede deshacer». `subscribeRecent`, `items` y `revert` son lo que listará la
pantalla Actividad (R1.3). Marcar capítulos como leídos en Novedades e Historial todavía no
entra en el diario.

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
