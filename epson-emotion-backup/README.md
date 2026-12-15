# Epson Emotion — trabajo final con Epson C4
**Estado al 15 de diciembre de 2026: desarrollo en simulador; presentación y calibración física pendientes.** Este directorio pertenece exclusivamente a la rama `backup/epson-emotion-rcplus-final`. El desarrollo Epson RA se mantiene en sus ramas originales. No fusionar este respaldo con main ni con las ramas de Epson RA.

## Configuración vigente (decisión del 15 de diciembre)
Pizarrón real de 397 × 295 × aproximadamente 3 mm, vertical en retrato (X=295, Y=3, Z=397), cara hacia el robot, base de esponja de 50 mm ajustable, gancho central del borde largo derecho. Dibujar con parte superior a la derecha e inferior a la izquierda; girar para presentar. No modelar el gancho ni añadir soporte vertical. Véase [nuevo diseño vertical](docs/PIZARRON_VERTICAL.md). El código RC+ respaldado corresponde al diseño anterior horizontal sobre vasos y NO debe ejecutarse con el tablero vertical. El nuevo [Main.prg vertical](rcplus/vertical/Main.prg) está disponible como borrador autónomo, pendiente de compilación, calibración y validación.

## Índice
- [Nuevo diseño: pizarrón vertical](docs/PIZARRON_VERTICAL.md)
- [Historial y decisiones](docs/HISTORIAL.md)
- [Arquitectura, comunicación y configuración](docs/ARQUITECTURA.md)
- [Calibración, trayectorias y pruebas](docs/PRUEBAS_Y_CALIBRACION.md)
- [Acta de entrega y puntos finales](docs/ENTREGA_FINAL.md)
- [Registro de CAD y visualización de trazos](docs/CAD_Y_VISUALIZACION.md)
- [Plantilla de puntos finales](final/puntos_finales.csv)
- [Borrador completo RC+ vertical vigente](rcplus/vertical/Main.prg)
- [Borrador RC+ horizontal histórico](rcplus/Main.prg)
- [Código original RC+ recuperado](archive/Main-original-2026-12-14.prg)
- [Aplicación Python histórica](archive/vision_control.py)
- [Firmware ESP32 histórico](archive/ESP32_Emotion.ino)
- [Generador Android histórico](archive/Crear_Epson_Emotion.ps1)

## Objetivo
Un robot Epson C4 de seis grados de libertad recibe una selección de una aplicación que reconoce gestos, a través de un ESP32; dibuja con un plumón, agarra el pizarrón por su borde, lo eleva inclinándolo, presenta la figura al frente y lo vuelve a colocar horizontalmente sobre sus soportes (vasos).

## Requisitos históricos del borrador horizontal y requisitos generales
- Entregar siempre Main.prg completo en chat al corregirlo, sin obligar a combinar fragmentos.
- Preservar las seis figuras: 1 feliz, 2 triste, 3 corazón, 4 enojada, 5 corazón con destellos, 6 rayo. No volver a usar texto como figura 4.
- HOME: pinza hacia abajo. main1: reset completo; main2: prueba de dibujo sin ESP32; main3: prueba de manipulación; main4: diagnóstico de destinos sin movimiento.
- Pinza real de dos mordazas, con una por encima y otra por debajo durante la inserción lateral. No asumir cuatro dedos.
- Mantener calibración paramétrica para minimizar puntos que enseñar en laboratorio. Conservar TCP, comunicación, funciones válidas y detección de colisiones.
- Levantamiento con rotación, sin subir primero todo horizontal. Retorno distinto: recuperar horizontal a altura segura, alinear sobre vasos y descender únicamente en Z. No voltear boca abajo ni apoyar inclinado.
- No declarar resuelto un error o una prueba física sin evidencia. SimSet Pick no verifica fuerza de agarre. TargetOK no verifica toda la trayectoria.
- El programa respaldado (diseño horizontal anterior) es un borrador reconstruido de la última versión publicada en el chat, con formato compacto y las 39 funciones incluidas. Se preservaron los comandos y parámetros principales; no es una copia binaria del proyecto local ni está certificado como compilado o libre de colisiones.
- Los archivos en archive son históricos, no finales: algunos conservan el texto de la figura 4 o una configuración anterior. No usarlos como versión definitiva.
- Al recibir puntos finales del robot y confirmación de presentación, registrar código, puntos, TCP, dimensiones y pruebas reales en final/; conservar histórico por commits.

## Estado
Respaldados los textos fuente recuperables. No están disponibles en GitHub todavía el proyecto completo RC+ con .pts y configuración del controlador, los CAD grandes, una APK final ni la versión exacta que se ejecute físicamente. Los nombres y huellas de CAD se anotan en el registro. No hay validación final de orientación de la figura, sentido de presentación, trayectoria o fricción. No ejecutar este borrador en un robot físico.
