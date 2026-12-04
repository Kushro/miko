# Tema y colores

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Elige el esquema de colores en **Ajustes → Apariencia**. Las instalaciones nuevas empiezan en
**Original**, el rojo de Miko; **Dinámico** (colores del fondo de pantalla) está a un toque ahí
y en el primer paso de la bienvenida (titulado **Tema**, bajo la marca torii de Miko). Si instalaste Miko antes de este cambio y nunca elegiste
un esquema, sigues en **Dinámico**: no cambia nada sin que lo pidas.

## Qué significa cada color

El mismo significado lleva el mismo color en todas las pantallas:

| Rol de color | Para qué se usa |
|---|---|
| Primario (rojo Miko en Original) | La acción principal, la selección actual, el progreso |
| Error | Fallos y acciones destructivas; siempre con icono y causa, nunca solo el color |
| Éxito (verde) | Una página mejorada, una conexión que funciona, un servicio con sesión iniciada |
| Aviso (ámbar) | Trabajo en pausa o sin avance, una fuente no instalada, un filtro activo |
| Terciario | La insignia de descargados en las portadas, y nada más en una portada |

- En las portadas, las insignias de idioma y de fuente son neutras: el recuento de descargados
  es la única insignia teñida junto a la de no leídos.
- La etiqueta "+18" de una extensión va en gris: describe la extensión, no es un error.
- Tipos de fuente: LOCAL gris, INTEGRADA neutra con borde, INTEGRADA+ contenedor terciario,
  EXT contenedor secundario, EXT+ secundario, NO INSTALADA neutra con borde e icono de aviso
  ámbar. Ninguno usa el rojo de la marca ni el de los errores.

**Modo oscuro negro puro** (Apariencia › "Modo oscuro negro puro") solo oscurece los fondos; los
roles de arriba conservan sus colores del modo oscuro.

## Contraste

Los roles de texto alcanzan WCAG AA (4,5:1). Relaciones del esquema Original:

| Pareja | Claro | Oscuro | Negro puro |
|---|---|---|---|
| Éxito sobre el fondo | 6,10 | 10,95 | 12,40 |
| Aviso sobre el fondo | 6,15 | 10,97 | 12,42 |
| Aviso sobre barras (icono de filtro activo) | 5,54 | – | – |
| Texto sobre éxito / sobre aviso | 6,40 / 6,45 | 7,75 / 7,75 | – |
| Texto sobre el contenedor de éxito / aviso | 10,34 / 12,68 | 7,64 / 7,28 | – |
| Error sobre el fondo | – | 5,85 | 6,62 |
| Texto sobre error | – | 5,95 | – |
| Texto sobre el contenedor primario | – | 7,23 | – |
| Acción del snackbar ("Deshacer") | 7,72 | 5,05 | – |

Antes de este cambio, el verde de "Listo" daba 2,65:1 sobre el fondo claro y 2,15:1 sobre la
hoja de mejora, y el amarillo del filtro activo 1,55:1.

## Referencia técnica y limitaciones

- **Valores oscuros de Original.** `primaryContainer` `#7A2E28`, `inversePrimary` `#B3261E`,
  `error` `#FF5449`, `onError` `#2D0001` (`MikoPalette`, que usa `TachiyomiColorScheme`, y en
  paralelo `presentation-core/.../values-night/colors_tachiyomi.xml`). Antes `primary` y `error`
  eran los dos `#FFB4AB` y los dos contenedores `#93000A`. En claro, `primary #C62828` y
  `error #BA1A1A` siguen siendo parecidos; lo cubre la regla "un error nunca se distingue solo
  por el color".
- **Roles extendidos.** `MikoColors` (`presentation-core`, `tachiyomi.presentation.core.theme`)
  reúne `success`, `warning`, sus colores "on" y sus parejas de contenedor. Se leen con
  `MaterialTheme.mikoColors`. Los provee `ProvideMikoColors` (una isla `// MIKO` en
  `TachiyomiTheme.kt`, en el tema de la app y en el de portada): valores exactos en Original; en
  los demás esquemas, Monet, Personalizado y el tema de portada, el tono de cada color se acerca
  al primario del esquema (`Blend.harmonize`, como mucho 15°, misma luminosidad), y si el color
  teñido baja de 4,5:1 sobre la superficie del esquema, o una pareja de contenedor baja de
  4,5:1, se usa el valor de Original. Fuera del tema se usa el juego de Original para la
  superficie clara u oscura actual.
- `ColorScheme.active` (el tinte de filtro activo de `presentation-core`) devuelve ahora `warning`.
- `upscale-state-*`: la franja de mejora, el indicador, la marca del deslizador y la prueba del
  servidor usan `success` para "hecho" y `warning` para "sin avance".
- **Valor por defecto.** `UiPreferences.appTheme()` usa `DEFAULT_APP_THEME` (`AppTheme.DEFAULT`).
  Mientras `pref_app_theme` no tiene valor, `App.initializeMigrator` lo fija al arrancar con la
  función pura `appThemeToPinAtStart(lastVersionCode, themeIsSet)`: en el primer arranque de
  una instalación (`eh_last_version_code` es 0, la misma prueba de instalación nueva que usa el
  Migrator) escribe `DEFAULT`; en cualquier arranque posterior escribe `MONET`, el tema que esa
  instalación venía viendo. Una elección guardada nunca se reescribe. Sustituye a una migración
  de la versión 4, que no se ejecutaba mientras `versionCode` seguía en 3 (una compilación debug
  instalada sobre la 1.2.0 pasó a Original en la prueba en el teléfono).
- **Pruebas.** `MikoPaletteContrastTest` comprueba cada pareja de la tabla contra 4,5:1;
  `AppThemeDefaultsTest` comprueba la instalación nueva, la actualización y el caso de mismo
  `versionCode`.
- **Sin verificar.** Las relaciones están calculadas, no medidas en un dispositivo. Las otras
  22 paletas, Monet y el tema de portada solo los protege la vuelta atrás en tiempo de
  ejecución; no se comprobaron una por una.
- **Caché de esquemas (lote F).** El tema de portada y el tema personalizado calculan su esquema
  dinámico una vez por combinación de entradas en el proceso (`MikoColorSchemes`,
  `ColorSchemeCache`: semilla, oscuro, AMOLED y estilo; SPEC_2025, contraste 0). Cada página y
  cada vista de transición del lector compone su propio `TachiyomiTheme`, y recalcular el esquema
  en cada una costaba minutos de CPU del hilo principal en una tableta lenta (el ANR al girar). Un
  cambio en las entradas sigue dando su esquema al momento; el color de portada ya no se anima
  entre dos semillas.
