' EPSON EMOTION - C4 - PIZARRON HORIZONTAL SOBRE ESPONJA
' SOLO SIMULADOR RC+ - HOME DEL USUARIO INALTERABLE
' El HOME se configura exclusivamente en el Administrador del robot.
' Caja X=397, Y=295, Z=3 mm; rotacion inicial 0,0,0
Global Double bx, by, bz, hx, hy, hz
Global Double gRotX, gRotY, gRotZ
Global Real gCentroX, gCentroY, suelo, esponja
Global Real altura, escala, escalaMax, margen
Global Real insercion, separacion, aproxZ
Global Real piValor, giroMordazas, frente
Global Real holguraBorrado
Global Real retiroCarga, ajusteXCarga, holguraCarga, salidaXCarga
Global Real inclinacionCarga, inicioGiroCarga
Global Integer figuraBorrado
Global Integer configuracion, variante, sentido
Global Integer agarreValido, dibujoValido, soloPrueba, puntoError

' main: prueba completa SIN puerto serial.
Function main
    Call Configurar
    Call ReiniciarSimulacion
    Call EjecutarCiclo(1)
Fend

' main10: comunicacion ESP32, solo con puerto configurado.
Function main10
    String dato$, linea$, gesto$
    Call Configurar
    Call ReiniciarSimulacion
    linea$ = ""
    Call AbrirPuertoESP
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
    Call AcomodarPizarron
    Call DefinirBorrador
    Call BuscarBorrado(0)
    Call DefinirPlumon
    Call BuscarDibujo
    Call BuscarAgarre
    Tool 0
    Print "DESTINOS COMPROBADOS SIN MOVIMIENTO"
Fend

' main5: borrado aislado de la figura 1, sin ESP32 ni Pick.
Function main5
    Call Parametros
    Call ComprobarHomeDefinido
    Call AcomodarPizarron
    Call DefinirBorrador
    Call BuscarBorrado(figuraBorrado)
    Call ConfigurarMotor
    Call HomeAbajo
    Call BorrarFigura(figuraBorrado)
    Call HomeAbajo
Fend

' main6: calcula y comprueba destinos de borrado sin mover.
Function main6
    Call Parametros
    Call AcomodarPizarron
    Call DefinirBorrador
    Call BuscarBorrado(0)
    Tool 0
    Print "BORRADO: DIAGNOSTICO TERMINADO SIN MOVIMIENTO"
    MsgBox "Diagnostico main6 terminado. No se ordeno movimiento. Para probar borrado ejecutar main5."
Fend

' main7: contacto nominal de borrado; SOLO SIMULADOR.
' Ejecutar despues de comprobar main6 y main5.
Function main7
    Call Parametros
    Call ComprobarHomeDefinido
    holguraBorrado = 0
    Call AcomodarPizarron
    Call DefinirBorrador
    Call BuscarBorrado(figuraBorrado)
    Call ConfigurarMotor
    Call HomeAbajo
    Call BorrarFigura(figuraBorrado)
    Call HomeAbajo
Fend

' main8: solo restablece el pizarron, sin movimiento del brazo.
Function main8
    Call Parametros
    Call AcomodarPizarron
Fend

' main11: leer ambos adaptadores y calcular TCP, sin movimiento.
Function main11
    Call Parametros
    Call DefinirPlumon
    Call DefinirBorrador
    Tool 0
    MsgBox "plumon y borrador reconocidos. TCP nominales calculados."
Fend

' main12: probar solo entrada y retorno de dibujo sin tocar el tablero.
Function main12
    Call Configurar
    Call ComprobarHomeDefinido
    Call HomeAbajo
    Call LeerPizarron
    Call DefinirPlumon
    Call BuscarDibujo
    Call EntrarDibujo
    Call SalirDibujo
    Print "PRUEBA DE APROXIMACION Y RETORNO TERMINADA"
Fend

' main13: prueba de dibujo sin agarre ni borrado.
Function main13
    Call Configurar
    Call ReiniciarSimulacion
    Call DefinirPlumon
    Call BuscarDibujo
    Tool 1
    Call EntrarDibujo
    SpeedS 40
    AccelS 100
    P22 = P1 +Z(altura)
    Call MoverTrazo(22)
    Call DibujarFigura(1)
    P22 = P1 +Z(altura)
    Call MoverTrazo(22)
    Call MoverTrazo(20)
    Call SalirDibujo
    Print "DIBUJO TERMINADO EN HOME"
Fend

' main14: comprobar orientacion de mordazas desde fuera del tablero.
' No agarra, no levanta y no entra hasta P4. Solo simulador.
Function main14
    Call Configurar
    Call ReiniciarSimulacion
    Call BuscarAgarre
    Tool 2
    Speed 5
    Accel 5, 5
    SpeedS 10
    AccelS 50
    CP Off
    Go P2
    Move P3
    Print "J6 EN APROXIMACION DE AGARRE: ", Agl(6)
    MsgBox "Comprobar una mordaza arriba y otra abajo del pizarron. Aceptar para retirar."
    Move P2
    Call HomeAbajo
Fend

Function Parametros
    piValor = 3.14159265
    gCentroX = 0
    gCentroY = 320
    suelo = 0
    esponja = 100
    altura = 15
    escalaMax = 1.5
    margen = 30
    retiroCarga = 100
    ajusteXCarga = 0
    salidaXCarga = 30
    inclinacionCarga = 60
    inicioGiroCarga = 15
    holguraCarga = 10
    insercion = 0
    separacion = 40
    aproxZ = 60
    giroMordazas = 0
    frente = 90
    agarreValido = 0
    dibujoValido = 0
    soloPrueba = 0
    holguraBorrado = 2
    figuraBorrado = 1
Fend

Function Configurar
    Call Parametros
    Call ConfigurarTools
    Call ConfigurarMotor
Fend

Function ConfigurarTools
    Tool 0
    TLSet 2, XY(0, 0, 100, giroMordazas, 0, 0)
Fend

Function ConfigurarMotor
    Motor On
    Power Low
    Speed 15
    Accel 15, 15
    SpeedS 50
    AccelS 150
    SpeedR 20
    AccelR 30, 30
    CP Off
