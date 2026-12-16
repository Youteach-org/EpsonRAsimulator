' EPSON EMOTION - C4 - PIZARRON HORIZONTAL SOBRE ESPONJA
' SOLO SIMULADOR RC+ - HOME DEL USUARIO INALTERABLE
' El HOME se configura exclusivamente en el Administrador del robot.
' Caja X=295, Y=397, Z=3 mm; rotacion inicial 0,0,0
Global Double bx, by, bz, hx, hy, hz
Global Double gRotX, gRotY, gRotZ
Global Real gCentroX, gCentroY, suelo, esponja
Global Real altura, escala, escalaMax, margen
Global Real insercion, separacion, aproxZ
Global Real piValor, giroMordazas, frente
Global Real holguraBorrado
Global Integer figuraBorrado
Global Integer configuracion, variante, sentido
Global Integer agarreValido, dibujoValido, soloPrueba, puntoError
Global Integer gJ6FijoActivo, gJ6Plan
Global Long gJ6Pulso
Global Double gJ6Angulo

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
    Call DibujarJ6Fijo(0)
    Print "PRUEBA DE APROXIMACION Y RETORNO TERMINADA"
Fend

' main13: prueba de dibujo sin agarre ni borrado.
Function main13
    Call Configurar
    Call ReiniciarSimulacion
    Call DefinirPlumon
    Call BuscarDibujo
    Tool 1
    Call DibujarJ6Fijo(1)
    Print "DIBUJO TERMINADO EN HOME"
Fend

Function Parametros
    piValor = 3.14159265
    gCentroX = 0
    gCentroY = 320
    suelo = 0
    esponja = 90
    altura = 15
    escalaMax = 1.5
    margen = 30
    insercion = 0
    separacion = 40
    aproxZ = 60
    giroMordazas = 90
    frente = 90
    agarreValido = 0
    dibujoValido = 0
    soloPrueba = 0
    gJ6FijoActivo = 0
    gJ6Plan = 0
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
    SimSet objeto$.HalfSizeX, 147.5
    SimSet objeto$.HalfSizeY, 198.5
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
    If Abs(hx - 147.5) > 1 Or Abs(hy - 198.5) > 1 Or Abs(hz - 1.5) > 0.5 Then
        Print "CONFIGURAR PIZARRON X=295 Y=397 Z=3"
        Print "SEMIDIMENSIONES: ", hx, hy, hz
        MsgBox "Dimensiones de pizarron incorrectas. Se esperaba X295 Y397 Z3."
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
    Double nivelEntrada
    Tool 1
    soloPrueba = 1
    ' Capturar la postura actual con la herramienta activa.
    P23 = Here
    ' No mantener la mano a la altura de HOME durante toda la traslacion.
    ' Buscar destinos de transito mas bajos. Solo simulador.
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
        If TargetOK(P24) And TargetOK(P25) Then
    ' Cuatro orientaciones del plumon; LJM prioriza menor giro J6.
    For orientacion = 1 To 4
        Select orientacion
            Case 1
                P80 = XY(bx, by, bz + hz, CU(P23), 0, 180)
            Case 2
                P80 = XY(bx, by, bz + hz, CU(P23) + 180, 0, 180)
            Case 3
                P80 = XY(bx, by, bz + hz, CU(P23) + 90, 0, 180)
            Case 4
                P80 = XY(bx, by, bz + hz, CU(P23) - 90, 0, 180)
        Send
        P26 = P80
        CZ(P26) = nivelEntrada
        P26 = LJM(P26, P25, 4)
        P1 = P26
        CZ(P1) = bz + hz
        P20 = P1 +Z(altura + 40)
        P22 = P1 +Z(altura)
        dibujoValido = 1
        If Not TargetOK(P26) Or Not TargetOK(P20) Or Not TargetOK(P22) Then
            dibujoValido = 0
        EndIf
        For figura = 1 To 6
            If dibujoValido = 1 Then
                Call DibujarFigura(figura)
            EndIf
        Next figura
        If dibujoValido = 1 Then
            soloPrueba = 0
            Print "ENTRADA PLUMON: P23 P24 P25 P26 P20"
            Print "ALTURA DE TRANSITO: ", nivelEntrada
            Print "P23 XYZ: ", CX(P23), CY(P23), CZ(P23)
            Print "P24 XYZ: ", CX(P24), CY(P24), CZ(P24)
            Print "P25 XYZ: ", CX(P25), CY(P25), CZ(P25)
            Exit Function
        EndIf
    Next orientacion
        EndIf
    Next nivelRuta
    soloPrueba = 0
    MsgBox "No se encontro una postura alcanzable para dibujar por la entrada alta."
    Quit All
