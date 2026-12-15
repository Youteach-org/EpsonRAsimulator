' EPSON EMOTION - C4 - SOLO CONTROLADOR VIRTUAL
' Respaldo reconstruido del ultimo codigo del chat; NO validado
Global Double bx, by, bz
Global Double hx, hy, hz
Global Real escala, altura, insercion, separacion
Global Real alturaAproximacion, piValor, giroMordazas
Global Real distanciaGiro, alturaRetorno
Global Integer configuracion, variante, agarreValido, puntoError

Function main
    String dato$, linea$, gesto$
    Call Configurar
    Call ReiniciarSimulacion
    linea$ = ""
    OpenCom #1001
    Print "EPSON EMOTION"
    Print "ESPERANDO ESP32"
    Do
        If ChkCom(1001) > 0 Then
            Read #1001, dato$, 1
            If dato$ = Chr$(10) Then
                gesto$ = ""
                If Left$(linea$, 7) = "BT RX: " Then
                    gesto$ = Mid$(linea$, 8, 1)
                Else
                    If Len(linea$) = 1 Then
                        gesto$ = linea$
                    EndIf
                EndIf
                Select gesto$
                    Case "1"
                        Call EjecutarCiclo(1)
                        Call LimpiarCom
                    Case "2"
                        Call EjecutarCiclo(2)
                        Call LimpiarCom
                    Case "3"
                        Call EjecutarCiclo(3)
                        Call LimpiarCom
                    Case "4"
                        Call EjecutarCiclo(4)
                        Call LimpiarCom
                    Case "5"
                        Call EjecutarCiclo(5)
                        Call LimpiarCom
                    Case "6"
                        Call EjecutarCiclo(6)
                        Call LimpiarCom
                Send
                linea$ = ""
            Else
                If dato$ <> Chr$(13) Then
                    linea$ = linea$ + dato$
                EndIf
                If Len(linea$) > 100 Then
                    linea$ = ""
                EndIf
            EndIf
        Else
            Wait 0.01
        EndIf
    Loop
Fend

Function main1
    Call Configurar
    Call ReiniciarSimulacion
    Print "RESET COMPLETADO"
Fend

Function main2
    Integer figura
    figura = 1
    Call Configurar
    Call ReiniciarSimulacion
    Call EjecutarCiclo(figura)
Fend

Function main3
    Call Configurar
    Call ReiniciarSimulacion
    Call BuscarAgarre
    Call Manipular
    Call HomeAbajo
Fend

Function main4
    Call Parametros
    Call ConfigurarTools
    Call LeerPizarron
    Call GenerarPuntos
    Tool 2
    Call BuscarAgarre
    Tool 0
    Print "DIAGNOSTICO TERMINADO"
    Print "NO SE REALIZARON MOVIMIENTOS"
Fend

Function Parametros
    piValor = 3.14159265
    altura = 15
    escala = 1
    insercion = 5
    separacion = 40
    alturaAproximacion = 100
    giroMordazas = 0
    agarreValido = 0
Fend

Function Configurar
    Call Parametros
    Call ConfigurarTools
    Call ConfigurarMotor
Fend

Function ConfigurarTools
    Tool 0
    TLSet 1, XY(40, 0, 150, 0, 0, 0)
    TLSet 2, XY(0, 0, 100, giroMordazas, 0, 0)
Fend

Function ConfigurarMotor
    Motor On
    Power Low
    Speed 5
    Accel 5, 5
    SpeedS 20
    AccelS 100
    SpeedR 10
    AccelR 30, 30
    CP Off
Fend

Function HomeAbajo
    Real sentido1, sentido2, sentido3
    Tool 0
    P90 = JA(0, 0, 0, 0, -90, 0)
    P91 = JA(0, 0, 0, 0, 90, 0)
    sentido1 = Cos(CV(P90) * piValor / 180)
    sentido1 = sentido1 * Cos(CW(P90) * piValor / 180)
    sentido2 = Cos(CV(P91) * piValor / 180)
    sentido2 = sentido2 * Cos(CW(P91) * piValor / 180)
    If sentido1 < sentido2 Then
        P0 = P90
    Else
        P0 = P91
    EndIf
    sentido3 = Cos(CV(P0) * piValor / 180)
    sentido3 = sentido3 * Cos(CW(P0) * piValor / 180)
    If sentido3 > -0.99 Then
        Print "ERROR: HOME NO VERTICAL"
        Quit All
    EndIf
    Speed 5
    Accel 5, 5
    Go P0
    Print "HOME: PINZA HACIA ABAJO"
