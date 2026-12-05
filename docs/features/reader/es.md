# Lectura y mejora de imágenes

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Miko ofrece visores configurables, direcciones de lectura, páginas dobles y desplazamiento
automático. La mejora de imagen funciona en el dispositivo o en un servidor auxiliar;
**Ajustes › Mejora de imagen** reúne sus ajustes, la prueba del servidor, la caché y el historial.
Los indicadores de la barra muestran descargas y mejoras. Las prioridades de grupos
de traducción eligen una versión de cada capítulo conservando el progreso de duplicados ocultos.

## Configurar la mejora de imagen

Abre **Ajustes › Mejora de imagen** (su fila dice el modo y, si usas un servidor, su dirección).
Las secciones mantienen su orden; lo que añade un modo aparece debajo del control de modo:

1. **Estado**: siempre visible. Un icono, una palabra y una línea: "Conectado" con el modelo y
   el tiempo de respuesta, "Sin conexión" o "Error del servidor" con el motivo, "Sin servidor",
   "Probando…", "En el dispositivo" o "Mejora desactivada". El enlace **Historial** de la derecha
   abre el historial; mientras se mejora un capítulo o una descarga, la tarjeta añade sus cifras
   y **Ver progreso**.
2. **Modo**: Desactivada, En el dispositivo o En un servidor, con lo que cuesta debajo. Sin
   Vulkan, "En el dispositivo" aparece deshabilitado y la pantalla dice por qué (salvo que ya lo
   uses).
3. **Servidor** (modo servidor): **Dirección** y **Puerto**, y después **Guardar y probar**. Nada
   se guarda mientras escribes. Una dirección vacía, con espacios o no válida, o un puerto fuera
   de 1–65535, se explica bajo el campo y no se guarda. Si pegas `http://192.168.1.20:8282/` se
   rellenan los dos campos ("Dirección y puerto separados."); un `192.168.1.20:8282` escrito a
   mano se separa al salir del campo o con **Guardar y probar**, nunca mientras escribes, y un
   puerto escrito solo se sustituye por uno con cifras. Un servidor que no responde nunca
   marca un campo como erróneo: la fila de resultado bajo el botón dice qué pasó, con icono y
   texto: "Conectado · modelo · 935 ms", "Nadie responde en 192.168.1.20:8283… El puerto habitual
   es 8282.", "192.168.1.20:8283 no contestó a tiempo. Comprueba la dirección y el puerto… El
   puerto habitual es 8282." (es lo que da un cortafuegos que descarta el puerto), "Hay un servicio en esa dirección, pero no es
   un servidor de mejora de imagen.", "El servidor respondió con un error (500)…". **Detalles**
   muestra el mensaje técnico.
4. **Cómo se envían las páginas** (modo servidor): qué se envía (la imagen o el enlace) y cómo
   (una a una o en lotes).
5. **En este dispositivo** (modo en el dispositivo): modelo, reducción de ruido, escala, uso de
   GPU (la recomendada para este dispositivo va marcada) y tamaño máximo.
6. **Mientras lees**: el indicador de progreso (Desactivado, Compacto o Detallado en un control
   conectado; su esquina en una lista de cuatro, junto a una vista previa de una página con el
   indicador en esa esquina y con la opacidad elegida; después la opacidad), la **Franja de
   mejora en la barra de páginas** y **Páginas por adelantado** con su número (se edita en
   Ajustes › Lector).
7. **Al descargar**: "Mejorar solo al descargar" y lo que cambia.
8. **Almacenamiento**: tamaño de la caché, su límite (una lista) y **Vaciar caché**, que dice
   cuántos archivos y megabytes se borran.
9. **Historial** y **Diagnóstico** (plegado): los totales de 30 días, el tiempo activo, las
   solicitudes y el modelo del servidor, y una mejora de prueba.

