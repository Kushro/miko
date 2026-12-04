# Historial de lectura

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Usa los filtros del Historial para seguir la categoría activa, ocultar entradas leídas
y ordenar por última lectura, título, fuente, capítulo o tiempo de lectura.
El diálogo de visibilidad oculta fuentes seleccionadas y admite presets con nombre.

## Seguir una categoría de biblioteca

Activa **Seguir la categoría de biblioteca** en los filtros. Un chip muestra la
restricción; púlsalo para desactivarla. El filtro excluye entradas fuera de la
biblioteca. Predeterminada corresponde a entradas sin categoría asignada.

El modo sin agrupación, la ausencia de categoría o una categoría borrada desactivan
la restricción en lugar de mostrar una lista vacía sin explicación. Se combina con
búsqueda y otros filtros. `scopeToLibraryCategory()` se incluye en copias;
`active_category_id` es estado local del dispositivo y usa `-1` para ninguna categoría.

## Borrar historial

El diálogo del menú ofrece **Todo** o **Solo las entradas mostradas**. Todo elimina
todas las filas del historial. La segunda opción realiza un borrado lógico para
los ID de manga visibles respetando filtros y búsqueda. Afecta a esos mangas, no
solo a un capítulo mostrado. Con una categoría activa se preselecciona esta opción.
La acción existente de la barra sigue entrando en modo selección.

## Filas, estadísticas y la insignia de novedades (R4.4)

- Una fila dice "Cap. 334 · 22:36" (`MKMR.history_chapter_time`; antes "Caps. 334-22:36") y el
  punto de no leído se lee "Sin terminar". La hoja de filtros dice "Títulos sin terminar" y
  "Capítulo sin terminar" (antes en inglés), y "Fuera de la biblioteca"
  (`MKMR.history_filter_outside_library`) en lugar de "Non-library entries", que solo existía en
  inglés. Una lista vacía usa el estado vacío común (R4.2).
- **Estadísticas.** "Empezados" cuenta un título en cuanto se abrió algún capítulo
  (`StatsCounts.isStarted`: un capítulo leído o una entrada de historial), no solo cuando uno se
  marcó como leído. La tarjeta Títulos muestra "Con descargas" (títulos con al menos un capítulo
  descargado) donde mostraba la fuente local, que ahora va en su propia fila solo si hay títulos
  locales. Cada tarjeta termina con una línea que dice qué cuentan sus cifras; "Descargados" cuenta
  todos los capítulos del dispositivo, también los de títulos fuera de la biblioteca.
- **Insignia de novedades.** La primera sincronización de un título (no tenía capítulos antes de
  la actualización) ya no suma todo su catálogo a la insignia de capítulos nuevos
  (`countsAsNewChapters` en `LibraryUpdateJob`). La lista de Novedades no cambia.
- **Insignia = "Hoy" (F-31).** La insignia ya no muestra el total acumulado del trabajo de
  actualización (`library_unseen_updates_count`, que se sigue escribiendo). `UpdatesBadgeCounter`
  ejecuta la misma consulta y los mismos filtros de la lista y cuenta las filas de "Hoy" obtenidas
  después de la última visita a Novedades (`miko_updates_last_seen_at`, al abrir y al cerrar la
  pestaña). Antes de la primera visita del día la insignia y "Hoy" dicen lo mismo; los días
  anteriores nunca cuentan.

## Tabletas (L19)

En una tableta horizontal las filas se detienen en 840 dp, centradas
(`ReadableFastScrollLazyColumn`, que suma `readableSideGutter` al relleno del contenido de la
lista). La lista conserva todo el ancho, así que el desplazamiento, el control de desplazamiento
rápido en el borde de la pantalla y la barra de selección funcionan como antes. Las pestañas de
Explorar Fuentes (vista de lista), Extensiones y Migrar hacen lo mismo, con su cuadro de búsqueda
y la cabecera de Migrar al mismo ancho; mira las notas de fuentes.

## Referencia técnica y límites

`LibraryScreenModel.updateActiveCategoryIndex` publica el ID de categoría.
`HistoryScreenModel` lo valida mediante la suscripción a categorías y pasa una
categoría opcional a `GetHistory` y a la consulta de `historyView.sq`. Es un filtro
de consulta, no otra tabla de historial. `HistorySorting.kt` contiene el orden;
`HistoryPreferences`, los ajustes.

La visibilidad usa `pref_history_hidden_sources`; Momentos tiene su propia selección.
Los presets con nombre se comparten mediante `miko_source_hide_presets`. No hay un
paginador de pestañas por fuente/estado de lectura. Comprueba cambios de categoría,
ID obsoletos, filtros combinados y alcance del borrado en un dispositivo al modificar estos flujos.