Fend

Function RegistrarHome
    Tool 0
    HomeSet Pls(1), Pls(2), Pls(3), Pls(4), Pls(5), Pls(6)
Fend

Function LiberarPizarron
    String robot$, objeto$
    robot$ = RobotName$()
    objeto$ = "Pizarron"
    OnErr GoTo ErrorLiberar
    SimSet robot$.Place, objeto$
    Exit Function
ErrorLiberar:
    If Err = 7779 Then
        EResume YaLiberado
    EndIf
    Print "ERROR AL LIBERAR: ", Err
    Quit All
YaLiberado:
    Print "PIZARRON LIBERADO"
Fend

Function ReiniciarSimulacion
    String objeto$
    objeto$ = "Pizarron"
    Call LiberarPizarron
    SimSet objeto$.PositionX, 0.0
    SimSet objeto$.PositionY, 400.0
    SimSet objeto$.PositionZ, 100.0
    SimSet objeto$.RotationX, 0.0
    SimSet objeto$.RotationY, 0.0
    SimSet objeto$.RotationZ, 0.0
    SimSet ResetCollision
    Call LeerPizarron
    Call GenerarPuntos
    Call HomeAbajo
    Call RegistrarHome
    Print "PIZARRON RESTAURADO"
    Print "SIMULACION REINICIADA"
Fend

Function LeerPizarron
    String objeto$
    objeto$ = "Pizarron"
    SimGet objeto$.PositionX, bx
    SimGet objeto$.PositionY, by
    SimGet objeto$.PositionZ, bz
    SimGet objeto$.HalfSizeX, hx
    SimGet objeto$.HalfSizeY, hy
    SimGet objeto$.HalfSizeZ, hz
    escala = 1
    If (hy - 10) / 78.5 < escala Then
        escala = (hy - 10) / 78.5
    EndIf
    If (hx - 10) / 44 < escala Then
        escala = (hx - 10) / 44
    EndIf
    If escala <= 0 Then
        Print "ERROR EN DIMENSIONES"
        Quit All
    EndIf
    distanciaGiro = hx * 2 - insercion
    Print "CENTRO: ", bx, by, bz
    Print "ANCHO: ", hx * 2
    Print "LARGO: ", hy * 2
    Print "ESPESOR: ", hz * 2
    Print "ESCALA: ", escala
    Print "RADIO DE LEVANTAMIENTO: ", distanciaGiro
Fend

Function GenerarPuntos
    Real superficieZ
    superficieZ = bz + hz
    P1 = XY(bx, by, superficieZ, 0, 0, 180)
    P20 = P1 +Z(altura + 40)
    agarreValido = 0
    Print "PUNTOS DE DIBUJO CALCULADOS"
Fend

Function AsignarConfiguracion(opcion As Integer)
    Select opcion
        Case 1
            P4 = P4 /R /A /NF
        Case 2
            P4 = P4 /R /A /F
        Case 3
            P4 = P4 /R /B /NF
        Case 4
            P4 = P4 /R /B /F
        Case 5
            P4 = P4 /L /A /NF
        Case 6
            P4 = P4 /L /A /F
        Case 7
            P4 = P4 /L /B /NF
        Case 8
            P4 = P4 /L /B /F
    Send
Fend

Function CalcularGiros
    Integer indice
    Real grados, radianes, avanceX, avanceZ
    P30 = P5
    For indice = 31 To 36
        grados = (indice - 30) * 15
        radianes = grados * piValor / 180
        avanceX = distanciaGiro * (Cos(radianes) - 1)
        avanceZ = (distanciaGiro + 10) * Sin(radianes)
        P(indice) = P30 +X(avanceX) +Z(avanceZ)
        If variante = 1 Then
            CU(P(indice)) = 180
            CV(P(indice)) = -90 + grados
            CW(P(indice)) = 180
        Else
            CU(P(indice)) = 0
            CV(P(indice)) = 90 - grados
            CW(P(indice)) = 180
        EndIf
    Next indice
    P37 = P36
    P38 = P36
    P39 = P36
    CU(P37) = CU(P36) - 30
    CU(P38) = CU(P36) - 60
    CU(P39) = CU(P36) - 90
    Call CalcularRetorno
