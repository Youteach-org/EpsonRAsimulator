Function main
  Out 9,8
  Out 10,0
  Out 11,0
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Speed 50
  SpeedS 25
  AccelS 80,80
  SpeedR 20
  AccelR 80,80
  Go JA(25,-25,40,40,-30,-25)
  ClearPoints
  P0=Here
  PLabel 200,"TaughtHome"
  CX(P200)=CX(P0)
  SavePoints "partial_stage.pts"
  CY(P200)=CY(P0)
  CZ(P200)=CZ(P0)
  CU(P200)=CU(P0)
  CV(P200)=CV(P0)
  CW(P200)=CW(P0)
  P201=P200:X(CX(P0)+30):Y(CY(P0)-18):Z(CZ(P0)+12):U(CU(P0)+8)
  P202=P200:X(CX(P0)-25):Y(CY(P0)+22):Z(CZ(P0)+28):V(CV(P0)+5)
  P203=P200:X(CX(P0)+15):Y(CY(P0)+28):Z(CZ(P0)+8):W(CW(P0)-7)
  PLabel 201,"InspectWest"
  PLabel 202,"InspectHigh"
  PLabel 203,"InspectEast"
  PLabel 299,"DraftOnly"
  CX(P299)=77
  SavePoints "robot1.pts"
  Call inspectroute
  Out 11,CX(P299)
  Out 9,62
Fend

Function runedit
  Out 9,9
  Out 10,0
  Out 11,0
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Speed 50
  SpeedS 25
  AccelS 80,80
  SpeedR 20
  AccelR 80,80
  Go JA(25,-25,40,40,-30,-25)
  LoadPoints "robot1.pts"
  Call inspectroute
  Out 11,CX(P299)
  Out 9,63
Fend

Function inspectroute
  Move P201 ROT
  Out 10,1
  Wait 0.4
  Move P202 ROT
  Out 10,2
  Wait 0.4
  Move P203 ROT
  Out 10,3
  Wait 0.4
  Move P200 ROT
  Out 10,4
Fend
