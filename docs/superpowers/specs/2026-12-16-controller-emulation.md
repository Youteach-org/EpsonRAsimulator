# EPSON RA SIMULATOR — IMPLEMENTACIÓN DEL CONTROLADOR Y COMUNICACIÓN CON EPSON RC+

## 1. Instrucción principal

Necesito que trabajes autónomamente sobre nuestro proyecto Epson RA Simulator hasta conseguir una integración funcional con Epson RC+.

No quiero únicamente explicaciones, ejemplos, fragmentos de código, propuestas de arquitectura ni instrucciones para realizar manualmente tareas que tú puedas ejecutar.

Utiliza todas tus capacidades disponibles: acceso al repositorio, terminal, PowerShell, Python, ADB, Gradle, análisis de archivos binarios, compilación, depuración, pruebas automatizadas y modificación del código fuente.

Investiga, implementa, compila, prueba, corrige errores y documenta los resultados.

Solo solicita mi intervención cuando exista un impedimento físico, una autorización necesaria o una operación que realmente no puedas realizar.

## 2. Repositorio y restricciones

Repositorio:

https://github.com/Youteach-org/EpsonRAsimulator

Antes de modificarlo:

- Lee README.md y toda la documentación técnica.
- Identifica la rama activa de desarrollo de Epson RA.
- Revisa el estado actual del código y las modificaciones anteriores.
- Conserva las funciones existentes, la interfaz, los modelos tridimensionales y los sistemas de cinemática.
- Crea una rama independiente para la integración del protocolo Epson.

Nombre sugerido:

feature/epson-controller-emulation

**IMPORTANTE:** Epson Emotion es otro proyecto almacenado en el mismo repositorio. No debes modificar, fusionar ni utilizar como base la rama backup/epson-emotion-rcplus-final ni el directorio epson-emotion-backup.

## 3. Objetivo final

El objetivo es que Epson RA Simulator, ejecutándose en una tablet Samsung Galaxy Tab S7 Plus con Android, pueda comunicarse bidireccionalmente con Epson RC+ instalado en una computadora Windows.

El objetivo ideal es conectar la tablet mediante USB y conseguir que Epson RC+ pueda comunicarse con ella como lo haría con un controlador Epson compatible, pero manteniendo el sistema exclusivamente en simulación.

Epson RC+ deberá poder enviar instrucciones, consultar estados, programar movimientos y recibir información de posición del robot simulado.

El robot tridimensional de nuestra aplicación deberá ejecutar visualmente los movimientos correspondientes.

No quiero que el resultado final sea únicamente un visor que copie las posiciones del simulador original de Epson. El objetivo es desarrollar nuestro propio controlador simulado.

## 4. Entorno identificado

- Sistema operativo: Windows 11 Pro x64.
- Epson RC+: generación 7.0, versión instalada 7.5.3.
- Directorio de instalación: C:\EpsonRC70
- Robot de referencia: Epson C4 de seis grados de libertad.
- Plataforma móvil: Android.
- Lenguaje principal del simulador: Kotlin.

Controlador USB original identificado:

- VID: 04B8.
- PID: 0526.
- Hardware ID: USB\VID_04B8&PID_0526.
- Driver: EPROBOT1x64.sys.
- Versión: 1.2.0.0.
- Fecha: 20/06/2022.
- Servicio de Windows: EpsonRobot.
- INF registrado en la computadora analizada: oem57.inf.

El nombre oem57.inf puede variar en otras instalaciones.

## 5. Arquitectura interna descubierta

Se identificaron los siguientes procesos:

- erc70.exe
- WBProxy70.exe
- miniWB.exe
- SpelParserCnt70.exe

La comunicación observada entre WBProxy70.exe y miniWB.exe utiliza TCP mediante localhost.

Puerto principal confirmado: 10001.

Puerto secundario observado en escucha: 5001. Su función todavía no está identificada.

Arquitectura observada:

