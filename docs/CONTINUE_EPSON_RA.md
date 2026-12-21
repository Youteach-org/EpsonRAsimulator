# Continuación Epson RA — 2026-12-20

## Estado m�s reciente: tablas .pts y Local; aceptaci�n Android pendiente

Implementados importaci�n nativa v2.0.0, LoadPoints/Merge, etiquetas, Local n,XY
y /n. Suite completa: 876 aprobadas, cero fallos/errores, una omitida. Revisi�n
independiente y regresi�n corregidas. Leer el [informe de puntos](superpowers/reports/2026-12-20-android-point-tables.md).

La versi�n final `.work/usbip-package/android-points-final.apk` se instal� en la
tablet tras reiniciarla, pero ADB volvi� a caer. Falta arrancar servidor
Android, forward 11002->10001, iniciar exporter USB/IP y conectar perfil USB de
RC+. RAUsbLab ya tiene UsbLocalTriangle.prg como main.prg y tabla robot1.pts.
Ejecutar desde GUI, registrar poses/v�deo/fin y actualizar informe. No sustituir
esta aceptaci�n por pruebas JVM. No tocar el programa del usuario.

La tarea usa cuatro puntos importados en un marco inclinado; no define Pn en el
c�digo. Los datos originales de referencia est�n en `.work/reference-controller`.
La tabla nativa original v�lida queda privada en RAUsbLab. El ejemplo p�blico
es `.pts.txt` sin cabecera, con CreateLocalTrianglePoints.prg para regenerar una
tabla nativa en referencia virtual. Cambiar la cabecera hace que Epson la rechace.


## Estado más reciente: Move lineal, puntos y TCP definidos en código

Move XY/Pn, Pn = XY(...), TLSet/Tool y SpeedS están implementados y probados
desde la GUI de RC+ por USB en Android. El ciclo nuevo aproxima 15 mm, recorre
un rectángulo de 30 x 20 mm y se retira al punto original. RC+ compiló sin
errores y la tarea terminó en la tablet. Leer el
[informe lineal](superpowers/reports/2026-12-20-android-linear.md) y el
[ejemplo](../tools/protocol/examples/UsbLinearInspection.prg).

APK instalado: `.work/usbip-package/android-linear-final.apk`.
Pruebas: 868 aprobadas, cero fallos/errores, una captura opcional omitida.
RC+ queda conectado por USB en RAUsbLab, tarea terminada, Android visible.
Video local: `.work/usbip-package/ra-linear-proof.mp4`.

Puntos y TCP se definen en el código fuente y se reinician al arrancar cada tarea.
Siguen pendientes tablas .pts, etiquetas/P(expr), Local, persistencia y calibración,
ramas/I/O, motor/potencia, aceleración/blending y reconexión robusta. No confundir
este subconjunto con compatibilidad completa SPEL. No modificar el programa del usuario.

## Estado anterior: variables, bucles y cuadrícula cartesiana en Android

Integer/Real locales, expresiones aritméticas, For/Next anidados con Step y
Go XY de seis coordenadas ya están implementados. RC+ compiló y transfirió
UsbInspectionGrid.prg por USB; Android recorrió seis destinos calculados y terminó.
Se verificó también reinicio y parada desde RC+. Leer el
[informe de cuadrícula](superpowers/reports/2026-12-20-android-grid.md) y
[ejemplo](../tools/protocol/examples/UsbInspectionGrid.prg).

APK final instalado: `.work/usbip-package/android-grid-final.apk`.
Regresión: 863 aprobadas, cero fallos/errores y una captura opcional omitida.
RC+ queda en RAUsbLab, conectado por USB y con la tarea detenida; Visual Lab
permanece visible en Android. Video local: `.work/usbip-package/ra-grid-proof.mp4`.

Go XY usa cinemática del TCP montado y marco Z-up del simulador; es movimiento
articular entre destinos, no Move lineal ni calibración del robot físico.
Las variables y bucles deterministas se expanden antes de ejecutar; no hay
variables globales, ramas, tablas de puntos ni expresiones dependientes de entradas.
Siguiente trabajo: Move lineal, ramas/I/O, puntos y selección de herramientas,
motor/potencia y reconexión. Ver el alcance exacto en PROGRAM_INTEROP.md.
No modificar el programa del usuario ni confundir el subconjunto fuente con
ejecución de cualquier SPEL o .obj.

