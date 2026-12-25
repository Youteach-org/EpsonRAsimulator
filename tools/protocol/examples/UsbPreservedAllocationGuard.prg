' Isolated simulator negative test: 4001 cells exceed the Preserve budget.
' Expected: output byte 9 stays 2; the following GO must never execute.
Global Preserve Integer guardedHistory(0)
Function main
  Out 9,2
  guardedHistory(0)=7
  Redim Preserve guardedHistory(4000)
  Go JA(0,0,0,0,0,0)
  Out 9,99
Fend
