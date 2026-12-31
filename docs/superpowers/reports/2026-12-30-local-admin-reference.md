# Local administration and winding — native virtual reference, 2026-12-30

All probes used the owned `.work/reference-controller`, fixed loopback11002, and
required `SpelGetControllerTypeName` to return `Virtual` before issuing commands.
The root agent disconnected RC+ and released its Android bridge endpoint first.
No physical controller or original user program was opened. The runner checks
for existing controller processes and occupied11002, bounds each command and the
whole probe, then stops only its exact owned processes. Raw command scripts and
logs remain ignored in `.work/local-admin-commands-{1,2,3,4}.txt` and
`.work/local-admin-reference-{1,2,3,4}.txt`; the final pass included synchronization before observing motion endpoints.
This report contains measured outputs and paraphrased installed API documentation,
not vendor files. No production code was edited by this reference task.

## Local lifecycle, expressions, and stored representation

- `Local(n)` returns a point. `Local n` displays that definition. Undefined reads
  produce2222; converting a point whose source local is undefined produces4010.
  `LocalClr` on an already undefined local succeeds. `LocalDef` returns-1 for a
  defined local and0 for an undefined one.
- Expressions work in definition, query, and clear: `Local 2+3,XY(...)`,
  `Local(2+3)`, `LocalClr 2+3`. Numbers truncate toward zero:15.9 selects15;
  1.5 selects1;0.9 and-0.9 select0 and fail. Range is1..15. Native error codes
  are2210 for `Local(0)`/`Local 0,...`,2203 for `LocalClr 0`, and2223 for16/-1.
- Direct point and raw coordinate definitions retain the supplied Euler numbers;
  U=200 is returned as200, rather than matrix-normalized-160. Coordinate order is
  X,Y,Z,U,V,W. Input point local metadata is retained by `Local(n)`, while
  hand/elbow/wrist and winding flags are reset to R/A/NF/J4F0/J6F0.
- The stored input local tag is not composed into the physical definition. With
  Local2=(100,200,300,90,0,0), defining Local7 from
  XY(10,20,30,11,22,33)/2 returns that same point with/2, but
  XY(0,0,0,0)/7 @0 becomes(10,20,30,11,22,33), not a composition through Local2.

## Pair calibration and BaseU

Syntax uses local coordinates before each colon and base coordinates afterward:
`Local n,(pLocal1:pBase1),(pLocal2:pBase2)[,L|R][,BaseU]`.
Both local inputs must carry the target local number. For target 6, unlabelled
/0, both /5, and mixed /6,/5 sources were rejected 4022. Inline modifiers, such as
`(P20/5:P22)`, were rejected at parse time3213, so these forms require point
references rather than arbitrary modified expressions.

Measured source points, in X,Y,Z,U order:

- P20=(10,20,30,40)/6; P21=(110,20,50,80)/6.
- P22=(100,200,60,70)/0; P23=(100,350,110,100)/0.

| Alignment | Local(6), X,Y,Z,U,V,W | P20 @0 without BaseU | With BaseU |
|---|---|---|---|
| midpoint/default |120,215,45,90,0,0|100,225,75,130,0,0|100,225,75,65,0,0|
| L |120,190,30,90,0,0|100,200,60,130,0,0|100,200,60,70,0,0|
| R |120,240,60,90,0,0|P21 maps100,350,110,170,0,0|P21 maps100,350,110,100,0,0|

Thus L fixes the first pair; R fixes the second; default fixes their midpoint.
Unequal pair distance does not scale the local frame. Z uses the corresponding
first/second/mean difference. The frame rotation is the difference of XY headings.

BaseU does not change the definition returned by Local(n), nor the XYZ mapping.
It supplies an independent orientation offset:25 degrees for the midpoint case,
30 for L,20 for R in this example. Those are the mean, first, or second
base-U minus local-U difference, rather than the90-degree positional frame
rotation. A single boolean that merely suppresses U rotation is insufficient.

The correction applies to planar input orientations (V=W=0). A point with
V=20,W=30 uses normal frame rotation: input U40 becomes U130, and inverse
input U65 becomes U-25 in the 25-degree BaseU example. Planar U uses raw
arithmetic: local U170/base U-170 produces offset -340, and a local U0 point
maps to U-340 without normalization. Midpoint base U170,-170 and local U0,0
produce offset 0 (arithmetic mean, not circular mean). Redefining the local by
a direct point clears its previous BaseU behavior.

Base-side pair points may belong to another defined local and are converted
to base. With Local2=(100,200,300,90), local sources (0,0,0)/6 and (100,0,0)/6,
and base-side points (100,200,0)/2 and (100,300,0)/2, the resulting Local6 is
(-100,300,300,180,0,0).

## Three-point calibration

