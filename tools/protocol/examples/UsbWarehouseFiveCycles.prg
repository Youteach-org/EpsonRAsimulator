Function main
  Integer cycle
  For cycle = 1 To 5
    Call inspection_cycle
  Next cycle
Fend

' Simulation-only inspection choreography: left, upper, right stations.
' Output 73 marks inspection; 74 marks completion. No physical sensor or pickup.
Function inspection_cycle
  Off 73
  Off 74
  Speed 35
  Go JA(0,-20,35,0,25,0)
  Call inspect_left
  Call inspect_upper
  Call inspect_right
  Speed 50
  Go JA(0,-20,35,0,25,0)
  Off 73
  On 74
Fend

Function inspect_left
  Go JA(-35,-15,25,-25,25,-35)
  On 73
  Wait 1
  Go JA(-35,-15,25,25,40,35)
  Wait 1
  Off 73
  Go JA(0,-20,35,0,25,0)
Fend

Function inspect_upper
  Go JA(0,-30,45,0,30,0)
  On 73
  Wait 1
  Go JA(0,-30,45,35,45,65)
  Wait 1
  Off 73
  Go JA(0,-20,35,0,25,0)
Fend

Function inspect_right
  Go JA(35,-10,30,25,20,35)
  On 73
  Wait 1
  Go JA(35,-10,30,-25,40,-45)
  Wait 1
  Off 73
Fend
