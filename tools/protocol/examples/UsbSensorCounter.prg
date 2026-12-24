' Simulation only: prepare default bases/piece; do not run the local demo.
' Inputs 64/65 presence. Output 0 gripper, 73 busy, 74 two verified transfers,
' 75 error, 76 at least one verified transfer, 77 at least two verified transfers.
' Fixed two-iteration loop; live counters never determine motion targets.
Function main
  Integer cycle, completed, errors
  completed = 0
  errors = 0
  Off 73
  Off 74
  Off 75
  Off 76
  Off 77
  Off 0
  Wait 0.2
  On 73
  For cycle = 1 To 2
    If errors = 0 Then
      If (Sw(64) = On) And (Sw(65) = Off) Then
        Call outbound
        If (Sw(64) = Off) And (Sw(65) = On) Then
          completed = completed + 1
          On 76
        Else
          errors = errors + 1
        EndIf
      ElseIf (Sw(64) = Off) And (Sw(65) = On) Then
        Call inbound
        If (Sw(64) = On) And (Sw(65) = Off) Then
          completed = completed + 1
          On 76
        Else
          errors = errors + 1
        EndIf
      Else
        errors = errors + 1
      EndIf
    EndIf
    Wait 0.2
  Next cycle
  If completed >= 2 Then
    On 77
  EndIf
  If (completed = 2) And (errors = 0) Then
    On 74
  Else
    On 75
  EndIf
  Off 73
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