Fend

Function HomeAbajo
    Tool 0
    If HomeDef = False Then
        MsgBox "HOME no definido en el controlador. No se movera el robot."
        Quit All
    EndIf
    If AtHome Then
        Print "YA ESTA EN HOME CONFIGURADO"
        Exit Function
    EndIf
    Speed 15
    Accel 15, 15
    Home
    If Not AtHome Then
        MsgBox "El robot no alcanzo el HOME configurado."
        Quit All
    EndIf
    Print "HOME DEL CONTROLADOR RESTAURADO"
    Print "J6 ACTUAL: ", Pls(6)
Fend

Function ConsultarHome
    Integer ejeHome
    If HomeDef = False Then
        MsgBox "HOME no definido en el controlador."
        Quit All
    EndIf
    For ejeHome = 1 To 6
        Print "J", ejeHome, " ACTUAL: ", Pls(ejeHome)
    Next ejeHome
    Print "EN HOME: ", AtHome
    Print "HOME CONSULTADO SIN MODIFICARLO"
Fend

Function ComprobarHomeDefinido
    If HomeDef = False Then
        MsgBox "HOME no definido en el controlador."
        Quit All
    EndIf
Fend

' main9: verificar AtHome y mostrar pulsos actuales, sin movimiento.
Function main9
    Call ConsultarHome
Fend

Function AbrirPuertoESP
    OnErr GoTo ErrorPuerto
    OpenCom #1001
    Exit Function
ErrorPuerto:
    Print "ERROR DE PUERTO ESP32: ", Err
    MsgBox "No se pudo abrir puerto 1001. Para simulacion sin ESP32 ejecute main."
    Quit All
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
    MsgBox "No fue posible liberar el pizarron. Revisar mensaje de error en Ejecucion."
    Quit All
YaLiberado:
    Print "PIZARRON LIBERADO"
Fend

' Restablece la caja horizontal sin mover el robot.
Function AcomodarPizarron
    String objeto$
    Double xReset, yReset, zReset
    objeto$ = "Pizarron"
    xReset = gCentroX
    yReset = gCentroY
    zReset = suelo + esponja + 1.5
    Call LiberarPizarron
    SimSet objeto$.RotationX, 0.0
    SimSet objeto$.RotationY, 0.0
    SimSet objeto$.RotationZ, 0.0
    SimSet objeto$.HalfSizeX, 198.5
    SimSet objeto$.HalfSizeY, 147.5
    SimSet objeto$.HalfSizeZ, 1.5
    SimSet objeto$.PositionX, xReset
    SimSet objeto$.PositionY, yReset
    SimSet objeto$.PositionZ, zReset
    SimSet ResetCollision
    Call LeerPizarron
    Print "PIZARRON HORIZONTAL RESTAURADO"
Fend

Function ReiniciarSimulacion
    Call ComprobarHomeDefinido
    Call AcomodarPizarron
    Call HomeAbajo
    Print "INICIO EN HOME CONFIGURADO"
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
    If Abs(hx - 198.5) > 1 Or Abs(hy - 147.5) > 1 Or Abs(hz - 1.5) > 0.5 Then
        Print "CONFIGURAR PIZARRON X=397 Y=295 Z=3"
        Print "SEMIDIMENSIONES: ", hx, hy, hz
        MsgBox "Dimensiones de pizarron incorrectas. Se esperaba X397 Y295 Z3."
        Quit All
    EndIf
    If Abs(gRotX) > 0.1 Or Abs(gRotY) > 0.1 Or Abs(gRotZ) > 0.1 Then
        Print "PIZARRON DEBE TENER ROTACIONES CERO"
        MsgBox "Rotaciones del pizarron incorrectas."
        Quit All
    EndIf
    escala = escalaMax
    If (hx - 15) / 44 < escala Then
        escala = (hx - 15) / 44
    EndIf
    If (hy - 15) / 44 < escala Then
        escala = (hy - 15) / 44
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
    Integer orientacion, figura, nivelRuta
    Integer rutaEncontrada
    Double nivelEntrada, anguloRuta, costoRuta, mejorCosto
    Double j6InicioRuta, j6MedioRuta
    Tool 1
    soloPrueba = 1
    P23 = Here
    j6InicioRuta = Agl(6)
    For nivelRuta = 0 To 3
        nivelEntrada = bz + hz + 160 + nivelRuta * 20
        P25 = P23
        CX(P25) = bx
        CY(P25) = by
        CZ(P25) = nivelEntrada
        P24 = P23
        CX(P24) = (CX(P23) + CX(P25)) / 2
        CY(P24) = (CY(P23) + CY(P25)) / 2
        CZ(P24) = (CZ(P23) + CZ(P25)) / 2
        rutaEncontrada = 0
        mejorCosto = 1000000
        If TargetOK(P24) And TargetOK(P25) Then
            j6MedioRuta = PAgl(P25, 6)
            ' Mantener la perpendicular del plumon; elegir el giro
            ' sobre su eje que menos cambie J6 al aproximarse.
            For orientacion = 0 To 23
                anguloRuta = CU(P23) + orientacion * 15
                P80 = XY(bx, by, bz + hz, anguloRuta, 0, 180)
                P26 = P80
                CZ(P26) = nivelEntrada
                P26 = LJM(P26, P25, 4)
                P1 = P26
                CZ(P1) = bz + hz
                P20 = P1 +Z(altura + 40)
                P22 = P1 +Z(altura)
                dibujoValido = 1
                If Not TargetOK(P26) Or Not TargetOK(P20) Or Not TargetOK(P22) Or Not TargetOK(P1) Then
                    dibujoValido = 0
                EndIf
                If dibujoValido = 1 Then
                    costoRuta = Abs(PAgl(P26, 6) - j6MedioRuta)
                    costoRuta = costoRuta + Abs(PAgl(P20, 6) - PAgl(P26, 6))
                    costoRuta = costoRuta + Abs(PAgl(P1, 6) - j6InicioRuta)
                    If costoRuta < mejorCosto Then
                        For figura = 1 To 6
                            If dibujoValido = 1 Then
                                Call DibujarFigura(figura)
                            EndIf
                        Next figura
                        If dibujoValido = 1 Then
                            mejorCosto = costoRuta
                            P27 = P26
                            rutaEncontrada = 1
                        EndIf
                    EndIf
                EndIf
            Next orientacion
        EndIf
        If rutaEncontrada = 1 Then
            P26 = P27
            P1 = P26
            CZ(P1) = bz + hz
            P20 = P1 +Z(altura + 40)
            P22 = P1 +Z(altura)
            dibujoValido = 1
            soloPrueba = 0
            Print "J6 HOME: ", j6InicioRuta
            Print "J6 TRANSITO: ", j6MedioRuta
            Print "J6 ORIENTADO: ", PAgl(P26, 6)
            Print "J6 DESCENSO: ", PAgl(P20, 6)
            Print "J6 CENTRO DIBUJO: ", PAgl(P1, 6)
            Print "ALTURA DE TRANSITO: ", nivelEntrada
            Exit Function
        EndIf
    Next nivelRuta
    soloPrueba = 0
    MsgBox "No se encontro postura alcanzable para dibujar."
    Quit All
