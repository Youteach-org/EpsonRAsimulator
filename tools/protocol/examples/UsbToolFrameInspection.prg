Function main
  Out 9,4
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Speed 30
  SpeedS 12
  AccelS 80,80
  SpeedR 12
  AccelR 60,60
  Go JA(20,-20,35,20,-25,-15)
  P0=Here
  Move Here+TLZ(12)
  P1=Here
  Move Here+TLX(10)
  Move Here+TLY(8)
  Move Here-TLX(10)
  Move Here-TLY(8)
  Move Here+TLU(8) ROT
  Move Here-TLU(8) ROT
  Move P0
  Out 9,56
Fend