Fend

Function CalcularRetorno
    Integer indice, origen
    Real diferenciaZ
    alturaRetorno = CZ(P36)
    For indice = 40 To 45
        origen = 75 - indice
        diferenciaZ = alturaRetorno - CZ(P(origen))
        P(indice) = P(origen) +Z(diferenciaZ)
    Next indice
    P46 = P4 +Z(30)
    P47 = P4 +Z(5)
Fend

Function CalcularAgarre
    Real agarreX
    agarreX = bx + hx - insercion
    If variante = 1 Then
        P4 = XY(agarreX, by, bz, 0, -90, 0)
    Else
        P4 = XY(agarreX, by, bz, 180, 90, 0)
    EndIf
    Call AsignarConfiguracion(configuracion)
    P3 = P4 +X(separacion + insercion)
    P2 = P3 +Z(alturaAproximacion)
    P5 = P4 +Z(5)
    Call CalcularGiros
Fend

Function VerificarAgarre
    Integer indice
    agarreValido = 0
    puntoError = 2
    If TargetOK(P2) = False Then
        Exit Function
    EndIf
    puntoError = 3
    If TargetOK(P3) = False Then
        Exit Function
    EndIf
    puntoError = 4
    If TargetOK(P4) = False Then
        Exit Function
    EndIf
    puntoError = 5
    If TargetOK(P5) = False Then
        Exit Function
    EndIf
    For indice = 31 To 47
        puntoError = indice
        If TargetOK(P(indice)) = False Then
            Exit Function
        EndIf
    Next indice
    puntoError = 0
    agarreValido = 1
Fend

Function BuscarAgarre
    Integer distancia, nivel, mejorPunto
    agarreValido = 0
    mejorPunto = 0
    Tool 2
    Print "BUSCANDO AGARRE Y RETORNO HORIZONTAL"
    For distancia = 0 To 2
        separacion = 40 - distancia * 10
        For nivel = 0 To 2
            alturaAproximacion = 100 - nivel * 30
            For variante = 1 To 2
                For configuracion = 1 To 8
                    Call CalcularAgarre
                    Call VerificarAgarre
                    If agarreValido = 1 Then
                        Print "CONFIGURACION VALIDA"
                        Print "CONFIGURACION: ", configuracion
                        Print "VARIANTE: ", variante
                        Print "SEPARACION: ", separacion
                        Print "ALTURA APROXIMACION: ", alturaAproximacion
                        Print "P4: ", CX(P4), CY(P4), CZ(P4)
                        Print "P36: ", CX(P36), CY(P36), CZ(P36)
                        Print "P45: ", CX(P45), CY(P45), CZ(P45)
                        Print "ALTURA RETORNO: ", alturaRetorno
                        Exit Function
                    EndIf
                    If puntoError > mejorPunto Then
                        mejorPunto = puntoError
                        Print "PUNTO RECHAZADO: P", puntoError
                        Print "CONFIGURACION: ", configuracion
                        Print "VARIANTE: ", variante
                    EndIf
                Next configuracion
            Next variante
        Next nivel
    Next distancia
    Print "NINGUNA CONFIGURACION COMPLETA VALIDA"
    Print "PUNTO RECHAZADO: P", mejorPunto
    Print "NO SE REALIZARAN MOVIMIENTOS"
    Quit All
Fend

Function EjecutarCiclo(figura As Integer)
    Call LeerPizarron
    Call GenerarPuntos
    Call HomeAbajo
    Call BuscarAgarre
    Tool 1
    SpeedS 20
    AccelS 100
    Go P20
    Move P1 +Z(altura)
    Select figura
        Case 1
            Print "CARITA FELIZ"
            Call Feliz
        Case 2
            Print "CARITA TRISTE"
            Call Triste
        Case 3
            Print "CORAZON"
            Call Corazon
        Case 4
            Print "CARITA ENOJADA"
            Call Enojada
        Case 5
            Print "CORAZON CON DESTELLOS"
            Call CorazonPequeno
        Case 6
            Print "RAYO"
            Call Rayo
    Send
    Move P1 +Z(altura)
    Move P20
    Print "DIBUJO TERMINADO"
    Call HomeAbajo
    Call Manipular
    Call HomeAbajo
    Print "CICLO TERMINADO"