Fend

' Solo simulador. No continuar automaticamente tras una colision.
Function EntrarDibujo
    String etapaEntrada$
    Integer errorEntrada
    OnErr GoTo FalloEntrada
    Tool 1
    Speed 15
    Accel 15, 15
    SpeedS 50
    AccelS 120
    SpeedR 20
    AccelR 40, 40
    etapaEntrada$ = "P24: acercamiento intermedio sin girar"
    Print etapaEntrada$
    If Abs(CX(P24) - CX(Here)) > 0.1 Or Abs(CY(P24) - CY(Here)) > 0.1 Or Abs(CZ(P24) - CZ(Here)) > 0.1 Then
        Move P24
    EndIf
    etapaEntrada$ = "P25: transito inferior sobre el tablero"
    Print etapaEntrada$
    If Abs(CX(P25) - CX(Here)) > 0.1 Or Abs(CY(P25) - CY(Here)) > 0.1 Or Abs(CZ(P25) - CZ(Here)) > 0.1 Then
        Move P25
    EndIf
    etapaEntrada$ = "P26: orientar plumon en alto"
    Print etapaEntrada$
    If Abs(CU(P26) - CU(Here)) > 0.1 Or Abs(CV(P26) - CV(Here)) > 0.1 Or Abs(CW(P26) - CW(Here)) > 0.1 Then
        Move P26 ROT
    EndIf
    etapaEntrada$ = "P20: descenso de aproximacion"
    Print etapaEntrada$
    Call MoverTrazo(20)
    Exit Function
FalloEntrada:
    errorEntrada = Err
    Print "ENTRADA DETENIDA: ", etapaEntrada$, " ERROR: ", errorEntrada
    MsgBox "Entrada detenida en " + etapaEntrada$ + ". Error " + Str$(errorEntrada) + ". No se ordenara HOME automatico tras un fallo."
    Quit All
Fend

Function SalirDibujo
    Tool 1
    SpeedS 50
    AccelS 120
    SpeedR 20
    AccelR 40, 40
    Call MoverTrazo(26)
    If Abs(CU(P25) - CU(Here)) > 0.1 Or Abs(CV(P25) - CV(Here)) > 0.1 Or Abs(CW(P25) - CW(Here)) > 0.1 Then
        Move P25 ROT
    EndIf
    If Abs(CX(P24) - CX(Here)) > 0.1 Or Abs(CY(P24) - CY(Here)) > 0.1 Or Abs(CZ(P24) - CZ(Here)) > 0.1 Then
        Move P24
    EndIf
    If Abs(CX(P23) - CX(Here)) > 0.1 Or Abs(CY(P23) - CY(Here)) > 0.1 Or Abs(CZ(P23) - CZ(Here)) > 0.1 Then
        Move P23
    EndIf
    Call HomeAbajo
Fend

Function CalcularAgarre
    Integer indice
    Real grados, radianes, radio, largo
    Real zSegura, uGiro
    Real fraccionRetiro, desplazamientoX, fraccionFinal
    Real fraccionGiro, giroActual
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
    P30 = P5
    For indice = 31 To 36
        grados = (indice - 30) * inclinacionCarga / 6.0
        radianes = grados * piValor / 180
        ' Completar separacion antes de la zona critica de 45 grados.
        fraccionRetiro = grados / 30.0
        If fraccionRetiro > 1 Then
            fraccionRetiro = 1
        EndIf
        zSegura = CZ(P30) + largo * Sin(radianes) + holguraCarga * fraccionRetiro
        ' Salir hacia +X hasta 30 grados, sin plegar hacia el cuerpo.
        ' Solo corregir X hacia dentro en la segunda mitad del giro.
        If grados <= 45 Then
            desplazamientoX = salidaXCarga * fraccionRetiro
        Else
            fraccionFinal = (grados - 45) / (inclinacionCarga - 45)
            desplazamientoX = salidaXCarga * (1 - fraccionFinal) - ajusteXCarga * fraccionFinal
        EndIf
        P(indice) = P30 +X(desplazamientoX) +Y(retiroCarga * fraccionRetiro) +Z(zSegura - CZ(P30))
        If variante = 1 Then
            CU(P(indice)) = 180
            CV(P(indice)) = -90 + grados
            CW(P(indice)) = 180
        Else
            ' Continuidad de orientacion desde la variante 2 del agarre.
            CU(P(indice)) = 0
            CV(P(indice)) = 90 - grados
            CW(P(indice)) = 180
        EndIf
        ' Componer la rotacion global Z con la inclinacion global Y.
        ' La cara gira hacia el publico durante la elevacion, no despues.
        fraccionGiro = 0
        If grados > inicioGiroCarga Then
            fraccionGiro = (grados - inicioGiroCarga) / (inclinacionCarga - inicioGiroCarga)
        EndIf
        giroActual = sentido * frente * fraccionGiro
        uGiro = CU(P(indice)) + giroActual
        If uGiro > 180 Then
            uGiro = uGiro - 360
        EndIf
        If uGiro < -180 Then
            uGiro = uGiro + 360
        EndIf
        CU(P(indice)) = uGiro
    Next indice
    ' La presentacion ya se alcanza en P36.
    For indice = 37 To 42
        P(indice) = P36
    Next indice
    ' Retorno fuera del cuerpo: conservar Y exterior y recuperar horizontal
    ' descendiendo progresivamente, sin bajar el borde al suelo.
    For indice = 43 To 48
        P(indice) = P(78 - indice)
        grados = (48 - indice) * inclinacionCarga / 6.0
        radianes = grados * piValor / 180
        CY(P(indice)) = by + retiroCarga
        CZ(P(indice)) = bz + margen + (largo + 5 + holguraCarga - margen) * Sin(radianes)
    Next indice
    ' Solo despues de recuperar horizontal, alinear sobre la esponja.
    P49 = P4 +Z(margen)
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
    For indice = 30 To 49
        puntoError = indice
        If Not TargetOK(P(indice)) Then
            Exit Function
        EndIf
    Next indice
    puntoError = 0
    agarreValido = 1
