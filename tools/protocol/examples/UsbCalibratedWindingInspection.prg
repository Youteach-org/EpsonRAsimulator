Function main
  Integer mode
  Out 9,4
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Speed 30
  SpeedS 12
  AccelS 80,80
  SpeedR 12
  AccelR 60,60
  Go JA(20,-20,35,170,-25,170)
  P0=Here
  P10=XY(0,0,0,0)/1
  P11=XY(40,0,0,0)/1
  P12=P0
  P13=P0+X(30)+Y(20)
  Local 1,(P10:P12),(P11:P13),L,BaseU
  P14=P0+X(40)
  P15=P0+Y(40)+Z(10)
  Local 2,P0,P14,P15,X
  P20=Local(1)
  P21=Local(2)
  If LocalDef(1) <> -1 Then
    Out 9,201
    Exit Function
  EndIf
  P1=Here@1
  Move P1+X(10)
  P2=Here@2
  Move P2+Y(8)
  Move P2+Y(8)+X(-10)
  Move P0
  P3=JA(20,-20,35,-170,-25,-170)
  Move P3 ROT
  Out 10,J4Flag*10+J6Flag()
  If J4Flag <> 1 Then
    Out 9,202
    Exit Function
  EndIf
  If J6Flag <> 1 Then
    Out 9,203
    Exit Function
  EndIf
  P4=Here
  For mode=1 To 4
    P5=LJM(P3,P4,mode)
  Next
  J4Flag P3,1
  J6Flag P3,1
  Out 11,J4Flag(P3)*10+J6Flag(P3)
  AutoLJM On
  Go P3
  AutoLJM Off
  Go P0
  LocalClr 1
  LocalClr 2
  If LocalDef(1)+LocalDef(2) <> 0 Then
    Out 9,204
    Exit Function
  EndIf
  Out 9,58
Fend
