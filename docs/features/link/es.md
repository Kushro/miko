# Link

[English](./en.md) · **Español** · [Documentación](../../README.es.md)

> En desarrollo (rama `feat/link`). Esta página describe el diseño acordado; el código llega por
> partes.

Link convierte el teléfono en un pequeño servidor web dentro de tu Wi‑Fi. Desde el navegador de un
PC en la misma red abres `http://<dirección del teléfono>:4567`, emparejas una vez con un código y
ya puedes organizar la biblioteca y leer capítulos. El teléfono sigue siendo la única fuente de
verdad: la web no tiene base de datos ni lógica de biblioteca propias, cada acción llama a los
mismos casos de uso que la app, y si pierde el teléfono no guarda cambios en cola.

- **Contrato:** [api.md](./api.md) (REST `/api/v1`, WebSocket `/api/v1/ws`, proxy de imágenes
  `/img`). Léelo antes de tocar `link-server/`, `link-web/` o el backend de la app.
- **Alcance:** v1 de la hoja de ruta (emparejar, biblioteca por categorías, buscar y añadir con
  aviso de duplicados, varias categorías a la vez, lector web que guarda el progreso y actualiza
  los seguimientos, categorías ocultas, avisos en vivo) y v2 (arrastrar entre categorías, selección
  con recuadro, reordenar categorías, marcar leídos / mover / quitar en bloque, cola de descargas,
  migrar desde el aviso de duplicados). El acceso remoto, TLS y mDNS quedan fuera.

## Piezas

| Pieza | Dónde | Qué hace |
|---|---|---|
| Servidor | `link-server/` (Kotlin/JVM puro, paquete `tachiyomi.link`) | Servidor Ktor CIO, emparejamiento, permisos, comprobación de Origin, WebSocket. No sabe nada de Android. |
| Backend | `app/…/eu/kanade/tachiyomi/link/` | Implementa `LinkBackend` y `LinkPairingStore` sobre los interactores que ya existen. |
| Web | `link-web/` (Svelte 5 + TypeScript + Vite) | La compila Gradle con un Node que descarga él solo; viaja en los assets del APK, en `link/`. |
| Interfaz del teléfono | Más › Link, `LinkService` | Encender y apagar, código y QR, dispositivos emparejados, ajustes, servicio en primer plano. |
| Ajustes | `eu.kanade.domain.link.LinkPreferences` | Puerto 4567, apagado tras 15 min, código de 2 min, 5 intentos, bloqueo de 60 s, permiso por defecto «Control total», categorías ocultas apagado, guardar progreso y seguimientos encendidos. |

## Decisiones

- Servicio en primer plano de tipo `connectedDevice` (permiso previo `CHANGE_NETWORK_STATE`);
  `dataSync` queda de reserva si Google Play no lo acepta; `specialUse`, descartado.
- Solo en la red local, HTTP sin cifrar, enlazado a la dirección de la Wi‑Fi, solo direcciones
  privadas y con comprobación de Host y Origin. Un token de 256 bits por navegador en una cookie
  `HttpOnly; SameSite=Strict`; el teléfono guarda solo su hash. Los dispositivos emparejados son
  estado de la app y nunca van en las copias de seguridad.
- Cada dispositivo tiene **Control total** o **Solo lectura**; solo lectura puede ver, leer y
  guardar su propio progreso.
- Las categorías ocultas solo llegan a la web con «Mostrar categorías ocultas en Link» activado.
- Terminar un capítulo en la web lo marca como leído y actualiza los seguimientos (se puede
  desactivar), igual que el lector del teléfono; el modo incógnito manda sobre los dos.
- Desde la web solo se reordenan las categorías, nunca los títulos.
- Con el bloqueo biométrico activo, los navegadores emparejados siguen funcionando; activar Link y
  emparejar exigen desbloquear.

## Compilar

`./gradlew assembleDebug` también compila la web (la primera vez descarga Node 26 LTS y los
paquetes de npm). Con `-Pskip-link-web` se incluye una página provisional de una línea, para
compilar rápido. `./gradlew :link-web:check` ejecuta `svelte-check` y `vitest`;
`./gradlew :link-server:test` ejecuta las pruebas del servidor en la JVM.
