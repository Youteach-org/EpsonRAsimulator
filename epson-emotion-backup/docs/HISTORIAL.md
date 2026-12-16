# Bitácora del proyecto Epson Emotion
Fecha de corte: 2026-12-15. Las fechas son de conversación o aproximadas; los resultados se distinguen de las propuestas.

## Noviembre: antecedente de círculos
- Flujo inicial DroidCam/cámara → Python/OpenCV (HoughCircles) → ESP32 → Epson RC+. Se probaron selección de figuras, casos 1–6 y recepción serial.
- Variante histórica: Bluetooth ESP32_Circulos, comando DIBUJAR:n, UART2 GPIO16 RX y GPIO17 TX, 9600 8N1. Se mencionó error COM -3 y diferencia entre puerto físico 1 y puerto lógico Windows 1001. No confundir con el protocolo final.
- Se prepararon imágenes de contorno de 64×64 para dibujar. El enfoque posterior usa coordenadas de trazos en mm, no obliga a usar mapa de píxeles.
- El objetivo del proyecto evolucionó de círculos a interacción por gestos y presentación del pizarrón. Requisito: utilizar robot de 6 GDL, sin líquidos y sin construcción compleja.

## 8–14 de diciembre: aplicación y electrónica
- Selección por cámara: pulgar arriba, pulgar abajo, señal de paz, dedo medio; originalmente la cuarta figura contenía texto, posteriormente se reemplazó por carita enojada.
- Se añadieron dos figuras: corazón con destellos y rayo. La asignación final de gestos 5 y 6 aún debe comprobarse con la aplicación real.
- Se planteó mantener un gesto estable 5 s; después se propuso 2 s para la versión Android. No confundir parámetros propuestos con lo que ejecuta cada archivo: el Python archivado usa 5 s.
- Python 3.12, MediaPipe 0.10.21, OpenCV, Tkinter, PySerial, Pillow; conflictos de dependencias NumPy/MediaPipe/OpenCV. Interfaz con cámara, COM Bluetooth y vista previa.
- ESP32 con Bluetooth clásico ESP32_Emotion, TFT ST7789 y OLED IdeaSpark; salida UART2 a 9600. ACK Bluetooth confirma recepción ESP32, no movimiento robot. El diagnóstico USB dice BT RX: n | UART TX: n.
- Se trabajó en una aplicación Android; el generador PowerShell recuperado queda archivado. Variantes descritas en conversaciones: Epson_Emotion_Continuo.ps1 y Epson_Emotion_Tablet.ps1, no recuperadas como archivos exactos. APK final no verificada.
- El programa inicial recuperado del 14 dic estaba limitado a selección y dibujo, modo=0 sin movimiento y modo=1 para simular con P0/P1. Es un antecedente, no la versión de manipulación.

