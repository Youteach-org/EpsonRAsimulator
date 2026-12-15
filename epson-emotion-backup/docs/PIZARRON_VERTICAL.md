# Configuración vigente: pizarrón vertical de canto largo derecho
Actualización del 15 de diciembre de 2026. Sustituye la propuesta anterior de formato apaisado con gancho arriba al dibujar.

## Confirmado por el usuario
- Dimensiones reales 397 × 295 mm; espesor aproximado 3 mm.
- Cara ancha de dibujo hacia el robot; tablero vertical en formato de retrato durante el dibujo, con borde largo de 397 mm a la derecha visto desde el robot, donde está el gancho de colgar. El gancho soporta la carga según prueba del usuario. No modelar el gancho: usar punto central del borde derecho como referencia nominal. Pinza de dos mordazas.
- Dibujar girado: parte inferior de la figura a la izquierda y superior a la derecha, visto desde el robot. Luego levantar y girar para presentar en formato apaisado con figura derecha.
- No hay soporte vertical adicional. Base de esponja que eleva el borde inferior aproximadamente 50 mm desde el suelo; altura ajustable en laboratorio. La estabilidad bajo presión del plumón debe verificarse; si la esponja no basta, una ranura en ella es una posibilidad, no requisito confirmado.

## Geometría nominal propuesta
Si tablero delante en +Y, robot mirando +Y, derecha = +X, arriba = +Z; cara de dibujo normal -Y. Definir caja directamente vertical con dimensiones globales X=295, Y=3, Z=397 mm. Semidimensiones 147.5, 1.5, 198.5. Si suelo coincide con Z=0, borde inferior Z=50 y centro Z=248.5 mm, borde superior Z=447 mm. En general centro Z=Z_suelo+altura_esponja+198.5.
Centro (bx,by,bz) todavía no medido en X/Y. Plano de dibujo Y=by-1.5 mm; agarre nominal (bx+147.5,by,bz) en borde derecho, ajustable con TCP real. No reutilizar el reset horizontal anterior ni rotar dos veces el objeto.
Para coordenadas de figura dx (derecha), dy (arriba), la transformación coherente con cara normal -Y es X=bx+dy*escala, Z=bz-dx*escala. Confirmar sistema de referencia del simulador y orientación final. Aproximación del plumón por -Y, retirada por -Y. Conservar las seis figuras: 1 feliz, 2 triste, 3 corazón, 4 enojada (sin texto), 5 corazón con destellos, 6 rayo.

## Ciclo propuesto
Dibujar con tablero en retrato → retirar plumón → aproximar pinza lateral al centro del borde derecho (gancho) → sujetar y elevar con holgura → girar 90° en el plano del tablero para que el borde derecho se convierta en superior → orientar cara al público si hace falta → invertir presentación y devolver a retrato en el aire → alinear y depositar verticalmente sobre esponja → liberar y HOME abajo. La rotación nominal alrededor de Y es -90° para llevar +X a +Z en sistema descrito; el giro hacia el público depende del frente real. Verificar el barrido del tablero y no asumir que un giro a TCP fijo es viable.
No aplicar antigua curva horizontal sobre vasos. Mantener colisiones activadas y validar agarre real. Altura de esponja y posición X/Y se ajustarán al montaje. Se creó el borrador autónomo [Main.prg vertical](../rcplus/vertical/Main.prg). Código horizontal anterior permanece histórico. No se ha compilado ni validado.

## Pendientes
Comprobar posición X/Y, altura de suelo respecto a base, estabilidad de esponja, TCP real, eje de cierre de mordazas, espacio de giro, dirección al público, puntos finales. No exigir modelo del gancho ni volver a pedir confirmación de su resistencia ya proporcionada. Pruebas físicas bajo supervisión. Actualizar entrega final cuando el usuario proporcione puntos.

## Implementación nominal respaldada
- Parámetros: centro X=0, Y=400 (heredados de montaje anterior, no medidos); suelo Z=0, esponja=50, margen=30, escalaMax=1.5 (figura de 132 mm aprox.), giroMordazas=90 (hipótesis de eje de cierre), frente=180 (público en +Y), inserción=0. Configurar caja manualmente con Half Size 147.5,1.5,198.5 y rotaciones 0. main1 restaura centro y orientación, pero no redimensiona la caja.
- Dibujo X=bx+dy*escala, Y=by-hy, Z=bz-dx*escala, retirada -Y. Búsqueda de orientaciones y flags; preflight de destinos para seis figuras sin mover.
- P4=(147.5,400,248.5) nominal, P5 eleva 5 mm, P30 eleva 30 mm. P31–P36 rotan alrededor de -Y en incrementos de 15° y trasladan el agarre: X=bx+(hx-insercion)cos(theta), Z=bz-hz+margen+(2hx-insercion)sin(theta)+hz*cos(theta); mantiene extremo inferior nominal sobre esponja con 30 mm de holgura en puntos discretos. P36 nominal=(0,400,375). P37–P42 giran al público alrededor de Z; regreso por poses altas inversas hasta P30, después descenso Z a P5 y P4 y comprobación del objeto antes de soltar.
- TargetOK no valida segmentos, colisiones, continuidad articular ni fuerza de agarre. No desactivar protecciones. No se ha ejecutado RC+; las poses, TCP, ejes y frente son supuestos de simulación. La estabilidad del soporte de esponja debe comprobarse.