Epson RC+ → WBProxy70.exe → TCP 127.0.0.1:10001 → miniWB.exe.

El controlador virtual original está instalado principalmente en:

C:\EpsonRC70\Virtual\Exe\

Archivos relevantes para investigar:

- WBProxy70.exe
- WBProxy70Lib.dll
- Interop.WBProxy70Lib.dll
- WBConnector.dll
- WBMsg.dll
- WBRemoteQueue.dll
- miniWB.exe
- VSRCMC.dll
- VSRCMCIO.dll
- SRCSoc.dll
- RobotSimController.dll
- RCAPINet.dll
- PCDaemon70.dll
- _EpsnTrace.dll
- erc70main.dll
- EPROBOT1x64.sys

En WBProxy70.exe fueron identificadas las clases CTcpSession y CUsbSession.

Investiga si ambas implementaciones comparten el protocolo de aplicación. No presupongas que son idénticas.

## 6. Investigación del protocolo ya realizada

Se adjunta el archivo:

EPSON_RA_20261215_210749.pcapng

Corresponde a una captura de la comunicación real entre Epson RC+ y su controlador virtual, realizada mediante Wireshark y Npcap.

Resultados:

- 22,795 paquetes TCP.
- Duración: 190.196 segundos.
- 11,396 mensajes con datos.
- 5,665 mensajes enviados por el cliente.
- 5,731 mensajes enviados por el controlador.
- 79 códigos de operación diferentes del cliente.
- 81 códigos diferentes del controlador.
- 114,485 bytes enviados por el cliente.
- 16,214,344 bytes enviados por el controlador.

En esta captura se observó una conexión desde el puerto local 55774 hacia el puerto 10001.

No se detectaron discontinuidades de secuencia en los segmentos TCP con datos.

### Estructura binaria confirmada

Todos los campos se interpretan en little-endian.

Cabecera:

| Offset | Tamaño | Campo |
|---|---:|---|
| 0 | 2 bytes | Campo A |
| 2 | 2 bytes | Campo B |
| 4 | 4 bytes | Código de operación |
| 8 | 4 bytes | Parámetro |
| 12 | 4 bytes | Longitud declarada |
| 16 | Variable | Cuerpo |

Longitud efectiva:

Longitud total = 16 + max(4, longitud declarada).

Los cuatro bytes mínimos del cuerpo deben conservarse incluso cuando la longitud declarada sea cero.

En la captura, el campo B presenta los valores:

- Cliente: 0x6163.
- Controlador: 0x0D89.

Su significado todavía no está demostrado. Investiga si son identificadores de sesión, indicadores de dirección u otro tipo de dato.

No hardcodear estos valores como universales.

## 7. Diccionario preliminar de operaciones

### 0x0070 / 0x0071

Consulta y respuesta de versión.

Cadenas observadas:

- 7. 5. 3. 0
- 7.0.0

### 0x0320 / 0x0321

Negociación observada durante la conexión.

Contiene la cadena SRC_VC70.

Investigar la estructura completa y el significado de sus parámetros.

### 0x0322 / 0x0323

Intercambio periódico de datos.

Se observaron 5,225 intercambios a aproximadamente 29.64 Hz.

La respuesta contiene un cuerpo de 3,072 bytes.

Durante la captura estática solo cambiaron los offsets 8, 9 y 10 del cuerpo de estas respuestas.

No está demostrado que esos mensajes contengan posiciones articulares. Investiga su significado antes de asignar campos.

### 0x0228 / 0x0229

Consulta y respuesta de posición cartesiana.

Se encontraron 15 solicitudes de 42 bytes y 15 respuestas de 152 bytes.

Los primeros seis valores double de la respuesta corresponden a:

- X = aproximadamente 0 mm.
- Y = 415 mm.
- Z = 570 mm.
- U = 0 grados.
- V = -90 grados.
- W = -90 grados.

Formato IEEE 754 double de 64 bits, little-endian.