Fend

' Solo simulador. No continuar automaticamente tras una colision.
Function EntrarDibujo
    MsgBox "Usar DibujarJ6Fijo para aproximar desde HOME."
    Quit All
Fend

Function SalirDibujo
    MsgBox "El retorno se realiza dentro de DibujarJ6Fijo."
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
    P30 = P5
    For indice = 31 To 36
        grados = (indice - 30) * 15
        radianes = grados * piValor / 180
        zSegura = CZ(P30) + largo * Sin(radianes)
        P(indice) = P30 +X(largo * (Cos(radianes) - 1)) +Z(zSegura - CZ(P30))
        If variante = 1 Then
            CU(P(indice)) = 180
            CV(P(indice)) = -90 + grados
            CW(P(indice)) = 180
        Else
            CU(P(indice)) = 180
            CV(P(indice)) = -90 + grados
            CW(P(indice)) = 0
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
    ' P43-P48: recuperar horizontal a altura de presentacion.
    For indice = 43 To 48
        P(indice) = P(78 - indice)
        CZ(P(indice)) = CZ(P36)
    Next indice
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
    Integer distancia, nivel, giro, mejorPunto
    Tool 2
    mejorPunto = 0
    For distancia = 0 To 2
        separacion = 40 - 10 * distancia
        For nivel = 0 To 2
            aproxZ = 60 - 20 * nivel
            For giro = 2 To 2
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
    MsgBox "No se encontro una trayectoria de agarre alcanzable. Consultar punto rechazado en Ejecucion."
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
    Call DibujarJ6Fijo(figura)
    Print "DIBUJO TERMINADO EN HOME"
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
    SpeedS 30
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
    For indice = 43 To 48
        Move P(indice) ROT
    Next indice
    Call ComprobarHorizontal
    Print "PIZARRON HORIZONTAL SOBRE ESPONJA"
    SpeedS 5
    Move P49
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
' Mantener el eje fisico 6 fijo durante la figura y las retiradas.
' P70: referencia; P71: inicio segmento; P72: objetivo cartesiano.
' P73/P74: candidatos IK; P75/P76: destino y punto medio por pulsos.
' P77: fin segmento; P78: pose original de aproximacion.
' Solo simulador. Los segmentos PTP cortos aproximan la recta.
Function DibujarJ6Fijo(figura As Integer)
    Long inicioUno, inicioDos, inicioTres
    Long inicioCuatro, inicioCinco
    Tool 1
    CP Off
    If Not AtHome Then
        MsgBox "El dibujo requiere comenzar en el HOME del usuario."
        Quit All
    EndIf
    inicioUno = Pls(1)
    inicioDos = Pls(2)
    inicioTres = Pls(3)
    inicioCuatro = Pls(4)
    inicioCinco = Pls(5)
    gJ6Pulso = Pls(6)
    gJ6Angulo = Agl(6)
    gJ6FijoActivo = 1
    gJ6Plan = 1
    P78 = Here
    P70 = P78
    Print "J6 FIJO DESDE HOME: ", gJ6Angulo, " PULSOS: ", gJ6Pulso
    ' Resolver todos los destinos de entrada antes de cualquier movimiento.
    P72 = P24
    Call ResolverDestinoJ6
    P82 = P75
    P70 = P75
    P72 = P25
    Call ResolverDestinoJ6
    P83 = P75
    P70 = P75
    P72 = P26
    Call ResolverDestinoJ6
    P84 = P75
    P70 = P75
    P72 = P20
    Call ResolverDestinoJ6
    P85 = P75
    P70 = P75
    If figura <> 0 Then
        Call RecorrerDibujoFijo(figura)
    EndIf
    Print "PLAN J6 FIJO ALCANZABLE. INICIANDO ENTRADA"
    gJ6Plan = 0
    Speed 15
    Accel 15, 15
    Call EjecutarPulsoFijo(82)
    Call EjecutarPulsoFijo(83)
    Call EjecutarPulsoFijo(84)
    Call EjecutarPulsoFijo(85)
    P70 = Here
    If figura <> 0 Then
        Call RecorrerDibujoFijo(figura)
    EndIf
    ' Volver por los destinos de entrada; todos con J6 invariable.
    Call EjecutarPulsoFijo(85)
    Call EjecutarPulsoFijo(84)
    Call EjecutarPulsoFijo(83)
    Call EjecutarPulsoFijo(82)
    Call ComprobarPulsoJ6
    Pulse inicioUno, inicioDos, inicioTres, inicioCuatro, inicioCinco, gJ6Pulso
    Call ComprobarPulsoJ6
    Tool 0
    If Not AtHome Then
        MsgBox "No se alcanzo HOME. No se ordenara otro movimiento."
        Quit All
    EndIf
    gJ6FijoActivo = 0
    Print "J6 INICIAL Y FINAL (PULSOS): ", gJ6Pulso, Pls(6)
