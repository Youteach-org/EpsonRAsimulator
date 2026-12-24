' Simulation only: prepare the default bases and piece; do not run the local demo.
' Input 64 = source presence, 65 = destination presence; output 0 = gripper close.
' 73 busy, 74 round trip complete, 75 error, 76 outbound verified, 77 return verified.
' Preflight reasons: 78 destination occupied, 79 no part, 80 both stations occupied.
' Uses only the proven JA approach/pick/place poses. Keep collision checks enabled.
Function main
  Off 73
  Off 74
  Off 75
  Off 76
  Off 77
  Off 78
  Off 79
  Off 80
  Off 0
  Wait 0.2
  If (Sw(64) = On) And Not (Sw(65) = On) Then
    On 73
    Call outbound
    If (Sw(65) = On) And Not (Sw(64) = On) Then
      On 76
      Call inbound
      If (Sw(64) = On) And Not (Sw(65) = On) Then
        On 77
        On 74
      Else
        On 75
      EndIf
    Else
      On 75
    EndIf
    Off 73
  ElseIf (Sw(64) = Off) And (Sw(65) = On) Then
    On 78
    On 75
  ElseIf Not ((Sw(64) = On) Or (Sw(65) = On)) Then
    On 79
    On 75
  Else
    On 80
    On 75
  EndIf
Fend

Function outbound
  Speed 50
  Go JA(20,-10,30,0,-110,0)
  Go JA(20,-20,30,0,-100,0)
  On 0
  Wait 0.2
  Go JA(20,-10,30,0,-110,0)
  Wait Sw(64) = Off
  Go JA(-20,-10,30,0,-110,0)
  Go JA(-20,-20,30,0,-100,0)
  Off 0
  Wait 0.2
  Go JA(-20,-10,30,0,-110,0)
Fend

Function inbound
  Speed 50
  Go JA(-20,-10,30,0,-110,0)
  Go JA(-20,-20,30,0,-100,0)
  On 0
  Wait 0.2
  Go JA(-20,-10,30,0,-110,0)
  Wait Sw(65) = Off
  Go JA(20,-10,30,0,-110,0)
  Go JA(20,-20,30,0,-100,0)
  Off 0
  Wait 0.2
  Go JA(20,-10,30,0,-110,0)
Fend
