# Point coordinates, distance and administration — native virtual reference, 2026-12-30

Two bounded runs used only the owned `.work/reference-controller`, guarded
loopback 11002, and required controller type `Virtual` before commands. The
parent disconnected RC+ and removed the Android forward first. No physical
controller, user program, or native motion command was used. Both runners exited
0 and cleaned up exact owned processes. The final elevated check returned
NO_REFERENCE_PROCESSES and NO_11002_LISTENER; the lease was released to the parent.
Raw commands and logs are ignored `.work/point-access-commands-{1,2}.txt` and
`.work/point-access-reference-{1,2}.txt`. No production source was edited here.

## Coordinate access

Help `cx_func.htm` specifies CX/CY/CZ/CU/CV/CW(pointExpression): X/Y/Z return
millimeters; U/V/W return degrees. The argument is mandatory; current position is
written explicitly as Here. `cx_stmt.htm` specifies `CX(pointReference)=value`,
where the target is Pn, P(expression), or a label. Setter values are real
expressions. Its generic value description says millimeters, but angular
coordinate meanings are degrees as documented by the functions.

Native observations:

- P1=XY(10,20,30,40,50,60)/5/L/B/F/J4F2/J6F3 reads as exactly
  10,20,30,40,50,60. Reads use the evaluated point's stored coordinates without
  implicit base conversion. With Local5=(100,200,300,90,0,0), reading P1 @0
  returns 80,210,330,130,50,60.
- All six setters replace only the selected coordinate and retain the other
  coordinates, Local number, hand/elbow/wrist flags and winding flags. A labeled
  point retains its label after CX(P(1.9))=77.
- Raw reads and writes succeed for a stored point whose Local14 is undefined.
  The raw accessor does not require that frame; an explicit conversion does.
- CX(P1+X(2.5)) and all six readers of Here succeed.
- CX(1) and CX(1)=88 fail 3205. Bare CX and CX() fail 3101.
- CX(P1/5)=88 fails 3203; CX(Here)=88 and CX(XY(...))=88 fail 3205.
- CX(P(1+0))=77 succeeds. CX(P(1.9)) and CX(P(-0.9)) select points1 and0;
  the setter also truncates a fractional P(expression) index toward zero.
- RHS division by zero returns 2242 and leaves the original point unchanged.
- CX(P900)=123, CU(P901)=270 and CW(P902)=30 all fail 7007 when those points are
  undefined. PDef remains false. Coordinate setters cannot create points.
- CU(P1)=720 succeeds and reads back 720 without normalization. The simulator
  deliberately retains its existing coordinate scope of +/-2000 mm and
  +/-360 degrees; these are simulator bounds, not measured native restrictions.

## Dist

Help `cmd_dist.htm` specifies exactly two point expressions, returns millimeters,
and excludes additional-axis travel. Measurements establish Euclidean XYZ
distance after transforming both points to base; orientation does not contribute.

Using Local1=(100,200,300,90), P10=(10,20,30,0)/1,
P11=(80,210,330,0)/0, and P12=(10,20,30,0)/0:

| Expression | Native result |
|---|---|
| Dist(P10,P11), Dist(P11,P10) | 0 |
| Dist(P10,P12) | 361.93922141708 |
| Dist(XY(0,0,0,0),XY(3,4,12,180,40,50)) | 13 |
| Same XYZ, different U/V/W | 0 |
| Dist(Here,Here) | 0 |

An undefined Local14 causes 4010 even when both operands have that same local,
or when both operands are the same point. Do not short-circuit these cases
before validating/converting both operands. Relabeling both operands /0 gives
the raw XYZ distance instead. Dist accepts P(1.9), truncating its point address.
One or three arguments fail 3101; Dist(10,11) fails 3205; an undefined numbered
point fails 7007.

## PDef