## 14–15 de diciembre: simulación RC+
1. Se incorporó el enclosure real a la simulación: GLB → VRML 2.0 (WRL), reducción de polígonos, milímetros, Z arriba y origen preservado. Se corrigió el desplazamiento inicial dejando traslación y rotación a cero; se reportó importación correcta. Ver CAD_Y_VISUALIZACION.
2. Colisiones habilitadas. Error 2997 durante Move P5, articulación 6; marcador rojo visible en esquina de pizarrón. No se determinó inequívocamente el par de objetos en contacto. Se propuso transparencia del enclosure y prueba temporal de colisión por objeto; no dejar protecciones deshabilitadas.
3. Se exigió main1 para restaurar Pizarron, liberar agarre, poner posición (0,400,100) y rotación cero, reiniciar indicador de colisiones y llevar a HOME. HOME debe tener pinza hacia abajo; no horizontal al frente.
4. Se intentó automatizar puntos a partir de dimensiones del objeto y TCP del plumón/centro de pinza. Se corrigieron problemas de compilación, incluyendo tipos Double de SimGet, nombres/funciones de círculo y uso de coordenadas precalculadas.
5. Se detectó error 4035 al intentar cambiar únicamente orientación con Move. Se propuso Move ... ROT y parámetros SpeedR/AccelR para rotación. Usuario completó una simulación pero reportó que el pizarrón terminaba boca abajo: la pose de regreso no restauraba orientación.
6. Se consideró sujetar por centro del borde que quedará arriba al presentar, para que centro de masa quede debajo del agarre. El pizarrón real es resbaladizo. Se propuso goma antideslizante o pestaña mecánica, no instalado ni probado.
7. Se ensayó borde -Y con aproximación horizontal. Error 4066 en Go P2 (restricción articular). Búsqueda de hasta 144 combinaciones con TargetOK no encontró ninguna para esa versión (captura de consola). Se volvió al borde +X; el usuario aclaró que la pinza solo tiene dos dedos. El eje de cierre exacto y geometría de mordazas quedan por verificar.
8. Se decidió levantar girando desde el borde +X en lugar de levantar horizontal y girar después. P30–P36: levantamiento progresivo de 0 a 90 grados; P37–P39: giro al público.
9. Usuario aclaró que el tablero va sobre vasos, por lo que no debe regresar por la trayectoria de levantamiento. P40–P45: horizontalización en el aire a altura de presentación, P46/P47/P4: bajada vertical, liberación después de comprobar posición/orientación. Este es el diseño actual.
10. La dirección del dibujo se ajustó con la transformación +X(dy*escala) -Y(dx*escala); se pretendió que el borde +X sea arriba al presentar. La orientación física final, signo de giro y efecto espejo aún necesitan prueba.
11. Se reiteró que no se usa texto: figura 4 es carita enojada. Se sustituyó Mensaje por Enojada en el borrador actual.
12. Se creó rama backup/epson-emotion-rcplus-final desde main, sin modificar main, para separar el respaldo del desarrollo RA. Se recuperaron Main.prg original, Python, ESP32 y generador Android, y se reconstruyó el Main.prg actual de la conversación.

## Punto de continuación
Primero validar manipulación y dirección de presentación/dibujo en RC+, sin desactivar colisiones. Después calibrar y presentar con el robot real bajo supervisión del laboratorio. Cuando la presentación esté correcta, incorporar los puntos, TCP, archivo RC+ y versiones finales de app/firmware que el usuario entregue. No tratar las coordenadas nominales actuales como mediciones finales.

## 15 de diciembre: cambio vigente a tablero vertical
Usuario confirmó medidas reales 39.7 × 29.5 cm y decidió colocarlo vertical mirando al robot, sujetándolo por el gancho de colgar ubicado en el centro del borde ancho superior. Se sustituye el ciclo de inclinación y depósito horizontal sobre vasos por dibujo y manipulación verticales. Consultar [PIZARRON_VERTICAL.md](PIZARRON_VERTICAL.md). Código anterior preservado, adaptación no validada ni implementada todavía.

## Corrección de orientación y medidas (15 de diciembre)
El usuario confirmó espesor aproximado 3 mm, esponja de 50 mm ajustable y ausencia de soporte vertical adicional. Tablero en retrato, borde largo con gancho a la derecha visto desde robot, parte inferior del dibujo hacia izquierda. Gancho soporta carga según usuario; no modelarlo. Nueva geometría y transformación en PIZARRON_VERTICAL.md. Sustituye propuesta de gancho superior durante dibujo.

## Borrador vertical implementado
Se guardó rcplus/vertical/Main.prg (39 funciones) separado del Main.prg horizontal. Incluye geometría nominal, seis figuras, preflight de destinos, giro en plano con holgura calculada, giro de presentación, retorno vertical y verificación de pose antes de liberar. Sin compilación ni prueba RC+ todavía. Ver PIZARRON_VERTICAL.md.

