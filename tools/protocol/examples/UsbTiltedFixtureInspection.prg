Function main
  Out 9,4
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Local 1,XY(100,-50,40,30,15,-10)
  Local 2,XY(-60,40,25,-25,-10,20)
  Speed 30
  SpeedS 12
  AccelS 80,80
  SpeedR 12
  AccelR 60,60
  Go JA(20,-20,35,190,-25,210)
  P0=Here
  Go P0/J4F0/J6F0
  Go JA(20,-20,35,20,-25,-15)
  P1=Here@1
  P2=P1+X(8)+Z(6)
  Move P2
  P3=Here@2
  Move P3+Y(8)
  Move Here+TLV(5) ROT
  Move Here-TLV(5) ROT
  Move Here+TLW(5) ROT
  Move Here-TLW(5) ROT
  Move P1@0
  Go P0/J4F1/J6F1
  Out 9,57
Fend
