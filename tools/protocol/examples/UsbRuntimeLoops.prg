' Simulation only. Runtime For bounds read sensors; Do loop drives an output sequence.
Function main
  Integer cycles, i, phase
  Out 9,0
  cycles=In(8)+39
  For i=1 To cycles
    Out 9,i
    Wait 0.5
  Next
  Do
    phase=phase+1
    Out 9,phase+32
    Wait 0.25
  Loop Until phase>=cycles
  If i=cycles+1 And phase=cycles Then
    Out 9,52
  Else
    Out 9,8
  EndIf
Fend