Offsets absolutos:

- X: 16.
- Y: 24.
- Z: 32.
- U: 40.
- V: 48.
- W: 56.

Las 15 respuestas registradas contienen la misma posición porque la captura fue realizada sin desplazamientos.

### 0x02C8

Contiene instrucciones SPEL+ en ASCII terminadas en NUL.

Se encontraron 22 cadenas distintas, entre ellas:

- PRINT TOOL
- PRINT ARM
- PRINT ECP
- PRINT MOTOR,POWER
- PRINT HOMEDEF
- RANGE
- WEIGHT
- INERTIA
- LOCAL
- HOMESET
- MOTOR ON
- LoadPoints

La presencia de estas cadenas no autoriza a ejecutarlas sobre hardware. Implementar su interpretación únicamente sobre el estado interno del simulador, cuando corresponda.

### 0x02F8

Contiene información de configuración en texto ASCII, incluyendo parámetros de herramientas, límites articulares y HOME.

## 8. Funciones internas identificadas

Investiga las interfaces y referencias correspondientes a:

- SpelConnectUSB2
- SpelConnectETH3
- SpelGetControllerVer
- SpelGetControllerType
- SpelGetControllerState
- SpelGetSerialNo
- SpelGetCurrPos
- SpelGetRealPos
- SpelGetPoseData
- SpelGetAllIo
- SpelAsyncMotion
- SpelContJog
- SpelAPICommand
- SpelSimSetJointValue
- SpelSimGetToolValue
- SpelSimGetLocalValue
- SpelSimGetController
- SpelSimSetCollisionDetection

Estos son nombres de interfaces y símbolos, no códigos de operación binarios confirmados.

Relaciona las funciones con el protocolo mediante análisis estático autorizado y pruebas controladas.

## 9. Código desarrollado previamente

Se adjunta:

Epson_RA_Protocolo_v0_1.zip

Contiene:

- EpsonFrameCodec.kt
- CodecTest.kt
- operaciones.csv
- README.md
- pruebas.txt

El módulo EpsonFrameCodec.kt utiliza Kotlin/JVM sin dependencias de Android.

Incluye:

- Lectura de cabeceras.
- Codificación y decodificación binaria.
- Manejo de flujos fragmentados.
- Conservación completa del cuerpo de los mensajes.
- Extracción de posiciones cartesianas mediante poseOrNull().
- Validación de longitudes.
- Detección de mensajes incompletos.

Pruebas realizadas:

- 5,665 mensajes del cliente decodificados correctamente.
- 5,731 mensajes del controlador decodificados correctamente.
- Reconstrucción byte por byte satisfactoria.
- Lectura mediante fragmentos de siete bytes satisfactoria.
- 15 posiciones cartesianas identificadas correctamente.

Integra este módulo en el proyecto real, adaptando los paquetes y la arquitectura cuando sea necesario.

No vuelvas a comenzar desde cero.

## 10. Fase A: completar el análisis del protocolo

Procesa automáticamente la captura original.

Implementa herramientas auxiliares capaces de:

- Reconstruir los flujos TCP.
- Identificar solicitudes y respuestas.
- Clasificar mensajes periódicos.
- Correlacionar códigos de operación.
- Comparar estructuras binarias.
- Identificar cadenas, enteros, floats y doubles.
- Detectar campos constantes y variables.
- Reconstruir la secuencia de establecimiento de conexión.
- Identificar mensajes espontáneos del controlador.
- Generar documentación y catálogos del protocolo.

Examina las bibliotecas instaladas localmente si tienes acceso autorizado.

No te limites a extraer cadenas: investiga referencias, estructuras, interfaces, serialización y funciones de comunicación.

No eludas licencias, contraseñas, mecanismos de autenticación ni protecciones de seguridad.

Si necesitas nuevas capturas y puedes automatizar Epson RC+ en un entorno exclusivamente virtual, hazlo tú mismo.

