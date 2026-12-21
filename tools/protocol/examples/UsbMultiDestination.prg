Function main
  Off 74
  On 73
  Wait Sw(7) = Off
  Speed 25
  Call transfer
  Speed 50
  Go JA(0, 0, 0, 0, 0, 0)
  Off 73
  On 74
Fend

Function transfer
  Go JA(25, -15, 20, 25, 15, 30)
  Wait 2
  Go JA(-25, -10, 30, -25, 20, -30)
  Wait 2
Fend
