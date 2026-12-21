# Continuación Epson RA — 2026-12-20

Requisito vigente: seleccionar **USB en RC+** y detectar la tablet como
controlador. No retomar Ethernet/localhost como solución de entrega. Leer primero
[USB_TRANSPORT.md](USB_TRANSPORT.md), luego el
[plan actualizado](superpowers/plans/2026-12-16-controller-emulation.md).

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
y ejecución desde la interfaz RC+. Un adaptador virtual USB de Windows sería
otra arquitectura, todavía no elegida ni implementada. No cambiar drivers,
firmware, root, bootloader o protecciones. No conectar robots físicos.

Capturas privadas: .work/capture; módulo original: .work/epson-protocol-v01.
No publicar capturas privadas, binarios Epson ni datos del programa del usuario.
Guardar los incrementos verificados y comprobar el hash remoto de GitHub.
