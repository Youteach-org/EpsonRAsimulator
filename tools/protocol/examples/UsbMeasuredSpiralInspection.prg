Function main
  Integer n, visits
  Double angle, x, y, z
  Out 9,5
  Out 10,0
  Out 11,99
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Speed 35
  SpeedS 15
  AccelS 60,60
  SpeedR 15
  AccelR 60,60
  Go JA(25,-25,40,40,-30,-25)
  ClearPoints
  P0=Here
  x=CX(Here)
  y=CY(Here)
  z=CZ(Here)
  visits=0
  For n=1 To 4
    angle=n*1.5707963267948966
    P(n)=P0
    CX(P(n))=x+18*Cos(angle)
    CY(P(n))=y+18*Sin(angle)
    CZ(P(n))=z+4*n
    CU(P(n))=CU(P0)+2*n
    CV(P(n))=CV(P0)+n
    CW(P(n))=CW(P0)-n
    If PDef(P(n)) <> -1 Then
      Out 9,211
      Exit Function
    EndIf
    Move P(n) ROT
    If Dist(Here,P(n)) > 0.05 Then
      Out 9,212
      Exit Function
    EndIf
    visits=visits+1
    Out 10,visits
    Wait 0.3
  Next
  Move P0 ROT
  PDel 1,4
  If PDef(P1)+PDef(P4) <> 0 Then
    Out 9,213
    Exit Function
  EndIf
  If Dist(Here,P0) > 0.05 Then
    Out 9,214
    Exit Function
  EndIf
  ClearPoints
  If Abs(CX(Here)-x)+Abs(CY(Here)-y)+Abs(CZ(Here)-z) > 0.1 Then
    Out 9,215
    Exit Function
  EndIf
  Out 11,-PDef(P0)
  Out 9,59
Fend
