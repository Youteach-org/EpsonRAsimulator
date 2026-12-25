' Simulation only; inputs66..71 must be Off. Out9 covers outputs72..79.
' Output0 is the gripper. Status2=busy,18=outbound,52=success,8=error.
Function main
  Integer status, station
  Out 9,0
  Off 0
  Wait 0.2
  status=2
  Out 9,status
  station=In(8)
  If station=1 Then
    Call outbound
    If In(8)=2 Then
      status=status+16
      Out 9,status
      Call inbound
      If In(8)=1 Then
        status=status+32+4-2
        Out 9,status
        If Out(9)<>52 Then
          Out 9,8
        EndIf
      Else
        Out 9,8
      EndIf
    Else
      Out 9,8
    EndIf
  Else
    Out 9,8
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