Fend

Function BuscarAgarre
    Integer distancia, nivel, mejorPunto
    Integer mejorConfig, mejorVariante, encontrado
    Real mejorSeparacion, mejorAprox
    Double j6Referencia, giroCandidato, giroMaximo
    Double mejorGiro, costoCandidato, mejorCosto
    Double semianchoReal, semilargoReal
    Real retiroReal
    Integer pasoY, pasoX, rutaNueva, pasoHolgura
    Integer rechazoNuevo, pasoSalida, pasoGiro
    Real mejorYcarga, mejorXcarga, mejorSalidaCarga, mejorHolguraCarga, mejorInicioGiro
    Double costoCarga, mejorCostoCarga
    Tool 2
    j6Referencia = Agl(6)
    mejorPunto = 0
    encontrado = 0
    mejorGiro = 1000000
    mejorCosto = 1000000
    sentido = -1
    ' Elegir la misma configuracion del montaje anterior, sin mover nada.
    ' Solo los calculos de referencia usan las dimensiones anteriores.
    semianchoReal = hx
    semilargoReal = hy
    retiroReal = retiroCarga
    hx = 147.5
    hy = 198.5
    retiroCarga = 60
    For distancia = 0 To 2
        separacion = 40 - 10 * distancia
        For nivel = 0 To 2
            aproxZ = 60 - 20 * nivel
            For variante = 1 To 2
                For configuracion = 1 To 8
                    Call CalcularAgarreReferencia
                    Call VerificarAgarre
                    If agarreValido = 1 Then
                        Call AjustarEntradaAgarre
                        If agarreValido = 1 Then
                            Call VerificarAgarre
                        EndIf
                    EndIf
                    If agarreValido = 1 Then
                        giroMaximo = Abs(PAgl(P2, 6) - j6Referencia)
                        giroCandidato = Abs(PAgl(P3, 6) - j6Referencia)
                        If giroCandidato > giroMaximo Then
                            giroMaximo = giroCandidato
                        EndIf
                        giroCandidato = Abs(PAgl(P4, 6) - j6Referencia)
                        If giroCandidato > giroMaximo Then
                            giroMaximo = giroCandidato
                        EndIf
                        costoCandidato = Abs(PAgl(P2, 6) - j6Referencia)
                        costoCandidato = costoCandidato + Abs(PAgl(P3, 6) - PAgl(P2, 6))
                        costoCandidato = costoCandidato + Abs(PAgl(P4, 6) - PAgl(P3, 6))
                        If giroMaximo < mejorGiro Or (giroMaximo = mejorGiro And costoCandidato < mejorCosto) Then
                            mejorGiro = giroMaximo
                            mejorCosto = costoCandidato
                            mejorConfig = configuracion
                            mejorVariante = variante
                            mejorSeparacion = separacion
                            mejorAprox = aproxZ
                            encontrado = 1
                        EndIf
                    EndIf
                    If puntoError > mejorPunto Then
                        mejorPunto = puntoError
                    EndIf
                Next configuracion
            Next variante
        Next nivel
    Next distancia
    hx = semianchoReal
    hy = semilargoReal
    retiroCarga = retiroReal
    If encontrado = 0 Then
        Print "AGARRE NO ALCANZABLE. P", mejorPunto
        MsgBox "No se encontro la configuracion de referencia anterior. No se cambia de lado."
        Quit All
    EndIf
    configuracion = mejorConfig
    variante = mejorVariante
    separacion = mejorSeparacion
    aproxZ = mejorAprox
    ' Mantener configuracion, variante, P4 y entrada lateral +X.
    ' Solo adaptar coordenadas de carga a la nueva longitud del tablero.
    rutaNueva = 0
    rechazoNuevo = 0
    mejorCostoCarga = 1000000
    ' Comparar posturas de muneca, no aceptar el primer destino alcanzable.
    For pasoGiro = 0 To 2
        inicioGiroCarga = 15 * pasoGiro
        For pasoHolgura = 0 To 1
            holguraCarga = 10 - 5 * pasoHolgura
            For pasoSalida = 0 To 1
                salidaXCarga = 30 - 30 * pasoSalida
                For pasoX = 0 To 3
                    ajusteXCarga = 25 * pasoX
                    For pasoY = 0 To 3
                        retiroCarga = 100 - 20 * pasoY
                        Call CalcularAgarre
                        Call VerificarAgarre
                        If agarreValido = 1 Then
                            Call AjustarEntradaAgarre
                            If agarreValido = 1 Then
                                Call VerificarAgarre
                            EndIf
                        EndIf
                        If agarreValido = 1 Then
                            costoCarga = CostoMunecaCarga()
                            If costoCarga < mejorCostoCarga Then
                                mejorCostoCarga = costoCarga
                                mejorYcarga = retiroCarga
                                mejorXcarga = ajusteXCarga
                                mejorSalidaCarga = salidaXCarga
                                mejorHolguraCarga = holguraCarga
                                mejorInicioGiro = inicioGiroCarga
                                rutaNueva = 1
                            EndIf
                        Else
                            rechazoNuevo = puntoError
                        EndIf
                    Next pasoY
                Next pasoX
            Next pasoSalida
        Next pasoHolgura
    Next pasoGiro
    If rutaNueva = 0 Then
        Print "ULTIMO PUNTO RECHAZADO: P", rechazoNuevo
        MsgBox "No hay ruta de carga alcanzable con la postura anterior. No se cambiara de lado."
        Quit All
    EndIf
    retiroCarga = mejorYcarga
    ajusteXCarga = mejorXcarga
    salidaXCarga = mejorSalidaCarga
    holguraCarga = mejorHolguraCarga
    inicioGiroCarga = mejorInicioGiro
    Call CalcularAgarre
    Call VerificarAgarre
    If agarreValido = 1 Then
        Call AjustarEntradaAgarre
        If agarreValido = 1 Then
            Call VerificarAgarre
        EndIf
    EndIf
    If agarreValido = 0 Then
        MsgBox "Ruta seleccionada no validada. No se movera el robot."
        Quit All
    EndIf
    Print "INICIO GIRO COMBINADO: ", inicioGiroCarga
    Print "COSTO ARTICULAR: ", mejorCostoCarga
    Print "RETIRO Y CARGA: ", retiroCarga
    Print "SALIDA X INICIAL: ", salidaXCarga
    Print "AJUSTE X FINAL: ", ajusteXCarga
    Print "HOLGURA ADICIONAL Z: ", holguraCarga
    Print "P36 XYZ: ", CX(P36), CY(P36), CZ(P36)
    Print "AGARRE DEL MISMO LADO Y CONFIGURACION DE REFERENCIA"
    Print "J6 REFERENCIA: ", j6Referencia
    Print "J6 P2: ", PAgl(P2, 6)
    Print "J6 P3: ", PAgl(P3, 6)
    Print "J6 P4: ", PAgl(P4, 6)
    Print "DESVIACION MAXIMA EN ENTRADA: ", mejorGiro
    Print "CONFIGURACION: ", configuracion
    Print "VARIANTE: ", variante
    Print "P4 XYZ: ", CX(P4), CY(P4), CZ(P4)
