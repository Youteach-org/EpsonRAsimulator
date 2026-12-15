' EPSON EMOTION - SOLO CONTROLADOR VIRTUAL C4
' USB COM del ESP32: 1001, 9600 8N1.
' modo = 0: comprobar seleccion, SIN MOVIMIENTO.
' modo = 1: dibujar en simulador, solo despues de ensenar P0 y P1.
' P0: espera segura; P1: centro del plano virtual XY, marcador hacia abajo.
' +Z debe alejarse del plano. Tool 0. NO usar en robot fisico.
Global Integer modo
Global Real escala, altura

Function main
    String dato$, linea$, gesto$
    modo = 0
    escala = 1.0
    altura = 15.0
    linea$ = ""

    If modo = 1 Then
        Motor On
        Power Low
        Speed 5
        Accel 5, 5
        SpeedS 20
        AccelS 100
        Tool 0
    EndIf

    OpenCom #1001
    Print "EPSON EMOTION - SIMULADOR"
    Print "Esperando gestos..."
    Do
        If ChkCom(1001) > 0 Then
            Read #1001, dato$, 1
            If dato$ = Chr$(10) Then
                If Left$(linea$, 7) = "BT RX: " Then
                    gesto$ = Mid$(linea$, 8, 1)
                    If gesto$ = "1" Or gesto$ = "2" Or gesto$ = "3" Or gesto$ = "4" Or gesto$ = "5" Or gesto$ = "6" Then
                        Print "Gesto recibido: ", gesto$
                        If modo = 1 Then
                            Go P0
                            Go P1 +Z(altura)
                        EndIf
                        Select gesto$
                            Case "1"
                                Print "Dibujo: Carita feliz"
                                If modo = 1 Then
                                    Call Feliz
                                EndIf
                            Case "2"
                                Print "Dibujo: Carita triste"
                                If modo = 1 Then
                                    Call Triste
                                EndIf
                            Case "3"
                                Print "Dibujo: Corazon"
                                If modo = 1 Then
                                    Call Corazon
                                EndIf
                            Case "4"
                                Print "Dibujo: FUCK YOU TOO"
                                If modo = 1 Then
                                    Call Mensaje
                                EndIf
                            Case "5"
                                Print "Dibujo: Corazon con destellos"
                                If modo = 1 Then
                                    Call CorazonPequeno
                                EndIf
                            Case "6"
                                Print "Dibujo: Rayo"
                                If modo = 1 Then
                                    Call Rayo
                                EndIf
                        Send
                        If modo = 1 Then
                            Move P1 +Z(altura)
                            Go P0
                            Call LimpiarCom
                            Print "Dibujo terminado"
                        EndIf
                    EndIf
                EndIf
                linea$ = ""
            Else
                If dato$ <> Chr$(13) Then
                    linea$ = linea$ + dato$
                EndIf
            EndIf
        Else
            Wait 0.01
        EndIf
    Loop
Fend

Function LimpiarCom
    String basura$
    Do While ChkCom(1001) > 0
        Read #1001, basura$, 1
    Loop
Fend

Function InicioTrazo(dx As Real, dy As Real)
    Move P1 +X(dx * escala) +Y(dy * escala) +Z(altura)

    Move P1 +X(dx * escala) +Y(dy * escala)

Fend

Function Trazo(dx As Real, dy As Real)
    Move P1 +X(dx * escala) +Y(dy * escala)

Fend

Function FinTrazo
    Move Here +Z(altura)

Fend

