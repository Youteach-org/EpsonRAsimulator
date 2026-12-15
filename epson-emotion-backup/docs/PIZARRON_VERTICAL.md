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
- Preparar y respaldar versión completa Main.prg para nueva geometría al contar con los datos; validar main1, main4, main3, main2 y main, no desactivar protecciones.
- Mantener comunicación ESP32, seis figuras, reset completo y HOME. Probar en simulación y supervisión de laboratorio. Registrar puntos y resultados finales en final/.
