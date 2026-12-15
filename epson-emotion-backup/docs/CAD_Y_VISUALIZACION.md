# CAD y trazos en RC+

## Enclosure
Se recuperaron los archivos en la sesión del 15/12/2026. No se transfirieron a GitHub por limitación de transferencia de archivos grandes del conector. Conservar los originales y subirlos a esta rama cuando sea posible. No confundir los modelos de Epson RA con este enclosure concreto.

| Archivo | Bytes | SHA-256 |
|---|---:|---|
| enclosure.glb | 16449072 | bb2ab68c399fd2476b22a57aa2dee86e277331223c12cd02b80f4a8c1f9592e1 |
| enclosure_Epson.wrl | 9190103 | 9da91e49e41e49e030cd0fe714e773214f486b564d5b0a61405a7c7a4fa8396b |

Conversión descrita en chat: 298 componentes, 760081 vértices y 1011690 triángulos en original; dimensiones nominales 1420×1400×1250 mm; reducción de triángulos 73.4% y variación máxima reportada de límites por componente 0.234 mm. Archivo WRL VRML 2.0, 298 objetos Shape (verificado), unidades numéricas mm y Z arriba. Transformación de ejes documentada en encabezado: X=x, Y=-z, Z=y; origen preservado.

Importación CAD: unidad milímetro, escala 1, posición XYZ=0, rotaciones XYZ=0 como ajuste inicial; calidad Fine si el equipo lo permite; CAD to Point activado si se necesita. Usuario informó que la importación quedó alineada tras poner valores en cero. Mantener detección de colisiones. Para diagnóstico: transparencia y marcador de colisión, no ocultar/eliminar geometría como sustituto de prueba.

## ¿Se pueden ver las líneas dibujadas?
En RC+ 7.5, Simulator Settings → Robot → Render TCP Path Options → Render TCP Path; elegir Style Line, Width y Color. Esta función muestra la trayectoria del origen de la herramienta activa durante un intervalo de tiempo. Para el dibujo se usa Tool 1 (punta del plumón). Clear TCP path limpia el rastro.

La trayectoria de TCP no equivale a tinta depositada en la superficie: incluye acercamientos y retiradas y no hay función nativa de pintado persistente sobre una pieza móvil identificada en el manual consultado. Por tanto, no asumir que la carita permanecerá adherida al tablero al levantarlo.

Alternativa de visualización (solo demostración, pendiente de implementación): preparar seis modelos/variantes del tablero con el contorno incorporado como geometría de líneas o textura, y mostrar la variante correspondiente al terminar el dibujo. Para que siga al tablero, incorporar la figura al mismo objeto Part o verificar una manera compatible de vincularla a él. No duplicar colisiones ni simular contacto real mediante un modelo visual. Una opción simple para una grabación es importar el tablero ya dibujado y comprobar primero orientación/presentación; no pretende simular tinta progresiva.
Otra alternativa: la vista previa de la aplicación muestra la figura por separado.

Fuente consultada: Epson RC+ 7.0 (Ver. 7.5) User's Guide, Rev.5, sección 8.3.2, páginas impresas 346–347 (Render TCP Path Options), y barra de simulador 318–319 (Clear TCP path). https://manualzz.com/doc/65062646/epson-rc%2B-7.0-user-s-guide ; manual oficial https://download.epson.biz/robots/data/ww/English/EPSONRC%2BUsersGuide75.pdf