Function Cara
    Call InicioTrazo(44.00, 0.00)
    Call Trazo(43.15, 8.58)
    Call Trazo(40.65, 16.84)
    Call Trazo(36.58, 24.45)
    Call Trazo(31.11, 31.11)
    Call Trazo(24.45, 36.58)
    Call Trazo(16.84, 40.65)
    Call Trazo(8.58, 43.15)
    Call Trazo(0.00, 44.00)
    Call Trazo(-8.58, 43.15)
    Call Trazo(-16.84, 40.65)
    Call Trazo(-24.45, 36.58)
    Call Trazo(-31.11, 31.11)
    Call Trazo(-36.58, 24.45)
    Call Trazo(-40.65, 16.84)
    Call Trazo(-43.15, 8.58)
    Call Trazo(-44.00, 0.00)
    Call Trazo(-43.15, -8.58)
    Call Trazo(-40.65, -16.84)
    Call Trazo(-36.58, -24.45)
    Call Trazo(-31.11, -31.11)
    Call Trazo(-24.45, -36.58)
    Call Trazo(-16.84, -40.65)
    Call Trazo(-8.58, -43.15)
    Call Trazo(-0.00, -44.00)
    Call Trazo(8.58, -43.15)
    Call Trazo(16.84, -40.65)
    Call Trazo(24.45, -36.58)
    Call Trazo(31.11, -31.11)
    Call Trazo(36.58, -24.45)
    Call Trazo(40.65, -16.84)
    Call Trazo(43.15, -8.58)
    Call Trazo(44.00, -0.00)
    Call FinTrazo

    Call InicioTrazo(-12.00, 12.00)
    Call Trazo(-12.57, 14.35)
    Call Trazo(-14.07, 15.80)
    Call Trazo(-15.93, 15.80)
    Call Trazo(-17.43, 14.35)
    Call Trazo(-18.00, 12.00)
    Call Trazo(-17.43, 9.65)
    Call Trazo(-15.93, 8.20)
    Call Trazo(-14.07, 8.20)
    Call Trazo(-12.57, 9.65)
    Call Trazo(-12.00, 12.00)
    Call FinTrazo

    Call InicioTrazo(18.00, 12.00)
    Call Trazo(17.43, 14.35)
    Call Trazo(15.93, 15.80)
    Call Trazo(14.07, 15.80)
    Call Trazo(12.57, 14.35)
    Call Trazo(12.00, 12.00)
    Call Trazo(12.57, 9.65)
    Call Trazo(14.07, 8.20)
    Call Trazo(15.93, 8.20)
    Call Trazo(17.43, 9.65)
    Call Trazo(18.00, 12.00)
    Call FinTrazo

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

Function Corazon
    Call InicioTrazo(0.00, 20.25)
    Call Trazo(0.16, 21.56)
    Call Trazo(1.25, 25.11)
    Call Trazo(3.97, 29.90)
    Call Trazo(8.61, 34.56)
    Call Trazo(14.99, 37.76)
    Call Trazo(22.45, 38.53)
    Call Trazo(29.99, 36.48)
    Call Trazo(36.47, 31.83)
    Call Trazo(40.85, 25.25)
    Call Trazo(42.40, 17.60)
    Call Trazo(40.85, 9.66)
    Call Trazo(36.47, 1.97)
    Call Trazo(29.99, -5.27)
    Call Trazo(22.45, -12.05)
    Call Trazo(14.99, -18.46)
    Call Trazo(8.61, -24.46)
    Call Trazo(3.97, -29.84)
    Call Trazo(1.25, -34.19)
    Call Trazo(0.16, -37.05)
    Call Trazo(0.00, -38.05)
    Call Trazo(-0.16, -37.05)
    Call Trazo(-1.25, -34.19)
    Call Trazo(-3.97, -29.84)
    Call Trazo(-8.61, -24.46)
    Call Trazo(-14.99, -18.46)
    Call Trazo(-22.45, -12.05)
    Call Trazo(-29.99, -5.27)
    Call Trazo(-36.47, 1.97)
    Call Trazo(-40.85, 9.66)
    Call Trazo(-42.40, 17.60)
    Call Trazo(-40.85, 25.25)
    Call Trazo(-36.47, 31.83)
    Call Trazo(-29.99, 36.48)
    Call Trazo(-22.45, 38.53)
    Call Trazo(-14.99, 37.76)
    Call Trazo(-8.61, 34.56)
    Call Trazo(-3.97, 29.90)
    Call Trazo(-1.25, 25.11)
    Call Trazo(-0.16, 21.56)
    Call Trazo(-0.00, 20.25)
    Call FinTrazo

Fend