## Incidencia de compilación del borrador vertical (15 de diciembre)
RC+ mostró únicamente «Compilación anulada debido a errores» sin línea ni código visible en la captura. Se revisó el fuente y se eliminaron coincidencias de nombres globales con argumentos de DibujarOvalo (centroX/centroY), se renombraron las variables de rotación, se separaron comprobaciones TargetOK y se simplificó la asignación de Z. Commit f9006cdcae2e94c26f366a31625c2a4567700f34. Se conservan 39 funciones, figuras y trayectoria nominal. Revisión estática: todas las funciones llamadas existen, sin coincidencias global/argumento. Causa concreta no confirmada y compilación pendiente en RC+. No presentar como solución probada.

## 15 de diciembre: mano real y borrado siguiendo trazos
Usuario montó cuerpo fijo, soportes y adaptadores impresos del plumón y borrador como manos independientes y reportó montaje sin colisiones. Se usaron STL y XVL en conversación; no se dispone del proyecto RC+ local ni de sus transformaciones guardadas. La cara exterior inclinada del STL original del borrador está en x+y=21.2132, z=10..60; se tomó su centro (10.6066,10.6066,35) y normal (-1,-1,0)/sqrt(2). El código usa SimGet Robot.Hand.Property para recuperar posición y rotación de Adaptador_Borrador; requiere ese nombre, montaje Tool0, escala 1, origen original, convención Rz*Ry*Rx. TLSet 3 se obtiene por composición de rotaciones. Se prueban cuatro giros sobre la normal y ocho configuraciones, se generan P60/P61/P62 y se reutilizan todas las figuras y funciones de trazo. Ciclo: después de Place, retirada y HOME intermedio, releer tablero, calcular borrado, recorrer figura original con Tool3 y volver HOME. main6 comprueba destinos sin mover; main5 prueba figura 1 con separación nominal 2 mm; main7 prueba contacto nominal de figura 1 en simulación con separación cero; ciclo conserva separación 2 mm hasta verificar. No desactivar colisiones. La cara elegida es hipótesis geométrica, no medición de fieltro. No hay modelo de punta de plumón instalada ni longitud real: no puede garantizarse que no toque el tablero. TargetOK solo valida destinos, no barrido ni contacto; validar en RC+ antes de usar. TCP 1/2 antiguos y compilación anterior sin verificar. No ejecutar en robot real. Commits ddb001ef24693230a90c18da4af9fa3e2464b1f2 y 1f19174ff57bc2f4b9a31dd4a4b71112552353e3.

## Correccion de declaracion de borrador
Captura muestra en rojo Double tx, ty, tz, tu, tv, tw, norma, cxCad, cyCad, czCad. Se sustituyeron por nombres borTcpX etc. y se declararon individualmente. Manual confirma Atan2(X,Y) y SimGet Robot.Hand.Property; las formulas existentes ya seguian ese orden. Sin compilador RC+ disponible, causa especifica y compilacion aun pendientes. Commit caa1010ce056ca9ec9d8e1e4b9c47dd7ddb9de07.

## Restauracion automatica del pizarron vertical
El reset anterior solo colocaba centro y angulos y comprobaba dimensiones; main4/5/6/7 no restauraban el tablero. Se extrae AcomodarPizarron, se establecen HalfSizeX=147.5, HalfSizeY=1.5, HalfSizeZ=198.5 mediante SimSet (documentado para Box), centro nominal (0,400,248.5), angulos cero. main4/5/6/7 llaman a esta funcion al inicio, main8 solo restaura el objeto sin mover el brazo; main1 mantiene HOME. No se altera el retorno fisico ni el trazado. Requiere objeto Box llamado Pizarron y controlador virtual; no compilado. Commit d6f998ec8393ced80362ad4c09e4d6f10ae28790.

## Diagnostico de paradas
Se agregaron MsgBox antes de las diez salidas Quit All y un mensaje de fin normal en main6, ademas de identificadores de etapa del ciclo completo. Se conserva la validacion previa de borrado y la deteccion de colisiones: no se fuerza una trayectoria rechazada. Sin compilacion ni ejecucion local; motivo de parada reportado por usuario no confirmado. Commit f64a96d61c28e6a427cdfefc404ffcd4989dd7cc.

