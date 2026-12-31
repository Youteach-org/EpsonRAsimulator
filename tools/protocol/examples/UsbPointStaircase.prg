Function main
  Integer i
  Double rise
  Out 9,3
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Local 1,XY(-206.885689,501.579413,721.319482,24.468286,-7.730085,-51.403045)
  P0=XY(0,0,0,0,0,0)/1/R/A/F
  rise=8
  For i=1 To 3
    P(i)=P0+XY(8*i,0,rise*i,0,0,0)
  Next
  P4=P3+Y(12):X(0)
  P5=P4-XY(0,12,0,0,0,0)
  Speed 30
  SpeedS 15
  AccelS 80,80
  Go JA(20,-20,35,20,25,-15)
  Go P0/R/A/NF
  Wait 0.5
  Go P0/R/A/F
  Go P0/R/B/F
  Wait 0.5
  Go P0/R/A/F
  For i=1 To 3
    Move P(i)
    Wait 0.3
  Next
  Move P4
  Move P5-Z(8)
  Move P0+Z(8)
  Move P0
  Out 9,55
Fend
