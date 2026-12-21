# Prompt para continuar en chat normal — 16 de diciembre de 2026

Actualización 20/12/2026: el usuario eligió el adaptador USB virtual de Windows.
Continuar desde tools/windows-usb/README.md y el plan
docs/superpowers/plans/2026-12-20-windows-usb-adapter.md. Hay driver UDE y broker
compilados y pruebas locales aprobadas; todavía no están instalados ni se ha
demostrado detección en RC+. No reinterpretar la conexión como Ethernet de RC+.

Copia desde aquí y adjunta el paquete de fuentes si el chat no puede acceder a GitHub.

Continúa la implementación de Epson RA Simulator. Quiero controlar el simulador Android directamente desde Epson RC+, como un controlador independiente: RC+ envía instrucciones y Android ejecuta su simulación. No quiero un espejo de un controlador virtual Epson. Actualización del 20 de diciembre: necesito seleccionar USB en RC+ y detectar la tablet como controlador. No retomes la ruta Ethernet/localhost como solución aprobada. Lee primero docs/USB_TRANSPORT.md: la prueba Ethernet se descartó y la enumeración USB nativa sigue sin implementar. Los resultados históricos de TCP sobre ADB no prueban compatibilidad USB nativa.

Repositorio: https://github.com/Youteach-org/EpsonRAsimulator, rama feature/epson-controller-emulation. Directorio en mi Windows: C:/Users/BATMAN/Documents/Codex/ra-local-release. Lee docs/CONTINUE_EPSON_RA.md y docs/superpowers/specs/2026-12-16-controller-emulation.md, que contiene el encargo maestro completo. Consulta el HEAD y el estado reales: este prompt no sustituye la comprobación del repositorio.

Restricciones: trabajar únicamente en Epson RA Simulator. No tocar mi programa PruebaEmotions ni las ramas/carpetas backup/epson-emotion-rcplus-final y epson-emotion-backup. No conectar a ningún robot físico. Pruebas exclusivamente locales y virtuales. No cambiar firmware, bootloader, root, drivers, licencias ni protecciones. Nada nuevo en el Escritorio. Preservar la escena, pinza, colisiones, controles J/XYZ y SharedRuntime único. Guardar código, pruebas y documentación en GitHub; no publicar capturas con datos de proyectos ni binarios Epson.

Estado comprobado:
- Se importó el códec Kotlin ORIGINAL del ZIP Epson_RA_Protocolo_v0_1.zip; no reescribirlo desde cero. Header little-endian HHIII: A u16, B u16, opcode u32, parámetro u32, longitud declarada u32. Tamaño total 16 + max(4,longitud). Incluso con longitud cero existen cuatro bytes de cuerpo.
- La captura privada EPSON_RA_20261215_210749.pcapng se reconstruyó sin huecos: 5665 frames cliente y 5731 servidor; roundtrip exacto Python/Kotlin, incluyendo lecturas fragmentadas de siete bytes y 15 poses estáticas. Los flujos están en .work/capture, ignorados por Git.
- Consulta 0x228: cuerpo de 42 bytes; respuesta 0x229: cuerpo de 152 bytes (19 doubles). Primeros seis parecen XYZUVW en la muestra estática, pero la cola y la calibración de orientación siguen sin validar. NO rellenar campos desconocidos y fingir compatibilidad.
- 0x320 pide SRC_VC70/3072; 0x321 devuelve un parámetro reutilizado por 0x322; 0x323 devuelve bloques de 3072 bytes. No se ha demostrado que sean posiciones articulares.
- Un objeto COM Epson nuevo, sin cargar mi proyecto, se conectó exclusivamente a 127.0.0.1:11001. Saludo experimental 0x0f (A=0, B=0x1234, parámetro=2, longitud=0, DWORD de cuerpo=1500) provoca 0x10 y 0xa8. Los campos B varían entre Ethernet y la captura virtual.
- SpelGetControllerVer de IWBPController23 aceptó una respuesta independiente 0x71, parámetro=0 y ASCII terminado en NUL "RA SIMULATION 0.1". También devolvió 4660 al recibir 0x66 con parámetro 4660. Ese número es diagnóstico propio, no un significado de error Epson documentado.
- SpelConnectETH3 devuelve 0 incluso cuando rechazamos bootstrap 0xa8: NO usar ese resultado como prueba de negociación completa. No está demostrada la compatibilidad con la GUI RC+ ni los movimientos.
- EpsonSimulationProtocol solo implementa versión 0x70/0x71, observa controles 0x10 y rechaza el resto mediante 0x66/4660. EpsonTcpServer escucha únicamente en loopback, puerto configurable, una sesión, límite entrante 64 KiB, timeout de lectura 3 s y logs acotados. No hace conexiones salientes.
- Android incluye permiso INTERNET y panel "Conexión Epson RC+" en el menú del proyecto: arranque/parada manual, puerto, estado, logs exportables, J1–J6 y posición del montaje de herramienta. Se detiene al pasar a segundo plano. La posición mostrada NO es una respuesta Epson validada. No hay comandos de movimiento conectados al runtime todavía.
- Compilación completa epson-android-full.log: BUILD SUCCESSFUL en 2m35s. XML locales: 778 pruebas, cero fallos, errores u omitidas. APK de app y androidTest generados. Ambos APK instalados en SM_T970. EpsonConnectionUiTest PASÓ (1 test, 2.321 s) tras corregir una carrera de sincronización del test: esperar a que Detener esté habilitado. La biblioteca Epson en Windows consultó la versión al código Kotlin real, primero en JVM y después en Android mediante ADB USB: resultado 0 y RA SIMULATION 0.1. Confirmado también cierre al pasar realmente al launcher y volver: Servidor detenido. Reenvío temporal 11001 retirado. Esto NO demuestra negociación completa ni movimientos. USB ha tenido desconexiones read failed intermitentes.