Fend

Function Manipular
    String robot$, objeto$
    Integer indice
    Double xInicial, yInicial, zInicial
    Double xFinal, yFinal, zFinal
    Double rotInicialX, rotInicialY, rotInicialZ
    Double rotFinalX, rotFinalY, rotFinalZ
    Real comprobacionX, comprobacionY, comprobacionZ
    robot$ = RobotName$()
    objeto$ = "Pizarron"
    Tool 2
    Speed 5
    Accel 5, 5
    SpeedS 10
    AccelS 50
    SpeedR 5
    AccelR 20, 20
    CP Off
    If agarreValido = 0 Then
        Call BuscarAgarre
    EndIf
    SimGet objeto$.PositionX, xInicial
    SimGet objeto$.PositionY, yInicial
    SimGet objeto$.PositionZ, zInicial
    SimGet objeto$.RotationX, rotInicialX
    SimGet objeto$.RotationY, rotInicialY
    SimGet objeto$.RotationZ, rotInicialZ
    Print "POSICION ORIGINAL GUARDADA"
    Print "APROXIMACION P2"
    Go P2
    P2 = Here
    Print "DESCENDIENDO A P3"
    Move P3
    P3 = Here
    Print "ENTRANDO ENTRE LAS MORDAZAS"
    Move P4
    Wait 0.5
    P4 = Here
    SimSet robot$.Pick, objeto$, 2
    Wait 0.5
    Print "PIZARRON AGARRADO"
    P5 = P4 +Z(5)
    Move P5
    P5 = Here
    SimGet objeto$.PositionZ, zFinal
    If Abs(zFinal - zInicial - 5) > 1 Then
        Print "ERROR: PIZARRON NO LEVANTADO"
        Quit All
    EndIf
    Print "AGARRE COMPROBADO"
    Call CalcularGiros
    Call VerificarAgarre
    If agarreValido = 0 Then
        Print "ERROR EN PUNTO P", puntoError
        Quit All
    EndIf
    Print "INICIANDO LEVANTAMIENTO CURVO"
    For indice = 31 To 36
        Print "INCLINACION: ", (indice - 30) * 15
        Move P(indice) ROT
        P(indice) = Here
    Next indice
    Print "PIZARRON VERTICAL"
    Wait 0.5
    Call CalcularRetorno
    For indice = 40 To 47
        If TargetOK(P(indice)) = False Then
            Print "RETORNO NO ALCANZABLE: P", indice
            Quit All
        EndIf
    Next indice
    Print "ORIENTANDO HACIA EL PUBLICO"
    For indice = 37 To 39
        Move P(indice) ROT
        P(indice) = Here
    Next indice
    Print "MOSTRANDO FIGURA"
    Wait 4
    Print "DESHACIENDO GIRO DE PRESENTACION"
    For indice = 38 To 36 Step -1
        Move P(indice) ROT
    Next indice
    Wait 0.5
    Print "RECUPERANDO HORIZONTAL EN EL AIRE"
    For indice = 40 To 45
        Print "INCLINACION: ", (45 - indice) * 15
        Print "ALTURA OBJETIVO: ", CZ(P(indice))
        Move P(indice) ROT
    Next indice
    Wait 0.5
    SimGet objeto$.RotationX, rotFinalX
    comprobacionX = Cos((rotFinalX - rotInicialX) * piValor / 180)
    SimGet objeto$.RotationY, rotFinalY
    comprobacionY = Cos((rotFinalY - rotInicialY) * piValor / 180)
    SimGet objeto$.RotationZ, rotFinalZ
    comprobacionZ = Cos((rotFinalZ - rotInicialZ) * piValor / 180)
    If comprobacionX < 0.9998 Or comprobacionY < 0.9998 Or comprobacionZ < 0.9998 Then
        Print "ERROR: PIZARRON NO HORIZONTAL"
        Print "ROTACION X: ", rotFinalX
        Print "ROTACION Y: ", rotFinalY
        Print "ROTACION Z: ", rotFinalZ
        Print "DESCENSO CANCELADO"
        Quit All
    EndIf
    Print "ORIENTACION ORIGINAL RESTAURADA"
    SimGet objeto$.PositionX, xFinal
    SimGet objeto$.PositionY, yFinal
    SimGet objeto$.PositionZ, zFinal
    If Abs(xFinal - xInicial) > 1 Then
        Print "ERROR: DESALINEACION X"
        Print "DESCENSO CANCELADO"
        Quit All
    EndIf
    If Abs(yFinal - yInicial) > 1 Then
        Print "ERROR: DESALINEACION Y"
        Print "DESCENSO CANCELADO"
        Quit All
    EndIf
    If zFinal < zInicial + 30 Then
        Print "ERROR: ALTURA INSUFICIENTE"
        Quit All
    EndIf
    Print "PIZARRON HORIZONTAL SOBRE LOS VASOS"
    SpeedS 10
    AccelS 30
    Print "DESCENSO HASTA 30 MM"
    Move P46
    SpeedS 5
    AccelS 20
    Print "DESCENSO HASTA 5 MM"
    Move P47
    Wait 0.5
    SpeedS 2
    AccelS 10
    Print "DEPOSITANDO PIZARRON"
    Move P4
    Wait 0.5
    SimGet objeto$.PositionX, xFinal
    SimGet objeto$.PositionY, yFinal
    SimGet objeto$.PositionZ, zFinal
    If Abs(xFinal - xInicial) > 1 Then
        Print "ERROR DE RETORNO X"
        Quit All
    EndIf
    If Abs(yFinal - yInicial) > 1 Then
        Print "ERROR DE RETORNO Y"
        Quit All
    EndIf
    If Abs(zFinal - zInicial) > 1 Then
        Print "ERROR DE RETORNO Z"
        Quit All
    EndIf
    SimGet objeto$.RotationX, rotFinalX
    comprobacionX = Cos((rotFinalX - rotInicialX) * piValor / 180)
    SimGet objeto$.RotationY, rotFinalY
    comprobacionY = Cos((rotFinalY - rotInicialY) * piValor / 180)
    SimGet objeto$.RotationZ, rotFinalZ
    comprobacionZ = Cos((rotFinalZ - rotInicialZ) * piValor / 180)
    If comprobacionX < 0.9998 Or comprobacionY < 0.9998 Or comprobacionZ < 0.9998 Then
        Print "ERROR: PIZARRON MAL ORIENTADO"
        Print "NO SE SOLTARA EL PIZARRON"
        Quit All
    EndIf
    Print "POSICION ORIGINAL COMPROBADA"
    Print "CARA DE DIBUJO HACIA ARRIBA"
    SimSet robot$.Place, objeto$
    Wait 0.5
    Print "PIZARRON LIBERADO"
    SpeedS 5
    AccelS 20
    Move P3
    SpeedS 10
    AccelS 50
    Move P2
    SpeedS 20
    AccelS 100
    Print "MANIPULACION TERMINADA"
