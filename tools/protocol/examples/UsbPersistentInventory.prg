' Owned simulator fixture: Run repeatedly without rebuilding/changing this project.
' Successful Run outputs 61, 62, 63... on byte 9; 8 means a failed check.
' At most 190 successful Runs per project, keeping the output byte bounded.
Global Preserve Integer runCount, direction, history(0)
Global Integer checksOk, localChecks

Function main
  Integer i, slot
  Tool 0
  Speed 40
  Out 9,2
  If checksOk<>0 Or localChecks<>0 Then
    Out 9,8
    Exit Function
  EndIf
  checksOk=1
  If runCount=0 Then
    history(0)=123
    direction=-1
  EndIf
  If history(0)<>123 Or runCount>=190 Then
    Out 9,8
    Exit Function
  EndIf
  If runCount>0 Then
    If history(runCount)<>runCount Then
      Out 9,8
      Exit Function
    EndIf
  EndIf
  runCount=runCount+1
  direction=-direction
  Redim Preserve history(runCount+1)
  If history(0)<>123 Or history(runCount)<>0 Or history(runCount+1)<>0 Then
    Out 9,8
    Exit Function
  EndIf
  history(runCount)=runCount
  Go JA(20,-20,35,20,25,-15)
  For i=0 To 2
    If direction=1 Then
      slot=i
    Else
      slot=2-i
    EndIf
    Call inspectSlot(slot)
    If checksOk<>1 Then
      Out 9,8
      Exit Function
    EndIf
  Next
  If localChecks=3 Then
    Out 9,60+runCount
  Else
    Out 9,8
  EndIf
Fend

Function inspectSlot(ByVal slot As Integer)
  Integer scratch(0)
  Real target(5)
  If UBound(scratch)<>0 Or scratch(0)<>0 Or target(0)<>0 Or target(5)<>0 Then
    checksOk=0
    Exit Function
  EndIf
  scratch(0)=70+slot
  Redim Preserve scratch(2)
  If scratch(0)<>70+slot Or scratch(1)<>0 Or scratch(2)<>0 Then
    checksOk=0
    Exit Function
  EndIf
  scratch(2)=99
  Redim scratch(0)
  If scratch(0)<>0 Then
    checksOk=0
    Exit Function
  EndIf
  Redim Preserve scratch(2)
  scratch(0)=44
  If slot=0 Then
    target(0)=-25
    target(1)=-25
    target(2)=45
    target(3)=-20
    target(4)=35
    target(5)=25
  Else
    If slot=1 Then
      target(0)=5
      target(1)=-35
      target(2)=55
      target(3)=-45
      target(4)=50
      target(5)=55
    Else
      target(0)=35
      target(1)=-15
      target(2)=25
      target(3)=15
      target(4)=20
      target(5)=-35
    EndIf
  EndIf
  Go JA(target(0),target(1),target(2),target(3),target(4),target(5))
  localChecks=localChecks+1
  Wait 0.4
Fend