## Estado anterior: controles y ciclo Android por USB

La conexión GUI, compilación/transferencia y ejecución fuente en Android ya están
verificadas; los bloqueos históricos de abajo no describen el estado actual.
RC+ Pause/Continue/Stop y factor de velocidad funcionan con el runtime Android.
Se ejecutó un ciclo de tres destinos que mueve los seis ejes, llama una subrutina,
usa Speed y Wait Sw. Pausa congeló la pose, Continuar terminó en cero y Detener
canceló los pasos restantes después de corregir el modo AbortAll(1).

Leer [el informe actual](superpowers/reports/2026-12-20-android-task-controls.md)
y [el ejemplo reutilizable](../tools/protocol/examples/UsbMultiDestination.prg).
APK final instalado; RC+ queda en RAUsbLab, USB conectado, tarea detenida.
Regresión: 859 pruebas aprobadas, cero fallos y una prueba privada opcional omitida.

En ese checkpoint quedaban variables/expresiones y bucles SPEL, I/O desde RC+,
puntos y movimiento cartesiano, motor/potencia y mejor reconexión. No repetir la prueba
de un único Go como sustituto. La app sigue ejecutando un subconjunto fuente;
no ejecuta .obj ni cualquier proyecto SPEL. No modificar el programa del usuario.

## Historial anterior (conservado como contexto)

Requisito vigente: seleccionar **USB en RC+** y detectar la tablet como
controlador. No retomar Ethernet/localhost como solución de entrega. Leer primero
[USB_TRANSPORT.md](USB_TRANSPORT.md), luego el
[plan actualizado](superpowers/plans/2026-12-16-controller-emulation.md).

Actualización posterior del 20/12: el usuario eligió el adaptador USB virtual de
Windows. Ya existe implementación UDE/KMDF y broker en tools/windows-usb, con
compilación y pruebas locales aprobadas. Leer su README antes de continuar:
driver sin firma, no cargado, sin perfil Epson verificado ni detección RC+ probada.

Repositorio local: C:/Users/BATMAN/Documents/Codex/ra-local-release.
Rama: feature/epson-controller-emulation. Consultar git status/log y remoto.
No modificar PruebaEmotions, Epson Emotion ni sus ramas de respaldo.

El perfil Ethernet sin guardar se descartó: quedan las ocho conexiones originales
y no existe Connection9. Se restauró la preferencia de proyecto de inicio.
La tablet enumera como Samsung 04E8:6860; el INF Epson espera 04B8:0526.
La aplicación no implementa una función USB Epson. Consultar el diagnóstico
reproducible tools/protocol/Get-NativeUsbReadiness.ps1 y su evidencia del 20/12.
ADB no ofrecía una sesión utilizable en esa comprobación, aunque Windows veía
la tablet. No atribuirlo automáticamente al cable ni insistir en reconectarlo.

El commit a410085 contiene transferencia atómica y ejecución de un subconjunto
acotado de programas fuente sobre SharedRuntime: cliente nativo Epson -> TCP
local -> Kotlin/JVM, con Start/Halt/Resume/Finish/Abort y efectos reales de I/O.
Su comprobación completa reportó 840 pruebas locales y ambos APK compilados.
Ver tools/protocol/PROGRAM_INTEROP.md y la evidencia jvm-source-program.json.
Esto no prueba USB nativo, compatibilidad completa de la interfaz RC+ ni ejecución
de cualquier programa SPEL+. No repetir estos ensayos como sustituto de USB.

Siguiente bloqueo: establecer una vía soportada para exponer la función USB,
verificar descriptores/endpoints/transferencias y después probar descubrimiento
y ejecución desde la interfaz RC+. El adaptador virtual USB de Windows ya está
elegido y en desarrollo; aún no se ha instalado. No cambiar drivers existentes,
firmware, root, bootloader o protecciones. No conectar robots físicos.

Capturas privadas: .work/capture; módulo original: .work/epson-protocol-v01.
No publicar capturas privadas, binarios Epson ni datos del programa del usuario.
Guardar los incrementos verificados y comprobar el hash remoto de GitHub.
