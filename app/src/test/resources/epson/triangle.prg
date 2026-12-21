Function main
  Off 76
  TLSet 1, XY(-0.018070,7.509800,-90.100000,0,0,180)
  Tool 1
  Local 1, XY(-206.885689,501.579413,721.319482,24.468286,-7.730085,-51.403045)
  LoadPoints "robot1.pts"
  SpeedS 10
  Go JA(20,-20,35,20,25,-15)
  Move P1
  On 73
  Move P2
  Move P3
  Move P1
  Off 73
  Move P0
  On 76
Fend