Fend

' Resolver el destino de transito con CV y CW dados, U libre.
' No ejecutar movimientos aqui. El punto P75 usa el pulso fijo.
Function ResolverDestinoJ6
    Integer intentoRuta, rutaResuelta
    Double giroRuta, errorRuta, pendienteRuta, ajusteRuta
    Double diferenciaRuta
    Long rutaUno, rutaDos, rutaTres, rutaCuatro, rutaCinco
    giroRuta = CU(P72)
    rutaResuelta = 0
    For intentoRuta = 1 To 24
        P73 = P72
        CU(P73) = giroRuta
        P73 = LJM(P73, P70, 2)
        If Not TargetOK(P73) Then
            Call FalloJ6Fijo
        EndIf
        errorRuta = gJ6Angulo - PAgl(P73, 6)
        If Abs(errorRuta) <= 0.005 Then
            rutaResuelta = 1
            Exit For
        EndIf
        P74 = P73 +U(0.5)
        P74 = LJM(P74, P70, 2)
        If Not TargetOK(P74) Then
            Call FalloJ6Fijo
        EndIf
        pendienteRuta = (PAgl(P74, 6) - PAgl(P73, 6)) / 0.5
        If Abs(pendienteRuta) < 0.001 Then
            Call FalloJ6Fijo
        EndIf
        ajusteRuta = errorRuta / pendienteRuta
        If ajusteRuta > 15 Then
            ajusteRuta = 15
        EndIf
        If ajusteRuta < -15 Then
            ajusteRuta = -15
        EndIf
        giroRuta = giroRuta + ajusteRuta
        If giroRuta > 180 Then
            giroRuta = giroRuta - 360
        EndIf
        If giroRuta < -180 Then
            giroRuta = giroRuta + 360
        EndIf
    Next intentoRuta
    If rutaResuelta = 0 Then
        Call FalloJ6Fijo
    EndIf
    rutaUno = PPls(P73, 1)
    rutaDos = PPls(P73, 2)
    rutaTres = PPls(P73, 3)
    rutaCuatro = PPls(P73, 4)
    rutaCinco = PPls(P73, 5)
    P75 = Pulse(rutaUno, rutaDos, rutaTres, rutaCuatro, rutaCinco, gJ6Pulso)
    If Not TargetOK(P75) Then
        Call FalloJ6Fijo
    EndIf
    diferenciaRuta = Sqr((CX(P75) - CX(P72)) ** 2 + (CY(P75) - CY(P72)) ** 2 + (CZ(P75) - CZ(P72)) ** 2)
    If diferenciaRuta > 0.1 Then
        Call FalloJ6Fijo
    EndIf