Help `cmd_pdef.htm` accepts an integer value, Pn, P(expression), or a point label.
It explicitly disallows a bare scalar variable and directs callers to
PDef(P(variable)). The separate .NET method in `vbg_PDef.htm` accepts an integer
expression; that method is not evidence that SPEL permits arbitrary bare syntax.

- Defined points return -1; undefined numbered slots return 0. Both PDef(998)
  and PDef(P998) return 0 after deletion, without first evaluating a point value.
- PDef(0), PDef(1), PDef(P1), PDef(P(1+1)), PDef(999), and PDef(1e0) succeed.
- PDef(1+1) fails 3203. PDef(1.9), PDef(-0.9), PDef(-1), PDef(+1),
  PDef((1)), PDef(XY(...)) and PDef(Here) fail 3205. PDef(P1/1) fails 3203.
  Empty and bare PDef are rejected.
- PDef(P(1.9)) selects1; PDef(P(-0.9)) selects0. PDef(P(-1)),
  PDef(P(1000)) and PDef(1000) produce runtime error 7006.
- PDef(ProbeAccess) succeeds for a defined label. PDel removes that label;
  PDef(ProbeAccess) afterward returns 2513, not false.

Point memory covers 0..999, also documented in `cmd_plist.htm` and
`editing_points.htm`. Other integral literal spellings, including 1.0, were not
measured; do not infer their exact acceptance from the tested 1.9 and 1e0 cases.

## PDel and ClearPoints

Help `cmd_pdel.htm` specifies a numeric first and optional last number and an
inclusive range. Its claim that first must be less than last is too strict:
PDel 1,1 succeeds natively. With no end, only the first point is deleted.

| Case | Native behavior |
|---|---|
| PDel 2,1 | Error2518; both points unchanged |
| PDel P1 or PDel P(1) | Syntax error3100 |
| PDel 1+1 | Deletes point2 |
| PDel 1.9,2.9 | Truncates and deletes points1 and2 |
| PDel -0.9 | Deletes point0 |
| Delete undefined point | Succeeds |
| PDel -1 or PDel 1000 | Error7006 |
| PDel -1,0 | Error7006; point0 remains defined |
| PDel 999,1000 | Deletes999, then error7006 at1000 |

The final partial-delete case was independently repeated with PDef(999)=-1
immediately before and 0 immediately after. Reversed-range and negative-first
nonmutation were likewise confirmed in the second run.

The historically named `cmd_clear.htm` documents actual SPEL `ClearPoints`,
without arguments. It clears position memory for the current robot. Native
ClearPoints retained Local3, active Tool7 and its transform; Here was unchanged.
All tested points became undefined. Repetition succeeds; ClearPoints 1 fails3101.
`cmd_LoadPoints.htm` and `cmd_SavePoints.htm` distinguish memory from backing .PTS
files; these probes issued no SavePoints and did not modify backing point files.

## Integration checks

Current `TaskPointExpression.coordinates` provides X,Y,Z,U,V,W order and maps
U/V/W to pose rz/ry/rx. Ordered MotionQuery lowering should propagate requiresPose
from every operand, including CX(Here), Dist(P1,Here), and nested LJM. Test after
a completed Go; this reference made no motions and therefore measured Here only
at the existing virtual pose. Stored-point queries need no current-pose sample.

Resolve PDef addresses without evaluating the pointed-to value, so an undefined
numbered slot can return false. Coordinate writes still require an existing point
and preserve the label/configuration. Preserve partial deletion state before the
invalid-upper-endpoint error, while invalid first endpoints and reversed ranges
must leave state unchanged.

Recommended edge tests: all six field reads/writes and preserved metadata;
undefined point versus undefined frame; two-frame Dist, orientation-only changes,
identical operands with undefined local; PDef=-1/0 and deleted labels; fractional
P(expression) versus invalid bare syntax; PDel equal/reversed/partial ranges;
ClearPoints preserving locals/tools and permitting reload from unchanged point
tables; ordered side-effecting expressions and immutable task snapshots.
