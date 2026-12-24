' Simulation only. First prepare bases and piece in Android; do not start its demo.
' School gripper: output 0 closes; inputs 64/65 detect source/destination presence.
' Run once from the preset posture; reset the cell before repeating the pickup.
Function main
  Off 73
  Off 74
  Off 75
  Off 0
  Wait 0.2
  If Sw(64) = On Then
    On 73
    Call pick_place
    Off 73
    If Sw(65) = On Then
      On 74
    Else
      On 75
    EndIf
  Else
    On 75
  EndIf
Fend

Function pick_place
  Speed 50
  Go JA(20,-10,30,0,-110,0)
  Go JA(20,-20,30,0,-100,0)
  On 0
  Wait 0.2
  Go JA(20,-10,30,0,-110,0)
  Wait Sw(64) = Off
  Go JA(-20,-10,30,0,-110,0)
  Go JA(-20,-20,30,0,-100,0)
  Off 0
  Wait 0.2
  Go JA(-20,-10,30,0,-110,0)
Fend
