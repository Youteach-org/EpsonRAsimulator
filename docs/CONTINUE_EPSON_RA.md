# Continuación Epson RA — 2026-12-21

## Aceptación completada — valores numéricos Sw/In, 2026-12-24

Implementados `Sw(bit)` e `In(byteport)` numéricos con direcciones estáticas:
bits0..4095 y puertos byte0..511. No incluye `Out` ni E/S nativa por lotes.
Suite JVM completa: 946 pruebas, 945 aprobadas, 1 omitida, 0 fallos. Compilación
APK en 1m31s. Transferencia rápida de 56.274.283 bytes en 1,359s totales
(51,2 MB/s, 1,048s de copia). APK instalado con SHA-256
`7b3e50f63106f05379e12025deb1adbd3a44fda2376c05f2f0834870f8ecd6a4`;
`pm install` devolvió `Success`. Código `e9e7624` subido. RC+ GUI compiló a las
18:42:02; `main` se ejecutó de 18:42:40 a 18:43:29 y terminó con entradas Android
64=1/65=0. La sonda nativa identificó C4-A601S / RA-SIM-0001 y verificó
salidas74=76=77=1 y salidas0=73=75=0.

Tras reconectar la GUI y crear una sesión USB/IP nueva explícita, sin reiniciar
aplicaciones, RC+ reconstruyó a las 18:44:38. Con Demo apagada y sin pieza,
`main` inició a las 18:45:09 y terminó en el mismo segundo sin mover las
articulaciones (20,-10,30,0,-110,0). Sonda: entradas64=65=0,
salidas0=73=74=76=77=0 y error75=1. Aceptación completada, incluida nueva ejecución
sin heredar éxito. Demo ya restaurada, entrada de origen64=1 y sin pieza adherida; RC+ USB sin
tareas activas y ADB online. Monitor nativo PID20668 activo; `transport-ready`
a las 18:45:56 en `.work/input-values-watch.log`. Siguientes incrementos:
`Out` byte atómico y E/S nativa por lotes. No se declara reparado el USB.

Ver [plan](superpowers/plans/2026-12-24-spel-input-values.md) y
[evidencia](superpowers/reports/2026-12-24-spel-input-values.md).
ADB quedó offline a las 18:36 y el agente principal lo recuperó con un reinicio
del daemon nativo; apareció el permiso USB y se aceptó. El monitor propio
PID16352 fue pausado entonces y ya fue sustituido por el monitor nativo activo
indicado arriba. La transferencia rápida sigue como
predeterminada; ACK solo como diagnóstico elegido manualmente. No declarar
reparación definitiva del USB. Usar solo RAUsbLab y conservar el programa ajeno.

## Histórico: aceptación completada — contadores numéricos, 2026-12-24

Estado anterior tras la aceptación de contadores: instalado el APK con SHA-256
`60C37AD001EC2BAC86C5B0A6B8C778B8F717E593757AC9F9F2D0D405B736D004`;
la instalación separada mediante `pm install -r` devolvió `Success`. Después se
verificó la transferencia rápida normal de los mismos 56.080.602 bytes mediante
`adb push`: 1,25 s totales, 55,2 MB/s de copia y SHA-256 remoto idéntico.
Por petición explícita del usuario, el método rápido es el predeterminado.
ACK queda solo como diagnóstico manual; no elegirlo automáticamente tras otra
falla. El cable se había reconectado y el monitor estaba pausado, por lo que
esta transferencia no demuestra una reparación definitiva del USB.

Aceptación hardware del incremento numérico completada: RC+ GUI reconstruyó
RAUsbLab sin errores por USB a las 18:25:21 y `main` terminó a las 18:26:42.
Android mostró origen → destino → pieza transportada → origen. La sonda nativa
`read_ok` identificó C4-A601S / RA-SIM-0001 y confirmó entradas64=1,65=0 y
salidas0=0,73=0,74=1,75=0,76=1,77=1.