Function Mensaje
    Call InicioTrazo(-44.00, 9.00)
    Call Trazo(-44.00, 36.00)
    Call Trazo(-25.00, 36.00)
    Call FinTrazo

    Call InicioTrazo(-44.00, 23.04)
    Call Trazo(-28.80, 23.04)
    Call FinTrazo

    Call InicioTrazo(-21.00, 36.00)
    Call Trazo(-21.00, 13.59)
    Call Trazo(-17.58, 9.00)
    Call Trazo(-5.42, 9.00)
    Call Trazo(-2.00, 13.59)
    Call Trazo(-2.00, 36.00)
    Call FinTrazo

    Call InicioTrazo(21.00, 36.00)
    Call Trazo(5.80, 36.00)
    Call Trazo(2.00, 30.60)
    Call Trazo(2.00, 14.40)
    Call Trazo(5.80, 9.00)
    Call Trazo(21.00, 9.00)
    Call FinTrazo

    Call InicioTrazo(25.00, 9.00)
    Call Trazo(25.00, 36.00)
    Call FinTrazo

    Call InicioTrazo(44.00, 36.00)
    Call Trazo(25.00, 22.50)
    Call Trazo(44.00, 9.00)
    Call FinTrazo

    Call InicioTrazo(-78.50, -3.00)
    Call Trazo(-69.00, -16.50)
    Call Trazo(-59.50, -3.00)
    Call FinTrazo

    Call InicioTrazo(-69.00, -16.50)
    Call Trazo(-69.00, -30.00)
    Call FinTrazo

    Call InicioTrazo(-51.70, -30.00)
    Call Trazo(-40.30, -30.00)
    Call Trazo(-36.50, -24.60)
    Call Trazo(-36.50, -8.40)
    Call Trazo(-40.30, -3.00)
    Call Trazo(-51.70, -3.00)
    Call Trazo(-55.50, -8.40)
    Call Trazo(-55.50, -24.60)
    Call Trazo(-51.70, -30.00)
    Call FinTrazo

    Call InicioTrazo(-32.50, -3.00)
    Call Trazo(-32.50, -25.41)
    Call Trazo(-29.08, -30.00)
    Call Trazo(-16.92, -30.00)
    Call Trazo(-13.50, -25.41)
    Call Trazo(-13.50, -3.00)
    Call FinTrazo

    Call InicioTrazo(13.50, -3.00)
    Call Trazo(32.50, -3.00)
    Call FinTrazo

    Call InicioTrazo(23.00, -3.00)
    Call Trazo(23.00, -30.00)
    Call FinTrazo

    Call InicioTrazo(40.30, -30.00)
    Call Trazo(51.70, -30.00)
    Call Trazo(55.50, -24.60)
    Call Trazo(55.50, -8.40)
    Call Trazo(51.70, -3.00)
    Call Trazo(40.30, -3.00)
    Call Trazo(36.50, -8.40)
    Call Trazo(36.50, -24.60)
    Call Trazo(40.30, -30.00)
    Call FinTrazo

    Call InicioTrazo(63.30, -30.00)
    Call Trazo(74.70, -30.00)
    Call Trazo(78.50, -24.60)
    Call Trazo(78.50, -8.40)
    Call Trazo(74.70, -3.00)
    Call Trazo(63.30, -3.00)
    Call Trazo(59.50, -8.40)
    Call Trazo(59.50, -24.60)
    Call Trazo(63.30, -30.00)
    Call FinTrazo

Fend


Function CorazonPequeno
    Call InicioTrazo(0.00, 11.14)
    Call Trazo(0.09, 11.86)
    Call Trazo(0.69, 13.81)
    Call Trazo(2.18, 16.45)
    Call Trazo(4.74, 19.01)
    Call Trazo(8.24, 20.77)
    Call Trazo(12.35, 21.19)
    Call Trazo(16.49, 20.06)
    Call Trazo(20.06, 17.51)
    Call Trazo(22.47, 13.89)
    Call Trazo(23.32, 9.68)
    Call Trazo(22.47, 5.31)
    Call Trazo(20.06, 1.08)
    Call Trazo(16.49, -2.90)
    Call Trazo(12.35, -6.63)
    Call Trazo(8.24, -10.15)
    Call Trazo(4.74, -13.45)
    Call Trazo(2.18, -16.41)
    Call Trazo(0.69, -18.80)
    Call Trazo(0.09, -20.38)
    Call Trazo(0.00, -20.93)
    Call Trazo(-0.09, -20.38)
    Call Trazo(-0.69, -18.80)
    Call Trazo(-2.18, -16.41)
    Call Trazo(-4.74, -13.45)
    Call Trazo(-8.24, -10.15)
    Call Trazo(-12.35, -6.63)
    Call Trazo(-16.49, -2.90)
    Call Trazo(-20.06, 1.08)
    Call Trazo(-22.47, 5.31)
    Call Trazo(-23.32, 9.68)
    Call Trazo(-22.47, 13.89)
    Call Trazo(-20.06, 17.51)
    Call Trazo(-16.49, 20.06)
    Call Trazo(-12.35, 21.19)
    Call Trazo(-8.24, 20.77)
    Call Trazo(-4.74, 19.01)
    Call Trazo(-2.18, 16.45)
    Call Trazo(-0.69, 13.81)
    Call Trazo(-0.09, 11.86)
    Call Trazo(-0.00, 11.14)
    Call FinTrazo

    Call InicioTrazo(-39, 12)
    Call Trazo(-27, 12)
    Call FinTrazo
    Call InicioTrazo(-33, 6)
    Call Trazo(-33, 18)
    Call FinTrazo
    Call InicioTrazo(27, 20)
    Call Trazo(39, 20)
    Call FinTrazo
    Call InicioTrazo(33, 14)
    Call Trazo(33, 26)
    Call FinTrazo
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