---
## Propuesta anterior (histórica, sustituida)
# Cambio de diseño: pizarrón vertical con gancho superior
Fecha: 2026-12-15. Decisión del usuario, sustituye el diseño horizontal sobre vasos como configuración a desarrollar. No validado aún en simulación ni hardware.

## Datos confirmados
- Pizarrón real 39.7 × 29.5 cm (397 × 295 mm, interpretación de unidades por contexto).
- Orientación horizontal del formato (ancho 397, alto 295), tablero colocado de pie, cara de dibujo hacia el robot.
- Gancho original de colgar en el centro del borde de 397 mm, objetivo de agarre para reducir deslizamiento del tablero. Pinza de dos mordazas. Validar retención positiva y resistencia del gancho; no asumir que sujetarlo por fricción garantiza seguridad.
- Semiancho 198.5 mm; semialto 147.5 mm. Espesor, posición exacta de centro, altura y dimensiones del gancho, geometría del soporte y TCP real pendientes.

## Modelo nominal propuesto
Si X es ancho y Y profundidad, el plano vertical de dibujo es X-Z. Con centro del tablero (bx,by,bz) y cara hacia -Y, superficie Y=by-espesor/2. Borde superior Z=bz+147.5; centro nominal del borde (bx,by,bz+147.5). El TCP de agarre debe obtenerse midiendo el gancho, no equipararse automáticamente al borde superior.
En modelo local originalmente horizontal (X ancho, Y alto, Z espesor), RotationX=+90° lleva el eje local Y hacia +Z global y la cara local +Z hacia -Y. Solo aplicar una vez si el objeto no es ya vertical. Para una caja definida directamente en ejes globales, X=397, Y=espesor, Z=295. Confirmar posición y orientación visualmente. La cara hacia el robot supone tablero delante en +Y; comprobar sistema de coordenadas. No reutilizar ciegamente Z=100 mm del reset horizontal. Si altura inferior de apoyo es h, bz=h+147.5 mm.
Trazos paramétricos en X-Z (sin texto), aproximación y retirada por la normal de la superficie. Conservar figuras 1 feliz, 2 triste, 3 corazón, 4 enojada, 5 corazón con destellos, 6 rayo. Confirmar orientación y frente real antes de elegir signos de dibujo.

## Ciclo propuesto
1. Tablero vertical inmovilizado en soporte estable que resista fuerza de plumón y permita retirada superior.
2. Dibujar en el plano vertical; mantener herramienta perpendicular a la superficie y retirar antes de manipular.
3. Aproximarse al gancho central con orientación de las dos mordazas compatible con geometría medida. Verificar cierre, retención y carga admisible.
4. Levantar verticalmente solo el espacio necesario para desenganchar del soporte y obtener holgura.
5. Presentar manteniendo tablero vertical; giro alrededor del eje global Z, nominalmente 180 grados si público en lado opuesto, sujeto a alcance, barrido, colisiones y configuración articular.
6. Deshacer giro de presentación y depositar verticalmente en soporte, comprobar asentamiento antes de liberar.
7. Retirar pinza y volver a HOME con pinza abajo.
No reutilizar la curva P30–P36, horizontalización P40–P45 ni depósito sobre vasos como si fueran vigentes. Conservarlos como historia en el Main.prg respaldado. Nuevo código aún pendiente de geometría, coordenadas, trayectoria y simulación.

## Pendientes
- Medir espesor, gancho (alto, ancho, abertura, distancia a borde, resistencia), masa y centro de gravedad; definir agarre con retención mecánica positiva.
- Confirmar soporte vertical estable y accesibilidad, frente del público, posición del tablero y altura inferior respecto a base del C4.
- Definir TCP del marcador y pinza, eje de cierre, configurar colisiones incluyendo soporte; verificar espacio de dibujo de 397×295 mm y barrido del tablero vertical al presentar. El gancho original no garantiza capacidad de carga de manipulación dinámica.
- Borrador Main.prg completo respaldado; validar main1, main4, main3, main2 y main, no desactivar protecciones.
- Mantener comunicación ESP32, seis figuras, reset completo y HOME. Probar en simulación y supervisión de laboratorio. Registrar puntos y resultados finales en final/.
