# C4 point configuration reference measurements — 2026-12-30

Only the owned `.work/reference-controller` was launched. The harness set its
virtual path, required controller type `Virtual`, queried point expressions on
loopback, and shut down the exact process it started. No physical robot or user
program was used. Raw local evidence remains ignored under `.work`.

Installed Epson help documents /R=1, /L=2; /A=1, /B=2; /NF=1, /F=2.
Native Hand(JA(...)), Elbow(JA(...)), Wrist(JA(...)) returned:

| Joint angles J1..J6 (degrees) | Hand | Elbow | Wrist |
|---|---:|---:|---:|
|20,-20,35,20,25,-15|1|1|2|
|20,-20,35,20,-25,-15|1|1|1|
|0,-100,150,0,30,0|1|2|2|
|0,50,35,0,30,0|2|2|1|
|0,50,150,20,30,-15|2|1|1|
|0,50,150,20,-30,-15|2|1|2|
|0,-20,120,20,-30,-15|1|2|1|

This establishes that elbow and wrist classification depend on the hand side;
classifying solely by J3 or J5 sign would be wrong. Tests retain these measured
values. Analytic IK enumerates bounded C4 branches and verifies each candidate
against forward kinematics, including the active tool. Explicit configurations
at hand/wrist singularities are conservatively rejected when not unique.

Native point arithmetic observations with
`P1=XY(10,20,30,40,50,60)/1/R/A/F`:

| Expression | Coordinates X,Y,Z,U,V,W | Metadata |
|---|---|---|
|P1+XY(1,2,3,4,5,6)-Z(8):X(99)|109,22,25,44,55,66|/1/R/A/F|
|P1+XY(1,2,3,4,5,6)/2/L/B/NF|11,22,33,44,55,66|/1/R/A/F|
|P1:X(99)|99,20,30,40,50,60|/1/R/A/F|
|P1-XY(1,2,3,4,5,6)-Z(8):X(99)|-89,18,35,36,45,54|/1/R/A/F|

Trailing adjustments and metadata bind to the right operand when adding or
subtracting two points. The resulting point retains the left operand's flags
and local frame. This differs from applying an absolute coordinate adjustment
after computing the entire sum.

Files are not vendor source reproductions; the table records locally observed
interoperability outputs. Reference binaries, manuals and raw traces are not
included. This report does not claim native joint calibration of all poses,
full SPEL support, or completed Android hardware acceptance.

Imported `.pts` configurations now propagate through both static and runtime
execution. J4Flag/J6Flag zero is retained as a winding constraint:
-180 < joint angle <= 180, as specified in the installed orientation help.
Other winding flags remain rejected. The prior triangle fixture stored NoFlip
while its taught J5=+25 pose is Flip; its nWrist fields are corrected to2.
Source expressions without explicit posture flags retain nearest-seed behavior.

Default flags were also measured directly: native `XY(10,20,30,40,50,60)`
returns Hand=1, Elbow=1, Wrist=1 and stores /R/A/NF/J4F0/J6F0/0.
The simulator deliberately retains legacy nearest-seed behavior for source XY
without explicit flags; this remains a known native-compatibility difference.
Use explicit posture flags when the branch matters. Imported tables enforce
the flags stored in the table. Raw result: `.work/point-default-reference.txt`.
