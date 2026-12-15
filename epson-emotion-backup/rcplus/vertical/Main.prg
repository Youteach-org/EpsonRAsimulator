' EPSON EMOTION - C4 - PIZARRON VERTICAL
' SOLO SIMULADOR RC+ - REVISION DE SINTAXIS 2026-12-15
' Caja X=295, Y=3, Z=397 mm; rotacion inicial 0,0,0
Global Double bx, by, bz, hx, hy, hz
Global Double gRotX, gRotY, gRotZ
Global Real gCentroX, gCentroY, suelo, esponja
Global Real altura, escala, escalaMax, margen
Global Real insercion, separacion, aproxZ
Global Real piValor, giroMordazas, frente
Global Integer configuracion, variante, sentido
Global Integer agarreValido, dibujoValido, soloPrueba, puntoError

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
    Call Configurar
    Call ReiniciarSimulacion
    Call EjecutarCiclo(1)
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
    Call BuscarDibujo
    Call BuscarAgarre
    Tool 0
    Print "DESTINOS COMPROBADOS SIN MOVIMIENTO"
Fend

Function Parametros
    piValor = 3.14159265
    gCentroX = 0
    gCentroY = 400
    suelo = 0
    esponja = 50
    altura = 15
    escalaMax = 1.5
    margen = 30
    insercion = 0
    separacion = 40
    aproxZ = 60
    giroMordazas = 90
    frente = 180
    agarreValido = 0
    dibujoValido = 0
    soloPrueba = 0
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
    Double xReset, yReset, zReset
    objeto$ = "Pizarron"
    xReset = gCentroX
    yReset = gCentroY
    zReset = suelo + esponja + 198.5
    Call LiberarPizarron
    SimSet objeto$.PositionX, xReset
    SimSet objeto$.PositionY, yReset
    SimSet objeto$.PositionZ, zReset
    SimSet objeto$.RotationX, 0.0
    SimSet objeto$.RotationY, 0.0
    SimSet objeto$.RotationZ, 0.0
    SimSet ResetCollision
    Call LeerPizarron
    Call HomeAbajo
    Call RegistrarHome
    Print "PIZARRON VERTICAL RESTAURADO"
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
    SimGet objeto$.RotationX, gRotX
    SimGet objeto$.RotationY, gRotY
    SimGet objeto$.RotationZ, gRotZ
    If Abs(hx - 147.5) > 1 Or Abs(hy - 1.5) > 0.5 Or Abs(hz - 198.5) > 1 Then
        Print "CONFIGURAR PIZARRON X=295 Y=3 Z=397"
        Print "SEMIDIMENSIONES: ", hx, hy, hz
        Quit All
    EndIf
    If Abs(gRotX) > 0.1 Or Abs(gRotY) > 0.1 Or Abs(gRotZ) > 0.1 Then
        Print "PIZARRON DEBE TENER ROTACIONES CERO"
        Quit All
    EndIf
    escala = escalaMax
    If (hx - 15) / 44 < escala Then
        escala = (hx - 15) / 44
    EndIf
    If (hz - 15) / 44 < escala Then
        escala = (hz - 15) / 44
    EndIf
    agarreValido = 0
    dibujoValido = 0
    Print "CENTRO: ", bx, by, bz
    Print "ESCALA: ", escala
Fend

Function AsignarConfiguracion(opcion As Integer)
    Select opcion
        Case 1
            P80 = P80 /R /A /NF
        Case 2
            P80 = P80 /R /A /F
        Case 3
            P80 = P80 /R /B /NF
        Case 4
            P80 = P80 /R /B /F
        Case 5
            P80 = P80 /L /A /NF
        Case 6
            P80 = P80 /L /A /F
        Case 7
            P80 = P80 /L /B /NF
        Case 8
            P80 = P80 /L /B /F
    Send
Fend

