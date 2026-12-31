# Doble autorización USB: diagnóstico de sólo lectura

## Resultado y alcance

El usuario informa dos avisos de autorización USB incluso después de marcar
«Permitir siempre». Hay dos secuencias históricas que reproducen exactamente
dos solicitudes pendientes: Android recibe la aceptación de una solicitud
anterior cuando ya espera otra y presenta el segundo aviso. La causa de que se
generen ambas solicitudes y la recurrencia actual todavía no están demostradas.
No se declara reparación permanente ni se atribuye el problema al cable.

Esta revisión del 31 de diciembre inspeccionó código, metadatos de procesos y
archivos, y mensajes filtrados de registros propios. No ejecutó ADB, Gradle,
RC+, reinicios, revocaciones ni cambios de claves, controladores o hardware.
No leyó archivos de claves; sólo sus tamaños y fechas. No se publican valores
de claves, identificadores del dispositivo, capturas completas ni datos Epson.

## Evidencia de dos solicitudes

Los tiempos de esta tabla pertenecen al reloj de Android del 24 de diciembre.
La fuente privada es `.work/usb-adb-diagnostic-since2138.txt`, líneas 3–29.

| Tiempo Android | Hecho observado |
| --- | --- |
| 21:41:57.860 | Se registra una entrada guardada inválida y se crea la solicitud 35. |
| 21:41:57.863 | Se crea la solicitud 36; queda pendiente porque hay otra confirmación en curso. |
| 21:41:57.864 | Se abre la primera actividad de confirmación. |
| 21:42:02.644 | Llega la aceptación 35; el transporte espera 36 y descarta esa respuesta. |
| 21:42:02.660 | Se abre la segunda actividad de confirmación. |
| 21:42:06.799 | Se acepta 36 y se informa que ya no quedan avisos pendientes. |

El mismo patrón aparece en `.work/usb-20261224-full-android.log`, líneas
305756–307045: solicitudes 2 y 3 separadas por 2 ms a las 10:10:52; aceptación 2
descartada a las 10:10:55.553 porque se esperaba 3; aceptación 3 a las
10:10:56.973. No hace falta inferir el segundo aviso a partir de `offline`:
ambos registros muestran dos confirmaciones explícitas.

