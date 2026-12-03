# Rediseño de UX y rendimiento de Miko (diciembre de 2026)

Resumen de la auditoría del 1 de diciembre de 2026 sobre la build `app.miko.dev` 1.2.0-23 (`2a36fdd`) y de la propuesta resultante. La evidencia completa está fuera del repositorio, en `~/miko-ux-audit/2026-12-01/`.

## Qué se auditó

Unas 130 superficies, de la biblioteca al onboarding, con 450 capturas y 22 flujos grabados en emuladores Pixel con Android 14, en español, sobre fuentes reales (Asura Scans, MangaDex) y un servidor de mejora remoto.

## Método

- Tres críticas independientes con heurísticas de Nielsen y recorridos de persona: biblioteca y explorar 18/40, lector y mejora de imagen 16/40, ajustes, accesibilidad y copy 12/20.
- Análisis estático de rendimiento con referencias `archivo:línea` y mediciones con `gfxinfo`, trazas Perfetto, vídeo y registro de SQL.
- Comparativa con Mihon, Kotatsu, Mangayomi y Material 3.

Límites: emulador y build de depuración; sin TalkBack, tablet ni teléfono físico.

## Hallazgos clave

124 hallazgos: 2 P0, 44 P1, 67 P2 y 11 P3.

- **P0.** La migración borra las descargas por defecto sin avisar. El lector se bloquea y se cierra con la mejora remota activa (emulador; falta repetirlo en hardware).
- **Cambios mudos y sin vuelta atrás.** Añadir, mover o marcar como leído no dicen dónde quedó nada ni se pueden deshacer.
- **«Mantener pulsado» significa siete cosas.** En el catálogo añade; en la biblioteca selecciona.
- **La mejora de imagen cuenta cuatro historias** desde tres fuentes de datos, y ninguna muestra un fallo del servidor.
- **Ajustes duplicados.** 49 claves del lector viven en dos sitios; Ajustes › Visor tiene 71 filas.
- **Accesibilidad y copy.** Interruptores sin estado accesible, filas de 44 dp, inglés, voseo y excepciones Java en la interfaz.
- **Rendimiento.** Escribir es rápido (143 ms de mediana por añadido). El arranque en frío tarda 4,5 s porque reescribe unas 1.000 fuentes en cada inicio; una portada GIF animada redibuja la ficha a 12 fotogramas por segundo; con 20 páginas de catálogo cargadas, cada añadido lanza 1.277 consultas.

## Decisiones

1. **Deshacer, no cola.** Cada cambio de biblioteca es una transacción que guarda el estado anterior. Snackbar con «Deshacer» y pantalla «Actividad» con el mismo «Deshacer» durante 14 días. La cola queda para trabajos largos.
2. **Mantener pulsado selecciona en todas partes**, con una barra de acciones con etiquetas. Un ajuste conserva «Añadir rápido» para quien ya tenía categoría predeterminada.
3. **Un solo estado de mejora** (`UpscaleProgressStore`), por eventos y por página.
4. **Un indicador con texto** sustituye a las variantes A a D y explica los errores.
5. **Lo rápido en el lector, lo permanente en Ajustes**, enlazados y con el alcance a la vista.
6. **Ajustes pasa de 13 a 11 entradas**, envolviendo las pantallas heredadas sin mover sus filas.
7. **Una fila, un feedback, un rojo.** Fila de ajuste de 48 dp, snackbar en cada escritura, tema «Original» por defecto y un error distinto del primario.

## Hoja de ruta

- **Fase 0, arreglos cortos y mitigaciones.** Migración segura, estado accesible, errores legibles, onboarding, copy, arranque, portadas estáticas, y mitigar el bloqueo del lector con mejora, con medición en hardware. Cierra 1 P0 y 20 P1 y ataca el segundo P0.
- **Fase 1, interacción.** Escrituras por lotes, «Deshacer», Actividad, selección unificada.
- **Fase 2, mejora de imagen.** Estado único, franja, indicador, historial, servidor con validación.
- **Fase 3, lector y ajustes.** Hoja rápida, subpáginas, árbol nuevo, búsqueda.
- **Fase 4, pulido.**

Respeta el fork: islas `// MIKO`, cadenas en `i18n-miko` y migraciones numeradas al fusionar.

## Dónde está la evidencia

`~/miko-ux-audit/2026-12-01/`: `design/proposal.md`, `design/DESIGN-target.md`, `design/artifact/index.html`, y `findings/`, `flows/`, `perf/`, `screens/`, `context/`.
