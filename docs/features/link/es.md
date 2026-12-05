# Link

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

Link convierte el teléfono en un pequeño servidor web dentro de tu Wi‑Fi. Desde el navegador de un
PC en la misma red abres `http://<dirección del teléfono>:4567`, emparejas una vez con un código y
ya puedes organizar la biblioteca y leer capítulos en la pantalla grande. El teléfono sigue siendo
la única fuente de verdad: la web no tiene base de datos ni lógica de biblioteca propias, cada
acción llama a los mismos casos de uso que la app, y si pierde el teléfono no guarda cambios en
cola.

## Activarlo

1. Conecta el teléfono a una Wi‑Fi. Link no funciona con datos móviles, a través de internet ni
   con una VPN.
2. Abre **Más › Link** (la fila bajo *Cola de descargas*). Antes de activarlo, la pantalla te dice
   lo que conviene saber: la Wi‑Fi que usará, que gasta batería y que el tráfico va sin cifrar
   dentro de tu red.
3. Toca **Activar Link**. Con el bloqueo de la app activo (Ajustes › Seguridad), Miko te pide
   desbloquear antes. En Android 13 o posterior también pide una vez permiso de notificaciones, para
   que veas la notificación de Link y su botón **Detener**.
4. La pantalla muestra la dirección, por ejemplo `http://192.168.1.42:4567`. Toca el icono de copiar
   o escríbela en el navegador del PC.

Mientras Link está activo, una notificación dice **Link activo · 192.168.1.42:4567**, cuántos
navegadores hay conectados y cuándo se detendrá solo. **Detener** lo apaga sin abrir la app.

Busca «Link» en Ajustes para llegar a la pantalla; sus ajustes también salen en la búsqueda.

## Emparejar un navegador

La primera vez que un navegador abre la dirección, pide un código de emparejamiento.

1. En el teléfono, en **Emparejar un dispositivo**, toca **Mostrar código y QR** (desbloquea antes
   si el bloqueo de la app está activo).
2. Escribe los seis dígitos en el navegador, o escanea el QR con una tableta: abre la dirección.
3. El navegador aparece en **Dispositivos emparejados** y sigue dentro hasta que lo revoques.

Un código sirve **una vez**, solo mientras la pantalla de Link está abierta, y durante 2 minutos
(1, 2 o 5 en los ajustes). Tras 5 códigos erróneos el emparejamiento se bloquea 60 segundos, y la
espera se duplica cada vez que se repite mientras Link sigue activo. Toca **Mostrar otro código**
para emparejar otro dispositivo.

## Dispositivos emparejados y permisos

Cada navegador emparejado muestra su nombre (por ejemplo *Chrome en Linux*), su permiso y cuándo se
vio por última vez, o *conectado ahora*.

- **Control total**: todo lo que ofrece la web: añadir y quitar títulos, moverlos entre categorías,
  reordenar categorías, marcar capítulos como leídos, descargar.
- **Solo lectura**: ver la biblioteca, leer y guardar su propio progreso de lectura. El resto de
  acciones aparecen desactivadas en la web.

Toca la pastilla del permiso para cambiarlo; el navegador lo nota al instante. **Revocar** cierra
la sesión del navegador al momento; para volver necesitará un código nuevo. Los dispositivos nuevos
reciben el permiso elegido en los ajustes (*Control total* por defecto).

## Ajustes

**Más › Link ›** icono del engranaje, o la fila **Ajustes de Link** al final de la pantalla.

| Ajuste | Por defecto | Qué hace |
|---|---|---|
| Puerto | 4567 | Entre 1024 y 65535. Si otra app lo usa, Link propone el siguiente puerto libre. Cambiarlo no desempareja a nadie. |
| Detener si nadie se conecta | 15 min | 5, 15, 30 o 60 minutos sin ningún navegador conectado, o Nunca. Una notificación avisa de que se detuvo. |
| Detener al salir de esta Wi‑Fi | Activado | La dirección solo existe en esa red. |
| El código caduca a los | 2 min | 1, 2 o 5 minutos. |
| Bloquear tras fallos | 5 intentos | 3, 5 o 10; luego 60 s de espera, y crece si se repite. |
| Permiso de los dispositivos nuevos | Control total | Se cambia luego en cada dispositivo. |
| Mostrar categorías ocultas en Link | Desactivado | Desactivado: la web nunca recibe las categorías ocultas ni los títulos que solo están en ellas. |
| Guardar progreso e historial | Activado | Desde el lector web. El modo incógnito manda. |
| Actualizar seguimientos | Activado | Al terminar un capítulo en la web, como el lector del teléfono. |

El puerto, la caducidad del código, los intentos y el permiso de los dispositivos nuevos se aplican
la próxima vez que Link arranque; el resto, al momento.

## Batería

Link mantiene despiertos la radio Wi‑Fi y el procesador **solo mientras hay un navegador
conectado**; sin nadie conectado el teléfono puede dormir, y pasado el tiempo de apagado automático
Link se apaga solo. Con la optimización de batería activa, Android aun así puede detener Link con
la pantalla apagada: la pantalla de Link y sus ajustes ofrecen **Quitar la restricción**. Para
sesiones largas, deja el teléfono en el cargador.

## Seguridad

