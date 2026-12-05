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
| `MIHON` | Legado | Biblioteca, Novedades, Historial, Explorar, Momentos, Más |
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

## Estilos de navegación

El preset decide qué pestañas tienes; **Ajustes → Apariencia → Botones y navegación →
Navegación** decide cómo se dibujan. Todos los estilos usan los destinos, el orden y las insignias
del preset (contador de Novedades, actualizaciones de extensiones), funcionan en teléfono y en
ventanas anchas, y se ocultan en el lector (otra actividad), en modo selección y con el teclado
abierto. El diálogo muestra un boceto vivo de cada estilo con tus opciones; las opciones del estilo
elegido aparecen bajo la fila.

| Estilo | Qué hace | Opciones |
|---|---|---|
| `CLASSIC` · Clásica | Exactamente la navegación anterior: barra inferior en el teléfono, riel en ventanas anchas (regla de arriba) | ninguna |
| `EDGE_TAB` · Pestaña en el borde (2A) | Una pestaña en el borde (zona táctil de 48 × 96 dp) abre el riel expandido como capa modal; Atrás o un toque fuera lo cierra | Lado; mantén pulsada la pestaña y arrástrala por el borde (se recuerda por orientación); "Animación de la pestaña": un empujón tres veces por visita, hasta abrirla 5 veces |
| `COLLAPSIBLE_RAIL` · Riel plegable (2B) | Riel de 56 dp solo con iconos y un botón de menú que abre el mismo riel modal con etiquetas; etiqueta emergente al mantener pulsado | "Mostrar etiquetas en el riel" (80 dp) |
| `FLOATING_TOOLBAR` · Barra flotante (2C) | Barra flotante con todos los destinos y el actual con nombre; se encoge a una píldora al desplazar hacia abajo y vuelve al subir o al tocarla | Izquierda / Centro / Derecha; "Encoger al desplazar" |
| `SHORT_BAR` · Barra corta (2D) | Barra de 64 dp; icono junto al nombre en ventanas de 600 dp o más, encima en el teléfono; se oculta al desplazar hacia abajo | "Ocultar al desplazar" |
| `FAB_MENU` · Botón de sección (2E) | Un botón redondo de 56 dp solo con un icono; late una vez la primera vez que aparece; abre un menú escalonado de destinos | Centro / Inferior izquierda / Inferior derecha / Libre; "Icono del botón": Miko / Paraguas / Sección actual |

**Icono del botón (2E).** `pref_nav_fab_icon` (`NavFabIcon`, por defecto `MIKO`) elige qué muestra
el botón contraído: el torii de Miko (`R.drawable.ic_komikku`, un único trazado relleno teñido con
el color de contenido del botón y dibujado al doble del tamaño del glifo, porque el vector del
lanzador deja margen al torii para la zona segura del icono adaptable), el paraguas de Material
(`Icons.Filled.Umbrella` de material-icons-extended) o el icono de la sección actual. El botón ya no
muestra el nombre de la sección; TalkBack sigue leyéndolo ("Navegación, Biblioteca. Contraído").
Con el torii o el paraguas el número de la insignia de la sección actual no tiene dónde ir, así que
también enciende el punto de insignia (`showsFabBadgeDot`). El boceto del estilo en el diálogo de
Navegación dibuja el icono elegido. La primera vez que el botón aparece en la pantalla principal su
icono crece una vez y vuelve con un rebote, la pista de que abre algo; sustituye a los antiguos
puntos que ondeaban y se omite con "Quitar animaciones".

**Pestaña en reposo (2A). Solo asoma una franja de 12 dp, más estrecha que el margen inicial de
16 dp de las filas, así que nunca queda sobre sus iconos; crece hasta la pestaña de 24 dp del anexo,
con su flecha, al tocarla, arrastrarla o durante el empujón, y se queda en 24 dp con TalkBack activo
(`edgeTabWidthDp`).

