Function main
  Integer i
  Double angle
  Tool 0
  Speed 35
  Out 9,2
  For i=0 To 4
    angle=i*1.5707963267948966
    Go JA(20+25*Sin(angle),-20+10*Cos(angle),35-10*Cos(angle),20+35*Sin(angle),25+15*Cos(angle),-15-40*Sin(angle))
    Wait 0.2
  Next
  Go JA(20,-20,35,20,25,-15)
  SpeedS 20
  AccelS 100,100
  For i=0 To 8
    angle=i*0.7853981633974483
    P1=XY(-172.043549516+15*Sin(angle),445.215580446+10*(1-Cos(angle)),659.808905266,24.468286074,-7.730084649,128.596954552)/R/A/F
    Move P1
  Next
  Out 9,53
Fend