La primera vez que tocas el botón de mejora del lector, una hoja explica los dos modos con su
coste; la línea de "En el dispositivo" añade lo que sugiere este dispositivo ("Recomendado en este
dispositivo: rendimiento Equilibrado.", un aviso de poca memoria o de calor) o por qué no se puede
usar. Una línea informativa dice "Mientras se mejora verás un indicador con el progreso. La página
original se muestra primero." Nada se activa hasta que eliges un modo y tocas **Configurar**, que
activa ese modo y abre Ajustes › Mejora de imagen sobre el lector (atrás vuelve a la página), donde
se escribe y se prueba el servidor; **Ahora no** no cambia nada. Aparece una sola vez, y nunca a quien ya
había activado o desactivado la mejora.

## Ver el progreso de la mejora mientras lees

Con un modo de mejora activo, un pequeño indicador aparece en una esquina del lector. Cuenta
sobre todas las páginas del capítulo ("12/40"), así que el total no cambia mientras lees.

| Indicador | Qué significa |
|---|---|
| **En cola** | Hay páginas esperando; todavía no ha empezado nada. |
| **12/40** con anillo | Páginas mejoradas hasta ahora. Una insignia roja con un número indica cuántas fallaron mientras otras siguen en curso. Cuando todas las páginas cargadas están mejoradas y las siguientes aún no han cargado, dice "12 de 40 mejoradas · Esperando a que carguen las páginas siguientes", sin tiempo restante: las páginas se mejoran a medida que el lector las carga (el ajuste de precarga de páginas marca hasta dónde). |
| **Listo** | Todas las páginas están mejoradas u omitidas. Se oculta a los 4 segundos aprox. Las páginas omitidas (demasiado grandes) se cuentan aparte y nunca como mejoradas. Un capítulo que abriste en una página guardada queda listo cuando lo están todas las páginas desde ahí: las anteriores salen como "sin pedir" (ni con error ni esperando) y tienen su propio chip en **Progreso de mejora**. Si vuelves a leerlas, se mejoran como siempre. |
| **3 con error** | Ya no queda trabajo y algunas páginas fallaron. Se queda hasta que lo tocas. |
| **Sin conexión** | El servidor rechazó la conexión o no respondió a tiempo. Se queda hasta que vuelva a responder. |
| **Configura el servidor** | El modo servidor está activo pero no hay dirección. Tócalo para abrir el ajuste. |
| **Sin avance** | Hay páginas en cola o mejorándose, pero no pasa nada desde hace un rato (30 s como mínimo; más con estrategias por lotes): lo que corre no responde. Las páginas que aún no han cargado se esperan sin contar como atascadas, y las anteriores a donde abriste el capítulo no se esperan. |
| **En pausa** | La mejora en el dispositivo se detuvo un momento para que la lectura siga fluida: el lector tardaba en responder a tu dedo, o el teléfono está muy caliente. Se reanuda sola tras unos segundos sin tirones. En modo servidor nunca se pausa por esto: el trabajo lo hace el servidor. |

Toca el indicador para abrir **Progreso de mejora** (más abajo), con las páginas que
necesitan atención y la causa de cada fallo. En **Ajustes › Mejora de imagen › Mientras lees** eliges **Compacto**
(una píldora), **Detallado** (dos líneas y una barra, por encima del número de página) o
**Desactivado**, además de la esquina y la opacidad. El indicador se oculta mientras el menú
del lector está abierto. Los lectores de pantalla oyen el estado completo al enfocar el
indicador, y un aviso corto solo cuando el estado cambia.

Tras actualizar, la elección del overlay anterior se traslada una sola vez: el panel detallado
pasa a **Detallado**; la barra, el contador, el anillo y "Desactivado" pasan a **Compacto**.
Para apagarlo otra vez, elige **Desactivado** en **Mientras lees**.

## Franja de mejora y "Progreso de mejora"

Con el menú del lector abierto, el indicador flotante se oculta y su texto pasa a una fila de
una línea encima de la barra de páginas ("Mejorando · 12 de 40 · falta 1 min 30 s aprox.").
Bajo la pista de la barra va la **franja de mejora**: un carril con el estado de cada página del
capítulo, que se distingue por la forma además del color.

| En la franja | Significado |
|---|---|
| Relleno verde | Mejorada |
| Relleno en el color de acento | Mejorándose ahora |
| Línea fina | En cola |
| Rojo, con un punto debajo | Con error |
| Discontinuo | Omitida (demasiado grande) |
| Carril vacío | Sin empezar |
| Carril discontinuo | Modo servidor sin servidor configurado |
| Carril atenuado con una nube tachada | No hay conexión con el servidor |

La marca de descarga sigue sobre la pista, así que las dos se leen a la vez. **Ajustes del
lector › General › Marcador de descarga en la barra de páginas** sigue encendiendo o apagando la
marca de descarga, y **Mejora › Marca de mejora en la barra de páginas** enciende o apaga ahora
la franja. Con el tamaño de pantalla del sistema en grande o más, el carril mide 6 dp en lugar
de 4 dp. TalkBack lee la barra como "Página 2 de 40. 12 páginas mejoradas, 3 en cola, 1 con
error".

Toca la fila de estado o el indicador flotante para abrir **Progreso de mejora**. Tiene dos
pestañas:

- **En curso** (maqueta 09): el título del capítulo y su línea de estado; la franja a todo el
  ancho con una marca cada 10 páginas y los números 1, 10, 20… debajo; los chips **Mejoradas**,
  **En cola**, **Error** y **Omitidas**, que son la leyenda de la franja y filtran la lista de
  abajo (con letra grande pasan a una segunda línea). Por defecto la lista, con el encabezado
  **Necesitan atención**, muestra solo las páginas con error (icono de error) u omitidas (icono
  de bloqueo), cada una con su causa y **Reintentar**. Después, **Pausar** / **Reanudar**,
  **Reintentar N fallidas** cuando hay fallos y, en **Más** (⋮), **Volver a mejorar el
  capítulo**, que pregunta antes y dice cuántas páginas va a rehacer. Un pie dice dónde se hace,
  con qué y a qué ritmo ("En un servidor · Real-ESRGAN Anime · 3,2 s por página") con
  **Configurar**. Una página que el límite de texturas del dispositivo recortó dice "Escala
  efectiva 1,02×, limitada por el dispositivo".
- **Historial** (maqueta 10): los capítulos recientes agrupados por día (**Hoy**, **Ayer** y
  luego la fecha), cada uno con un icono de estado (hecho, con error, sin servidor, en curso, sin
  terminar), "16 de 16 · 51 s · Al descargar" (o "En el lector", "2 con error · 1 omitida", "Sin
  conexión con el servidor"), una barra fina y la hora, o **Reintentar** en una fila con error o
  sin servidor (en el lector, para el capítulo abierto; desde Ajustes abre el capítulo). Toca
  una fila para ver su detalle: modelo o servidor, páginas omitidas, el último error y, cuando
  se registran, los datos enviados y recibidos. Debajo, **Resumen** ("66 páginas mejoradas en un
  servidor · 4,2 s por página de media") y "Se guardan los últimos 100 capítulos durante 30 días."

Las mismas dos pestañas se abren a pantalla completa desde **Ajustes › Mejora de imagen › Ver historial**, donde "En curso" lista todos los trabajos activos. Las estadísticas de esa
pantalla son totales del historial (últimos 30 días, hasta 100 capítulos), así que siempre
coinciden con él. Los ajustes del lector ya no tienen una quinta pestaña "Progreso del
capítulo".

## Opciones del lector mientras lees

Toca el centro de la página y luego **Ajustes** (el engranaje) para abrir la hoja rápida del
lector. Tiene una sola altura que nunca cambia (el 60 % de la pantalla; toda la altura con el
teléfono en horizontal, y la página se sigue viendo a los lados) y tres pestañas que no se
mueven:

| Pestaña | Qué contiene |
|---|---|
| **Lectura** | Bajo el encabezado **Modo y rotación**, **Esta serie** / **Todas las series** decide adónde van el tipo, la dirección y la rotación: solo este título o el predeterminado de todos. **Páginas** / **Tira** y después la **dirección** (→ ← ↓) para páginas o **Con separación entre páginas** para la tira. Una línea dice cuál es el predeterminado ("Automático: tira vertical." cuando lo eligió el modo webtoon automático) y termina con **Usar el predeterminado** (marcado mientras la serie lo usa). **Rotación ›** abre la lista de orientaciones. Debajo, bajo el nombre del modo con **Todas las series** a la derecha, las cinco opciones del modo en uso (los interruptores son switches) (zonas de toque, escala, recortar bordes, página doble y zoom en horizontal para páginas; zonas de toque, margen lateral, recortar bordes, zoom con doble toque y ancho para la tira) y, tras un separador, **Todos los ajustes del lector ›**. Iconos de las pestañas: libro, brillo, imagen. |
| **Pantalla** | Color de fondo, brillo personalizado, filtro de color (sus deslizadores se abren dentro de la hoja sin que salte, y la página no se oscurece para que veas el resultado), escala de grises, colores invertidos, mantener la pantalla encendida y el número de página. Se aplican a todas las series. |
| **Mejora** | Maqueta 16: una tarjeta de estado con las palabras del indicador ("Mejorando · 12 de 40" / "2 con error · falta 1 min 30 s aprox.") y **Ver progreso** a la derecha (apagada: lo dice; servidor sin dirección: lo dice, con **Configurar**); **Modo** con tres botones conectados **Desactivada / Dispositivo / Servidor**; "Se aplica a todas las series."; **Volver a mejorar este capítulo** con "Repite las 40 páginas en el servidor" (o en el dispositivo; la confirmación dice cuántas páginas); un separador; **Mejora de imagen** ("Servidor, indicador, caché y diagnóstico") con cheurón. La dirección y el puerto del servidor solo están en la pantalla Mejora de imagen. |

Solo el asa de arriba cierra la hoja, tocándola o arrastrándola hacia abajo (TalkBack la lee
como "Cerrar las opciones del lector"); desplazarte dentro nunca la cierra. La
hoja vuelve a abrirse en la última pestaña que usaste mientras lees el capítulo. El indicador
de mejora sigue abriendo **Progreso de mejora** directamente, o la pestaña Mejora si el
servidor no está configurado.

**Todos los ajustes del lector** y **Configurar mejora de imagen** abren Ajustes encima del
lector; al volver sigues en la página.

La barra inferior muestra una etiqueta bajo cada botón siempre que cada uno tenga al menos
64 dp del ancho de la ventana (`readerBarShowsLabels`; en tablet siempre), y un aviso con el
nombre si no. Lote K (maqueta 07): las instalaciones que nunca cambiaron "Botones inferiores"
tienen Capítulos · Web · Mejora · Ajustes (`MIKO_READER_BUTTONS_DEFAULTS`), los iconos son
`onSurface` y el botón Mejora activo va en primary (icono y etiqueta). **Modo de lectura** y **Rotación** se aplican en cuanto tocas una
opción; ya no hay botón "Aplicar". Las dos marcan como elegido el modo o la rotación en uso
(si la serie usa el predeterminado, el del predeterminado), y **Restablecer vista** está siempre;
sale atenuado mientras la serie ya usa el predeterminado.

### Hojas del lector a un lado

El lector sigue **Ajustes › Apariencia › Menús y paneles**, como el resto de la app; no hay un
ajuste aparte para el lector. Con **Automática**, una tablet o un teléfono en horizontal (600 dp
de ancho o más) abre las hojas del lector a la derecha; **Izquierda** y **Derecha** también se
aplican con el teléfono en vertical, siempre que la ventana tenga al menos 336 dp de ancho.

- **Toda la altura:** la hoja rápida, **Progreso de mejora** y la lista de capítulos van del borde
  de arriba de la pantalla al de abajo, en una columna de 400 dp (menos en un teléfono, que
  siempre deja 56 dp de la página a la vista). Las alturas del 60 % y del 75 % y el tope de 500 dp
  de la lista de capítulos solo se aplican abajo. La lista de capítulos se sigue abriendo en el
  capítulo que lees.
- **Hojas cortas:** **Modo de lectura**, **Rotación**, las acciones de página (mantén pulsada una
  página) y la hoja de primera activación de la mejora de imagen conservan su altura y se colocan
  donde diga **Alineación de los paneles laterales** (centradas, si no la cambias).
- **Pestaña Pantalla:** la página no se oscurece y las barras del lector se ocultan, igual que
  abajo. A un lado, la página queda junto a la hoja y no debajo, así que ves el resultado entero
  del filtro de color mientras mueves los deslizadores.
- **Cerrar:** en la hoja rápida, el asa pasa a ser un botón de cerrar arriba; tocar la página que
  queda al lado o el botón atrás también la cierran. Arrastrar la hoja nunca cierra la hoja
  rápida, así que los deslizadores no corren peligro.

## Ajustes › Lector

Ajustes › Lector es una portada con **Modo de lectura predeterminado**, una fila por página con
un adelanto de lo que contiene, y un enlace a **Mejora de imagen** con su modo actual (su fila propia
está en la raíz de Ajustes):

| Página | Qué contiene |
|---|---|
| **Modo y orientación** | Animación del doble toque, aviso del modo de lectura, superposición de zonas de toque, rotación predeterminada, saltar capítulos leídos, filtrados o duplicados, transiciones entre capítulos, webtoon automático, conservar la posición de lectura |
| **Páginas** | Todo lo de la lectura por páginas, más el diseño de página doble, invertir páginas dobles y el margen central |
| **Tira vertical** | Todo lo de la tira y la tira con separación, más el desplazamiento automático suave |
| **Controles y gestos** | Zonas de toque más pequeñas, la barra de páginas (horizontal, vertical en horizontal, para zurdos), teclas de volumen, pulsación prolongada, carpeta por título y los botones de la barra inferior |
| **Pantalla** | Fondo, pantalla completa, zona recortada, mantener la pantalla encendida, número de página, destellos E-Ink y el grupo **Barra de páginas** (marca de descarga, franja de mejora) |
| **Carga y caché** | Páginas precargadas, hilos de descarga, tamaño de la caché, carga agresiva, reintento inmediato y modo de archivo |

Ninguna página pasa de 18 filas. Si una actualización añade una opción del lector que aún no
tiene página, aparece en la portada una fila **Otros ajustes** con ella, así que nada se pierde.

## Mejorar una portada

1. Añade el manga a la biblioteca y abre su portada a pantalla completa.
2. Elige **Mejorar** y selecciona el motor local o remoto.
3. Espera o cancela explícitamente. El resultado se guarda como portada personalizada y el
   diálogo del resultado ofrece **Conservar** o **Volver a la original**.

Una portada mejorada que sale de un solo color plano, o que no se puede decodificar, nunca se
guarda: el diálogo se cierra con "La portada mejorada salió en blanco, así que se queda la
original" (`EnhancedImageCheck.isBlank`, sobre el JPEG codificado decodificado a 1/8).

La opción remota permanece desactivada hasta que un servidor configurado confirme
que está listo. Los modelos locales vienen en el APK y usan los ajustes del lector:
modelo, escala, ruido y rendimiento. Se muestra progreso nativo cuando existe; en
caso contrario, un indicador de actividad. No hay selector de modelo por portada ni vista
previa; **Volver a la original** en el diálogo del resultado lo deshace.

## Administrar el almacenamiento de portadas

El visor muestra el tamaño cuando puede medirlo. **Volver a descargar** confirma
la eliminación de la portada personalizada/mejorada y del archivo de red en caché
antes de solicitar el original. **Recomprimir** genera WebP con pérdida a calidad 85
y lo conserva solo si es menor. Estas acciones se aplican a entradas de biblioteca
con fuentes de red, no a archivos locales. En pantallas estrechas se agrupan en el menú.

## Referencia técnica y limitaciones

`MangaCoverScreenModel` gestiona la mejora fuera del diálogo del manga para que el
progreso no reemplace al visor. Solicita bitmaps de software sin asignación por hardware
ni inserción en caché de memoria. No recicla bitmaps propiedad de Coil. Limita y codifica
los resultados, los guarda mediante `Manga.editCover` y actualiza `coverLastModified`.

**Portadas blancas (corregido tras la prueba en el teléfono de la 4a).** El paso nativo
(`waifu2x.cpp`) escribía el alfa de cada píxel como `alfa * 255`, pero el plano alfa bicúbico ya va
de 0 a 255: ~65025 se estrechaba a un byte y daba 1, así que cada píxel mejorado era casi
transparente. Codificado a JPEG, salía blanco entero. Ahora el alfa se limita como el RGB. El fallo
estaba desde el primer commit y lo comparten todas las rutas locales (páginas del lector,
descargas, portadas).

**Resultado local en blanco: archivos de modelo dañados (corregido tras la prueba final).** El
arreglo del alfa era necesario pero no bastaba: git había dañado todos los pesos NCNN incluidos
(`app/src/main/assets/*/*.bin`). `.gitattributes` dice `* text eol=lf`, así que el commit inicial
convirtió cada par de bytes CRLF dentro de los pesos en LF (cada archivo perdió de 1 a 8 bytes y
ya no quedaba ni un CRLF). Las redes dañadas cargan sin error y devuelven NaN en cada píxel, y
`std::min(255.f, NaN)` vale 255, así que el recorte nativo lo convertía en blanco entero. Desde el
primer commit, la mejora local nunca produjo una imagen real con ningún modelo.

- Los pesos se restauraron desde las versiones oficiales (nihui/realcugan-ncnn-vulkan 20220728,
  nihui/waifu2x-ncnn-vulkan 20250915, xinntao/Real-ESRGAN v0.2.5.0); cada archivo dañado es igual
  al oficial tras aplicar CRLF → LF. `*.bin` y `*.db` ahora son `binary` en `.gitattributes`, y
  `LocalModelAssetsTest` fija el SHA-256 de cada peso incluido.
  `realesrgan-models/v3-general/x4.bin` no tiene origen conocido ni quien lo use; queda igual.
- `Waifu2x.extractModelsToCache` conservaba cualquier archivo ya extraído, así que un teléfono
  seguía con las copias dañadas tras actualizar. Ahora vuelve a extraer cuando cambia el APK
  instalado (marca `.extracted-from-apk`: versionCode + `lastUpdateTime`) y escribe por un
  archivo temporal.
- El paso nativo rechaza la imagen si un tile trae NaN/Inf, si un tile falla o si la salida es
  menor que el contenido del tile, en vez de escribir blanco o dejar un hueco transparente.
  `Waifu2x.processBitmapHelper` trata «el nativo devolvió su entrada» como fallo (antes se
  guardaba en caché como página mejorada).
- La geometría de tiles está en `cpp/tile_geometry.h` y se prueba en el host con
  `app/src/test/cpp/tile_geometry_test.cpp` (Gradle no lo ejecuta; el comando está en el
  archivo). Medido con los modelos oficiales: Real-CUGAN SE/Pro/Nose y waifu2x upconv7 devuelven
  contenido × escala (relleno ya recortado, desplazamiento 0); Real-ESRGAN devuelve el tile con
  relleno × escala (desplazamiento relleno × escala); waifu2x cunet necesita contenido par para 2x
  (los tiles impares del borde perdían 2 px) y múltiplo de 4 con borde de 28 px para su modelo
  solo de ruido. Real-CUGAN y Nose devuelven el tamaño correcto con cualquier tile, pero píxeles
  basura si el contenido no es múltiplo de 2 (2x, 4x) o de 4 (3x), lo que afectaba la columna del
  borde de casi todas las imágenes (una portada de 883 px deja 115 px). Ahora esos tiles se
  redondean (`tile_align`). Real-CUGAN 4x devuelve un residuo y salía oscuro y ruidoso; ahora se
  le suma la entrada ampliada por vecino más cercano (`add_nearest_input`), como hace
  realcugan-ncnn-vulkan.
- `UpscaleModels.effectiveScale` es la única regla de la escala con que corre un modelo. La
  preferencia de escala es compartida: un 4 guardado para Real-CUGAN hacía que Waifu2x cargara su
  red 2x en un búfer 4x y que Pro buscara un archivo `up4x` que no existe.
- Lector, modo local: una página ya mayor que **Tamaño final** (1600 × 1600 por defecto) no se
  mejora (`LocalUpscaleSizing`, con tests). Eso omite todas las páginas de tira larga, que es el
  «0 de 16» de la prueba final; el decodificador ahora registra la omisión con los tamaños, y
  también un modelo que no carga o un fallo nativo, en vez de callar. La ruta de descargas no
  aplica esta regla (mejora y limita la salida); queda abierto si el recuadro debe aplicarse a
  las tiras.

Cancelar una operación remota detiene la corrutina. Una llamada nativa bloqueante
termina antes de reciclar el resultado cancelado. El motor nativo tiene un único
modelo/mutex; cambiarlo durante una mejora del lector puede interrumpir la mejora de
esa página. La recompresión usa un temporal y renombrado, comprobando el tamaño antes
del reemplazo. Las imágenes grandes pueden muestrearse para limitar memoria. Faltan
comprobaciones de estos recorridos en dispositivos.

### Almacén de progreso de la mejora (R2.1)

`UpscaleProgressStore` (`util/waifu2x/progress/`, singleton de Injekt) guarda un
`ChapterUpscaleProgress` por capítulo: un `PageState` por página (`NONE`, `QUEUED`, `WORKING`,
`DONE`, `SKIPPED`, `FAILED`), los fallos con su `FailCause`, una media móvil del tiempo por
página y el hash de configuración con que se calculó. Nada sondea el disco: la caché se lee una
vez al abrir el capítulo en el lector (`ReaderUpscaleProgress`) y otra tras cada invalidación.

- **Quién envía eventos.** `ImageEnhancer` (en cola, empezada, resultados de lote, cola
  vaciada), el decodificador de Coil (hecha, acierto de caché, omitida, fallida) y la ruta
  directa de los holders para la página visible (`UpscaleEvents.trackRemote`). El upscaler
  remoto sigue devolviendo `null` al fallar, pero anota la causa en un elemento de corrutina
  `UpscaleFailureCapture`, así que el decodificador informa `CONNECTION_REFUSED`, `TIMEOUT`,
  `SERVER_ERROR`, `WRONG_SERVICE` (HTTP 404/405), `NOT_CONFIGURED` o `DECODE` antes de caer a
  la imagen original. Un lote fallido marca todas sus páginas.
- **Estado del servidor.** Una conexión rechazada o agotada pone `ServerState.Offline(host)`;
  una página que el servidor mejora lo devuelve a `Ok`; sin dirección es `NotConfigured`.
- **Invalidación.** Cambiar modo, modelo, escala o servidor llama a `onConfigChanged`, y
  `ImageEnhancementCache.onInvalidated` avisa de `clear`, `clearChapterCache`,
  `clearForChapter` y `trimIfNeeded`; las páginas afectadas dejan de contar como hechas hasta la
  siguiente lectura de la caché.
- **Estrategia y reconstrucciones.** La estrategia remota no forma parte de la configuración:
  manda las mismas páginas al mismo servidor y escribe la misma caché, así que cambiarla solo
  mueve el ritmo (`onPacingChanged`, `UpscaleProgressReducer.paced`). Antes reconstruía la
  entrada desde cero: el decodificador da una página por hecha antes de escribirla, la lectura de
  la reconstrucción llegaba antes que el archivo y el reintento de la página se perdía porque su
  petición seguía pendiente, así que el recuento se quedaba en una menos ("12 de 18") y luego
  decía "Sin avance". Quedan dos protecciones para cualquier reconstrucción: `onChapterOpened`
  conserva una entrada con el mismo origen, hash de configuración y páginas
  (`UpscaleProgressReducer.reopen`), y `onPageSettled` sobre una página que ya no tenía estado
  (su resultado fue a una entrada que se reemplazó) vuelve a leer el disco, así que una página
  que terminó entretanto sigue contando.
- **Sin avance.** El temporizador del propio almacén marca una entrada como detenida cuando hay
  páginas en cola o en curso (`ChapterUpscaleProgress.hasActiveWork`) y no llega ningún evento
  en `max(30 s, 3 × ms por página × tamaño del lote)`, nunca por debajo de la espera de 120 s
  del holder con estrategias por lotes, y con la espera del holder (45 s / 120 s) mientras no
  hay media. Las páginas sin estado desde `focusPage` (`hasPendingAhead`) se siguen debiendo
  pero nunca se detienen: la precarga pone una página en cola cuando llega a
  `Page.State.Ready`, así que son páginas más allá de la ventana de precarga, esperando al
  lector. Antes contaban, y un capítulo abierto en la página 1 decía "Sin avance" unos 45 s
  después, cuando terminaban sus páginas cargadas (segunda prueba en el teléfono). Sin nada en
  cola ni en curso y con páginas debidas, el indicador es
  `IndicatorState.Processing(waiting = true)`: "12 de 16 mejoradas · Esperando a que carguen las
  páginas siguientes", sin tiempo restante ni "Trabajando". El lector informa su posición con
  `onFocusChanged`; moverla no es un evento, y quita un "sin avance" cuando no queda nada en
  cola ni en curso. Las páginas anteriores a `focusPage` nunca entran en la cola
  (`isFarBehind`), así que no cuentan como debidas y el tiempo restante (`owedPages`) las deja
  fuera. Las entradas de descarga solo se detienen con trabajo en cola o en curso.
- **Sin pedir.** Las páginas sin estado anteriores a `focusPage` son
  `ChapterUpscaleProgress.notRequested` (solo en entradas del lector). El indicador las cuenta
  como resueltas: sin errores y con el resto hechas u omitidas es `IndicatorState.Done(…,
  notRequested)`, y con errores y nada debido es un error. Un capítulo abierto en una página
  guardada y leído hasta el final se quedaba para siempre en "Mejorando · 13 de 18 · Trabajando"
  con el círculo girando. La franja las cuenta (`StripCounts.notRequested`), las filas llevan
  `UpscalePageRow.notRequested` y el chip `PageFilter.NOT_REQUESTED` de la hoja las lista; si el
  foco vuelve atrás, se vuelven a deber.
- **Seguir al capítulo.** `ReaderViewModel.onPageSelected` llama a `followEnhancementChapter`
  antes de poner nada en cola: la primera página que se selecciona de otro capítulo reinicia el
  mejorador con esa página como objetivo inicial y lleva la entrada del almacén (y con ella el
  indicador, la hoja y la fila del historial) a ese capítulo. Cubre abrir el lector en una
  página guardada, los botones de anterior y siguiente, la lista de capítulos y pasar una
  transición desplazándote. Un capítulo elegido en la lista de capítulos se abre como lo abre el
  lector: en su página guardada si no está leído (o con "conservar la posición de lectura"), y
  si no en la página 1 (`ChapterJump.startPage`, tomada al elegirlo, antes de que nada pueda
  escribir su progreso). En modo webtoon, `WebtoonViewer.prepareChapterJump` oculta la tira antes
  de cargar; cuando `setChapters` trae el capítulo elegido, va a esa página, selecciona solo esa
  página y muestra la tira (`finishChapterJump` cubre una carga fallida y elegir el capítulo ya
  abierto). El paginado se mueve tras la carga (`moveToRequestedPage`), como los botones. El
  recycler del webtoon conservaba su índice de desplazamiento sobre la nueva lista: al elegir el
  capítulo siguiente seguía mostrando la página del anterior, y al elegir uno no contiguo
  seleccionaba de paso páginas de un capítulo vecino, lo marcaba como leído y guardaba la página
  1 encima de la página guardada del capítulo elegido. No mover el visor venía heredado
  (`loadNewChapterFromDialog`). `followEnhancementChapter` antes corría solo desde `init` y
  `loadNewChapter`, cuando el visor ya
  había seleccionado la página (el reinicio tiraba lo que acababa de entrar en cola y ponía el
  objetivo en la página 0), y nunca con los botones ni el diálogo, que cargan por
  `loadAdjacent`. Además, `ImageEnhancer.enhance` abre su compuerta de objetivo inicial con
  cualquier petición de prioridad alta, y la precarga manda la primera página que pone en cola
  con prioridad alta, así que una página enfocada que no necesita nada no frena al resto.
- **Otra vez en cola al momento.** Tras una invalidación o un cambio de ajustes, el almacén
  vuelve a escanear el capítulo y después emite su id en `requeueRequests`; el lector repite su
  precarga desde la página actual. "Volver a mejorar el capítulo", **Limpiar caché** en el
  centro y cambiar de modelo o de servidor esperaban al siguiente cambio de página (minutos con
  el tiempo restante congelado). La precarga se salta las páginas que el almacén ya tiene
  hechas, omitidas o en curso (`UpscaleSchedule.shouldQueue`), así que un cambio de página ya
  no vuelve a mandar a la cola las páginas terminadas.
- **Reductores y proyecciones.** Todas las transiciones son funciones puras en
  `UpscaleProgressReducer` (con pruebas unitarias). Las superficies leen proyecciones con
  `distinctUntilChanged` de `UpscaleProjections.kt`: `activeIndicator()` (indicador del
  lector), `activeSummary()` (centro y hoja del lector), `activeRows()` (filas por página),
  `pageStates(chapterId)` (marca de la barra de páginas).
- **Ya no hay bucle de sondeo.** `ReaderViewModel` ya no consulta archivos de caché; las marcas
  de la barra de páginas siguen los flujos de estado de las páginas y el almacén mientras el
  menú está abierto. Se eliminaron las variantes A–D del overlay, `processingStatus`,
  `PreloadStatus` y los registros por página del enhancer.
- **Enganches para lo siguiente.** La franja (R2.2) lee `pageStates`/`activeRows`. La hoja de
  progreso y el historial (R2.4) usan `setPaused` y escriben la fila de historial antes de que
  `onChapterClosed` desaloje la entrada. La mejora al descargar (R2.5) abrirá entradas con
  `UpscaleOrigin.DOWNLOAD`; hasta entonces, los eventos de un capítulo sin entrada se descartan.
  Las comprobaciones del servidor (R2.6) informan con `onServerState`. La protección por
  bloqueo de entrada (R2.8) usa `PauseReason.INPUT_PROTECTION`.
- **Indicador.** `UpscaleIndicator` (`presentation/reader/`) se dibuja después de las barras,
  lee `ReaderPreferences.upscaleIndicator()` (`miko_upscale_indicator`: 0 desactivado, 1
  compacto, 2 detallado; posición y opacidad reutilizan las claves del overlay anterior) y tiene
  área táctil de 48 dp, rol de botón, descripción completa y región viva educada.
  `UpscaleIndicatorLegacyMigration` (versión 4) escribe la clave nueva una vez a partir de
  `pref_enhancement_overlay_type` cuando nunca se fijó.
- **Límites conocidos.** Las mitades de una página dividida comparten una casilla. Las páginas
  omitidas siguen alargando la marca antigua de la barra de páginas, que solo aparece cuando no
  hay franja.

### Franja, hoja de progreso e historial (R2.2, R2.4)

- **Franja.** `UpscaleStrip.kt` (`presentation/reader/`) dibuja `UpscaleStripState`, que
  construyen las funciones puras `toStripState`/`buildStripRuns` de `UpscaleStripModel.kt`: las
  páginas contiguas con el mismo estado forman un solo `StripRun`, así que un capítulo largo
  dibuja unas pocas formas y no una por página. `ChapterNavigator` la obtiene de
  `rememberActiveUpscaleStrip()` (la proyección `activeStrip()` del almacén, condicionada por
  `showUpscaleNotch()`) dentro de islas `// MIKO`: el carril va en la ranura de la pista del
  deslizador, desplazado 4 dp por debajo, de modo que el giro (barra vertical) y RTL se aplican
  como a las marcas; la marca de mejora solo se dibuja si no hay franja. La fila de estado
  (`UpscaleStatusRow`) solo la emite el navegador horizontal, dentro de la columna de la barra
  inferior; `ReaderActivity` aporta `LocalUpscaleProgressOpener` alrededor de las barras para
  que abra la hoja. Los colores son los tokens `upscale-state-*` (`upscaleStateColors()`);
  "hecha" usa verdes fijos (#2E6B3A claro, #8FD7A0 oscuro) porque Material 3 no tiene rol de
  éxito.
- **Hoja.** `UpscaleProgressSheet.kt` sustituye a `UpscalingProgressPage`. `MikoReaderSheet`
  (antes `ReaderSettingsDialog`) la muestra (un `AdaptiveSheet` del 75 % del alto de pantalla, alto completo por debajo de
  480 dp) cuando se abre en `READER_SETTINGS_UPSCALE_PROGRESS_TAB`; el diálogo queda con cuatro
  pestañas. Reintentar recarga el visor (`onRequestReload`): las páginas fallidas vuelven a
  procesarse y las terminadas salen de la caché. "Volver a mejorar el capítulo" llama a
  `forceReupscale`, que ahora borra el capítulo con el hash del modo en uso
  (`enhancementConfigHash`) y no siempre con el remoto. `UpscaleProgressScreen` aloja el mismo
  contenido desde el centro. Las listas de páginas son `LazyColumn` filtradas por las funciones
  puras `filterPageRows`/`PageFilter`.
- **Escala efectiva.** El decodificador informa `UpscaleEvents.limited(chapterId, page, scale)`
  cuando el límite de texturas recorta un resultado (C2-23); el almacén lo guarda en
  `ChapterUpscaleProgress.limitedScales` hasta que cambian los ajustes o la caché.
- **Tabla de historial.** `upscale_history` (migración `56.sqm`, mismo DDL en
  `upscale_history.sq`) guarda una fila por sesión de capítulo: ids de capítulo y manga,
  títulos, origen (0 lector, 1 descarga), modo, modelo (nombre del modelo local o `host:puerto`),
  recuentos de páginas, bytes, `started_at`, `updated_at`, `finished_at` (nulo mientras sigue
  abierta), `active_ms` y `last_error` (el nombre de un `FailCause`). Sin claves foráneas, para que las filas
  sobrevivan a sus capítulos. No entra en las copias de seguridad.
  `UpscaleHistoryRepository` / `UpscaleHistoryRepositoryImpl` siguen el patrón del diario de
  acciones.
- **Escritura.** `UpscaleHistoryRecorder` sigue la instantánea del almacén (se engancha cuando
  se crea el almacén, en `AppModule`). Una sesión empieza con la primera página en cola, en
  curso o con error, así que un capítulo que la caché ya tiene entero no escribe nada. Continúa
  la última fila del capítulo cuando tiene el mismo origen, modo y modelo y terminó hace menos
  de 30 minutos; si no, inserta otra. Los recuentos se guardan como mucho cada 2 s; la fila se
  cierra cuando se desaloja la entrada (lector cerrado o en otro capítulo, descarga terminada) o
  cambia su hash de configuración. Su `finished_at` es cuando se resolvió su última página
  (hecha, con error u omitida, `historySettledAt`), no cuando se cerró el lector, así que seguir
  leyendo con el capítulo ya mejorado no infla el tiempo por página del centro. Una fila
  continuada que no recibe ninguna página nueva conserva su final anterior. Al arrancar se
  cierran, en su `updated_at` (el último guardado, a menos de 2 s del último evento de página),
  las filas que dejó abiertas un proceso muerto, y después se poda a 100 filas y 30 días. El
  almacén, y con él esta limpieza, se crea al arrancar la app (`App.onCreate`), no cuando el
  lector o el centro lo necesitan por primera vez.
- **Duración.** `active_ms` suma los tramos en que la entrada tenía alguna página en cola o en
  curso (`HistoryActiveTime`); una fila continuada conserva su total anterior y no se le suma el
  hueco, y un tramo aún abierto al cerrar la sesión cuenta hasta su última página resuelta. La
  duración de la fila y el tiempo por página del centro salen de ahí
  (`UpscaleHistoryEntry.durationMs`, `UpscaleHistoryStats.avgMsPerPage`, sin las filas que no
  tienen tiempo activo). Una fila continuada tras 20 minutos de lectura duraba 20 minutos, y el
  centro decía 26 s por página en vez de 10–20 s.
- **Estadísticas.** `UpscaleHistoryStats.from(rows)` da los totales del centro; los contadores
  de sesión y "de siempre" ya no se muestran. `UpscaleStats` sigue alimentando las preferencias
  acumuladas, ahora con actualizaciones atómicas.
- **Tráfico (F-34).** `bytes_sent`/`bytes_received` son los bytes reales de las peticiones
  remotas: `RemoteUpscaler` cuenta el cuerpo enviado y la respuesta mientras la lee
  (`CountingSource`) y los informa con `reportUpscaleTraffic`, que los suma al capítulo que indica
  el `UpscaleTrafficTarget` de la corrutina que llama (lo ponen `UpscaleEvents.trackRemote`,
  `DownloadEnhancer` y el camino por lotes de `ImageEnhancer`; un lote cuenta para el capítulo de
  su primera página). El almacén los guarda en `ChapterUpscaleProgress.bytesSent/bytesReceived`;
  una fila del historial que continúa los suma a los que ya tenía. La mejora en el dispositivo no
  envía nada. El detalle de la fila los muestra cuando no son 0.
- **Límites conocidos.** **Pausar** en "Progreso de mejora" pone `PauseReason.USER` en el capítulo del lector
  (`ImageEnhancer.awaitNotPaused` lo espera); la pausa de protección nunca la sustituye ni la
  quita. Con la barra en un lateral, la fila de estado va sobre la barra inferior
  (`ReaderAppBars`, F-16).

### La lectura sigue fluida con la mejora activa (R2.8)

Lo que R0.17 no cubrió de C2-31 (propuesta 4.9). Las reglas puras están en
`util/waifu2x/schedule/` y tienen pruebas unitarias (`UpscaleScheduleTest`, `ProtectionPolicyTest`).

- **Trabajo fuera del hilo principal.** `WebtoonPageHolder.setImage` y `PagerPageHolder.setImage`
  corren en el hilo principal (`MainScope`). En modo servidor buscaban ahí en la caché, leían una
  página mejorada entera (varios MB) y copiaban dos veces el original; ahora todo eso va en
  `withIOContext`.
- **Sin subida dentro del fotograma.** La página mejorada llegaba a la vista como bitmap de
  software, y RenderThread la subía (hasta el límite de textura del dispositivo, unos 100 MB en
  una página de tira a 2x) dentro del fotograma que la dibujaba por primera vez, con el hilo
  principal esperando en `syncAndDrawFrame`: la pila del ANR de C2-31. Ahora
  `TachiyomiImageDecoder` convierte las páginas mejoradas (`enhanced` o `alreadyUpscaled`, que el
  cambio de `ReaderPageImageView.replaceWithEnhanced` ahora marca) en bitmaps de hardware en el
  hilo del decodificador, hasta `GLUtil.DEVICE_TEXTURE_LIMIT`
  (`UpscaleSchedule.enhancedMayUseHardware`). Si bajaste el **tamaño máximo para decodificar imágenes por hardware** (Avanzado)
  por debajo de su valor por defecto, se mantienen los bitmaps de software. Las peticiones de la
  propia cola piden `ARGB_8888`: nadie muestra ese bitmap, así que nunca se sube.
- **Por delante del lector.** La cola ordena el trabajo con `UpscaleSchedule.rank`: la página
  actual, luego todas las de delante en orden de lectura y por último las dos de justo detrás.
  Antes ordenaba solo por distancia, así que la página de detrás empataba con la de delante.
  `reprioritizeAround` cancela el trabajo en cola de las páginas que quedan a más de dos por
  detrás (`isFarBehind`); su casilla vuelve a sin estado.
- **Cada holder sigue su casilla.** `ImageEnhancer.awaitQueuedResult` lee la casilla de su página
  en el almacén de progreso (en memoria) en lugar de comprobar el archivo de caché cada 500 ms, y
  ya no se rinde tras 1,5 s de gracia. Solo la página enfocada manda su propia petición al
  servidor (`holderMayRequest`); `isFocusedTarget` ahora recibe el capítulo, para que la página 3
  del capítulo siguiente no se confunda con la 3 del actual. Antes, cada holder que la cola no
  había reclamado en 1,5 s mandaba una petición duplicada, también las páginas del capítulo
  siguiente, que se enlazan en cuanto la precarga las añade.
- **Pausa de protección.** `UpscaleFrameMonitor` (lo instala `ReaderActivity`) le pasa a
  `UpscaleProtection` la duración de cada fotograma (`FrameMetrics`, en su propio hilo) y, desde
  Android 10, el estado térmico. `ProtectionPolicy` pausa la cola con un fotograma de 500 ms o
  más, tres de 100 ms o más en 2 s, o calor severo en modo dispositivo, y solo mientras la mejora
  tiene trabajo pendiente. El desplazamiento por sí solo nunca pausa: en la tira la mejora no
  avanzaría nunca. Los fotogramas con una duración imposible (las líneas "Davey!
  duration=9223…ms" de R0.18) se ignoran. Se reanuda tras 5 s sin fotogramas malos; una pausa
  poco después de reanudar duplica ese tiempo, hasta 60 s. La página en pantalla sigue su propio
  camino, así que se mejora igual. La pausa se refleja en el almacén como
  `PauseReason.INPUT_PROTECTION` (indicador: "En pausa para no frenar la lectura") y nunca
  sustituye ni quita una pausa del usuario. Los fotogramas solo cuentan en modo dispositivo
  (`ProtectionPolicy.framesCount`): el trabajo de un servidor no frena los fotogramas del lector,
  y pausarlo por un deslizamiento lento frenaba las páginas siguientes mientras te desplazabas
  (la prueba de la fase 2 en el teléfono vio 1 página mejorada por tanda de 20 deslizamientos,
  frente a 4-5 antes de R2.8; esta pausa es una causa probable y el trabajo del servidor tirado
  en peticiones canceladas, la otra). La cola también espera mientras el capítulo que lees
  tiene `PauseReason.USER`, el gancho para una acción de pausa.
- **Cancelar no es fallar.** Una página que el lector deja atrás mientras su petición corre (se
  recicla el holder, la cola se reinicia o se libera) vuelve a no tener estado: no cuenta como
  fallida, no se marca en la franja y no se escribe en el historial. Las peticiones de una sola
  imagen (`/upscale`, `/upscale/url`) ahora se pueden cancelar como las de lotes, así que
  cancelar cierra la conexión y el servidor deja el trabajo que nadie va a leer; los holders, el
  decodificador, el escalador remoto y el bucle del mejorador relanzan la cancelación en vez de
  registrarla como error.
- **Sin conexión antes.** El tiempo de conexión de los clientes remotos es de 5 s (antes 10 s).
  Solo cubre el saludo TCP; las subidas y el trabajo del servidor tienen sus propios límites. Un
  servidor que no responde se informa sin conexión en menos de 10 s con la primera página.
- **Verificación.** Repite el guion de R0.18 (`r018-phone/run_build.sh`, modos 2 y 3) con una
  traza de Perfetto en cada repetición, no solo en la primera: el peor deslizamiento entre las
  repeticiones remotas, los tramos del hilo principal de más de 100 ms cerca de `Requesting to
  preload chapter`, y si `syncAndDrawFrame` sigue esperando a una subida de textura.

### Pantalla de mejora de imagen y prueba del servidor (R2.6)

- **Una pantalla.** A `UpscalingHubScreen` (solo de Miko, editada en su sitio) se llega desde una
  fila en la raíz de Ajustes (`SettingsMainScreen`, isla `// MIKO`; el subtítulo sale de
  `upscaleSettingsSummary()`, solo preferencias). La antigua primera fila de Ajustes › Lector ya
  no está (`SettingsReaderScreen`, isla `// MIKO`). La búsqueda de ajustes indexa sus secciones y
  controles (`UpscalingHubSections`, R3.4; ver [Ajustes](../settings/es.md)).
- **Validación.** `ServerAddress` (`util/waifu2x/UpscaleServerCheck.kt`, pura, con pruebas)
  separa las URL pegadas (`splitHostInput`; `applyHostEdit` decide cuándo: un pegado completo al
  momento, lo demás al salir del campo o al guardar, nunca mientras escribes; `insertedLength`
  distingue un pegado de una tecla) y comprueba
  la dirección (IPv4, nombre de equipo, IPv6 entre corchetes) y el puerto (1–65535).
  `UpscaleServerForm` (`presentation/reader/settings/`) guarda el texto escrito y escribe
  `pref_remote_upscaler_host` / `pref_remote_upscaler_port` solo desde **Guardar y probar** y solo
  si los dos son válidos. Las claves y sus valores no cambian; una dirección guardada que hoy no
  pasaría se conserva hasta que el usuario vuelva a guardar.
- **Prueba.** `RemoteUpscaler.testServer` llama a `/status` con el mismo tiempo de conexión de
  5 s y un límite de lectura de 10 s, y `ServerTestRules.classify` convierte la respuesta en
  `ServerTestResult`: `Connected(model, latencyMs)`, `NotReady` (`upscaler_ready` o
  `binaries_ready` en false) o `Failed(FailCause, httpCode)`; una respuesta que no es JSON, o un
  JSON sin ningún campo de servidor de mejora, es `WRONG_SERVICE`, y las excepciones pasan por
  `classifyUpscaleFailure`. El resultado se escribe en el almacén de progreso
  (`ServerTestRules.toServerState`), así que el indicador del lector coincide. `checkStatus` no
  cambia para sus otros usos. El modelo que se muestra es `model_display_name`, si no `model`.
- **Envío.** `RemoteStrategyChoice` traduce las dos preguntas al mismo entero de
  `pref_remote_upscale_strategy`.
- **Componentes compartidos.** `ConnectedChoiceRow` (elección única conectada de 48 dp, con una
  marca en la opción elegida; las etiquetas pasan a dos líneas y, si una no cabe sin cortar una
  palabra, `ChoiceRowFit` apila las opciones en filas de ancho completo) y `UpscaleServerSection` los usan la pantalla, la hoja de primera
  activación y la pestaña Mejora de la hoja del lector, cuyos campos de servidor se validan igual
  ahora (ya no queda el "!" rojo sin texto). `LocalUpscalerSettings` recibe `showPreload` y
  `recommendedPerformance`.

### Primera activación y límites del dispositivo (R2.7)

- `UpscaleDeviceCapabilities.read` comprueba Vulkan 1.0 (`FEATURE_VULKAN_HARDWARE_VERSION`),
  `isLowRamDevice`, `memoryClass` y si el estado térmico ya es grave (el umbral en el que pausa
  `UpscaleProtection`). `UpscaleDeviceRules` (pura, con pruebas) decide: la mejora en el
  dispositivo necesita Vulkan; el uso de GPU recomendado es Equilibrado, o Ahorro de batería en
  dispositivos con poca memoria (`isLowRamDevice` o una clase de memoria por debajo de 256 MB).
- **Los usuarios existentes conservan lo que tienen.** `applyFirstActivationDefaults` escribe el
  `pref_realcugan_performance_mode` recomendado solo si nunca se guardó **y** la mejora nunca se
  activó (`pref_enhancement_mode` y `pref_last_enhancement_mode` sin escribir). Lo llaman la hoja,
  el control de modo de la pantalla y el botón del lector.
- **Una sola vez.** `ReaderBottomBar` (isla `// MIKO` dentro del bloque KMK del botón) consulta
  `UpscaleDeviceRules.shouldShowFirstRun`: la nueva preferencia de estado
  `miko_upscale_first_run_shown` (`Preference.appStateKey`, por defecto false, fuera de las copias
  de seguridad) es false, la mejora nunca se activó ni desactivó y está apagada. La preferencia se
  escribe al abrir la hoja. F-01: la preferencia ya no decide; mientras la mejora está apagada y
  `pref_last_enhancement_mode` nunca se escribió, cada toque vuelve a abrir la hoja, también tras
  **Ahora no**, así que un toque nunca arranca la mejora en el dispositivo sin una elección.
  Apagarla desde el botón o desde la hoja rápida escribe esa preferencia
  (`UpscaleDeviceRules.rememberModeBeforeOff`), y el siguiente toque recupera el modo elegido. El botón es un
  `IconToggleButton`, así que anuncia si está activado o desactivado.

### Lista de capítulos sin runBlocking (R2.9)

`ReaderViewModel.chapterList` era un `lazy` con `runBlocking` dentro, calculado por el hilo que lo
leyera primero; `getChapters()` se llamaba desde composición (el diálogo de capítulos). Ahora lo
carga una vez `init()` en el despachador de IO (`loadChapterList()`, una función suspendida con el
mismo cuerpo, con `run` en lugar de `runBlocking`) en `chapterListState`; `chapterList` lee su
valor y `chapterListFlow` lo expone. Las lecturas síncronas siguen funcionando igual: `init()`
(`first { chapterId }`), `getChapters()` (el diálogo, ahora con `chapterListFlow` como clave en
`ReaderActivity`), `loadChapter()` (los vecinos), `loadNewChapterFromDialog()`,
`deleteChapterIfNeeded()` y `toggleBookmark()`. `unfilteredChapterList` (marcar anteriores como
leídos en E-Hentai y marcar duplicados, con un llamador en el hilo principal) pasa a ser una
función suspendida con la misma caché de una sola carga. Sin convertir: los dos `runBlocking` de
las referencias fusionadas en `init()`, que ya corren dentro de `withIOContext`.

### Hoja rápida, páginas de ajustes y la fila de ajuste (R3.1, R3.2, R3.5)

- **`SettingRow`** (`presentation-core/.../components/SettingRow.kt`) es la única fila para
  cualquier tipo de preferencia. `SettingRowControl` (`Switch`, `Checkbox`, `Radio`, `TriState`,
  `Slider`, `Navigation`, `Action`) decide el contrato de accesibilidad en
  `Modifier.settingRowSemantics`: la fila entera es un solo foco con el rol y el estado
  (`toggleable` / `selectable` / `triStateToggleable`, con `stateDescription` explícito para los
  filtros de tres estados y los valores de deslizador), el control de dentro es pasivo y la fila
  mide al menos 48 dp. Anatomía: hueco inicial, título, resumen, una línea con el motivo que solo
  sale si está deshabilitada, control final y un hueco inferior (el deslizador).
  `SettingRowStyle` lleva las medidas: `preferenceStyle` conserva los márgenes de 16 dp y el
  título de 16 sp de Ajustes, `sheetStyle` conserva los márgenes de 24 dp de las hojas con el
  control delante, y `style()` es la anatomía objetivo para superficies nuevas. Pasan por ella
  `BasePreferenceWidget` (así, todas las filas de Ajustes) y `BaseSettingsItem`, `TriStateItem`
  y `BaseSliderItem` de `SettingsItems.kt` (así, `CheckboxItem`, `RadioItem`, `SortItem`,
  `IconItem`, `SliderItem`). La fila de deslizador es la excepción a "la fila es el foco": el foco
  único es la caja del deslizador, con el título como nombre, el valor como estado y el rango, de
  al menos 48 dp, y los textos de la fila se ocultan a TalkBack (un deslizador enfocable conserva su propio
  nodo, así que una fila fusionada se leería dos veces y dejaría el deslizador sin nombre). La
  fila del filtro "Mis tags" de la biblioteca también pasa por `SettingRow`. Las filas de los diálogos de lista
  (`ListPreferenceWidget.DialogRow`) usan `settingRowSemantics` directamente y ahora anuncian el
  rol de opción.
- **Filas con deslizador** (`BaseSliderItem`, R4.8): un solo foco de al menos 48 dp que es un
  SeekBar con la etiqueta y el valor. El deslizador de Material3 no se puede fusionar en un padre
  con etiqueta: su nodo es una frontera de fusión propia (`progressSemantics` de foundation usa
  `mergeDescendants`), así que una caja fusionada solo daba un View con etiqueta junto a un SeekBar
  sin nombre (prueba en el teléfono de la 4a). Una caja que fusiona tampoco sirve: Compose mueve la
  descripción de un nodo que fusiona y tiene hijos a un hijo falso, así que la prueba final aún
  vio un SeekBar sin nombre sobre un View con etiqueta y no enfocable. Por eso la caja que rodea al
  deslizador usa `clearAndSetSemantics`: es una hoja (el deslizador de dentro, que sigue
  respondiendo al tacto, sale del árbol) y lleva ella misma la descripción, `stateDescription`,
  `progressBarRangeInfo` y `setProgress` (deslizar arriba/abajo con TalkBack y las teclas de
  volumen lo mueven; `sliderValueForProgress` ajusta el objetivo al rango). Además refleja el foco
  de teclado del deslizador (`focused`, `requestFocus`, con su fuente de interacción y un
  `FocusRequester`), así que es enfocable y las flechas siguen moviendo el deslizador. La descripción lleva el valor ("Títulos por fila, 4",
  `sliderDescription`) porque uiautomator en API 31 no muestra `stateDescription`.
- **Ajustes › Lector** son `ReaderSettingsCoverScreen` y `ReaderSettingsSubpageScreen(page)`
  (`presentation/more/settings/screen/reader/`). `SettingsReaderScreen.kt` no se edita:
  `ReaderSettingsPartition` aplana su `getPreferences()` y asigna cada ítem a una
  `ReaderSettingsPage` por clave de preferencia (`pageOfKey`). Los ítems sin clave (deslizadores)
  toman la página del ítem con clave más cercano de su grupo; las claves desconocidas van a
  `OTHERS`. Un grupo conserva su encabezado solo en la página que tiene la mayoría de sus filas.
  Las filas que solo estaban en la hoja antigua (`smoothAutoScroll`, `showDownloadNotch`) las
  añade su subpágina. La raíz de Ajustes apunta "Lector" a la portada con una isla en
  `SettingsMainScreen.kt`. La búsqueda de ajustes (R3.4) indexa la portada y
  cada subpágina mediante `readerSettingsSearchScreens`, así que un resultado del lector abre su
  subpágina y nunca la pantalla heredada plana ([Ajustes](../settings/es.md)). Las filas heredadas cuyas cadenas de KMR/SYMR
  no tienen español llevan etiquetas de Miko en las subpáginas mediante `readerRowLabelOverrides`
  (por clave de preferencia, en `ReaderSettingsScreens.kt`); la pantalla plana conserva el texto
  de upstream. `ReaderSettingsPartitionTest` lee el código
  de la pantalla heredada y falla cuando una fila no tiene página, así que un merge que añada una
  no pasa desapercibido.
- **Hoja rápida.** `MikoReaderSheet.kt` sustituye a `ReaderSettingsDialog` con una isla en
  `ReaderActivity.kt` (`Dialog.Settings` y `Dialog.UpscaleSettings`); `ReadingModePage`,
  `GeneralSettingsPage`, `UpscalingPage` y `ReaderSettingsDialog` siguen en el árbol sin uso, y
  `ColorFilterPage` se reutiliza tal cual. Las partes puras están en `MikoReaderSheetModel.kt`:
  `readerSheetEntryFor` traduce los números de página de la fase 2
  (`READER_SETTINGS_UPSCALING_TAB` → Mejora, `READER_SETTINGS_UPSCALE_PROGRESS_TAB` →
  `UpscaleProgressSheet`), `ReaderSheetWriter` escribe "Esta serie" a través del lector y "Todas
  las series" en `defaultReadingMode` / `defaultOrientationType`, `ReadingModeChoice` traduce
  tipo/dirección/separación a los cinco modos guardados y `readerSheetHeightDp` es la regla de
  altura (60 %, toda la altura por debajo de 480 dp). La hoja es un `AdaptiveSheet` sin cierre
  por deslizamiento y con asa propia (tocarla o arrastrarla la cierra). Desde el lote J todo
  `AdaptiveSheet` es una hoja inferior también en tablet (el envoltorio de la app usa siempre la
  disposición de teléfono: anclada abajo, centrada, 460 dp de ancho como mucho, velo y deslizamiento
  de 350 ms), como en las maquetas; el diálogo centrado del componente compartido ya no se usa.
  La ventana del diálogo va de borde a borde (`decorFitsSystemWindows = false`): la hoja llega al
  borde inferior, redondeada solo arriba, deja el hueco de la barra de navegación dentro de sí y
  el teclado la levanta (`imePadding`).
  El modo de la pestaña Mejora
  usa `ConnectedChoiceRow`, el control de la pantalla Mejora de imagen, así que sus etiquetas
  pasan a otra línea en vez de cortarse. `ReaderSettingsActivity` muestra Ajustes › Lector (o la
  pantalla Mejora de imagen encima) sobre el lector. Desde R2.6 la pestaña Mejora no tiene opciones
  del indicador propias (están en "Mientras lees" de esa pantalla); en modo servidor muestra
  `UpscaleServerSection` con su propio `UpscaleServerForm`, y elegir "En este dispositivo" aplica
  `UpscaleDeviceRules.applyFirstActivationDefaults` como la pantalla. El enlace de la portada a la
  pantalla muestra `upscaleSettingsSummary()`; la fila de precarga de la pantalla abre la subpágina
  "Carga y caché". Las filas de la portada llevan un icono y una línea fija por página
  (`ReaderSettingsPage.icon` / `summaryRes`, maqueta 18; ver [Ajustes](../settings/es.md)).
- **Pasada de fidelidad (F-11, F-12, F-13).** La tarjeta de estado de la pantalla es `StatusCard` +
  `statusHeadline` en `UpscalingHubScreen.kt` (siempre visible, DECIDIDO D-02); reutiliza
  `serverTestText` para el detalle de los fallos. Las opciones del indicador (`OverlaySettings` en
  `UpscalingPage.kt`) usan `ConnectedChoiceRow` para el estilo y `RadioItem` para la esquina;
  `UpscaleIndicatorPreview.kt` dibuja la vista previa a escala de miniatura (texto medido en dp para
  que sea una imagen con cualquier tamaño de letra, decorativa para TalkBack). Copia la forma de la
  píldora y el panel de `UpscaleIndicator` en lugar de llamarlos: son privados del archivo del
  lector; exponer allí un `UpscaleIndicatorContent(state, style, opacity)` permitiría compartirlos.
  La hoja de primera activación (`UpscaleFirstRunSheet.kt`) ya no incluye el formulario del
  servidor: **Configurar** escribe el modo (con `applyFirstActivationDefaults` para el dispositivo,
  como antes) y abre `ReaderSettingsActivity.newIntent(context, enhancement = true)`. Las etiquetas
  de modo son los valores de `reader_enhancement_*` ("Desactivada / En el dispositivo / En un
  servidor"), así que la hoja del lector, el diálogo de portada y la hoja de primera activación
  también las usan.
- **Comprobación en cada merge.** Si upstream añade una opción del lector a `ReadingModePage`,
  `GeneralSettingsPage` o `ColorFilterPage`, llega sola a Ajustes › Lector (por la partición) pero
  no a la hoja rápida; compara esas tres páginas en cada merge.
- **Barra inferior.** `ReaderBarAction` envuelve cada botón de `ReaderBottomBar`;
  `readerBottomBarButtonCount` repite las condiciones de la barra para decidir etiquetas (≤ 5) o
  avisos. `ModeSelectionDialog` acepta `onApply` nulo para ocultar "Aplicar"; las hojas de modo
  de lectura y de rotación se aplican al tocar, marcan `effectiveReadingMode` /
  `effectiveOrientation` (el valor de la serie o, si no, lo que vale "Predeterminado") y pasan
  `useDefaultEnabled` para que el restablecer siga visible.

### Rotación, hojas sobre las barras y límites de salida (L18)

- **Girar mantiene la hoja abierta.** El diálogo abierto vive en `ReaderViewModel.State.dialog`,
  que sobrevive a la rotación; lo cerraba `setProgressDialog(false)`: el flujo
  `isLoadingAdjacentChapter` vuelve a emitir `false` cada vez que se recrea la actividad. Ahora
  solo cierra `Dialog.Loading`. Dentro de `MikoReaderSheet` la pestaña y la vista de progreso
  usan `rememberSaveable`, así que vuelve la misma hoja en la misma pestaña (la pestaña propia de
  la hoja de progreso ya lo hacía). La última pestaña de la sesión se guarda con
  `ReaderSettingsScreenModel.sessionKey` (el flujo de estado del lector), no con el modelo de
  pantalla, que la actividad crea de nuevo en cada rotación. `initialReaderSheetTab` es la regla
  pura.
- **Nada asoma bajo una hoja.** Las hojas son ventanas de diálogo, así que ellas y su velo ya
  quedan sobre las barras. Pero la fila de estado de la mejora en la barra quedaba justo debajo
  de la hoja en horizontal y asomaba a sus lados. Mientras `state.dialog != null`,
  `LocalReaderSheetOpen` hace que `UpscaleStatusRow` no dibuje nada, y el indicador flotante y la
  línea de aviso de descargas se ocultan como bajo el menú.
- **Tamaño final 0 = sin límite.** Los campos aceptan `LocalUpscaleSizing.FINAL_SIZE_RANGE`
  (0..99999) y dicen «0 = sin límite» debajo. Con 1..99999, borrar «1600» guardaba 1 por el
  camino y el «0» final se rechazaba, así que se omitían todas las páginas. Los valores guardados
  no cambian.
- **Límite de salida.** Todo resultado se reduce a `min(límite de textura GL, 16383)` (el límite
  de WebP) antes de guardarse o mostrarse. Una página de 900 × 16000 a 2x tardó 6,5 minutos y
  quedó en 921 × 16382. El decodificador del lector y el mejorador de descargas comprueban antes
  `LocalUpscaleSizing.isWorthEnhancing` y omiten la página (`SkipReason.TOO_LARGE`, una línea WARN
  en el log, la marca `.skip` del lector) cuando el límite dejaría menos de `MIN_USEFUL_SCALE`
  (1,5x). Elegimos omitir en vez de guardar JPEG o PNG en la caché porque un archivo más grande no
  ayudaría. El lector decodifica cada página de la caché en un solo bitmap y lo pasa a bitmap de
  hardware, así que el límite de textura GL se aplica sea cual sea el formato, y el contrato de la
  caché (un archivo con nombre `.webp` por página) no cambia. Las
  páginas que aún ganan 1,5x o más se mejoran y se reducen como antes (`UpscaleEvents.limited`).
- **Portadas y servidor.** Las portadas se guardan en JPEG tras `clampToDisplayLimits` y quedan
  muy por debajo del límite, así que no cambian. La ruta del servidor tiene el mismo límite en el
  cliente: `displayableBytes` decodifica, reduce y vuelve a codificar un resultado mayor que el
  límite, así que en el teléfono no se pierde nada. Pero el servidor ya hizo todo el trabajo. La
  escala la decide el servidor, así que el cliente no puede comprobarla antes.
- **Páginas del servidor que superan el límite de salida (L19).** El cliente no envía escala, pero
  `/status` informa la `scale` del servidor; `RemoteUpscaler` la guarda por `host:port` junto a los
  formatos de entrada. Antes de una petición, `RemoteUpscaleSkip` lee el tamaño de la página (el
  bitmap decodificado en el decodificador, la cabecera de la imagen con `inJustDecodeBounds` en los
  holders, el trabajo por lotes y el mejorador de descargas) y aplica `RemoteUpscaleSizing`, la
  misma regla de 1,5x que en el dispositivo. Una página que quedaría por debajo no se envía: línea
  WARN «Server enhancement skipped …» y `SkipReason.TOO_LARGE` en la hoja de progreso (descargas:
  `UpscaleResult.Skipped`). Sin escala conocida solo se omite una página mayor que el propio
  límite. Solo se pregunta a `/status` (como mucho una vez por minuto y servidor) por una página
  cuya respuesta depende de ella: lado mayor entre límite / 1,5 y el límite. Las estrategias por
  URL, donde el tamaño no se conoce antes, envían todas las páginas como antes.

### Hojas a un lado en el lector (hojas laterales, paquete C)

- **Ningún código del lector decide el lado.** `LocalSheetPlacement` se provee dentro de
  `TachiyomiTheme`, así que el tema oscuro forzado del lector resuelve el mismo ajuste y el
  `AdaptiveSheet` de la app elige abajo o `MikoSideSheet`. Las hojas del lector solo dicen cómo
  usan un lado.
- **Fill:** `MikoReaderSheet`, `UpscaleProgressSheet` y `ChapterListDialog` pasan
  `sideHeight = SheetSideHeight.Fill`. Sus alturas de abajo pasan a ser condicionales:
  `MikoReaderSheet` quita `Modifier.height(readerSheetHeightDp)` cuando
  `rememberSheetSide().isSide` (el modificador está fuera de la hoja, así que tiene que preguntar
  antes de que `AdaptiveSheet` resuelva); `UpscaleProgressSheet` y `ChapterListDialog` leen
  `LocalSheetSide` dentro de la hoja y usan `fillMaxHeight()` en vez del 75 % o de
  `heightIn(200.dp, 500.dp)`. `readerSheetHeightDp` y sus pruebas siguen describiendo la
  posición de abajo sin cambios.
- **Asa compartida.** Se quitó el `SheetHandle` privado del lector; la hoja rápida usa
  `MikoSheetHandle(closeLabel = reader_sheet_close)`, que dibuja la píldora abajo y un botón de
  cerrar a un lado. TalkBack sigue leyendo "Cerrar las opciones del lector".
- **Pestaña Pantalla.** La regla no cambia: `LaunchedEffect(tab)` pone el oscurecido de la
  ventana del diálogo en 0 y oculta los menús en Pantalla, y lo devuelve a 0.5 con los menús
  visibles en las demás. La hoja lateral usa ese mismo oscurecido como fondo, así que la regla
  no necesita una rama para el lado; tocar fuera sigue cerrando la hoja con el oscurecido en 0.
  Al cerrar, `dismiss` vuelve a mostrar los menús, como antes.
- **Modo inmersivo.** Una hoja lateral Fill deja el margen de las barras del sistema según los
  insets de su propia ventana de diálogo. Con **Pantalla completa** activada, pasar a Pantalla y
  volver muestra y oculta las barras del sistema; si la hoja usa el inset de la barra de estado
  solo cuando es visible, su cabecera se mueve lo que mide esa barra. `MikoSideSheet` debería usar
  `statusBarsIgnoringVisibility` arriba en Fill para que la cabecera no se mueva; hay que
  comprobarlo en un dispositivo (lista de validación, "Reader, immersive").
- **Rotación.** El lado se resuelve con la ventana en vivo, así que girar un teléfono en
  Automática mueve la hoja rápida abierta entre abajo y la derecha. Su pestaña y la vista de
  progreso son `rememberSaveable`, y la regla del oscurecido vuelve a correr para la pestaña
  actual.
- **Hojas cortas, sin cambios.** `ReadingModeSelectDialog`, `OrientationSelectDialog`,
  `ReaderPageActionsDialog` y `UpscaleFirstRunSheet` no fijan altura propia (la de primera
  activación se desplaza dentro de la altura que reciba), así que pasan por el envoltorio como
  hojas Wrap. Los tres botones de las acciones de página se reparten 400 dp (355 dp en un
  teléfono) igual que se repartían 460 dp.
- **Barras.** Las hojas son ventanas de diálogo por encima de las barras del lector, y
  `LocalReaderSheetOpen` sigue ocultando la fila de estado de la mejora. Una hoja en el mismo lado
  que el navegador de capítulos vertical lo tapa mientras está abierta, lo cual está bien en una
  hoja modal.

## Fidelidad al diseño, tanda A (cromo del lector y progreso de mejora)

- **Primera activación (F-01).** Ver "Una sola vez" arriba: `UpscaleDeviceRules.shouldShowFirstRun(lastModeIsSet, currentMode)`.
- **Hoja rápida** (F-02, F-17): la pestaña Mejora está en `ReaderSheetEnhanceTab.kt`; la pestaña
  Lectura de `MikoReaderSheet.kt` usa `SheetSectionHeading`, `DefaultModeLine` y filas con
  interruptor. La hoja mantiene la misma altura en todas las pestañas.
- **Progreso de mejora** (F-03, F-09, F-10): `UpscaleProgressSheet.kt`; las reglas puras de las
  filas (estado, agrupación por día, resumen) están en `UpscaleHistoryRows.kt`
  (`UpscaleHistoryRowsTest`). El indicador en pausa ("Toca para reanudar") reanuda al tocarlo
  (`resumeUpscaleUserPause`).
- **Número de página** (F-05): `ReaderPageIndicator` es una píldora de 24 dp, `inverseSurface` al
  80 % con texto `inverseOnSurface`.
- **Superposición de zonas de toque** (F-06): `ReaderNavigationOverlayView` consume todo el gesto
  que empieza mientras se ve (solo se desvanece; ni menú ni cambio de página) y dibuja "Toca en
  el centro para ver el menú." cerca del borde inferior.
- **Avisos** (F-08, F-14): `ReaderNotices` / `ReaderNoticeHost` muestran los snackbars del lector
  sobre la barra inferior (sobre la barra de navegación con el menú oculto), con 560 dp de ancho
  como máximo: "Página guardada en Momentos" con **Añadir nota** (abre `PageBookmarkNoteDialog` y
  guarda con `TogglePageBookmark.updateNote(chapterId, pageIndex, note)`), "Mejora de imagen
  activada/desactivada", "Recortar bordes activado/desactivado", "Lectura estilo webtoon", los
  cambios de modo y rotación, el tipo de marcador, la imagen guardada y la portada. Los errores de
  carga y las herramientas de E-Hentai siguen con avisos (toasts).
- **Botón Mejora** (F-15): `ReaderBottomButton.ImageEnhancement` ("ie") aparece en Ajustes ›
  Lector › Controles › Botones inferiores. Su visibilidad es la preferencia nueva
  `miko_reader_bar_enhance_button` (visible por defecto), combinada con el conjunto heredado
  `reader_bottom_buttons` por `ReaderBottomButtonsPreference` (misma clave): ningún conjunto
  guardado se reescribe y todos conservan el botón. Activada: icono de imagen relleno;
  desactivada: contorno (no atenuado).
- **Vista previa del indicador**: `UpscaleIndicatorContent(state, style, opacityPct)` dibuja solo
  el aspecto del indicador, para la vista previa de la pantalla Mejora de imagen.

### Arreglos de la prueba en tableta (lote F)

- **El modo servidor sin dirección espera.** `UpscaleDeviceRules.remoteWaitsForSetup` impide que
  la cola del lector y las páginas se mejoren mientras el modo es «Servidor» y la dirección está
  vacía, así que «Configurar» de la primera activación ya no encola páginas que solo fallan. La
  hoja viene con «En un servidor» elegido (mockup 14) y «Configurar» abre Mejora de imagen sola,
  así que Atrás vuelve a la página.
- **«Sin conexión» se recupera.** Mientras el almacén dice «Sin conexión», pregunta `/status` cada
  15 s y vuelve a Ok cuando el servidor responde (`UpscaleProgressStore.onServerRecovered`, que
  además vuelve a encolar el capítulo del lector).
- **Historial**: una fila por capítulo y día, su sesión más reciente (`groupHistoryByDay`).
- **Número de página**: queda libre de la barra de navegación aunque esté oculta
  (`pageIndicatorInsets`), a la altura del indicador compacto; los snackbars van encima. La pista
  de las zonas de toque se dibuja justo bajo el centro de la pantalla, donde ninguna barra la tapa.
- **Barra vertical**: «Mostrar barra de desplazamiento vertical en horizontal» ahora vale también
  para los lectores por páginas.
- **Palabras**: la hoja rápida dice «Rotación», «Predeterminada» y «Predeterminadas» en vez del
  «Original» heredado; Ajustes dice «Lector» (`settings_reader_title`), con «Modo de lectura
  predeterminado» como primera fila de la portada.

### Arreglos de la revisión en tableta (lote G)

- La hoja rápida recupera el `bodyLarge` estándar (el tema del lector lo cambia por `bodySmall`
  para los textos de KMK), así que las etiquetas vuelven a ser mayores que los valores; las
  pestañas llevan icono y texto en línea (`LeadingIconTab`); en una tableta en horizontal la hoja
  ocupa el 85 % de la altura.
- Pantalla usa interruptores y las etiquetas del mockup («Brillo personalizado», «Filtro de
  color») con filas propias (`DisplayFilterRows`); `ColorFilterPage` no cambia.
- La fila de estado es una banda a lo ancho con el glifo y dos líneas (mockup 07); la píldora de
  página es oscura (`scrim` al 72 %) y comparte la línea del indicador.
- Mejora de imagen: dirección y puerto en línea con una sola línea de ayuda, el resultado en un
  contenedor de éxito o de error, «Volver a probar» tras un fallo, y la tarjeta dice «Último
  intento: hace un momento» en vez de repetir la causa. Los números siguen el idioma de la app
  (`formatDecimal`, `formatFileSize`); «falta 1 min aprox.» sin «0 s»; el resumen del Historial y
  el centro cuentan las filas que muestra la lista (`visibleHistoryRows`).

### Lote K (auditoría visual 2)

- El cromo del lector (barras, hojas, indicador, franja) usa siempre la variante oscura del tema
  actual, con el tono de la portada: `TachiyomiTheme(forceDark = true)` desde `ReaderActivity`.
- La hoja rápida mide el 60 % de la ventana entera (`LocalWindowInfo`, no `screenHeightDp`),
  también en horizontal en tablet; una ventana compacta sigue usándola entera.
- "Añadir a…", "Mover…", "Activar mejora de imagen" y "Progreso de mejora" llevan el mismo asa que
  la hoja rápida (`MikoSheetHandle`). Las pestañas de progreso van sobre la superficie de la hoja
  (primary la elegida, `onSurfaceVariant` la otra); el chip de error es tonal de error y la
  leyenda usa puntos y un guion.
- Toda elección única dibujada como control segmentado (`ConnectedChoiceRow`) es el
  `SegmentedButton` unido de M3; solo se apila cuando una etiqueta no cabe.
- Textos del indicador: "Esperando al servidor" en cola con servidor, "2 páginas no se mejoraron ·
  Error del servidor · Reintentar", "… no responde · Revisar", círculo de pausa ámbar, marca de
  error rellena, títulos en `onSurface` e insignia "! 2"; el panel detallado mide hasta 300 dp.
- La tarjeta de fallo de la prueba del servidor pone en negrita la primera frase sobre el resto
  (`splitResultSentence`); dirección y puerto van a 16 sp.
- Historial: un capítulo con todas sus páginas tratadas está "hecho" aunque su sesión siga abierta,
  y los fallos por un servidor inaccesible dicen "Sin conexión con el servidor".
- Lote K, resto: "Usar el predeterminado" de la pestaña Lectura es un enlace en línea (primary,
  atenuado si ya se usa), los deslizadores de Pantalla son filas compactas (etiqueta y valor sobre
  el deslizador, unos 58 dp, `SheetSliderRow`) y el indicador detallado empieza su línea con el
  capítulo mientras mejora sin fallos ("Cap. 333 · …", `shortChapterNumber`, `detailedLine`).
  Mejora de imagen: el modelo lleva su escala ("Real-ESRGAN Anime ×2", `ServerTestRules.modelName`),
  el modo servidor no lleva línea de ayuda del modo, las dos preguntas de envío comparten una sola
  ayuda, "Páginas por adelantado" encabeza "Mientras lees" y un capítulo terminado dice "Capítulo
  mejorado · 19 de 19 páginas" en vez de "Mejorando".

### Lote L (auditoría, ronda 2)

- `TachiyomiTheme` conserva sus firmas de upstream; `forceDark` va en sobrecargas MIKO aparte, así
  el código compilado contra las antiguas sigue enlazando. El lector pone iconos claros en las
  barras del sistema (`SystemBarStyle.dark`), porque su cromo es siempre oscuro.
- Los indicadores de error y sin conexión llevan contorno `error`; el título de la fila de estado
  queda en `onSurface` y la fila sin conexión añade "· Revisar". El botón "Mejora" activo va sobre
  una píldora tonal.
- Hoja de progreso: el chip de error solo se rellena por encima de 0; sin "⋮" (volver a mejorar
  está en la pestaña Mejora). Formulario del servidor: marcas rellenas, línea de éxito en negrita,
  sin "Detalles".
- `ConnectedChoiceRow` prueba `labelLarge`, `labelMedium` y `labelSmall` (relleno de 8 dp) antes de
  apilar, así "Modo" sigue en una fila unida en un panel de 400 dp.
- "Usar el predeterminado" es un enlace dentro del texto de la línea; el icono de Lectura es un
  libro con contorno; la fila de modo predeterminado de Ajustes › Lector es una fila de portada.

### Lote N

Los avisos del lector son tarjetas oscuras en el esquema del lector (`surfaceContainerHighest`), no
el snackbar inverso claro. `ConnectedChoiceRow` mantiene hasta tres opciones en una fila unida incluso
a escala 1,3 (las etiquetas no elegidas recuperan el sitio del check y, si no, el tipo más pequeño).

### Tarjetas seleccionables

Con **Estilo de las opciones › Tarjetas** (Ajustes › Apariencia), las hojas de modo de lectura y de
rotación muestran cada opción como una tarjeta con el icono encima del nombre, y la esquina del
indicador en Mejora de imagen es una cuadrícula de 2 × 2 tarjetas dispuesta como la pantalla
(esquinas de arriba, arriba), junto a la vista previa del indicador (`IndicatorCornerCards.kt`,
`IndicatorCornerRows`). Los diálogos de lista del lector (`RadioItem`) también pasan a tarjetas. Las
tarjetas usan el esquema oscuro del lector, como el resto de su cromo. Clásica conserva los botones
de alternar y las filas con botón redondo.