Tras desconectar la GUI y crear una nueva sesión USB/IP explícita, sin reiniciar
aplicaciones, RC+ reconstruyó sin errores a las 18:27:40. Con Demo apagada y sin
celda, otra ejecución de `main` terminó rápidamente sin mover las articulaciones
(20,-10,30,0,-110,0). La sonda confirmó entradas64=65=0,
salidas0=73=74=76=77=0 y error75=1: los contadores no heredaron el éxito anterior.
Demo quedó restaurada, con pieza en origen y ninguna sujeta. RC+ está conectado
por USB sin tareas en ejecución; ADB está en línea. Programa del usuario
intacto. La estabilidad USB intermitente sigue sin resolverse definitivamente.

### Estado histórico anterior a la instalación correcta

Código c6a0035 subido: Integer/Real locales en ejecución, comparaciones y tarea
UsbSensorCounter. 935 pruebas JVM aprobadas/1 omitida;70 Python aprobadas.
APK compilado, pero instalación pendiente: copia USB terminó con EOF y ADB
offline16:45:37. No atribuir aceptación Android a estas pruebas de software.
Se solicitó reconectar; después usar transferencia ACK verificada e instalar,
preparar celda y ejecutar desde RAUsbLab. No tocar el programa del usuario.
Monitor corregido cb9d7f1: iniciar con `--adb-backend native`; no reinicia un
daemon activo ni resuelve por sí mismo las caídas físicas/del transporte.
Ver [plan](superpowers/plans/2026-12-24-spel-runtime-variables.md) y
[evidencia](superpowers/reports/2026-12-24-spel-runtime-variables.md).

## Último avance — condiciones compuestas y puente USB, 2026-12-24

And/Or/Not con agrupación y ElseIf ya están implementados. El programa de ida y
vuelta compiló desde RC+ USB y terminó en Android, con las salidas76/77 y74
confirmadas por el cliente Epson. Pausa y continuación comprobadas. Los fallos de
cierre de sockets y superposición de sesiones del puente están corregidos; no se
atribuye por ello una reparación física del cable o del enlace USB.
Pasó ElseIf con destino ocupado y parada/reconexión conservando pieza y ángulos
durante30s. ADB perdió USB durante dos capturas grandes; el puente recuperó sus
sesiones. Sigue pendiente aislar esa caída. RC+ queda conectado sin tarea activa;
Android conserva la pieza en la postura detenida.
Ver [plan actual](superpowers/plans/2026-12-24-spel-conditions-usb.md) y
[pruebas actuales](superpowers/reports/2026-12-24-spel-conditions-usb.md).


## Hito actual — lógica SPEL y recogida con sensores, 2026-12-24

Implementación y aceptación Android completadas: If/Else con Sw en ejecución,
sensores64/65, salida0 de pinza y lectura/escritura nativa por bit. RC+ USB
compiló y ejecutó recogida, traslado y colocación reales en la celda simulada.
Pausa30s, continuación, alternativa sin pieza y parada/reconexión comprobadas.
No se ejecutó la demo local ni se modificó el programa del usuario.
Plan: [sensor pick/place](superpowers/plans/2026-12-24-spel-sensor-pick-place.md).
Evidencia: [resultados Android](superpowers/reports/2026-12-24-sensor-pick-place.md).
910 pruebas JVM aprobadas, una omitida;57 Python aprobadas. APK final instalado.
Compatibilidad SPEL sigue parcial: variables numéricas calculadas antes de
la ejecución, no intérprete completo .obj ni Monitor E/S por lotes completo.
Los apartados históricos siguientes conservan sus resultados originales.


## Preferencias actualizadas — 2026-12-24

El usuario retiró la aceptación de 30 minutos como requisito. Los toques para
cambiar cámara son uso normal, no errores de conexión. El monitor conserva esos
datos como observaciones y ya no falla por cambios de actividad; sí falla por
ADB perdido, pantalla dormida o sesión de backend distinta/ausente.