## Correccion final de postura inicial: tablero horizontal sobre esponja rectangular
Usuario aclara expresamente que la esponja sostiene todo el tablero acostado, no de pie. Sustituye el diseno vertical. Borrador vigente rcplus/Main.prg (anterior horizontal preservado en commit previo; vertical separado). Caja X295 Y397 Z3, centro nominal (0,400,51.5) si suelo Z0 y esponja 50. Cara superior Z53; dibujo/borrado en X-Y con retirada +Z. Dibujo superior hacia +X e inferior hacia -X, giro nominal -90 alrededor de Y y -90 alrededor de Z para presentar hacia +Y. P43-P48 recuperan horizontal a altura de presentacion; P49, P5, P4 descienden verticalmente tras comprobar alineacion. TCP1/2 siguen nominales, Tool3 CAD hipotetico; no se conoce desplazamiento exacto de esponja, sobrevuelo del borde para mordaza inferior, longitud del plumon ni montaje real. Colisiones activas, sin compilacion ni validacion local. Commit 1376e1af080e2d1fdb7ca138f31e4c7459b20299.

## Arranque sin rotar J6 y separacion de comunicacion
Captura muestra error 7251 en OpenCom #1001 al ejecutar main; usuario solicita preservar postura de pinza inicial sin rotacion. main ahora ejecuta ciclo de simulacion figura 1 sin serial, main10 conserva ESP32 y mensaje de fallo de apertura; main2 sigue prueba completa. Elimina HOME sintetico JA con J6=0. RegistrarHome guarda seis pulsos actuales en variables Global Preserve, P0=Here, sin movimiento; GuardarInicio solo registra si no existe. main9 permite registrar nueva postura sin movimiento. ReiniciarSimulacion restaura tablero sin ordenar HOME; main1 retorna al HOME guardado, no cambia postura si ya coincide. EjecutarCiclo no ordena HOME antes del dibujo. Retornos intermedios y finales usan Pulse de los seis valores guardados. No se cambia geometria, TCP ni trayectorias de trabajo; estas pueden requerir rotaciones de J6 para operar. Sin compilacion ni ejecucion; no usar en controlador real. Commit 2d891d8f083b98bde7656f1413b839d533b9d162.

## Error en DefinirBorrador
Captura muestra mensaje generico del manejador. No identifica si falla nombre de mano, SimGet, calculo o TLSet. Se mantiene el nombre esperado Adaptador_Borrador y se agrega mensaje emergente con Err, etapa exacta y nombres de robot/mano. No se omite el borrado ni se inventa un TCP. Sin prueba RC+. Commit d1a5df1a26e91f9a324e200236176a72f571b66a.

## Nombre real del borrador
Usuario confirma que la mano se llama `borrador` debido al limite de longitud del nombre en RC+. Se sustituyen las referencias anteriores en rcplus/Main.prg, sin cambiar puntos ni geometria. Pendiente verificar SimGet/TLSet en RC+. Commit 9d090eede1dacaefd40903b30bf1674f9dace5a6.

## Nombre plumon y TCP de ambos adaptadores
Usuario confirma nombres `plumon` y `borrador`. Se reutiliza lectura SimGet de montaje de ambas manos y transformacion CAD, Tool1 desde centro del anillo (9.45,20.5,35) y eje Y CAD. Se supone punta a 40 mm del centro, eligiendo extremo por proyeccion hacia TCP nominal anterior (40,0,150); NO es longitud medida y debe validarse visualmente. Tool3 conserva cara inclinada nominal. main11 comprueba ambos TCP sin mover; main4 y ciclo calculan Tool1 antes de dibujo. No se cambia el HOME, el tablero ni las trayectorias. No hay compilador RC+ disponible. Commit 91e68c36433dbdcfa74dff5c5041a7c9edee311b.