Fend

Function ComprobarPulsoJ6
    If Abs(Pls(6) - gJ6Pulso) > 2 Then
        MsgBox "J6 no coincide con HOME. Movimiento cancelado."
        Quit All
    EndIf
Fend

Function EjecutarPulsoFijo(puntoRuta As Integer)
    Long rutaUno, rutaDos, rutaTres, rutaCuatro, rutaCinco
    Call ComprobarPulsoJ6
    rutaUno = PPls(P(puntoRuta), 1)
    rutaDos = PPls(P(puntoRuta), 2)
    rutaTres = PPls(P(puntoRuta), 3)
    rutaCuatro = PPls(P(puntoRuta), 4)
    rutaCinco = PPls(P(puntoRuta), 5)
    Pulse rutaUno, rutaDos, rutaTres, rutaCuatro, rutaCinco, gJ6Pulso
    Call ComprobarPulsoJ6
Fend

Function RecorrerDibujoFijo(figura As Integer)
    P22 = P1 +Z(altura)
    Call MoverTrazo(22)
    Call DibujarFigura(figura)
    P22 = P1 +Z(altura)
    Call MoverTrazo(22)
    Call MoverTrazo(20)
Fend

Function MoverJ6Fijo(numeroPunto As Integer)
    Integer subPaso, totalPasos, iterJ6, ejeJ6, solucionJ6
    Double deltaXJ6, deltaYJ6, deltaZJ6
    Double largoJ6, fraccionJ6, giroCalc, errorJ6
    Double pendienteJ6, ajusteJ6, errorPosJ6, normalJ6
    Long pulsoUno, pulsoDos, pulsoTres
    Long pulsoCuatro, pulsoCinco
    P71 = P70
    P77 = P(numeroPunto)
    deltaXJ6 = CX(P77) - CX(P71)
    deltaYJ6 = CY(P77) - CY(P71)
    deltaZJ6 = CZ(P77) - CZ(P71)
    largoJ6 = Sqr(deltaXJ6 * deltaXJ6 + deltaYJ6 * deltaYJ6 + deltaZJ6 * deltaZJ6)
    If largoJ6 < 0.001 Then
        Exit Function
    EndIf
    totalPasos = Int(largoJ6 / 4) + 1
    For subPaso = 1 To totalPasos
        fraccionJ6 = subPaso / totalPasos
        P72 = P70
        CX(P72) = CX(P71) + deltaXJ6 * fraccionJ6
        CY(P72) = CY(P71) + deltaYJ6 * fraccionJ6
        CZ(P72) = CZ(P71) + deltaZJ6 * fraccionJ6
        CV(P72) = CV(P1)
        CW(P72) = CW(P1)
        giroCalc = CU(P70)
        solucionJ6 = 0
        For iterJ6 = 1 To 10
            P73 = P72
            CU(P73) = giroCalc
            P73 = LJM(P73, P70, 2)
            If Not TargetOK(P73) Then
                Call FalloJ6Fijo
            EndIf
            errorJ6 = gJ6Angulo - PAgl(P73, 6)
            If Abs(errorJ6) <= 0.005 Then
                solucionJ6 = 1
                Exit For
            EndIf
            P74 = P73 +U(0.5)
            P74 = LJM(P74, P70, 2)
            If Not TargetOK(P74) Then
                Call FalloJ6Fijo
            EndIf
            pendienteJ6 = (PAgl(P74, 6) - PAgl(P73, 6)) / 0.5
            If Abs(pendienteJ6) < 0.001 Then
                Call FalloJ6Fijo
            EndIf
            ajusteJ6 = errorJ6 / pendienteJ6
            If ajusteJ6 > 15 Then
                ajusteJ6 = 15
            EndIf
            If ajusteJ6 < -15 Then
                ajusteJ6 = -15
            EndIf
            giroCalc = giroCalc + ajusteJ6
            If giroCalc > 180 Then
                giroCalc = giroCalc - 360
            EndIf
            If giroCalc < -180 Then
                giroCalc = giroCalc + 360
            EndIf
        Next iterJ6
        If solucionJ6 = 0 Then
            Call FalloJ6Fijo
        EndIf
        ' Rechazar cambios de rama o saltos bruscos en las otras articulaciones.
        For ejeJ6 = 1 To 5
            If Abs(PAgl(P73, ejeJ6) - PAgl(P70, ejeJ6)) > 8 Then
                Call FalloJ6Fijo
            EndIf
        Next ejeJ6
        pulsoUno = PPls(P73, 1)
        pulsoDos = PPls(P73, 2)
        pulsoTres = PPls(P73, 3)
        pulsoCuatro = PPls(P73, 4)
        pulsoCinco = PPls(P73, 5)
        P75 = Pulse(pulsoUno, pulsoDos, pulsoTres, pulsoCuatro, pulsoCinco, gJ6Pulso)
        If Not TargetOK(P75) Then
            Call FalloJ6Fijo
        EndIf
        errorPosJ6 = Sqr((CX(P75) - CX(P72)) ** 2 + (CY(P75) - CY(P72)) ** 2 + (CZ(P75) - CZ(P72)) ** 2)
        normalJ6 = Cos(CV(P75) * piValor / 180) * Cos(CW(P75) * piValor / 180)
        If errorPosJ6 > 0.1 Or normalJ6 > -0.99985 Then
            Call FalloJ6Fijo
        EndIf
        ' Comprobar tambien una muestra intermedia del segmento articular.
        P76 = Pulse(Int((PPls(P70, 1) + pulsoUno) / 2), Int((PPls(P70, 2) + pulsoDos) / 2), Int((PPls(P70, 3) + pulsoTres) / 2), Int((PPls(P70, 4) + pulsoCuatro) / 2), Int((PPls(P70, 5) + pulsoCinco) / 2), gJ6Pulso)
        errorPosJ6 = Sqr((CX(P76) - (CX(P70) + CX(P72)) / 2) ** 2 + (CY(P76) - (CY(P70) + CY(P72)) / 2) ** 2 + (CZ(P76) - (CZ(P70) + CZ(P72)) / 2) ** 2)
        normalJ6 = Cos(CV(P76) * piValor / 180) * Cos(CW(P76) * piValor / 180)
        If errorPosJ6 > 0.25 Or normalJ6 > -0.99985 Then
            Call FalloJ6Fijo
        EndIf
        If gJ6Plan = 0 Then
            If Abs(Pls(6) - gJ6Pulso) > 2 Then
                Call FalloJ6Fijo
            EndIf
            Pulse pulsoUno, pulsoDos, pulsoTres, pulsoCuatro, pulsoCinco, gJ6Pulso
            If Abs(Pls(6) - gJ6Pulso) > 2 Then
                Call FalloJ6Fijo
            EndIf
        EndIf
        P70 = P75
    Next subPaso
Fend

Function FalloJ6Fijo
    Print "NO SE PUDO CONSERVAR J6 FIJO EN XYZ: ", CX(P72), CY(P72), CZ(P72)
    If gJ6Plan = 1 Then
        MsgBox "No hay solucion comprobada con J6 fijo. No se iniciara el dibujo."
    Else
        MsgBox "Movimiento detenido: condicion J6 fijo no satisfecha."
    EndIf
    Quit All
Fend

Function MoverTrazo(numeroPunto As Integer)
    If gJ6FijoActivo = 1 Then
        Call MoverJ6Fijo(numeroPunto)
        Exit Function
    EndIf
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
    If gJ6FijoActivo = 1 Then
        P22 = P70 +Z(altura)
    Else
        P22 = Here +Z(altura)
    EndIf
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
