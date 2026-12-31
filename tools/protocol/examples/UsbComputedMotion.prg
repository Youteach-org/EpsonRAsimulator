Function main
  Integer i
  Tool 0
  Speed 50
  Out 9,2
  For i=0 To 3
    Call visit(i)
  Next
  Call visit(0)
  SpeedS 20
  AccelS 100,100
  For i=1 To 3
    P1=XY(-172.043549516+i*10,445.215580446,659.808905266,24.468286074,-7.730084649,128.596954552)/R/A/F
    Move P1
  Next
  P0=XY(-172.043549516,445.215580446,659.808905266,24.468286074,-7.730084649,128.596954552)/R/A/F
  Move P0
  Out 9,52
Fend

Function visit(ByVal stepIndex As Integer)
  Go JA(20+stepIndex*10,-20+stepIndex*5,35-stepIndex*5,20+stepIndex*15,25+stepIndex*10,-15-stepIndex*15)
  Wait 0.3
Fend
