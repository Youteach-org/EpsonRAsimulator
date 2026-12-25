Function main
  Integer cycles, i, total
  cycles=In(8)+2
  For i=1 To cycles
    Call emit(increment(i))
    total=total+increment(i)
  Next
  If total=cycles*(cycles+3)/2 Then
    Out 9,52
  Else
    Out 9,8
  EndIf
Fend

Function increment(ByVal value As Integer) As Integer
  Integer localCount
  localCount=localCount+1
  increment=value+localCount
Fend

Function emit(value As Integer)
  Out 9,value
  Wait 0.5
Fend
