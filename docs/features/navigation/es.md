# Navegación

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Elige un diseño en **Ajustes → Apariencia → Barra de navegación**. El mismo preset
controla la barra inferior del teléfono y la barra lateral de tablets.

**Barra o riel (F-33).** Además del diseño de tableta, toda ventana de al menos 600 dp de ancho
(un teléfono o una tableta dividida en horizontal) muestra el riel cuando "Interfaz de tableta"
está en Automático, siempre que todos los destinos quepan en su altura con el tamaño de letra
actual (`useNavigationRail`, `NavRailRule.kt`). "Nunca" conserva la barra. Solo la navegación sigue
esta regla; los diseños de dos paneles y las hojas siguen usando `isTabletUi()`.

| Preset | Nombre visible | Orden |
|---|---|---|
| `STANDARD` (predeterminado en instalaciones nuevas) | Estándar | Biblioteca, Novedades, Historial, Explorar, Más |
| `MIHON` | Clásica | Biblioteca, Novedades, Historial, Explorar, Momentos, Más |
| `KOTATSU` | Historial primero | Historial, Biblioteca, Explorar, Novedades, Momentos, Más |
| `COMPACT` | Compacta | Biblioteca, Explorar, Momentos, Más |
| `CUSTOM` (predeterminado anterior) | Personalizada | Orden MIHON, con Novedades e Historial opcionales |

Los nombres del enum son internos; el diálogo nombra los diseños por lo que hacen, no
por otras apps. Cada diseño es una fila de opción con el nombre en la primera línea y sus
pestañas en la segunda, separadas 8 dp (`NavPresetPreferenceWidget`); la fila de ajustes
muestra solo el nombre. `STANDARD` deja la barra en cinco destinos, el máximo de Material 3,
para que las etiquetas quepan con letra grande. Momentos pasa a la primera fila de
Más, a un toque.

Solo CUSTOM usa los interruptores heredados de Novedades/Historial. La primera
pestaña es el inicio y el destino de Atrás. Buscar en la biblioteca sigue abriendo
Biblioteca. Si un cambio oculta la pestaña seleccionada, Miko vuelve a la inicial.

Novedades/Historial siguen disponibles desde Más, notificaciones y accesos
directos. Si no están en la barra, se abren como pantallas independientes. Momentos
aparece antes de Más en todos los presets salvo `STANDARD`, donde es la primera fila
de Más. Su ID interno sigue siendo `NavTabId.FAVORITES`.

## Predeterminado en instalaciones nuevas y actualizaciones

`pref_bottom_nav_preset` tiene como valor predeterminado `DEFAULT_NAV_PRESET`
(`STANDARD`), que solo ven las instalaciones nuevas. `NavPresetLegacyDefaultMigration`
(versión 4, el primer versionCode después de 1.2.0) solo corre al actualizar: si la
preferencia nunca se guardó, escribe el valor antiguo `CUSTOM` para que la barra no
cambie. Un diseño que el usuario eligió nunca se reescribe. Las migraciones por versión
no corren en instalaciones nuevas ni cuando el versionCode no cambia, así que reinstalar
encima de 1.2.0 una compilación con el mismo versionCode muestra `STANDARD`.

## Etiqueta de Novedades

La pestaña, el título de su pantalla y su fila en Más usan
`MKMR.strings.label_updates_tab`: "Updates" en inglés, "Novedades" en español. La clave
heredada `label_recent_updates` ("Actualizaciones") sigue nombrando el canal de
notificaciones y el estado de Discord. La subpestaña Feed de
Explorar, su grupo de ajustes y sus diálogos usan `MKMR.strings.browse_feed_label`
("Feed" / "Portada") en lugar de `feed` de SY, cuyo texto en español también es
"Novedades". Los demás textos de la portada (estado vacío, diálogos, filas de ajustes,
ordenar, aviso de límite, pista de búsquedas guardadas) usan claves `browse_feed_*` de `MKMR`.

## Accesos directos y apariencia

El launcher tiene un acceso a Momentos después de Explorar. Selecciona `FavoritesTab`,
o abre `FavoritesScreen` si el diseño deja Momentos fuera de la barra. Los launchers limitados a cuatro accesos pueden ocultar este quinto.
Todas las etiquetas comparten un tamaño: el mayor, hasta labelLarge con la escala de
fuente del usuario, con el que todas caben (como mínimo 10 sp), para no cortar palabras
con letra grande. Llevan 2 dp de margen a cada
lado para no tocarse. Si con escala de fuente mayor que 1,15 una etiqueta sigue cortada,
solo el elemento seleccionado muestra la suya.
Momentos usa un icono estático. Desactivar la mascota en Apariencia no elimina notas.

## Referencia técnica

`NavPreset.kt` define los ID, presets y la función pura `resolveNavTabs()`.
`UiPreferences.bottomNavPreset()` guarda `pref_bottom_nav_preset` en las copias de
preferencias. `HomeScreen`, las filas alternativas de Más y `UpdatesTab`/`HistoryTab.isEnabled()`
deben usar el resolver, no leer interruptores por separado.
`NavPresetTest` comprueba pestañas obligatorias, unicidad, orden, el diseño `STANDARD`
de cinco pestañas y el predeterminado en instalación nueva y actualización. Los accesos están
en `app/shortcuts.xml`; `MainActivity` procesa `SHORTCUT_FAVORITES`.
