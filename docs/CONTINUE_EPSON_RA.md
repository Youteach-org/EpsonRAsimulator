# Prompt de continuación — Epson RA, 2026-12-16

Continúa autónomamente la implementación del controlador independiente Epson RA. No te limites a un plan. Primero lee este estado y el prompt maestro guardado en docs/superpowers/specs/2026-12-16-controller-emulation.md; ese documento contiene las instrucciones completas del usuario y sus criterios de aceptación.

Repositorio local: C:/Users/BATMAN/Documents/Codex/ra-local-release
Remoto: https://github.com/Youteach-org/EpsonRAsimulator
Rama: feature/epson-controller-emulation, creada desde fbc8877 de feature/local-training-cell.
Consulta git status/log y compara HEAD con origin antes de actuar. El commit que contiene este archivo es el punto de continuación; no vuelvas a la rama anterior ni pierdas los cambios ya probados.

PROHIBIDO modificar, usar como base o fusionar backup/epson-emotion-rcplus-final y epson-emotion-backup. No cambiar el programa PruebaEmotions. No controlar robots físicos. No root, firmware, bootloader, driver Epson, mecanismos de seguridad o licencias. Se autoriza automatizar pruebas exclusivamente virtuales e independientes. No escribir nada en el Escritorio.

OBJETIVO: Android ejecuta su propio controlador sobre el SharedRuntime existente; RC+ envía órdenes/consulta estados. No hacer otro visor del controlador virtual Epson. Priorizar TCP sobre USB mediante ADB y configuración Ethernet; distinguirlo explícitamente de USB nativo. No inventar respuestas de éxito ni reproducir ciegamente paquetes como controlador.

ARCHIVOS ENCONTRADOS Y YA PROCESADOS:
- C:/Users/BATMAN/Downloads/Epson_RA_Protocolo_v0_1.zip, extraído en .work/epson-protocol-v01/epson_ra_protocolo (ignorado).
- C:/Users/BATMAN/Desktop/EPSON_RA_20261215_210749.pcapng, leído sin modificar.
- .work/capture contiene flujos TCP reconstruidos, catalog.json y timeline.csv. No publicar flujos/captura: pueden contener datos del proyecto.
- Python: C:/Users/BATMAN/AppData/Local/Programs/Python/Python312/python.exe
- tshark: C:/Program Files/Wireshark/tshark.exe

IMPLEMENTADO:
1. Códec ORIGINAL importado en app/src/main/java/mx/youteachtk/epsonrasimulator/epson/protocol/EpsonFrameCodec.kt. Paquete adaptado y máximo de payload configurable; preserva cuerpo mínimo de cuatro bytes. NO reescribir desde cero.
2. EpsonTcpServer.kt: listener JVM/Android de loopback, puerto configurable, una sesión activa, límite entrante64KiB, timeout3s, registro200 eventos, stop/reconnect, handler inyectado. Desconoce operaciones de Epson por sí mismo: NO es un controlador compatible ni está conectado aún a la UI/SharedRuntime. Los handlers echo de tests NO son implementación final.
3. Pruebas EpsonFrameCodecTest (5) y EpsonTcpServerTest (4), pasaron Gradle. Test rojo previo registrado por ausencia de clase antes de implementar. ImportedCaptureTest envuelve el test original con EPSON_CAPTURE_DIR; consulta INTEGRATION_TESTS para resultado de su última ejecución.
4. tools/protocol/capture_analysis.py y test_capture_analysis.py: reensamblado con huecos/solapamientos/retransmisiones, catálogo, variación de offsets, tasas, cronología y pares candidatos. Cinco pruebas Python pasaron. Los pares son heurísticos, no semántica confirmada.
5. Documentos EPSON_PROTOCOL.md, CONTROLLER_EMULATION.md, USB_TRANSPORT.md, INTEGRATION_TESTS.md y evidencias 2026-12-16.