- El servidor escucha en todas las interfaces del teléfono, pero solo acepta peticiones cuyo `Host`
  sea la dirección Wi‑Fi y el puerto del teléfono, y solo desde equipos de una red privada (tu red
  local); el resto se rechaza. Es HTTP sin cifrar: cualquiera en la misma red puede ver el tráfico,
  así que úsalo solo en redes en las que confíes.
- Cada navegador recibe su propio token de 256 bits en una cookie `HttpOnly; SameSite=Strict`; el
  teléfono guarda solo su hash. Las peticiones desde otros sitios se rechazan (comprobación de Host
  y Origin).
- Los dispositivos emparejados son estado de la app: nunca van en las copias de seguridad, así que
  restaurar una copia nunca deja entrar a un navegador.
- Con el bloqueo de la app activo, los navegadores emparejados siguen funcionando con el teléfono
  bloqueado, pero activar Link y mostrar un código de emparejamiento exigen desbloquear.

## Límites

- Solo red local: sin acceso remoto, sin TLS, sin descubrimiento automático (mDNS). Si cambia la
  dirección del teléfono (otra Wi‑Fi, una nueva concesión DHCP), abre la dirección nueva que muestra
  la pantalla de Link.
- Desde la web solo se reordenan las categorías, nunca los títulos.
- La web necesita el teléfono: si el teléfono desaparece, la web muestra un aviso de sin conexión y
  no guarda cambios en cola.

## Para desarrolladores

- **Contrato:** [api.md](./api.md) (REST `/api/v1`, WebSocket `/api/v1/ws`, proxy de imágenes
  `/img`). Léelo antes de tocar `link-server/`, `link-web/` o el backend de la app. Cambia a la vez
  los DTO de Kotlin, `link-web/src/lib/api/types.ts` y api.md.
- **Alcance:** v1 de la hoja de ruta (emparejar, biblioteca por categorías, buscar y añadir con
  aviso de duplicados, varias categorías a la vez, lector web que guarda el progreso y actualiza
  los seguimientos, categorías ocultas, avisos en vivo) y v2 (arrastrar entre categorías, selección
  con recuadro, reordenar categorías, marcar leídos / mover / quitar en bloque, cola de descargas,
  migrar desde el aviso de duplicados).

| Pieza | Dónde | Qué hace |
|---|---|---|
| Servidor | `link-server/` (Kotlin/JVM puro, paquete `tachiyomi.link`) | Servidor Ktor CIO, emparejamiento, permisos, comprobación de Origin, WebSocket. No sabe nada de Android. |
| Backend | `app/…/eu/kanade/tachiyomi/link/backend/` | Implementa `LinkBackend` y `LinkPairingStore` sobre los interactores que ya existen. |
| Web | `link-web/` (Svelte 5 + TypeScript + Vite) | La compila Gradle con un Node que descarga él solo; viaja en los assets del APK, en `link/`. |
| Controlador | `app/…/eu/kanade/tachiyomi/link/service/LinkController.kt` | Un `LinkServer` por arranque (su `LinkServerConfig` sale de `LinkPreferences` al arrancar). Se enlaza a la red Wi‑Fi con `ConnectivityManager.requestNetwork`, prueba el puerto y propone el siguiente libre, mantiene un bloqueo de Wi‑Fi y un wake lock parcial mientras `connectedDevices` no está vacío, se apaga solo según `lastActivity`/`connectedDevices` y al perder la red. |
| Servicio | `app/…/eu/kanade/tachiyomi/link/LinkService.kt` | Servicio en primer plano de tipo `connectedDevice`; canal de notificaciones `link_channel` (`Notifications.CHANNEL_LINK`). |
| Interfaz del teléfono | `ui/link/LinkScreen.kt`, `presentation/more/link/` | Fila de Más (`LinkMoreRow`), pantalla de Link, `LinkSettingsScreen` (un `SearchableSettings`, indexado por `settingsSearchIndex` bajo Más). |
| Ajustes | `eu.kanade.domain.link.LinkPreferences` | Todos los valores por defecto de la tabla de arriba. `enabled()` y `pairedDevices()` son claves de estado de la app. |

Decisiones:

- Servicio en primer plano de tipo `connectedDevice`. En Android 14 o posterior necesita un
  requisito previo de su lista; `CHANGE_NETWORK_STATE` (permiso normal, y que de verdad se usa para
  `requestNetwork`) lo cumple. `dataSync` queda de reserva si Google Play no lo acepta;
  `specialUse`, descartado.
- Android 12 o posterior no deja arrancar un servicio en primer plano desde segundo plano, así que
  `LinkService` solo arranca con un toque en la pantalla de Link (`LinkController.requestStart`).
  Nada reinicia Link si el proceso muere; `link_enabled` se pone a falso en el siguiente arranque.
- Las categorías ocultas, guardar progreso y actualizar seguimientos los lee el backend en vivo;
  los ajustes del servidor quedan fijos durante un arranque.

Compilar: `./gradlew assembleDebug` también compila la web (la primera vez descarga Node 26 LTS y
los paquetes de npm). Con `-Pskip-link-web` se incluye una página provisional de una línea, para
compilar rápido. `./gradlew :link-web:check` ejecuta `svelte-check` y `vitest`;
`./gradlew :link-server:test` ejecuta las pruebas del servidor en la JVM.