## 11. Fase B: desarrollar un controlador virtual independiente

Implementa un servidor TCP compatible con el protocolo identificado, inicialmente configurable en el puerto 10001.

El servidor deberá incluir:

- Gestión de sesiones.
- Negociación inicial.
- Identificación y versión del controlador simulado.
- Estado interno del robot.
- Posiciones articulares.
- Posiciones cartesianas.
- Herramientas y TCP.
- Sistemas de coordenadas.
- HOME.
- Puntos enseñados.
- Entradas y salidas virtuales.
- Estados de movimiento.
- Errores y alarmas simulados.
- Respuestas periódicas.
- Gestión de desconexiones.
- Registro de operaciones.

Construye las respuestas a partir de un modelo de estado real del simulador.

No utilices la reproducción ciega de paquetes capturados como implementación definitiva. Las respuestas deberán actualizarse dinámicamente.

Las operaciones no identificadas deben quedar registradas y manejarse de forma controlada, sin inventar respuestas de éxito ni ejecutar acciones desconocidas.

## 12. Fase C: integrar la cinemática y los movimientos

Integra el controlador con la arquitectura existente de Epson RA Simulator.

La comunicación deberá permitir, progresivamente:

- Desplazamiento articular J1–J6.
- Movimiento cartesiano X, Y, Z, U, V, W.
- Cinemática directa e inversa.
- Movimiento punto a punto.
- Movimiento lineal.
- Control de velocidad y aceleración.
- HOME.
- Enseñanza de puntos.
- Ejecución de secuencias.
- Activación de herramientas virtuales.
- Control de pinza y otras entradas y salidas simuladas.

Investiga la compatibilidad con las instrucciones SPEL+:

Go, Move, Jump, Home, Speed, Accel, SpeedS, AccelS, Tool, TLSet, Here, Agl, Pls y TargetOK.

Conserva el sistema cinemático existente y evita introducir un segundo modelo incompatible de posición.

La actualización de la escena 3D y los estados reportados a Epson RC+ deben ser coherentes.

## 13. Fase D: conexión entre Windows y Android mediante USB

Investiga e implementa dos alternativas de transporte.

### Alternativa 1: TCP sobre cable USB

Prioriza esta alternativa para conseguir una primera conexión funcional sin rootear Android.

Investiga:

- Android Debug Bridge.
- ADB port forwarding.
- Red USB mediante tethering.
- RNDIS o interfaces equivalentes.
- Puente local de comunicación en Windows.
- Configuración Ethernet de Epson RC+.

Si resulta viable, configura un servidor TCP en Android y utiliza un puerto local de Windows que reenvíe los datos a la tablet.

Comprueba primero si Epson RC+ permite configurar la dirección y el puerto necesarios y si acepta el protocolo del controlador virtual por esa ruta.

No presupongas que la conexión Ethernet física utiliza exactamente la misma negociación.

### Alternativa 2: USB nativo

Investiga la capacidad real de la Samsung Galaxy Tab S7 Plus para implementar una función USB personalizada.

Considera:

- USB Gadget.
- ConfigFS.
- FunctionFS.
- USB Device Controller.
- Descriptores USB.
- Endpoints.
- Control transfers.
- Bulk transfers.
- Compatibilidad del driver Epson con un dispositivo simulado.

Determina experimentalmente si es posible implementar esa función sin modificar Android.

Si requiere root, desbloqueo del bootloader, cambios de kernel o firmware, detente antes de realizar operaciones irreversibles y documenta exactamente qué se necesita.

No rootees la tablet ni modifiques el driver original de Epson sin autorización.

No confundas una conexión mediante ADB o Ethernet sobre USB con la emulación USB nativa: son soluciones distintas.

## 14. Fase E: integración visual

Añade a Epson RA Simulator una sección denominada:

Conexión Epson RC+

Debe mostrar:

- Tipo de conexión.
- Dirección IP.
- Puerto.
- Estado del servidor.
- Estado de conexión con RC+.
- Versión detectada.
- Mensajes recibidos y enviados.
- Posición cartesiana.
- Posiciones J1–J6.
- Última operación recibida.
- Errores de comunicación.
- Botón para iniciar y detener la conexión.
- Registro técnico exportable.

La interfaz debe adaptarse al diseño existente de la aplicación y funcionar correctamente en una tablet horizontal.

La aplicación debe identificar claramente que se encuentra en modo simulación.

## 15. Fase F: automatización y pruebas

No me pidas ejecutar pruebas manuales que puedas automatizar.

Utiliza las herramientas disponibles para:

- Compilar el proyecto Android.
- Ejecutar pruebas unitarias.
- Ejecutar pruebas de integración.
- Generar clientes TCP de prueba.
- Simular desconexiones.
- Probar mensajes fragmentados y concatenados.
- Comprobar errores de longitud.
- Evaluar la negociación de sesión.
- Comprobar consultas de posición.
- Verificar la actualización cinemática.
- Probar movimientos virtuales.
- Generar un APK.
- Instalarlo mediante ADB si existe una tablet o emulador autorizado disponible.
- Probar la conexión con Epson RC+ si está accesible.
- Capturar automáticamente las nuevas comunicaciones cuando sea técnicamente posible.

Si dispones de acceso gráfico a Windows, realiza las pruebas en Epson RC+ tú mismo.

Trabaja con un controlador exclusivamente virtual y sin robots físicos conectados.

No envíes paquetes experimentales a controladores industriales reales ni modifiques mecanismos de seguridad, límites físicos o protecciones de emergencia.

## 16. Criterios de aceptación

El proyecto no debe considerarse terminado únicamente porque compile.

Los objetivos funcionales son:

1. Epson RA inicia correctamente su servidor de comunicación.
2. El servidor acepta conexiones y procesa mensajes correctamente.
3. Epson RC+ establece una conexión compatible con nuestro controlador simulado.
4. Epson RC+ consulta su configuración y recibe respuestas coherentes.
5. Epson RC+ muestra la posición reportada por Epson RA.
6. Las posiciones cambian cuando se mueve el robot virtual.
7. Los comandos de movimiento producen una trayectoria visible y coherente.
8. Se pueden gestionar puntos y herramientas.
9. Es posible ejecutar secuencias SPEL+ dentro del alcance implementado.
10. Se consigue comunicación mediante cable USB, al menos utilizando un transporte TCP sobre USB, si la compatibilidad con Epson RC+ lo permite.
11. Se genera un APK funcional.
12. Los cambios quedan respaldados en GitHub.

Distingue claramente los objetivos comprobados, los parcialmente implementados y los pendientes.

No declares compatible el protocolo USB físico mientras no exista evidencia experimental suficiente.

## 17. Forma de trabajo obligatoria

Continúa trabajando mientras existan tareas técnicamente ejecutables.

No te detengas después de entregar un plan.

No me entregues pseudocódigo cuando puedas implementar código real.

No me solicites que copie fragmentos manualmente si puedes modificar los archivos directamente.

No elimines funciones existentes para simplificar artificialmente el proyecto.

No cambies aspectos del diseño que no estén relacionados con esta implementación.

Registra los cambios mediante commits descriptivos.

Genera los siguientes documentos:

- docs/EPSON_PROTOCOL.md
- docs/CONTROLLER_EMULATION.md
- docs/USB_TRANSPORT.md
- docs/INTEGRATION_TESTS.md

Incluye un registro de evidencia, hipótesis pendientes y decisiones técnicas.

Empieza ahora por revisar el repositorio y los dos archivos adjuntos. Integra el módulo ya desarrollado, completa el análisis de la negociación inicial e implementa la primera versión funcional del servidor del controlador virtual.

Después continúa con la integración, compilación y pruebas, sin esperar confirmación para cada paso reversible de desarrollo.