Fend

' Heuristica de continuidad de muneca; NO es detector de colisiones.
Function CostoMunecaCarga() As Double
    Integer puntoCosto, anteriorCosto
    Double costoTotal, cambio4, cambio5, cambio6, distancia5, maximo4
    Double excursion4
    costoTotal = 0
    maximo4 = 0
    anteriorCosto = 30
    For puntoCosto = 31 To 49
        If puntoCosto <= 36 Or puntoCosto >= 43 Then
            cambio4 = Abs(PAgl(P(puntoCosto), 4) - PAgl(P(anteriorCosto), 4))
            cambio5 = Abs(PAgl(P(puntoCosto), 5) - PAgl(P(anteriorCosto), 5))
            cambio6 = Abs(PAgl(P(puntoCosto), 6) - PAgl(P(anteriorCosto), 6))
            excursion4 = Abs(PAgl(P(puntoCosto), 4) - PAgl(P30, 4))
            If excursion4 > maximo4 Then
                maximo4 = excursion4
            EndIf
            distancia5 = Abs(PAgl(P(puntoCosto), 5))
            costoTotal = costoTotal + 2 * cambio4 + cambio5 + cambio6
            If distancia5 < 10 Then
                costoTotal = costoTotal + 10 * (10 - distancia5)
            EndIf
            If cambio4 > 30 Then
                costoTotal = costoTotal + 5 * (cambio4 - 30)
            EndIf
            anteriorCosto = puntoCosto
        EndIf
    Next puntoCosto
    CostoMunecaCarga = costoTotal + 3 * maximo4
Fend

Function CalcularAgarreReferencia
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
    P30 = P5
    For indice = 31 To 36
        grados = (indice - 30) * 15
        radianes = grados * piValor / 180
        zSegura = CZ(P30) + largo * Sin(radianes)
        ' Mantener el agarre del lado derecho; alejar la carga hacia +Y.
        P(indice) = P30 +Y(retiroCarga * Sin(radianes)) +Z(zSegura - CZ(P30))
        If variante = 1 Then
            CU(P(indice)) = 180
            CV(P(indice)) = -90 + grados
            CW(P(indice)) = 180
        Else
            ' Continuidad de orientacion desde la variante 2 del agarre.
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
    ' Retorno fuera del cuerpo: conservar Y exterior y recuperar horizontal
    ' descendiendo progresivamente, sin bajar el borde al suelo.
    For indice = 43 To 48
        P(indice) = P(78 - indice)
        grados = (48 - indice) * 15
        radianes = grados * piValor / 180
        CY(P(indice)) = by + retiroCarga
        CZ(P(indice)) = bz + margen + (largo + 5 - margen) * Sin(radianes)
    Next indice
    ' Solo despues de recuperar horizontal, alinear sobre la esponja.
    P49 = P4 +Z(margen)
Fend

' Mantiene orientacion cartesiana y familia de muneca.
' Ajusta vueltas de J4/J6 de la entrada y la trayectoria de carga.
Function AjustarEntradaAgarre
    Integer indiceAgarre
    OnErr GoTo FalloAjusteAgarre
    ' No convertir puntos que ya fueron rechazados por el controlador.
    If agarreValido = 0 Then
        Exit Function
    EndIf
    puntoError = 2
    P2 = LJM(P2, Here, 2)
    puntoError = 3
    P3 = LJM(P3, P2, 2)
    puntoError = 4
    P4 = LJM(P4, P3, 2)
    puntoError = 5
    P5 = LJM(P5, P4, 2)
    puntoError = 30
    P30 = LJM(P30, P5, 2)
    For indiceAgarre = 31 To 42
        puntoError = indiceAgarre
        P(indiceAgarre) = LJM(P(indiceAgarre), P(indiceAgarre - 1), 2)
    Next indiceAgarre
    puntoError = 43
    P43 = LJM(P43, P36, 2)
    For indiceAgarre = 44 To 49
        puntoError = indiceAgarre
        P(indiceAgarre) = LJM(P(indiceAgarre), P(indiceAgarre - 1), 2)
    Next indiceAgarre
    puntoError = 0
    Exit Function