Visual Lab ya mantiene la pantalla encendida mientras el servidor está iniciado
y visible (`AppExperienceRoot.keepScreenOn`); no hace falta reproducir un video.
Al detener el servidor o salir se restaura el comportamiento anterior.

Nuevo ejemplo `UsbJointLimitSweep.prg`: 13 desplazamientos con J1 ±169°, J4 ±199°,
J5 ±134° y J6 ±359°, un grado dentro de los límites configurados. J2/J3 se
mantienen en -20°/35°; esto no certifica todos los límites ni todo el espacio de
trabajo. Las colisiones siguen activas. Prueba JVM de finalización aprobada.
RC+ compiló el barrido a las 10:33:30 e inició a las 10:33:56. Android mostró
movimiento de J1, pero ADB registró otra pérdida de transporte a las 10:34:21
y RC+ notificó desconexión. La ejecución completa en tablet NO está validada.
No atribuir esta nueva caída a un toque de cámara ni asumir manipulación del cable.
25 pruebas Python aprobadas, incluida regresión que acepta actividad de cámara;
la nueva prueba JVM de los 13 movimientos también pasó.

## Estado más reciente: tarea distinta y caída USB espontánea documentada

RAUsbLab usa ahora `tools/protocol/examples/UsbWarehouseInspection.prg`: diez
movimientos, tres estaciones y cambios de orientación de muñeca, usando los seis
ejes. RC+ compiló a las 01:07:44 y ejecutó de 01:08:25 a 01:09:27 en Android.
Lecturas de la tablet confirmaron las tres estaciones y la postura final.
No recoge objetos: es una secuencia de inspección con marcadores de E/S simulados.
Programa del usuario intacto. 879 pruebas JVM aprobadas, una omitida; 24 Python.

Corregido el ejemplo para importación en RC+: necesita CRLF. LF solo produjo
3100 en línea 1; el mismo texto con CRLF compiló. `.gitattributes` conserva ese
formato en ejemplos SPEL. Usar Recompilar si se sustituyó el archivo externamente.

Auto Connect nativo habilitado con perfil USB. Tras reconocer el aviso de pérdida,
abrir Ejecutar (F5) reconecta y compila sin pulsar Conectar; Iniciar sigue explícito.
Probado con pérdida controlada y nuevamente con caída espontánea a las 01:09:33:
RC+ recompiló a las 01:10:02 e inició la nueva secuencia a las 01:10:28.
Terminó a las 01:11:30; lecturas nuevas de Android confirmaron movimiento y
postura final. Reconexión, compilación y ejecución verificadas tras la caída real.

La aceptación de 20 minutos FALLÓ. Última muestra estable a 1110.61 segundos;
después ADB registró read failed / Input-output error y Android USB se reenumeró.
No se ordenó un reinicio del enlace en ese momento. No atribuir todavía la causa
a cable, controlador o ahorro de energía: falta aislarla. El supervisor permanece
activo; no reinicia ADB ni reanuda movimientos. El aviso modal de RC+ todavía
requiere reconocimiento. Pendientes: causa del reinicio USB, aceptación prolongada
sin caídas y comportamiento tras reinicio de PC/tablet. No declarar conexión
ininterrumpida ni reconexión desatendida completa.

[Informe completo](superpowers/reports/2026-12-21-rcplus-autoconnect.md).
Evidencia privada en `.work/warehouse-android-joints.json`,
`.work/warehouse-after-recovery.json`, `.work/usb-autoconnect-long-soak.json`
y `.work/usb-spontaneous-drop-android.log`. Los últimos dos registros de la primera
captura de articulaciones reutilizaron XML tras fallo de ADB y no son evidencia.

## Estado anterior: recuperación del puente y recompilación después de caída

Añadido supervisor `tools/windows-usb/recover_android_usb.py`: al volver ADB,
restaura el reenvío y la importación USB sin reiniciar ADB ni repetir movimientos.
Probado dos veces con pérdida controlada; ambos recursos volvieron en la ventana
de cinco segundos. Queda activo un proceso oculto de laboratorio; PID y registros
en `.work/usb-recovery-watch.*`. No se instala arranque automático de Windows.

