Function main
  String file$
  Out 9,6
  Out 10,0
  Out 11,0
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Speed 60
  Go JA(25,-25,40,40,-30,-25)
  ClearPoints
  P100=Here
  P101=JA(-35,-30,50,-60,-35,90)
  P102=JA(40,-20,35,70,-45,-100)
  P103=JA(-10,-45,65,115,-20,160)
  PLabel 100,"HomeRack"
  PLabel 101,"WestRack"
  PLabel 102,"EastRack"
  PLabel 103,"UpperRack"
  file$="saved_labels.pts"
  SavePoints file$
  ClearPoints
  LoadPoints file$
  Call route
  If Out(10)=4 And Out(11)=103 Then
    Out 9,60
  EndIf
Fend

Function restore
  Out 9,7
  Out 10,0
  Out 11,0
  TLSet 1,XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Speed 60
  ClearPoints
  LoadPoints "saved_labels.pts"
  Call route
  If Out(10)=4 And Out(11)=103 Then
    Out 9,61
  EndIf
Fend

Function route
  String label$
  label$=PLabel$(101)
  If label$<>"WestRack" Then
    Out 9,220
    Exit Function
  EndIf
  Go P(PNumber(label$))
  Wait 0.4
  Out 10,1
  Go P(PNumber("EastRack"))
  Wait 0.4
  Out 10,2
  Go P(PNumber(PLabel$(103)))
  Wait 0.4
  Out 10,3
  Out 11,PNumber("UpperRack")
  Go P(PNumber("HomeRack"))
  Out 10,4
Fend