FalloAjusteAgarre:
    agarreValido = 0
    Exit Function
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
    Print "ETAPA 1: LEER PIZARRON"
    Call LeerPizarron
    Print "ETAPA 2: CALCULAR TCP DEL BORRADOR"
    Call DefinirBorrador
    Print "ETAPA 3: VALIDAR DESTINOS DEL BORRADOR"
    Call BuscarBorrado(figura)
    Print "ETAPA 4: CALCULAR TCP Y DESTINOS DEL PLUMON"
    Call DefinirPlumon
    Call BuscarDibujo
    Print "ETAPA 5: VALIDAR AGARRE Y RETORNO"
    Call BuscarAgarre
    Print "ETAPA 6: DIBUJO DESDE POSTURA ACTUAL"
    Tool 1
    SpeedS 40
    AccelS 100
    Call EntrarDibujo
    SpeedS 40
    AccelS 100
    P22 = P1 +Z(altura)
    Call MoverTrazo(22)
    Call DibujarFigura(figura)
    P22 = P1 +Z(altura)
    Call MoverTrazo(22)
    Call MoverTrazo(20)
    Print "DIBUJO TERMINADO"
    Call SalirDibujo
    Print "ETAPA 7: MANIPULAR Y DEVOLVER"
    Call Manipular
    Call HomeAbajo
    Call LeerPizarron
    Call DefinirBorrador
    Call BuscarBorrado(figura)
    Print "ETAPA 8: BORRAR FIGURA"
    Call BorrarFigura(figura)
    Call HomeAbajo
    Print "CICLO TERMINADO"
Fend

' Tool1 y Tool3: montaje CAD nominal; solo simulador.
' Se supone montaje Tool0, escala 1 y rotaciones Rz*Ry*Rx.
' La cara exterior del soporte es x+y=21.2132, z=10..60.
' No incluye espesor del fieltro ni medicion de la punta del plumon.
Function DefinirPlumon
    Call DefinirHerramienta(1)
Fend

Function DefinirBorrador
    Call DefinirHerramienta(3)
Fend

Function DefinirHerramienta(tipoTCP As Integer)
    String robot$, mano$, etapaBor$, mensajeBor$
    Integer codigoBor
    Double signoPlumon
    Double proyPlumon
    Double mx
    Double my
    Double mz
    Double angX
    Double angY
    Double angZ
    Double ca
    Double sa
    Double cb
    Double sb
    Double cc
    Double sc
    Double r11
    Double r12
    Double r13
    Double r21
    Double r22
    Double r23
    Double r31
    Double r32
    Double r33
    Double a11
    Double a12
    Double a21
    Double a22
    Double a31
    Double a32
    Double a33
    Double borTcpX
    Double borTcpY
    Double borTcpZ
    Double borTcpU
    Double borTcpV
    Double borTcpW
    Double borNorma
    Double borCadX
    Double borCadY
    Double borCadZ
    robot$ = RobotName$()
    If tipoTCP = 1 Then
        mano$ = "plumon"
    Else
        mano$ = "borrador"
    EndIf
    Print "LEYENDO MONTAJE: ", mano$
    OnErr GoTo ErrorBorradorCAD
    etapaBor$ = "SimGet PositionX"
    SimGet robot$.mano$.PositionX, mx
    etapaBor$ = "SimGet PositionY"
    SimGet robot$.mano$.PositionY, my
    etapaBor$ = "SimGet PositionZ"
    SimGet robot$.mano$.PositionZ, mz
    etapaBor$ = "SimGet RotationX"
    SimGet robot$.mano$.RotationX, angX
    etapaBor$ = "SimGet RotationY"
    SimGet robot$.mano$.RotationY, angY
    etapaBor$ = "SimGet RotationZ"
    SimGet robot$.mano$.RotationZ, angZ
    etapaBor$ = "Calculo de rotacion"
    ca = Cos(angX * piValor / 180)
    sa = Sin(angX * piValor / 180)
    cb = Cos(angY * piValor / 180)
    sb = Sin(angY * piValor / 180)
    cc = Cos(angZ * piValor / 180)
    sc = Sin(angZ * piValor / 180)
    r11 = cc * cb
    r12 = cc * sb * sa - sc * ca
    r13 = cc * sb * ca + sc * sa
    r21 = sc * cb
    r22 = sc * sb * sa + cc * ca
    r23 = sc * sb * ca - cc * sa
    r31 = -sb
    r32 = cb * sa
    r33 = cb * ca
    If tipoTCP = 1 Then
        ' Centro del anillo: X=9.45, Y=20.5, Z=35.
        ' Punta nominal a 40 mm del centro. Elegir extremo
        ' mas cercano a la referencia anterior (40,0,150).
        borCadX = 9.45
        borCadY = 20.5
        borCadZ = 35
        borTcpX = mx + r11 * borCadX + r12 * borCadY + r13 * borCadZ
        borTcpY = my + r21 * borCadX + r22 * borCadY + r23 * borCadZ
        borTcpZ = mz + r31 * borCadX + r32 * borCadY + r33 * borCadZ
        proyPlumon = (40 - borTcpX) * r12 - borTcpY * r22 + (150 - borTcpZ) * r32
        signoPlumon = 1
        If proyPlumon < 0 Then
            signoPlumon = -1
        EndIf
        borCadY = 20.5 + signoPlumon * 40
        ' X herramienta = X CAD, Y = -signo*Z CAD,
        ' Z = signo*Y CAD, hacia punta nominal.
        a11 = r11
        a21 = r21
        a31 = r31
        a12 = -signoPlumon * r13
        a22 = -signoPlumon * r23
        a32 = -signoPlumon * r33
        a33 = signoPlumon * r32
    Else
        borCadX = 10.6066
        borCadY = 10.6066
        borCadZ = 35
        ' X=-Z CAD, Y=(X-Y)/sqrt(2), Z=-(X+Y)/sqrt(2)
        a11 = -r13
        a21 = -r23
        a31 = -r33
        a12 = (r11 - r12) * 0.70710678
        a22 = (r21 - r22) * 0.70710678
        a32 = (r31 - r32) * 0.70710678
        a33 = -(r31 + r32) * 0.70710678
    EndIf
    borTcpX = mx + r11 * borCadX + r12 * borCadY + r13 * borCadZ
    borTcpY = my + r21 * borCadX + r22 * borCadY + r23 * borCadZ
    borTcpZ = mz + r31 * borCadX + r32 * borCadY + r33 * borCadZ
    borNorma = Sqr(a11 * a11 + a21 * a21)
    borTcpV = Atan2(borNorma, -a31) * 180 / piValor
    If borNorma > 0.00001 Then
        borTcpU = Atan2(a11, a21) * 180 / piValor
        borTcpW = Atan2(a33, a32) * 180 / piValor
    Else
        borTcpU = Atan2(a22, -a12) * 180 / piValor
        borTcpW = 0
    EndIf
    etapaBor$ = "Tool 0"
    Tool 0
    If tipoTCP = 1 Then
        etapaBor$ = "TLSet 1"
        TLSet 1, XY(borTcpX, borTcpY, borTcpZ, borTcpU, borTcpV, borTcpW)
    Else
        etapaBor$ = "TLSet 3"
        TLSet 3, XY(borTcpX, borTcpY, borTcpZ, borTcpU, borTcpV, borTcpW)
    EndIf
    Print mano$, " TCP NOMINAL XYZ: ", borTcpX, borTcpY, borTcpZ
    Print mano$, " TCP NOMINAL UVW: ", borTcpU, borTcpV, borTcpW
    Exit Function