Corregido 4660 al recompilar tras reconectar: operación 0x15F cierra realmente el
proyecto en reposo y conserva archivos para reabrir. APK actualizado instalado:
`.work/usbip-package/android-usb-recovery.apk`. 878 pruebas JVM aprobadas, una
omitida; 16 pruebas Python aprobadas. RC+ recompiló a las 00:38:11 y ejecutó main
de 00:38:47 a 00:39:00; Android movió los seis ejes y terminó en la postura prevista.
Programa del usuario intacto. [Informe y pendientes](superpowers/reports/2026-12-21-usb-recovery.md).

Tras una caída auténtica, cerrar el aviso y reconectar el perfil USB de RC+;
no hay continuidad transparente de la sesión. La causa física de los errores
históricos de ADB sigue sin demostrarse. No confundir recuperación con prevención.

## Estado anterior: cierre por inactividad corregido y probado

El servidor activo mantiene encendida la pantalla de Visual Lab y restaura el
estado anterior al detenerlo o salir. La versión corregida está instalada.
Pasaron 5 pruebas Android y 876 JVM (una captura opcional omitida).
Android permaneció 12m13s sin interacción, despierto y con la misma conexión
RC+ USB; una transferencia de 55 MB también terminó sin desconexión.
RC+ compiló a las 00:10:45 e inició el triángulo a las 00:13:17; Android movió
los seis ejes y terminó a las 00:13:30 del 21 de diciembre, hora de México.
Leer el [informe de estabilidad](superpowers/reports/2026-12-21-usb-session-stability.md).

Mantener Visual Lab visible durante la sesión. Bloquear deliberadamente o salir
todavía cierra el servidor; no hay reanudación automática de movimientos.
Las antiguas fallas de transporte ADB son una causa distinta aún no demostrada;
no atribuirles esta corrección ni prometer estabilidad ante cualquier fallo físico.
APK: `.work/usbip-package/android-usb-stability.apk`. Programa del usuario intacto.

## Estado anterior: tablas .pts y Local probados desde RC+ USB en Android

Implementados importación nativa v2.0.0, LoadPoints/Merge, etiquetas, Local n,XY
y /n. Suite completa: 876 aprobadas, cero fallos/errores, una omitida. Revisión
independiente y regresiones corregidas. Leer el [informe de puntos](superpowers/reports/2026-12-20-android-point-tables.md).

La reconexión física del mismo cable recuperó ADB. El APK final ya instalado
`.work/usbip-package/android-points-final.apk` ejecutó la prueba real: RC+ compiló
sin errores a las 23:41:15, inició main a las 23:41:59 y notificó fin natural a
las 23:42:11 del 20 de diciembre, hora de Ciudad de México. Android movió el robot
y volvió a [20,-20,35,20,25,-15] grados. Vídeo local:
`.work/usbip-package/ra-local-triangle-proof.mp4`.

RAUsbLab conserva UsbLocalTriangle.prg como main.prg y la tabla nativa robot1.pts.
Se importan cuatro puntos en un Local inclinado; no hay Pn definidos en código.
La tabla válida original queda privada. El ejemplo público es `.pts.txt` legible
más CreateLocalTrianglePoints.prg para regenerar una tabla nativa en referencia
virtual. Android no implementa SavePoints; no modificar la cabecera nativa.

RC+ queda conectado por USB, tarea finalizada y Visual Lab visible. La causa de
las caídas USB no quedó resuelta: no asumir reconexión estable. Pendientes del
subconjunto: Local por varios puntos/LocalClr, P(expr), persistencia, ramas y
expresiones dependientes de I/O, motor/potencia y aceleración/blending. No tocar
el programa del usuario ni confundir esta aceptación con compatibilidad SPEL total.

## Estado anterior: Move lineal, puntos y TCP definidos en código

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