Fend

Function LimpiarCom
    String basura$
    Do While ChkCom(1001) > 0
        Read #1001, basura$, 1
    Loop
Fend

Function InicioTrazo(dx As Real, dy As Real)
    Move P1 +X(dy * escala) -Y(dx * escala) +Z(altura)
    Move P1 +X(dy * escala) -Y(dx * escala)
Fend

Function Trazo(dx As Real, dy As Real)
    Move P1 +X(dy * escala) -Y(dx * escala)
Fend

Function FinTrazo
    Move Here +Z(altura)
Fend

Function DibujarSegmento(xInicial As Real, yInicial As Real, xFinal As Real, yFinal As Real)
    Call InicioTrazo(xInicial, yInicial)
    Call Trazo(xFinal, yFinal)
    Call FinTrazo
Fend

Function DibujarOvalo(centroX As Real, centroY As Real, radioX As Real, radioY As Real)
    Call InicioTrazo(centroX + radioX, centroY)
    Call Trazo(centroX + radioX * 0.9808, centroY + radioY * 0.1951)
    Call Trazo(centroX + radioX * 0.9239, centroY + radioY * 0.3827)
    Call Trazo(centroX + radioX * 0.8315, centroY + radioY * 0.5556)
    Call Trazo(centroX + radioX * 0.7071, centroY + radioY * 0.7071)
    Call Trazo(centroX + radioX * 0.5556, centroY + radioY * 0.8315)
    Call Trazo(centroX + radioX * 0.3827, centroY + radioY * 0.9239)
    Call Trazo(centroX + radioX * 0.1951, centroY + radioY * 0.9808)
    Call Trazo(centroX, centroY + radioY)
    Call Trazo(centroX - radioX * 0.1951, centroY + radioY * 0.9808)
    Call Trazo(centroX - radioX * 0.3827, centroY + radioY * 0.9239)
    Call Trazo(centroX - radioX * 0.5556, centroY + radioY * 0.8315)
    Call Trazo(centroX - radioX * 0.7071, centroY + radioY * 0.7071)
    Call Trazo(centroX - radioX * 0.8315, centroY + radioY * 0.5556)
    Call Trazo(centroX - radioX * 0.9239, centroY + radioY * 0.3827)
    Call Trazo(centroX - radioX * 0.9808, centroY + radioY * 0.1951)
    Call Trazo(centroX - radioX, centroY)
    Call Trazo(centroX - radioX * 0.9808, centroY - radioY * 0.1951)
    Call Trazo(centroX - radioX * 0.9239, centroY - radioY * 0.3827)
    Call Trazo(centroX - radioX * 0.8315, centroY - radioY * 0.5556)
    Call Trazo(centroX - radioX * 0.7071, centroY - radioY * 0.7071)
    Call Trazo(centroX - radioX * 0.5556, centroY - radioY * 0.8315)
    Call Trazo(centroX - radioX * 0.3827, centroY - radioY * 0.9239)
    Call Trazo(centroX - radioX * 0.1951, centroY - radioY * 0.9808)
    Call Trazo(centroX, centroY - radioY)
    Call Trazo(centroX + radioX * 0.1951, centroY - radioY * 0.9808)
    Call Trazo(centroX + radioX * 0.3827, centroY - radioY * 0.9239)
    Call Trazo(centroX + radioX * 0.5556, centroY - radioY * 0.8315)
    Call Trazo(centroX + radioX * 0.7071, centroY - radioY * 0.7071)
    Call Trazo(centroX + radioX * 0.8315, centroY - radioY * 0.5556)
    Call Trazo(centroX + radioX * 0.9239, centroY - radioY * 0.3827)
    Call Trazo(centroX + radioX * 0.9808, centroY - radioY * 0.1951)
    Call Trazo(centroX + radioX, centroY)
    Call FinTrazo
