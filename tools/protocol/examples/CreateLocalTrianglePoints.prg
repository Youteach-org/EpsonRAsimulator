' Run only in an isolated native Epson virtual C4 project to generate its table.
' Android does not implement SavePoints. This helper commands no robot movement.
Function main
  P0 = XY(0,0,0,0,0,0) /1/R/A/F
  P1 = XY(0,0,15,0,0,0) /1/R/A/F
  P2 = XY(25,0,15,0,0,0) /1/R/A/F
  P3 = XY(12,20,15,0,0,0) /1/R/A/F
  SavePoints "robot1.pts"
Fend