**Posición libre (2E).** Mantén pulsado el botón y arrástralo. Solo se mueve dentro de la franja
inferior (`freeFabArea`): la mitad inferior de la ventana, nunca más arriba que la barra superior
más una fila de pestañas (64 + 48 dp), dentro de los márgenes seguros y de gestos del sistema, así
que no puede tapar controles como las pestañas o el buscador de Explorar. Al soltarlo se ajusta a
la más cercana de cinco zonas: las esquinas inferiores, el centro inferior y el centro de cada
borde lateral dentro de la franja (`NavFabZone`). La zona se guarda por orientación como fracciones
de la franja (`pref_nav_fab_free_portrait` / `_landscape`, "x,y"), así que sobrevive a la rotación
y a otros tamaños de pantalla. Los valores que 1.4.0 guardó arriba se corrigen al leerlos
(`NavFabZone.clamp`): una esquina superior pasa al centro de su lado y el centro superior al centro
inferior. El menú se abre hacia arriba (`FloatingActionButtonMenu` de Material 3) y puede subir
hasta la barra superior sobre su velo; nunca sale de la pantalla. TalkBack ofrece "Mover al otro
lado".
Cuando una pestaña muestra su propio botón flotante en el mismo lado, el botón pasa a la otra
esquina inferior (`avoidOwnFab`, alimentado por el `Scaffold` de las pestañas).

**Las listas nunca quedan tapadas.** Los estilos flotantes (2C, y 2E en el borde inferior) dan a los
`Scaffold` de las pestañas un margen inferior extra (`LocalFloatingNavBottomInset`: 96 dp y 88 dp)
en cualquier orientación, así que listas, botones flotantes y snackbars terminan por encima; una
lista corta que no se desplaza termina igualmente sobre la barra, y una larga deja pasar su última
fila. Todos los destinos principales pasan ese margen a su lista (páginas de Biblioteca, Novedades,
Historial, Explorar mediante `TabbedScreen`, Más). 2B y 2D ocupan su sitio en el diseño.

**Insignias.** Cada elemento muestra su insignia como la barra clásica (`rememberNavBadge`). Donde
solo se ve el destino actual (el botón 2E contraído, la píldora 2C encogida) un punto pequeño avisa
de que otro destino tiene una, y TalkBack la lee tras el nombre ("Navegación, Biblioteca.
Novedades, 3 capítulos nuevos", `navSummaryDescription`).

**Oculta.** Todos los estilos se ocultan en el lector (otra actividad), en modo selección (las
pestañas llaman a `HomeScreen.showBottomNav(false)`, lo que cubre también el botón Añadir del
catálogo en la pestaña Feed; el catálogo es una pantalla apilada sin navegación) y con el teclado
abierto; un riel modal de 2A/2B abierto se cierra a la vez.

**Accesibilidad y movimiento.** Todo objetivo mide al menos 48 dp. 2C y 2D nunca se encogen con
TalkBack activo. Con "Quitar animaciones" no hay empujón ni latido del 2E, y lo demás corta. La pestaña del
borde dice "Abrir navegación. Estás en Biblioteca" y tiene las acciones "Subir/Bajar"; solo su zona
táctil se excluye de los gestos del sistema, y se abre con un toque, así que el gesto Atrás se
conserva.

**Valores iniciales.** Las instalaciones nuevas empiezan con `FAB_MENU` en el centro.
`NavStyleLegacyDefaultMigration` (versión 5, el primer versionCode tras 1.3.0) escribe `CLASSIC` en
las actualizaciones que nunca eligieron estilo; la versión publicada debe subir `versionCode` a 5 o
más para que se ejecute.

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
Estilos de navegación: `NavStyle.kt` (enums, `navStyleToPinOnUpgrade`), `NavStylePreferences`,
`ui/home/nav/` (`MikoNavHost.kt` conecta las tres llamadas de `HomeScreen`; un archivo por estilo;
`NavGeometry.kt` es la parte pura: zonas, colocación, dirección del menú, ocultar al desplazar), la
isla de `Scaffold` y `FloatingNavInsets.kt` en `presentation-core`, y
`settings/screen/appearance/ButtonsNavigationGroup.kt`. Pruebas: `NavGeometryTest`,
`NavStyleLegacyDefaultMigrationTest`.
