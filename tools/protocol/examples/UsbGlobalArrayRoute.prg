Global Real routeJoints(3,5)
Global Integer visitCount(3), totalVisits

Function main
  Integer i
  Tool 0
  Speed 50
  Out 9,2
  totalVisits=0
  For i=0 To 3
    visitCount(i)=0
    Call defineRoute(i)
  Next
  For i=0 To 3
    Call visitRoute(i)
  Next
  Go JA(routeJoints(0,0),routeJoints(0,1),routeJoints(0,2),routeJoints(0,3),routeJoints(0,4),routeJoints(0,5))
  If totalVisits=4 And visitCount(0)=1 And visitCount(1)=1 And visitCount(2)=1 And visitCount(3)=1 Then
    Out 9,52
  Else
    Out 9,8
  EndIf
Fend

Function defineRoute(ByVal stepIndex As Integer)
  routeJoints(stepIndex,0)=20+stepIndex*10
  routeJoints(stepIndex,1)=-20+stepIndex*5
  routeJoints(stepIndex,2)=35-stepIndex*5
  routeJoints(stepIndex,3)=20+stepIndex*15
  routeJoints(stepIndex,4)=25+stepIndex*10
  routeJoints(stepIndex,5)=-15-stepIndex*15
Fend

Function visitRoute(ByVal stepIndex As Integer)
  Go JA(routeJoints(stepIndex,0),routeJoints(stepIndex,1),routeJoints(stepIndex,2),routeJoints(stepIndex,3),routeJoints(stepIndex,4),routeJoints(stepIndex,5))
  visitCount(stepIndex)=visitCount(stepIndex)+1
  totalVisits=totalVisits+1
  Wait 0.3
Fend