EVIDENCIA IMPORTANTE:
- Captura: 5665frames/114485bytes cliente;5731frames/16214344bytes servidor;79/81opcodes. Roundtrip exacto Python.
- HeaderLE HHIII; total16+max(4,len). 42/152 de0x228/229 son longitudes DEL CUERPO (58/168totales). Primeros6double de respuestaXYZUVW; cola sin semántica completa. No asignar campos desconocidos.
- 0x320 solicitaSRC_VC70/3072;0x321 devuelve parámetro reutilizado por0x322. Posible handle/dirección, NO confirmado.0x323bloque3072 NO se ha demostrado que contenga J.
- Sesión inicial: servidor0x0F, cliente0x10 y0xA8; servidor publica eventos/configuración y0x65, luego consulta versión0x70/71.
- Reflexión de IWBPController23 confirma SpelConnectETH3(PcPassword,Address,TimeOut,ShareMode,EventFlgs,PortNo,StartMode,out ControllerName,out MacAddress).
- Prueba aislada con objeto COM nuevo hacia127.0.0.1:11001:TCPaceptado, ningún byte antes de saludo. Prueba diagnóstica envió saludo construido0x0F(A0,B0x1234,param2,cuerpoDWORD1500); cliente contestó0x10 y0xA8 conB0 (capturaB0x6163). NO hardcodear B universal. No se completó negociación; proceso propio acabó por timeout. No se cerraron procesos del usuario ni se cargó su proyecto.
- Código y registros de experimentos en .work/LoopbackProbe.cs, .work/Inspect.cs, .work/loopback*.json. No ejecutar automáticamente la prueba anterior sin acotar tiempo total del servidor: recibía heartbeats y el timeout por lectura no limitaba el total.
- Análisis estático WBProxy70: pareja0x228/229, tamaño42 y19elementos COMdouble en0x42168e..0x421698. No copiar código ni binarios de Epson a GitHub. WBMsg/WBConnector/WBRemoteQueue nativos.
- B virtual y Ethernet difiere. Puerto configurable en interfaz probado; opción de puerto en GUI RC+ y negociación completa siguen sin probar.

SIGUIENTES PASOS REALES:
1. Revisar estado/pruebas/documentos y completar verificación del códec con captura si falta; no repetir investigación inicial.
2. Caracterizar bootstrap0xA8/0x65, heartbeat y configuración sin falsificar éxito. Usar pruebas en endpointLOCAL, jamás controlador físico. Obtener sesión virtual aislada para capturar movimientos controlados sin tocar PruebaEmotions; no asumir que activar COM reutiliza/abre un proyecto de forma segura.
3. Implementar handler/sesiones y respuestas dinámicas verificadas, apoyado en SharedRuntime único. No emitir respuestas de pose152bytes rellenando la cola desconocida por conveniencia. Calibrar marcos/orientación frente a casos de referencia.
4. Integrar comandos/movimientos/IO/puntos/herramientas y vista Conexión Epson RC+; snapshots inmutables y dispatch serializado al hilo propietario, sin mutación de runtime desde socketworker. Mantener colisiones, límites, ownership y escena3D.
5. PermisoINTERNET, lifecycle, exportlogs, pruebas reales de sockets, Gradle completo/APK; ADBforward localhost11001->tablet10001, prueba real RC+, instalación solo después de verificar.
6. Investigar USBnativo solo lectura. No tocar root/driver.
7. Commit/push descriptivo y verificar ls-remote; actualizar matriz de12criterios sin afirmar compatibilidad por compilar.

ENTORNO DE PRUEBAS:
C:/Users/BATMAN/Documents/Codex/2026-11-22/s/work/Build-768.ps1 ejecuta Gradle offline en este repo. -Focused -TestPattern '*Epson*Test' -Log nombre.log. Sin-Focused ejecuta testDebugUnitTest,assembleDebug,assembleDebugAndroidTest.
Logs: C:/Users/BATMAN/Documents/Codex/2026-10-08/ontin-a-desde-pr-25-commit/outputs/
JAVA_HOME C:/Program Files/Android/Android Studio/jbr; GRADLE_USER_HOME C:/Users/BATMAN/Documents/Codex/ra-tools/gradle-home.
Para ImportedCaptureTest definir EPSON_CAPTURE_DIR=C:/Users/BATMAN/Documents/Codex/ra-local-release/.work/capture antes de Gradle.
ADB: C:/Users/BATMAN/AppData/Local/Android/Sdk/platform-tools/adb.exe. Intento sandbox falló al arrancar daemon; no demuestra tablet ausente. Reintentar elevado antes de pedir conexión física. No se instaló APK nuevo en este checkpoint.
Git push suele requerir elevación y flags por comando: -c safe.directory=C:/Users/BATMAN/Documents/Codex/ra-local-release -c http.sslBackend=openssl. No cambiar configuración global. Subida ya autorizada por el usuario.

El usuario pidió este prompt antes de agotar la cuota. No le pidas volver a explicar requisitos ni reemplaces la arquitectura por un espejo. Comunica con franqueza lo verificado y lo pendiente y sigue implementando mientras haya trabajo ejecutable.
