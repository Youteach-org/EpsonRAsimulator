# Calibración y pruebas

**Histórico del diseño horizontal sobre vasos.** La configuración nueva de 397 × 295 mm vertical y agarre por gancho está en [PIZARRON_VERTICAL.md](PIZARRON_VERTICAL.md). No aplicar estos puntos nominales al nuevo montaje.

## Parámetros nominales del borrador
- Pizarrón: centro X=0, Y=400, Z=100 mm, rotaciones X/Y/Z=0; tamaño de ejemplo 200×150×10 mm (semidimensiones 100/75/5). Dimensiones reales aún pendientes.
- El tablero descansará sobre vasos, con superficie inferior nominal Z=95 mm. Debe haber acceso a la mordaza inferior por el borde sobresaliente. Se necesitan soportes estables y margen suficiente.
- Separación del borde: 40, 30 o 20 mm; aproximación en Z: 100, 70 o 40 mm; inserción nominal 5 mm; retirada del plumón 15 mm.
- Borde elegido +X, centro Y=400, agarre nominal X=95, Z=100. Pinza de dos mordazas; una sobre la cara y otra debajo. Confirmar dirección de cierre y TCP.
- P90/P91 son candidatos HOME con J5=-90/+90 y otras articulaciones a cero; se elige candidato según orientación nominal y se registra P0. Verificar que realmente sea la postura HOME del robot de laboratorio.
- Escala de dibujo actual min(1,(hy-10)/78.5,(hx-10)/44); la referencia 78.5 proviene del texto histórico, aunque la figura actual no lo contiene. Se preserva en borrador para no alterar comportamiento; se puede recalcular después de medir.
- Transformación del dibujo: X=bx+dy*escala, Y=by-dx*escala, Z=bz+hz. La cima del dibujo apunta a +X inicialmente. Confirmar que borde +X termina arriba, cara dibujada hacia público y derecha correcta (usar rayo asimétrico; no texto).
- Posición de presentación nominal +Y como hipótesis del chat. No confirmada respecto al frente real del enclosure.

## Puntos de la trayectoria vigente
| Punto | Función |
|---|---|
| P0 | HOME, pinza hacia abajo |
| P1 | Centro de superficie para dibujo |
| P20 | Aproximación elevada a dibujo |
| P2 | Aproximación de agarre elevada y exterior |
| P3 | Aproximación lateral exterior |
| P4 | Centro de agarre |
| P5/P30 | Prueba de levantamiento 5 mm / inicio de curva |
| P31–P36 | Elevación progresiva 15,30,45,60,75,90° |
| P37–P39 | Giro de presentación en 3 pasos |
| P40–P45 | Recuperar horizontal a altura constante |
| P46 | 30 mm sobre depósito |
| P47 | 5 mm sobre depósito |
| P4 | Depósito horizontal; comprobación antes de liberar |
| P90/P91 | Candidatos de HOME |

Para tablero nominal, radio L=2hx-insercion=195 mm; P30=(95,400,105).
Trayectoria nominal: X=95+195(cos θ-1), Y=400, Z=105+205 sin θ.
P31 ≈ (88.36,400,158.06), P32=(68.87,400,207.50), P33=(37.89,400,249.96), P34=(-2.50,400,282.54), P35=(-49.53,400,303.01), P36=(-100,400,310). Retorno P40–P45 reutiliza X/Y y orientación de la inclinación anterior pero a Z=310 nominal; P45=(95,400,310), P46=(95,400,130), P47=(95,400,105), P4=(95,400,100). No son puntos enseñados ni resultados de medición.

## Pruebas de simulación
- [ ] Importar CAD y comprobar escala/origen, posición del robot/mesa.
- [ ] Incluir vasos con altura y dimensiones reales para comprobar interferencias.
- [ ] Confirmar orientación y abertura de las dos mordazas, plumón y TCP.
- [ ] main1 restaura objeto, orientación y HOME; probar desde un estado seguro.
- [ ] main4 encuentra destinos alcanzables y muestra punto rechazado si falla. TargetOK no verifica colisiones/interpolación.
- [ ] main3: aproximación exterior, entrada lateral, agarre de prueba, elevación inclinada, cara correcta, giro al público, horizontalización en alto, alineación y descenso en Z, liberación y retirada.
- [ ] main2: figura 1 derecha; confirmar figura 6 no reflejada. Probar las seis figuras.
- [ ] main conectado con ESP32: verificar 1–6, evitar comandos duplicados, confirmar ACK y terminación.
- [ ] Verificar todos los recorridos intermedios con colisiones activadas, incluyendo giros, aproximación desde HOME y retorno.
- [ ] Registrar captura/log del ciclo completo y duración.

## Errores históricos
- 2997: colisión durante P5, indicador rojo en esquina del tablero; causa exacta sin confirmar.
- 4035: giro sin traslación mediante movimiento lineal; se propuso ROT para rotación.
- 4066: restricción articular en P2 con agarre -Y; búsqueda automática de esa variante no encontró solución. Se regresó a +X.
- Errores de compilación anteriores: SimGet, círculo/Elipse; coordenadas precalculadas y Double. El borrador reconstruido tiene las funciones referenciadas, pero no se ha compilado aquí.
- El programa guarda y compara posición/orientación del objeto antes de liberar. Comparación de ángulos Euler por coseno es un control aproximado, no una validación general de equivalencia de poses.

## Validación física, pendiente
Medir TCP real, abertura/fuerza de mordazas, espesor, masa, centro de gravedad, fricción, posiciones de vasos y mesa. Identificar puertos y E/S, asegurar retención mecánica suficiente. Probar bajo supervisión, con área despejada, guardas y protecciones activas. No trasladar automáticamente SimSet Pick/Place o reset de objeto a hardware; no forzar HOME tras una colisión. Los parámetros físicos finales se registrarán después de la presentación.
