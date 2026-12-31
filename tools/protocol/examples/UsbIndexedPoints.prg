Function main
  Integer i
  Double angle
  Out 9,2
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Local 1,XY(-206.885689,501.579413,721.319482,24.468286,-7.730085,-51.403045)
  P(0)=XY(0,0,0,0,0,0)/1/R/A/F
  For i=1 To 4
    angle=(i-1)*1.5707963267948966
    P(i)=XY(15*Sin(angle),15*(1-Cos(angle)),15,0,0,0)/1/R/A/F
  Next
  Speed 35
  SpeedS 15
  AccelS 80,80
  Go JA(20,-20,35,20,25,-15)
  For i=1 To 4
    Move P(i)
    Wait 0.3
  Next
  Move P(1)
  Move P(0)
  Out 9,54
Fend
