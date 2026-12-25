' Simulation only: prepare default bases/piece; do not run the local demo.
' In(8) captures inputs 64..71; Sw(64/65) reads source/destination presence.
' Precondition: unused inputs 66..71 must be Off for In(8) = 1 or 2.
' Outputs: 0 gripper, 73 busy, 74 success, 75 error, 76 outbound, 77 return.
' Numeric snapshots never determine addresses or fixed motion targets.
Function main
  Integer station, before, after, returned
  Off 73
  Off 74
  Off 75
  Off 76
  Off 77
  Off 0
  Wait 0.2
  On 73
  station = In(8)
  before = Sw(64) + 2 * Sw(65)
  If (station = 1) And (before = 1) Then
    Call outbound
    after = In(8)
    If (station = 1) And (after = 2) And (Sw(65) = 1) Then
      On 76
      Call inbound
      returned = In(8)
      If returned = 1 Then
        On 77
        On 74
      Else
        On 75
      EndIf
    Else
      On 75
    EndIf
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