Function BuscarDibujo
    Integer opcion, orientacion, figura
    Tool 1
    soloPrueba = 1
    For orientacion = 1 To 2
        For opcion = 1 To 8
            If orientacion = 1 Then
                P80 = XY(bx, by - hy, bz, 0, 0, -90)
            Else
                P80 = XY(bx, by - hy, bz, 180, 0, 90)
            EndIf
            Call AsignarConfiguracion(opcion)
            P1 = P80
            P20 = P1 -Y(altura + 40)
            dibujoValido = 1
            P22 = P1 -Y(altura)
            If Not TargetOK(P20) Then
                dibujoValido = 0
            EndIf
            If Not TargetOK(P22) Then
                dibujoValido = 0
            EndIf
            For figura = 1 To 6
                If dibujoValido = 1 Then
                    Call DibujarFigura(figura)
                EndIf
            Next figura
            If dibujoValido = 1 Then
                soloPrueba = 0
                Print "PLANO DE DIBUJO X-Z VALIDO"
                Exit Function
            EndIf
        Next opcion
    Next orientacion
    soloPrueba = 0
    Print "NO SE ENCONTRO CONFIGURACION DE DIBUJO"
    Quit All
Fend

Function CalcularAgarre
    Integer indice
    Real grados, radianes, radio, largo
    Real zSegura, uGiro
    radio = hx - insercion
    largo = hx + radio
    If variante = 1 Then
        P80 = XY(bx + radio, by, bz, 0, -90, 0)
    Else
        P80 = XY(bx + radio, by, bz, 180, 90, 0)
    EndIf
    Call AsignarConfiguracion(configuracion)
    P4 = P80
    P3 = P4 +X(separacion + insercion)
    P2 = P3 +Z(aproxZ)
    P5 = P4 +Z(5)
    P30 = P4 +Z(margen)
    For indice = 31 To 36
        grados = (indice - 30) * 15
        radianes = grados * piValor / 180
        zSegura = bz - hz + margen + largo * Sin(radianes) + hz * Cos(radianes)
        P(indice) = P30 +X(radio * (Cos(radianes) - 1)) +Z(zSegura - CZ(P30))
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
    For indice = 37 To 42
        P(indice) = P36
        uGiro = CU(P36) + sentido * frente * (indice - 36) / 6
        If uGiro > 180 Then
            uGiro = uGiro - 360
        EndIf
        If uGiro < -180 Then
            uGiro = uGiro + 360
        EndIf
        CU(P(indice)) = uGiro
    Next indice
Fend

Function VerificarAgarre
    Integer indice
    agarreValido = 0
    For indice = 2 To 5
        puntoError = indice
        If Not TargetOK(P(indice)) Then
            Exit Function
        EndIf
    Next indice
    For indice = 30 To 42
        puntoError = indice
        If Not TargetOK(P(indice)) Then
            Exit Function
        EndIf
    Next indice
    puntoError = 0
    agarreValido = 1
Fend

Function BuscarAgarre
    Integer distancia, nivel, giro, mejorPunto
    Tool 2
    mejorPunto = 0
    For distancia = 0 To 2
        separacion = 40 - 10 * distancia
        For nivel = 0 To 2
            aproxZ = 60 - 20 * nivel
            For giro = 1 To 2
                sentido = 1
                If giro = 2 Then
                    sentido = -1
                EndIf
                For variante = 1 To 2
                    For configuracion = 1 To 8
                        Call CalcularAgarre
                        Call VerificarAgarre
                        If agarreValido = 1 Then
                            Print "AGARRE DERECHO VALIDO"
                            Print "CONFIGURACION: ", configuracion
                            Print "VARIANTE: ", variante
                            Print "SENTIDO GIRO: ", sentido
                            Print "P4: ", CX(P4), CY(P4), CZ(P4)
                            Print "P36: ", CX(P36), CY(P36), CZ(P36)
                            Exit Function
                        EndIf
                        If puntoError > mejorPunto Then
                            mejorPunto = puntoError
                            Print "PUNTO RECHAZADO: P", puntoError
                        EndIf
                    Next configuracion
                Next variante
            Next giro
        Next nivel
    Next distancia
    Print "AGARRE NO ALCANZABLE. P", mejorPunto
    Quit All