Archivos clave:
app/src/main/java/mx/youteachtk/epsonrasimulator/epson/protocol/{EpsonFrameCodec,EpsonTcpServer,EpsonSimulationProtocol}.kt
app/src/main/java/mx/youteachtk/epsonrasimulator/ui/epson/EpsonConnectionPanel.kt
AppSessionViewModel.kt, ui/AppExperienceRoot.kt, ProjectPersistenceUi.kt y AndroidManifest.xml contienen la integración.
app/src/test/.../epson/protocol/ contiene tests; app/src/androidTest/.../EpsonConnectionUiTest.kt contiene la prueba real de socket desde la UI.
tools/protocol/capture_analysis.py y sus pruebas contienen el análisis de captura.
Documentos: EPSON_PROTOCOL.md, CONTROLLER_EMULATION.md, USB_TRANSPORT.md, INTEGRATION_TESTS.md.

Siguientes pasos: revisar el último estado y cambios; conservar las pruebas Android/COM/USB ya aprobadas y ampliar cobertura para el siguiente cambio. Resolver bootstrap 0xa8/0x65, eventos/configuración y heartbeat con evidencia aislada, sin inventar respuestas exitosas. Después implementar consultas dinámicas y movimiento sobre SharedRuntime, con snapshots inmutables y dispatch al hilo propietario; conservar límites y colisiones. No reproducir paquetes de captura como controlador. Falta también determinar si es viable USB nativo sin modificaciones prohibidas.

Entorno Windows: ADB en C:/Users/BATMAN/AppData/Local/Android/Sdk/platform-tools/adb.exe; tablet SM_T970 serial R52R10FE27X. ADB requiere el contexto autorizado del host: fallo al iniciar daemon en sandbox no demuestra ausencia física. Build helper C:/Users/BATMAN/Documents/Codex/2026-11-22/s/work/Build-768.ps1; sin opciones ejecuta testDebugUnitTest, assembleDebug, assembleDebugAndroidTest. Logs en C:/Users/BATMAN/Documents/Codex/2026-10-08/ontin-a-desde-pr-25-commit/outputs/. EPSON_CAPTURE_DIR debe apuntar a .work/capture para no omitir el test original. Epson instalado en C:/EpsonRC70; COM requiere proceso x86. Los experimentos deben tener límite de tiempo TOTAL, no solo timeout de lectura.

Si eres chat normal y no tienes acceso a mi Windows, ADB o repositorio privado, dilo claramente. Trabaja con las fuentes adjuntas y genera parches y pruebas concretos; no inventes ejecuciones ni instalaciones. Pide únicamente los archivos imprescindibles que falten. El paquete de continuación excluye capturas privadas, binarios Epson y assets 3D voluminosos; para compilar toda la app se necesita el repositorio completo. No des por terminado el proyecto por haber compilado. Continúa con resultados verificables y separa hechos, hipótesis y trabajo pendiente.