Fend

Function Cara
    Call DibujarOvalo(0, 0, 44, 44)
    Call DibujarOvalo(-15, 12, 3, 4)
    Call DibujarOvalo(15, 12, 3, 4)
Fend

Function Feliz
    Call Cara
    Call BocaFeliz
Fend

Function BocaFeliz
    Call InicioTrazo(-20.85, -12.03)
    Call Trazo(-19.26, -14.38)
    Call Trazo(-17.29, -16.53)
    Call Trazo(-14.98, -18.42)
    Call Trazo(-12.36, -20.02)
    Call Trazo(-9.49, -21.31)
    Call Trazo(-6.44, -22.24)
    Call Trazo(-3.25, -22.81)
    Call Trazo(-0.00, -23.00)
    Call Trazo(3.25, -22.81)
    Call Trazo(6.44, -22.24)
    Call Trazo(9.49, -21.31)
    Call Trazo(12.36, -20.02)
    Call Trazo(14.98, -18.42)
    Call Trazo(17.29, -16.53)
    Call Trazo(19.26, -14.38)
    Call Trazo(20.85, -12.03)
    Call FinTrazo

Fend

Function Triste
    Call Cara
    Call BocaTriste
Fend

Function BocaTriste
    Call InicioTrazo(20.85, -22.97)
    Call Trazo(19.26, -20.62)
    Call Trazo(17.29, -18.47)
    Call Trazo(14.98, -16.58)
    Call Trazo(12.36, -14.98)
    Call Trazo(9.49, -13.69)
    Call Trazo(6.44, -12.76)
    Call Trazo(3.25, -12.19)
    Call Trazo(0.00, -12.00)
    Call Trazo(-3.25, -12.19)
    Call Trazo(-6.44, -12.76)
    Call Trazo(-9.49, -13.69)
    Call Trazo(-12.36, -14.98)
    Call Trazo(-14.98, -16.58)
    Call Trazo(-17.29, -18.47)
    Call Trazo(-19.26, -20.62)
    Call Trazo(-20.85, -22.97)
    Call FinTrazo

Fend