Fend

Function DibujarFigura(figura As Integer)
    Select figura
        Case 1
            Call Feliz
        Case 2
            Call Triste
        Case 3
            Call Corazon
        Case 4
            Call Enojada
        Case 5
            Call CorazonPequeno
        Case 6
            Call Rayo
    Send
Fend

Function EjecutarCiclo(figura As Integer)
    Call LeerPizarron
    Call HomeAbajo
    Call BuscarDibujo
    Call BuscarAgarre
    Tool 1
    SpeedS 20
    AccelS 50
    Go P20
    Move P1 -Y(altura)
    Call DibujarFigura(figura)
    Move P1 -Y(altura)
    Move P20
    Print "DIBUJO TERMINADO"
    Call HomeAbajo
    Call Manipular
    Call HomeAbajo
    Print "CICLO TERMINADO"
Fend

Function ComprobarRetorno
    String objeto$
    Double xFinal, yFinal, zFinal
    Double rxFinal, ryFinal, rzFinal
    objeto$ = "Pizarron"
    SimGet objeto$.PositionX, xFinal
    SimGet objeto$.PositionY, yFinal
    SimGet objeto$.PositionZ, zFinal
    SimGet objeto$.RotationX, rxFinal
    SimGet objeto$.RotationY, ryFinal
    SimGet objeto$.RotationZ, rzFinal
    If Abs(xFinal - bx) > 1 Or Abs(yFinal - by) > 1 Or Abs(zFinal - bz) > 1 Then
        Print "ERROR DE POSICION. NO LIBERAR"
        Quit All
    EndIf
    If Cos((rxFinal - gRotX) * piValor / 180) < 0.9998 Or Cos((ryFinal - gRotY) * piValor / 180) < 0.9998 Or Cos((rzFinal - gRotZ) * piValor / 180) < 0.9998 Then
        Print "ERROR DE ORIENTACION. NO LIBERAR"
        Quit All
    EndIf
    Print "POSICION Y ORIENTACION RESTAURADAS"
Fend

Function Manipular
    String robot$, objeto$
    Integer indice
    Double zFinal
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
    Go P2
    Move P3
    Move P4
    Wait 0.5
    SimSet robot$.Pick, objeto$, 2
    Wait 0.5
    Move P5
    SimGet objeto$.PositionZ, zFinal
    If Abs(zFinal - bz - 5) > 1 Then
        Print "ERROR DE AGARRE VIRTUAL"
        Quit All
    EndIf
    Move P30
    For indice = 31 To 36
        Print "GIRO EN PLANO: ", (indice - 30) * 15
        Move P(indice) ROT
    Next indice
    Print "FIGURA DERECHA"
    If frente <> 0 Then
        For indice = 37 To 42
            Move P(indice) ROT
        Next indice
    EndIf
    Print "MOSTRANDO PIZARRON"
    Wait 4
    If frente <> 0 Then
        For indice = 41 To 36 Step -1
            Move P(indice) ROT
        Next indice
    EndIf
    For indice = 35 To 30 Step -1
        Move P(indice) ROT
    Next indice
    Print "PIZARRON EN RETRATO SOBRE ESPONJA"
    SpeedS 5
    Move P5
    SpeedS 2
    Move P4
    Wait 0.5
    Call ComprobarRetorno
    SimSet robot$.Place, objeto$
    Wait 0.5
    SpeedS 5
    Move P3
    SpeedS 10
    Move P2
    Print "PIZARRON DEVUELTO"
Fend

Function LimpiarCom
    String basura$
    Do While ChkCom(1001) > 0
        Read #1001, basura$, 1
    Loop
Fend

Function InicioTrazo(dx As Real, dy As Real)
    P21 = P1 +X(dy * escala) -Z(dx * escala)
    If soloPrueba = 1 Then
        P22 = P21 -Y(altura)
        If Not TargetOK(P22) Then
            dibujoValido = 0
        EndIf
        If Not TargetOK(P21) Then
            dibujoValido = 0
        EndIf
        Exit Function
    EndIf
    Move P21 -Y(altura)
    Move P21