El mensaje de aceptación inicial se registra antes de comprobar el identificador;
por eso una línea que diga «cliente autorizado» no basta para afirmar que la
sesión quedó autorizada. El código AOSP distingue una solicitud obsoleta de un
transporte ya eliminado. Su historial documenta solicitudes concurrentes o un
reinicio entre solicitud y respuesta como situaciones que requieren esa
distinción. Es contexto de implementación, no prueba de la causa en esta
tablet. Véanse [comprobación de identificadores en AOSP](https://android.googlesource.com/platform/packages/modules/adb/+/887ab012f1a9fe8d86485d9d508457cc55171600%5E!/)
y [callback actual de autorización](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/daemon/auth.cpp).

La entrada inválida no demuestra que la clave activa esté corrupta. Tampoco los
mensajes de persistencia prueban por sí solos el contenido finalmente guardado.
Android separa la respuesta al aviso de la persistencia solicitada por
`alwaysAllow`; no se modifica ese mecanismo. Referencia:
[AdbDebuggingManager de Android 13](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android13-release/services/core/java/com/android/server/adb/AdbDebuggingManager.java).

## Correlación Windows y estado actual

El registro privado habitual `%TEMP%/adb.log`, líneas 961–971, contiene fallo
de lectura/escritura a las 21:39:25.700, una petición remota de terminar el
servidor a las 21:42:01.470 y el arranque de otro proceso a las 21:42:03.568.
Ambos usan SDK ADB 37.0.3 desde la misma ruta. La petición remota demuestra un
reinicio solicitado por un cliente, pero el registro no identifica qué cliente.
El [diagnóstico anterior](2026-12-24-usb-authorization-diagnosis.md) midió un
desfase aproximado de 6–7 segundos entre Windows y Android: los eventos son
cercanos, pero no permiten deducir el orden exacto ni atribuir el doble aviso a
ese reinicio. Las dos solicitudes Android están separadas por milisegundos.

En esta revisión `Get-Process` y `netstat` muestran un solo `adb.exe`, PID 40576,
con inicio el 30 de diciembre a las 22:26:45 y listener local 5037. Su ruta es
`%LOCALAPPDATA%/Android/Sdk/platform-tools/adb.exe`; `source.properties` declara
37.0.3. Existe una copia de prueba 36.0.2 en `.work/adb-36-test`, pero no se
observó un proceso que la usara. La existencia de esa copia no prueba competencia.

Los metadatos de `adbkey` y `adbkey.pub` en el perfil habitual mantienen fechas
de creación/modificación del 8 de diciembre de 2023 y tamaños 1732/716 bytes.
Eso descarta una regeneración visible en esos metadatos, no certifica identidad
por contenido. En el cliente de esta revisión no están definidos
`ADB_VENDOR_KEYS`, `ANDROID_USER_HOME`, `ANDROID_SDK_HOME`, `ADB_SERVER_SOCKET`
ni `ANDROID_ADB_SERVER_PORT`; ese dato no describe el entorno heredado del
daemon. La inspección WMI del propietario y línea de comandos fue denegada en
este contexto. No se elevó ni se inspeccionó memoria de procesos.

El registro también muestra, con el mismo PID 40576, una pérdida de lectura
el 31 de diciembre a las 00:14:50.059 y un reset de transporte a las
00:17:29.248. El agente principal informa que en esta ocasión ejecutó sólo
`adb reconnect offline`, recuperó `device` con transport ID 7 y no reinició
el daemon ni cambió claves. No hay confirmación del usuario de otro aviso en
esa recuperación; no se contabiliza como reproducción nueva del doble aviso.

## Auditoría de nuestras herramientas

- [recover_android_usb.py](../../../tools/windows-usb/recover_android_usb.py)
  consulta dispositivos y retorna inmediatamente si el estado es `offline` o
  `unauthorized`. No ejecuta `reconnect`, `kill-server` ni revocaciones. Los
  reenvíos y USB/IP sólo se intentan después de `device`. El watcher usa espera
  creciente hasta 30 segundos y no repite movimientos.
- [test_android_recovery.py](../../../tools/windows-usb/tests/test_android_recovery.py)
  ya comprueba, con frontera de comandos falsa, que los estados ausente,
  `offline` y `unauthorized` no producen mutaciones. Se leyó la prueba; no se
  ejecutó en esta investigación.
- [check_android_usb_session.py](../../../tools/windows-usb/check_android_usb_session.py)
  rechaza la ausencia del daemon antes de cada CLI. El watcher puede iniciarlo
  implícitamente si no existe, pero exige política de backend y un perfil
  Windows válido. Ambas guardias tienen una ventana de carrera entre comprobar
  el listener e invocar el CLI, ya documentada.
- [Start-AndroidSimulator.ps1](../../../tools/windows-usb/Start-AndroidSimulator.ps1),
  [transfer_android_apk.py](../../../tools/windows-usb/transfer_android_apk.py)
  y [probe_adb_download.py](../../../tools/windows-usb/probe_adb_download.py)
  ejecutan el CLI suministrado directamente. No tienen operaciones explícitas
  de reconexión, pero no todos protegen frente al arranque implícito de un
  daemon ausente. Es una oportunidad de endurecimiento, no una causa demostrada
  de los avisos observados.
- La búsqueda en herramientas mantenidas y scripts diagnósticos propios no
  encontró un bucle ADB de reconexión mientras está `unauthorized`. Existe el
  antiguo script manual `.work/reset-owned-adb-interface.ps1`, que reinicia
  la interfaz mediante `pnputil`; no es invocado por el watcher actual y no
  se ejecutó durante esta revisión. El exporter USB/IP no administra ADB.

No se modificaron herramientas: aún no hay un defecto de ellas vinculado de
forma reproducible con la doble solicitud. Alterar a ciegas reintentos o claves
podría ocultar la secuencia sin corregirla.

## Trabajo pendiente concreto

1. Registrar una recurrencia nueva con reloj de host y Android correlacionado,
   PID/ruta del daemon, cambios de transport ID y eventos de solicitud/aceptación
   filtrados sin material de claves. Registrar también si hubo intervención de
   recuperación; una aceptación vieja no cuenta para una solicitud nueva.
2. Mantener un único responsable del transporte durante el aviso. No repetir
   resets mientras espera autorización. Investigar el origen de la segunda
   solicitud antes de cambiar el comportamiento de recuperación.
3. Si se amplían las herramientas, centralizar la política de «usar daemon
   existente» para launcher/transferencia/diagnóstico y separar el arranque
   explícito. Añadir pruebas aisladas de ausencia de servidor y estado
   `unauthorized`. No presentar ese endurecimiento como reparación de la tablet.
4. Verificar la persistencia de «Permitir siempre» tras una caída real y con
   el daemon/identidad autorizados conservados. No revocar ni regenerar claves
   para hacer pasar la prueba. La recurrencia del consentimiento y los errores
   físicos de transacción USB siguen siendo problemas relacionados pero
   distintos; ambos permanecen abiertos en el [inventario](../../KNOWN-REMAINING.md).
