Function main
  Integer row, col
  Real x, y
  Off 74
  Speed 50
  Go JA(20,-20,35,20,25,-15)
  For row = 0 To 1
    y = 501.579413 + row * 10
    For col = 0 To 2
      x = -206.885689 + col * 10
      Go XY(x,y,721.319482,24.468286,-7.730085,-51.403045)
      On 73
      Wait 0.5
      Off 73
    Next col
  Next row
  On 74
Fend