Fend

Function Trazo(dx As Real, dy As Real)
    P21 = P1 +X(dy * escala) -Z(dx * escala)
    If soloPrueba = 1 Then
        If Not TargetOK(P21) Then
            dibujoValido = 0
        EndIf
        Exit Function
    EndIf
    Move P21
Fend

Function FinTrazo
    If soloPrueba = 1 Then
        P22 = P21 -Y(altura)
        If Not TargetOK(P22) Then
            dibujoValido = 0
        EndIf
        Exit Function
    EndIf
    Move Here -Y(altura)
Fend

Function DibujarSegmento(xInicial As Real, yInicial As Real, xFinal As Real, yFinal As Real)
    Call InicioTrazo(xInicial, yInicial)
    Call Trazo(xFinal, yFinal)
    Call FinTrazo
Fend

Function DibujarOvalo(ovalX As Real, ovalY As Real, radioX As Real, radioY As Real)
    Call InicioTrazo(ovalX + radioX, ovalY)
    Call Trazo(ovalX + radioX * 0.9808, ovalY + radioY * 0.1951)
    Call Trazo(ovalX + radioX * 0.9239, ovalY + radioY * 0.3827)
    Call Trazo(ovalX + radioX * 0.8315, ovalY + radioY * 0.5556)
    Call Trazo(ovalX + radioX * 0.7071, ovalY + radioY * 0.7071)
    Call Trazo(ovalX + radioX * 0.5556, ovalY + radioY * 0.8315)
    Call Trazo(ovalX + radioX * 0.3827, ovalY + radioY * 0.9239)
    Call Trazo(ovalX + radioX * 0.1951, ovalY + radioY * 0.9808)
    Call Trazo(ovalX, ovalY + radioY)
    Call Trazo(ovalX - radioX * 0.1951, ovalY + radioY * 0.9808)
    Call Trazo(ovalX - radioX * 0.3827, ovalY + radioY * 0.9239)
    Call Trazo(ovalX - radioX * 0.5556, ovalY + radioY * 0.8315)
    Call Trazo(ovalX - radioX * 0.7071, ovalY + radioY * 0.7071)
    Call Trazo(ovalX - radioX * 0.8315, ovalY + radioY * 0.5556)
    Call Trazo(ovalX - radioX * 0.9239, ovalY + radioY * 0.3827)
    Call Trazo(ovalX - radioX * 0.9808, ovalY + radioY * 0.1951)
    Call Trazo(ovalX - radioX, ovalY)
    Call Trazo(ovalX - radioX * 0.9808, ovalY - radioY * 0.1951)
    Call Trazo(ovalX - radioX * 0.9239, ovalY - radioY * 0.3827)
    Call Trazo(ovalX - radioX * 0.8315, ovalY - radioY * 0.5556)
    Call Trazo(ovalX - radioX * 0.7071, ovalY - radioY * 0.7071)
    Call Trazo(ovalX - radioX * 0.5556, ovalY - radioY * 0.8315)
    Call Trazo(ovalX - radioX * 0.3827, ovalY - radioY * 0.9239)
    Call Trazo(ovalX - radioX * 0.1951, ovalY - radioY * 0.9808)
    Call Trazo(ovalX, ovalY - radioY)
    Call Trazo(ovalX + radioX * 0.1951, ovalY - radioY * 0.9808)
    Call Trazo(ovalX + radioX * 0.3827, ovalY - radioY * 0.9239)
    Call Trazo(ovalX + radioX * 0.5556, ovalY - radioY * 0.8315)
    Call Trazo(ovalX + radioX * 0.7071, ovalY - radioY * 0.7071)
    Call Trazo(ovalX + radioX * 0.8315, ovalY - radioY * 0.5556)
    Call Trazo(ovalX + radioX * 0.9239, ovalY - radioY * 0.3827)
    Call Trazo(ovalX + radioX * 0.9808, ovalY - radioY * 0.1951)
    Call Trazo(ovalX + radioX, ovalY)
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