ErrorBorradorCAD:
    codigoBor = Err
    mensajeBor$ = "Error " + Str$(codigoBor) + " en " + etapaBor$ + ". Robot: " + robot$ + ". Mano: " + mano$
    Print mensajeBor$
    MsgBox mensajeBor$
    Quit All
Fend

' Genera el plano de borrado con Z de Tool3 hacia -Z.
' Prueba 4 giros de la herramienta alrededor de su normal
' y las 8 configuraciones cinematicas existentes.
' figura=0 comprueba las seis figuras.
Function BuscarBorrado(figura As Integer)
    Integer giroB, opcionB, pruebaB
    Tool 3
    soloPrueba = 1
    Print "BUSCANDO POSTURA PARA BORRADOR"
    For giroB = 1 To 4
        For opcionB = 1 To 8
            Select giroB
                Case 1
                    P80 = XY(bx, by, bz + hz + holguraBorrado, 0, 0, 180)
                Case 2
                    P80 = XY(bx, by, bz + hz + holguraBorrado, 180, 0, 180)
                Case 3
                    P80 = XY(bx, by, bz + hz + holguraBorrado, 90, 0, 180)
                Case 4
                    P80 = XY(bx, by, bz + hz + holguraBorrado, -90, 0, 180)
            Send
            Call AsignarConfiguracion(opcionB)
            P60 = P80
            P61 = P60 +Z(altura + 40)
            P62 = P60 +Z(altura)
            P1 = P60
            dibujoValido = 1
            If Not TargetOK(P60) Then
                dibujoValido = 0
            EndIf
            If Not TargetOK(P61) Then
                dibujoValido = 0
            EndIf
            If Not TargetOK(P62) Then
                dibujoValido = 0
            EndIf
            If dibujoValido = 1 Then
                If figura = 0 Then
                    For pruebaB = 1 To 6
                        If dibujoValido = 1 Then
                            Call DibujarFigura(pruebaB)
                        EndIf
                    Next pruebaB
                Else
                    Call DibujarFigura(figura)
                EndIf
            EndIf
            If dibujoValido = 1 Then
                soloPrueba = 0
                Print "BORRADOR: DESTINOS ALCANZABLES"
                Print "GIRO Y CONFIGURACION: ", giroB, opcionB
                Print "P60 XYZ: ", CX(P60), CY(P60), CZ(P60)
                Print "P60 UVW: ", CU(P60), CV(P60), CW(P60)
                Exit Function
            EndIf
        Next opcionB
    Next giroB
    soloPrueba = 0
    Print "NO HAY POSTURA ALCANZABLE PARA EL BORRADOR"
    MsgBox "No se encontro postura de borrado alcanzable. No se inicia el ciclo."
    Quit All
Fend

Function BorrarFigura(figura As Integer)
    Tool 3
    P1 = P60
    Speed 15
    Accel 15, 15
    SpeedS 40
    AccelS 100
    CP Off
    Print "INICIANDO BORRADO DE FIGURA: ", figura
    Go LJM(P61, Here, 2)
    Call MoverTrazo(62)
    Call DibujarFigura(figura)
    Call MoverTrazo(62)
    Call MoverTrazo(61)
    Print "TRAYECTORIA DE BORRADO TERMINADA"
Fend

' Verificar orientacion antes de trasladar horizontalmente la carga.
Function ComprobarOrientacionCarga
    String carga$
    Double cargaRX, cargaRY, cargaRZ
    carga$ = "Pizarron"
    SimGet carga$.RotationX, cargaRX
    SimGet carga$.RotationY, cargaRY
    SimGet carga$.RotationZ, cargaRZ
    If Cos((cargaRX - gRotX) * piValor / 180) < 0.9998 Or Cos((cargaRY - gRotY) * piValor / 180) < 0.9998 Or Cos((cargaRZ - gRotZ) * piValor / 180) < 0.9998 Then
        MsgBox "La carga no recupero su orientacion inicial. No se trasladara sobre la esponja."
        Quit All
    EndIf
Fend

Function InformarCarga
    String carga$
    Double cargaX, cargaY, cargaZ
    carga$ = "Pizarron"
    SimGet carga$.PositionX, cargaX
    SimGet carga$.PositionY, cargaY
    SimGet carga$.PositionZ, cargaZ
    Print "CENTRO CARGA XYZ: ", cargaX, cargaY, cargaZ