For origin=(10,20,30), X-point=(110,20,30), Y-point=(80,120,130), independent of
all three points' supplied U,V,W values:

| Alignment | Returned X,Y,Z,U,V,W |
|---|---|
| omitted or X |10,20,30,0,0,45|
| Y |10,20,30,-19.290,18.281,41.867|

This matches preserving the selected axis and orthogonalizing the other axis.
Origin-only is the direct-point definition and preserves orientation. Origin+X
without Y is rejected3201; origin,,Y is rejected3205. Numeric point IDs supplied
as `Local7,24,25,26` are rejected3205. Use point references/expressions.

All three/2 points are converted to base before calibration: with the Local2
above they produce(80,210,330,90,0,45)/0. Degenerate origin=X-point fails4021 and
leaves the previous definition unchanged.

## Winding functions and statements

`J4Flag` and `J6Flag` accept bare current-position queries, empty parentheses, or
one point-expression argument. Two arguments are rejected3101. Their statements
accept Pn/P(expression)/label with optional value; omitted value displays the
point flag and omitted point displays Here. `J4Flag XY(...),1` is rejected3100.
Dynamic point index and value expressions work. Values1.6/2.6 truncate to1/2.

Both metadata fields accept0..127 despite J4's narrower help-table description.
128 is rejected2264 and leaves the old value. Values below-1 are rejected2264;
-1 resets the stored flag to0. This was confirmed with Here flags1/1 and
stored point flags127/127, so -1 does not copy the current robot flags.

## LJM, AutoLJM, and Move

`LJM(target[,reference[,mode]])` returns a point and does not toggle state.
Reference defaults to Here; mode defaults to1. Omitted middle syntax
`LJM(target,,2)` is rejected3205. Modes0/5 fail4002 for this C4; fractional mode
1.6 is accepted as1. The target's Cartesian coordinates and local number are
retained. A reference transformed to another local produces the same result.

With reference JA(20,-20,35,170,-25,170) and target
JA(20,-20,35,-170,-25,-170), modes1..4 and default all return target Cartesian
coordinates with J4F1/J6F1, rather than target's stored0/0. Supplying target
/L/B/F still produces reference R/A/NF even in mode2: the reference posture is
the baseline. An unreachable reference/L/B/F fails4007. Mode2 permits winding
changes but retains the reference wrist posture.

Exact180-degree selections in reconstructed Cartesian points showed sensitivity
to inverse-kinematic precision; these samples do not establish a universal tie
rule. Joint limits also constrain possible equivalents. Do not infer tie policy
from a single printed three-decimal pose.

`AutoLJM On/Off` sets separate state, queried by bare `AutoLJM` (returns1/0).
Installed help lists Arc,Arc3,Go,Jump3,Jump3CP,Move as affected motions and reset
points at startup, Reset, all-task-stop, Motor On, or operation-mode change.

A verified-Virtual motion run started at JA(20,-20,35,170,-25,30), then executed
`Move P60` where P60=JA(20,-20,35,-170,-25,30), storedJ4F0. With AutoLJM Off,
Move succeeded and Here ended J4F1 (continuous equivalent near+190 degrees).
Explicit `Move LJM(P60,Here,2)` and AutoLJM On produced the same result.
Therefore continuous Move cannot require the target's stored winding flags at
intermediate samples or at the final sample.

In a synchronized repeat using CP Off, WaitPos, and Wait 1 before Here queries,
both Move P60/F and Move P60/B succeeded, reaching the target Cartesian pose
with the actual continuous R/A/NF/J4F1 posture. Requested wrist and elbow flags
did not select another branch for this Move path. Move P60/L failed 4007, which
the help describes as a conversion/out-of-motion-area error; that sample does
not distinguish hand-flag enforcement from an unreachable branch.

A separate sample distinguishes LJM priorities: reference
JA(20,-20,35,0,-25,170), target JA(20,-20,35,170,-25,0). Modes 1 and 4 selected
F; modes 2 and 3 selected NF; all used J4F0/J6F0. Using reference/F with mode 2
selected F/J4F0/J6F1. This agrees with the documented J4/J5/J6 priorities and
the reference posture baseline.

The final run completed Motor Off successfully. An elevated process/port check
then returned NO_REFERENCE_PROCESSES and NO_11002_LISTENER. The root agent was
notified that the reference lease was released before bridge restoration.

Installed help consulted: local_func.htm, local_stmt.htm, LocalDef_Function.htm,
LocalClr_Statement.htm, cmd_J4Flag.htm, cmd_J6Flag.htm, J4Flag_Statement.htm,
J6Flag_Statement.htm, LJM.htm, AutoLJM_Statement.htm, AutoLJM_Function.htm, and
Error_Codes_4000-4999.htm.
