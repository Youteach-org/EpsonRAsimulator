# Indexed SPEL points in the general Android simulator

The parser rejected indexed definitions and Go/Move targets even though the
runtime movement model already accepted a numeric point operand. Four new
source integration tests reproduced the rejection before the change.

The parser now lowers P(expression)=XY(...) and Go/Move P(expression) to typed
runtime commands. Definitions carry an optional dynamic index with their six
coordinates. Operand capture preserves one evaluation, in source order, even
when a user function changes a global used by a later coordinate expression.
Validation occurs before committing a new point; motion resolves the current
table entry, local frame and selected tool through the existing guarded planner.

Confirmed reference: installed Epson help cmd_pntexpr.htm shows P(i)=XY(...),
and cmd_go.htm shows Go P(i) in a For loop. No Epson binaries or manuals are
included in the repository.

Focused tests:4 passed after4 failures before the implementation. They cover:
- Runtime table generation, Tool1, Local1, guarded linear traversal and return.
- Negative, fractional and1000 indices rejected without point mutation/movement.
- Undefined indexed target aborting before movement and the success output.
- Side-effecting index function evaluated once before coordinate operands.

Physical acceptance and full regression results are recorded below.
This increment does not implement native IK configuration branches, arbitrary
point arithmetic, extra axes, Here/PDef or a complete SPEL interpreter. It does
not change USB recovery or claim to fix historical transport interruptions.
Only the owned RAUsbLab project is used; original user programs remain untouched.

## Executed validation (2026-12-30, UTC-6)

Full JVM regression: 1096 tests, 1095 passed, 1 skipped, 0 failures/errors.
Debug APK build passed. Normal fast ADB push transferred 56,623,323 bytes in
0.928 seconds; package installation returned Success.
APK SHA256: 81DE37113D52C1CFD441B5368BE976B266EF941E959D76AD6F566997E28647F7.

Physical Android acceptance through the Windows RC+ USB interface:
- Owned RAUsbLab/Main.prg loaded from UsbIndexedPoints.prg.
- Native RC+ compile/download completed without errors at 19:28:44.
- Started from RC+ at 19:29:09; task finished at 19:29:26.
- Android moving sample: (15.4,-15.4,26.9,16.6,21.0,-12.9) degrees.
- Final Android sample: (20,-20,35,20,25,-15) degrees, expected return pose.
- Native RC+ I/O monitor confirmed output byte 9 = 54 and no running tasks.
- USB remained selected; no new EOF after import at 19:26:26 during acceptance.

Raw Android samples are ignored .work/indexed-running.xml and
.work/indexed-traverse.xml. Invalid-index cases were unit tested, not physically
executed in this increment. No Windows bridge code changed. Historical USB
interruptions remain unresolved; this short successful run is not a stability
certification. Original user projects were not modified.
