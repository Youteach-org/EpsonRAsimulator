# Arquitectura y comunicaciones

## Cadena funcional
Cámara → reconocimiento de gesto → aplicación Python o Android → Bluetooth clásico → ESP32 → comunicación serial con Epson RC+ → selección de dibujo → trayectorias SPEL+ → agarre/presentación/retorno.

| Comando ASCII | Figura vigente | Gesto conocido |
|---|---|---|
| 1 | Feliz | Pulgar arriba |
| 2 | Triste | Pulgar abajo |
| 3 | Corazón | Paz |
| 4 | Enojada (sin texto) | Dedo medio |
| 5 | Corazón con destellos | Pendiente confirmar gesto en aplicación final |
| 6 | Rayo | Pendiente confirmar gesto en aplicación final |

## Aplicación
- archive/vision_control.py: Python 3.12, MediaPipe 0.10.21, OpenCV, Tkinter, PySerial, Pillow; selección de cámara, COM Bluetooth saliente, vista previa, activación y desactivación. TIEMPO=5.0.
- Atención: archivo histórico de cuatro gestos; contiene vista previa y texto antiguo de la figura 4. La versión final debe actualizarse y probarse con las seis figuras; no volver a introducir texto en la versión vigente.
- archive/Crear_Epson_Emotion.ps1: generador Android para Windows; construye APK con Gradle/SDK/JDK y modelo MediaPipe. Archivo histórico; APK no respaldada ni compilación final comprobada. Se discutió validación de 2 segundos y versiones continua/tablet.
- No se han recuperado archivos exactos de esas variantes posteriores. No afirmar que el generador histórico corresponde a la APK usada finalmente.

## ESP32 (firmware archivado)
- BluetoothSerial: nombre ESP32_Emotion; comandos ASCII 1–6. '?' responde PONG sin movimiento. ACK:n confirma recepción por Bluetooth, no ejecución Epson.
- Serial USB a 9600 para diagnóstico. UART2 Serial2 9600 SERIAL_8N1, RX GPIO16, TX GPIO17; se envía un byte ASCII y se imprime en USB una línea BT RX: n | UART TX: n.
- OLED SSD1306 128×64, SDA GPIO22, SCL GPIO21, prueba I2C 0x3C y 0x3D.
- TFT ST7789, CS 27, DC 32, RST 33, SCK 18, MISO 19, MOSI 23, TOUCH_CS 14 deseleccionado, 240×320, SPI 4 MHz, rotación 1. Dependencias Adafruit_GFX, Adafruit_ST7789, Adafruit_SSD1306, Wire, SPI, BluetoothSerial.
- La pantalla muestra recepción, transmisión y figuras; vista previa y recursos históricos deben sincronizarse con dibujo vigente.
- No conectar UART TTL directamente a un puerto RS-232 físico: verificar interfaz, niveles y cableado con laboratorio; si corresponde usar conversor compatible (p. ej. MAX3232). No asumir configuración física definitiva.
- Protocolo de simulación actual: RC+ OpenCom #1001, 9600 8N1 configurado en el software; procesa líneas terminadas en LF, ignora CR; admite "BT RX: n..." o un único dígito terminado en LF. El firmware UART envía un byte sin LF; la línea USB de diagnóstico sí incluye LF. Esto significa que el flujo USB de diagnóstico puede funcionar para simulación, pero la UART física requiere adaptar y comprobar el encuadre (byte directo o LF) antes de usarla. No confundir las dos interfaces.
- LimpiarCom drena el buffer después del ciclo; no implementa cola garantizada de gestos ni ACK del robot. No enviar repetidamente mientras esté ocupado sin validar la política de comandos.

## Controlador
- Epson C4, seis articulaciones, RC+ y SPEL+. Proyecto virtual separado de Epson RA.
- Tool 0: brida/base para HOME. Tool 1: punta plumón TLSet 1, XY(40,0,150,0,0,0). Tool 2: centro de pinza TLSet 2, XY(0,0,100,giroMordazas,0,0), giroMordazas inicial 0. Son valores nominales recuperados del programa, no calibración física confirmada.
- main: escucha ESP32 y ejecuta ciclo. main1: reset. main2: prueba completa sin ESP32 (figura=1). main3: manipulación sin dibujar. main4: búsqueda de destinos sin movimiento.
- Pizarron: objeto tipo Part en simulador, manipulado con SimSet Pick/Place. La sujeción virtual no representa fuerza o fricción. Para hardware real se requiere E/S de pinza, identificación de señales, realimentación/interbloqueos y validación por personal del laboratorio.
- El borrador usa Power Low, velocidad articular 5 y aceleración 5/5; SpeedS 20 durante dibujo, 10 durante agarre, 5 y 2 cerca del depósito. No extrapolar a hardware sin validar.