## Colision 2997 en Go P20
Usuario muestra error 2997 en linea 549, Robot1 articulacion 6, al entrar al dibujo; se confirma ejecucion hasta etapa 6, no par fisico exacto. TargetOK no verifica trayectoria. Se reemplaza Go P20 por P23 (pose actual Tool1), P24 (elevar hasta maximo de Z actual y cara superior+140), P25 (traslado alto), P26 (orientar en alto mediante LJM con prioridad J6), P20 (descenso). Se reduce velocidad, se registra cada tramo y se agrega retorno inverso tras dibujo; main12 prueba entrada y retorno sin contacto. La holgura de 140 mm es nominal, no medida del enclosure. El camino puede seguir colisionando o no ser alcanzable; no se desactivan colisiones ni se ordena HOME automaticamente tras error. Se requiere recuperar postura libre en simulador antes de nueva prueba. main1/main9 conservan semantica anterior. Sin compilacion o ejecucion local. Commit b658b5147fed380d4e4e2fb53b031f1b49a407d7.

## Colision repetida en P25
Captura posterior confirma Error 2997 durante P25 con altura de transito 369.1935 mm, antes de orientar plumon. Se cambia a aproximacion diagonal por P24 intermedio y P25 a cara superior +160/180/200/220 mm (primer conjunto de destinos alcanzable; nominal 213 mm), sin cambiar orientacion inicial. Retorno inverso comprueba desplazamiento XYZ. No se determina par de colision ni se garantiza ruta libre. Activar Collision > Show result > WholeAndPoint en objetos de diseno para localizar contacto, sin desactivar deteccion. Probar main12 desde HOME libre, no ciclo completo. Solo simulador. Commit a218792c6b0c501216b78bd21437014441552fd3.

## HOME configurado por usuario, no capturado por programa
Usuario reporta herramientas giradas 90 grados en J6 al volver a HOME. Se elimina la copia privada de pulsos, Pulse de retorno y registro de postura actual. HomeAbajo usa HomeDef, AtHome y Home nativos; main9 solo imprime Pls(i) y HomeSet(i) sin modificar. ReiniciarSimulacion vuelve al HOME configurado antes de calcular trayectorias, omite movimiento si AtHome. No se redefine HomeSet ni Hordr. Si una version anterior sobrescribio el HOME del controlador, se debe recuperar su configuracion original; no se conoce el signo ni valor exacto de J6. No hay prueba local. No ordenar HOME desde choque sin recuperacion previa. Commit 6cd5f74a58e0ac86561192296635d3ecca9c7453.

## HOME corregido manualmente por el usuario
El usuario confirma que ya restauro manualmente su HOME. Se conserva exclusivamente Home, HomeDef y AtHome; se eliminan incluso las consultas HomeSet y se renombran funciones de consulta para evitar ambiguedad. main9 solo informa AtHome y pulsos actuales. No cambia ninguna trayectoria, dimensiones, TCP ni ajuste de colisiones. Revision estatica confirma 58 funciones, ninguna llamada ausente y ninguna instruccion HomeSet/HomeClr/Hordr. Sin prueba RC+. Commit c472c026a77e743d3aaab275c780f0d26944b7a0.

## Ajuste de velocidad solicitado
Se aumentan velocidades y aceleraciones nominales: transito 50 mm/s, dibujo y borrado 40, manipulacion 30, giro 20 grados/s, HOME 15%. Insercion lateral 5 mm/s, deposito final 2 mm/s; espera de exhibicion 4 s. Se conserva Power Low, CP Off y todos los puntos, figuras, herramientas y HOME. Comparacion estatica confirma que solo cambiaron instrucciones Speed/Accel. Power Low puede limitar velocidades reales. Solo simulador, no validado localmente, no usar en robot fisico. Commit cb3b77b0b9abd1efcc5e9387f204f1cd1c3f6cca.