Function DibujarCorazon(factor As Real)
    Call InicioTrazo(0, 20.25 * factor)
    Call Trazo(0.16 * factor, 21.56 * factor)
    Call Trazo(1.25 * factor, 25.11 * factor)
    Call Trazo(3.97 * factor, 29.90 * factor)
    Call Trazo(8.61 * factor, 34.56 * factor)
    Call Trazo(14.99 * factor, 37.76 * factor)
    Call Trazo(22.45 * factor, 38.53 * factor)
    Call Trazo(29.99 * factor, 36.48 * factor)
    Call Trazo(36.47 * factor, 31.83 * factor)
    Call Trazo(40.85 * factor, 25.25 * factor)
    Call Trazo(42.40 * factor, 17.60 * factor)
    Call Trazo(40.85 * factor, 9.66 * factor)
    Call Trazo(36.47 * factor, 1.97 * factor)
    Call Trazo(29.99 * factor, -5.27 * factor)
    Call Trazo(22.45 * factor, -12.05 * factor)
    Call Trazo(14.99 * factor, -18.46 * factor)
    Call Trazo(8.61 * factor, -24.46 * factor)
    Call Trazo(3.97 * factor, -29.84 * factor)
    Call Trazo(1.25 * factor, -34.19 * factor)
    Call Trazo(0.16 * factor, -37.05 * factor)
    Call Trazo(0, -38.05 * factor)
    Call Trazo(-0.16 * factor, -37.05 * factor)
    Call Trazo(-1.25 * factor, -34.19 * factor)
    Call Trazo(-3.97 * factor, -29.84 * factor)
    Call Trazo(-8.61 * factor, -24.46 * factor)
    Call Trazo(-14.99 * factor, -18.46 * factor)
    Call Trazo(-22.45 * factor, -12.05 * factor)
    Call Trazo(-29.99 * factor, -5.27 * factor)
    Call Trazo(-36.47 * factor, 1.97 * factor)
    Call Trazo(-40.85 * factor, 9.66 * factor)
    Call Trazo(-42.40 * factor, 17.60 * factor)
    Call Trazo(-40.85 * factor, 25.25 * factor)
    Call Trazo(-36.47 * factor, 31.83 * factor)
    Call Trazo(-29.99 * factor, 36.48 * factor)
    Call Trazo(-22.45 * factor, 38.53 * factor)
    Call Trazo(-14.99 * factor, 37.76 * factor)
    Call Trazo(-8.61 * factor, 34.56 * factor)
    Call Trazo(-3.97 * factor, 29.90 * factor)
    Call Trazo(-1.25 * factor, 25.11 * factor)
    Call Trazo(-0.16 * factor, 21.56 * factor)
    Call Trazo(0, 20.25 * factor)
    Call FinTrazo

Fend

Function Corazon
    Call DibujarCorazon(1)
Fend

Function Enojada
    Call DibujarOvalo(0, 0, 44, 44)
    Call DibujarOvalo(-15, 9, 3, 4)
    Call DibujarOvalo(15, 9, 3, 4)
    Call InicioTrazo(-26, 23)
    Call Trazo(-7, 15)
    Call FinTrazo
    Call InicioTrazo(7, 15)
    Call Trazo(26, 23)
    Call FinTrazo
    Call InicioTrazo(-19, -23)
    Call Trazo(-16, -19)
    Call Trazo(-12, -16)
    Call Trazo(-8, -14)
    Call Trazo(-4, -13)
    Call Trazo(0, -12)
    Call Trazo(4, -13)
    Call Trazo(8, -14)
    Call Trazo(12, -16)
    Call Trazo(16, -19)
    Call Trazo(19, -23)
    Call FinTrazo
Fend

Function CorazonPequeno
    Call DibujarCorazon(0.55)
    Call DibujarSegmento(-39, 12, -27, 12)
    Call DibujarSegmento(-33, 6, -33, 18)
    Call DibujarSegmento(27, 20, 39, 20)
    Call DibujarSegmento(33, 14, 33, 26)
Fend

Function Rayo
    Call InicioTrazo(5, 40)
    Call Trazo(-29, -4)
    Call Trazo(-5, -4)
    Call Trazo(-17, -40)
    Call Trazo(30, 9)
    Call Trazo(6, 9)
    Call Trazo(18, 40)
    Call Trazo(5, 40)
    Call FinTrazo
Fend