Fend

Function ComprobarHorizontal
    String objeto$
    Double borCheckX, borCheckY, borCheckZ
    Double borCheckRX, borCheckRY, borCheckRZ
    objeto$ = "Pizarron"
    SimGet objeto$.PositionX, borCheckX
    SimGet objeto$.PositionY, borCheckY
    SimGet objeto$.PositionZ, borCheckZ
    SimGet objeto$.RotationX, borCheckRX
    SimGet objeto$.RotationY, borCheckRY
    SimGet objeto$.RotationZ, borCheckRZ
    If Abs(borCheckX - bx) > 1 Or Abs(borCheckY - by) > 1 Or borCheckZ < bz + margen Then
        MsgBox "Tablero no alineado sobre la esponja. Descenso cancelado."
        Quit All
    EndIf
    If Cos((borCheckRX - gRotX) * piValor / 180) < 0.9998 Or Cos((borCheckRY - gRotY) * piValor / 180) < 0.9998 Or Cos((borCheckRZ - gRotZ) * piValor / 180) < 0.9998 Then
        MsgBox "Tablero no horizontal o cara invertida. Descenso cancelado."
        Quit All
    EndIf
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
        MsgBox "Posicion de retorno incorrecta. No se libera el pizarron."
        Quit All
    EndIf
    If Cos((rxFinal - gRotX) * piValor / 180) < 0.9998 Or Cos((ryFinal - gRotY) * piValor / 180) < 0.9998 Or Cos((rzFinal - gRotZ) * piValor / 180) < 0.9998 Then
        Print "ERROR DE ORIENTACION. NO LIBERAR"
        MsgBox "Orientacion de retorno incorrecta. No se libera el pizarron."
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
    Speed 15
    Accel 15, 15
    SpeedS 30
    AccelS 100
    SpeedR 20
    AccelR 40, 40
    CP Off
    If agarreValido = 0 Then
        Call BuscarAgarre
    EndIf
    Go P2
    Move P3
    SpeedS 5
    Move P4
    Wait 0.5
    SimSet robot$.Pick, objeto$, 2
    Wait 0.5
    Move P5
    SimGet objeto$.PositionZ, zFinal
    If Abs(zFinal - bz - 5) > 1 Then
        Print "ERROR DE AGARRE VIRTUAL"
        MsgBox "El agarre virtual no desplazo el pizarron como se esperaba."
        Quit All
    EndIf
    ' Levantamiento y giro en baja potencia: reducir velocidades solo con carga.
    SpeedS 8
    AccelS 30
    SpeedR 4
    AccelR 10, 10
    Move P30
    For indice = 31 To 36
        Print "LEVANTAMIENTO P", indice, " ANGULO: ", (indice - 30) * inclinacionCarga / 6.0
        Print "J2 ACTUAL/DESTINO: ", Agl(2), PAgl(P(indice), 2)
        Print "J4 ACTUAL/DESTINO: ", Agl(4), PAgl(P(indice), 4)
        Print "J5 ACTUAL/DESTINO: ", Agl(5), PAgl(P(indice), 5)
        Print "XYZ DESTINO: ", CX(P(indice)), CY(P(indice)), CZ(P(indice))
        Move P(indice) ROT
        Call InformarCarga
    Next indice
    Print "INCLINACION DE PRESENTACION: ", inclinacionCarga
    ' P36 ya incluye giro hacia publico. El retorno invierte ambos giros.
    Print "MOSTRANDO PIZARRON"
    Wait 4
    For indice = 43 To 48
        Print "HORIZONTALIZAR FUERA DEL ROBOT P", indice
        Move P(indice) ROT
        Call InformarCarga
    Next indice
    Call ComprobarOrientacionCarga
    Print "PIZARRON HORIZONTAL FUERA DEL ROBOT"
    SpeedS 5
    Move P49
    Call ComprobarHorizontal
    Print "PIZARRON ALINEADO SOBRE ESPONJA"
    Move P5
    SpeedS 2
    Move P4
    Wait 0.5
    Call ComprobarRetorno
    SimSet robot$.Place, objeto$
    Wait 0.5
    SpeedS 5
    Move P3
    SpeedS 30
    Move P2
    Print "PIZARRON DEVUELTO"
Fend

Function LimpiarCom
    String basura$
    Do While ChkCom(1001) > 0
        Read #1001, basura$, 1
    Loop
Fend

' Ajustar J4Flag y J6Flag respecto a la posicion REAL de inicio.
' No cambia XYZ, UVW, familia de muneca ni HOME.
Function MoverTrazo(numeroPunto As Integer)
    P28 = LJM(P(numeroPunto), Here, 2)
    If Not TargetOK(P28) Then
        Print "DESTINO NO ALCANZABLE TRAS LJM: P", numeroPunto
        MsgBox "Destino no alcanzable despues de ajustar J4 y J6."
        Quit All
    EndIf
    Move P28
Fend

Function InicioTrazo(dx As Real, dy As Real)
    P21 = P1 +X(dy * escala) -Y(dx * escala)
    If soloPrueba = 1 Then
        P22 = P21 +Z(altura)
        If Not TargetOK(P22) Then
            dibujoValido = 0
        EndIf
        If Not TargetOK(P21) Then
            dibujoValido = 0
        EndIf
        Exit Function
    EndIf
    P22 = P21 +Z(altura)
    Call MoverTrazo(22)
    Call MoverTrazo(21)
Fend

Function Trazo(dx As Real, dy As Real)
    P21 = P1 +X(dy * escala) -Y(dx * escala)
    If soloPrueba = 1 Then
        If Not TargetOK(P21) Then
            dibujoValido = 0
        EndIf
        Exit Function
    EndIf
    Call MoverTrazo(21)
Fend

Function FinTrazo
    If soloPrueba = 1 Then
        P22 = P21 +Z(altura)
        If Not TargetOK(P22) Then
            dibujoValido = 0
        EndIf
        Exit Function
    EndIf
    P22 = Here +Z(altura)
    Call MoverTrazo(22)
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
