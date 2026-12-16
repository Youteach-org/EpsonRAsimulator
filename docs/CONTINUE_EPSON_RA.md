# Continuación Epson RA — 2026-12-16

El estado vigente y prompt autocontenido están en [CONTINUE_NORMAL_CHAT_ES.md](CONTINUE_NORMAL_CHAT_ES.md). Leerlo primero, seguido del [encargo maestro](superpowers/specs/2026-12-16-controller-emulation.md).

Repositorio local: C:/Users/BATMAN/Documents/Codex/ra-local-release.
Rama: feature/epson-controller-emulation. Consultar git status/log y remoto antes de modificar. No usar la rama de respaldo Epson Emotion ni tocar PruebaEmotions.

Último hito: APK instalado, 778 pruebas locales aprobadas en epson-android-full.log; prueba de UI Android aprobada; consulta de versión con la biblioteca Epson aceptada por el código Kotlin real tanto en JVM local como en Android sobre USB/ADB. Solo versión y rechazos están implementados. Negociación completa, poses por protocolo y movimiento NO están terminados.

Evidencias y limitaciones: INTEGRATION_TESTS.md y superpowers/reports/evidence/2026-12-16/. Herramientas reproducibles propias: tools/protocol/LoopbackVersionProbe.cs, JvmProtocolProbe.java y run_jvm_com_probe.py. No redistribuir DLL/EXE Epson. Todas las direcciones de pruebas son loopback y no se carga ningún proyecto.

La captura original y flujos están en .work/capture (privados, ignorados). El ZIP importado está extraído en .work/epson-protocol-v01. No repetir la búsqueda inicial ni reemplazar el códec original. La reconexión USB es intermitente; comprobar host ADB autorizado y PnP antes de pedir acciones al usuario. No hacer cambios de driver/root.

El siguiente trabajo es caracterizar bootstrap 0xa8/0x65 y configuración con evidencia, después consultas y órdenes sobre SharedRuntime único. Nunca declarar compatibilidad por SpelConnectETH3==0: esa función devolvió cero aun rechazando bootstrap.
