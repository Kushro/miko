# Migración

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

La migración mueve un título de una fuente a otra y copia lo que elijas: capítulos
leídos, categorías, seguimiento y el resto de opciones.

## Migrar un título

1. Abre **Migrar** desde un título, o selecciona varios títulos en la biblioteca.
2. Elige las fuentes de destino. El selector empieza con las fuentes que guardaste la
   última vez. La primera vez empieza con el preset de fuentes activo, o con tus
   fuentes ancladas, o sin ninguna. Nunca preselecciona todas las fuentes.
   **Deseleccionar todo** vacía la selección, y la barra indica cuántas fuentes hay
   elegidas.
3. En la hoja de opciones, **Qué se copia** muestra los chips de datos. **Después de
   migrar** contiene el interruptor que borra las descargas del título actual. Viene
   apagado porque esas descargas pueden ser la única copia si la fuente antigua ya no
   existe.
4. En la lista de migración, usa la flecha atrás o el gesto atrás del sistema para
   salir. Solo se pregunta "¿Parar la migración?" mientras hay una búsqueda en curso o
   una coincidencia pendiente de migrar.
5. **Buscar manualmente** abre una búsqueda con el encabezado "Elige el título de
   destino", que nombra el título que vas a sustituir. **Reintentar fallidas (N)**
   vuelve a consultar las fuentes que fallaron.

**Usar búsqueda inteligente** (solo con un título) elige sola la mejor coincidencia.
Si está desactivada, eliges tú entre todos los resultados.

## Referencia técnica

- `isInitiallySelectedForMigration` (`MigrationSourceDefaults.kt`) decide la primera
  selección. Un `migration_sources` no vacío siempre gana. El preset activo sale de
  `active_source_preset` y `sources_tab_source_categories`.
- `hasPendingMigrationWork` (`MigrationExitRule.kt`) decide si salir de la lista pide
  confirmación (hay algún `SearchResult.Searching` o `Success`).
- El valor por defecto de `migration_flags` excluye `REMOVE_DOWNLOAD`. Solo afecta a
  quien nunca cambió las opciones.
- Los cambios en `mihon/feature/migration/**` son islas `// MIKO` sobre código de Mihon.
- Pruebas: `app/src/test/java/mihon/feature/migration/`.

## Limitaciones

Las variantes del mismo sitio ("MangaDex" en cinco idiomas) comparten una fila en el selector, con
un selector «+4» que cambia el idioma de la fila (F-25, lote E); un idioma ya seleccionado conserva
su propia fila y «Seleccionar todo» selecciona los idiomas que se ven.
