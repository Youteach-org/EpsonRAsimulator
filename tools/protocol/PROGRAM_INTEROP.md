# Native source-program interoperability test

## Saved point files and labels — 2026-12-30

SavePoints, PLabel, PLabel$ and PNumber now share the point memory used by
Here/motion. File saves use app-private project snapshots and a task continuation
barrier; disconnects and app recreation retain committed files. Label-only
points retain undefined coordinates and cannot silently become motion targets.
Local scalar String expressions, concatenation and comparisons support computed
filenames and labels. Source order and temporary values are preserved across
numeric function calls. Legacy static LoadPoints validation is retained.

The new [labelled rack route](examples/UsbSavedLabelRoute.prg) visits three
stations with six-axis joint changes, returns home, and has a separate restore
entry point. Actual RC+ GUI USB builds and Android executions passed on
2026-12-30: main completed23:25:53 with I/O bytes9/10/11=60/4/103;
restore completed23:29:23 after closing/reopening the app with61/4/103.
Changing tablet joints and the unchanged saved-file hash were verified.
[Acceptance and scope](../../docs/superpowers/reports/2026-12-30-saved-points-acceptance.md)
records the actual software/hardware gates; no full SPEL parity is implied.


## Point access and administration - 2026-12-30

Source CX/CY/CZ/CU/CV/CW(point) and coordinate assignments are implemented,
along with Dist, PDef, PDel and ClearPoints. Reads evaluate point expressions
and current Here at runtime; edits retain stored metadata. Dist uses base XYZ
after Local conversion. PDef returns-1/0 and can inspect undefined numbered
slots. PDel has inclusive/truncated indices and native partial deletion before
an invalid upper endpoint; ClearPoints retains frame/tool/table configuration.
Coordinate bounds remain +/-2000mm and +/-360degrees. General controller memory
persistence and complete SPEL support are not implied.

[UsbMeasuredSpiralInspection.prg](examples/UsbMeasuredSpiralInspection.prg)
passes guarded runtime tests and completed from the actual RC+ GUI over USB
on Android22:53:41-22:53:51 UTC-6. Changing tablet joints, return pose and native
I/O bytes59/4/0 were verified. See [the acceptance report](../../docs/superpowers/reports/2026-12-30-point-access-acceptance.md).
[Native semantics](../../docs/superpowers/reports/2026-12-30-point-access-reference.md)
include measured syntax/Local/error behavior and retained scope limitations.

## Indexed points — 2026-12-30

Source now accepts `P(expression)=XY(x,y,z,u,v,w)/local` and
`Go P(expression)` / `Move P(expression)`, with optional Local override and ROT
on Move. The index and coordinates are evaluated at runtime in source order,
once per statement. Indices must be integral0..999; invalid definitions or
undefined movement targets abort without the following motion/I/O effects.
Fixed Pn and labels retain their existing behavior. Local and Tool transforms,
speed profiles and collision checks use the same runtime planner.

`examples/UsbIndexedPoints.prg` builds a five-point table in a loop and follows
a raised four-sided path with Tool1 and Local1, finishing with byte9=54.
See the indexed-points report for software and actual Android acceptance;
this feature does not imply support for point arithmetic or IK branch flags.

## General numeric and motion increment — 2026-12-30

Source `Double` now supports local/global/preserved scalars, arrays, parameters
and return values without conversion to Real/Float32. `Abs`, `Sin`, `Cos`, `Sqr`
and `Atan2(X,Y)` work in bounded numeric expressions, including runtime motion
operands and nested user calls. Angles are radians; invalid arity, square-root
domain and non-finite results fail instead of producing successful motion.

`examples/UsbParametricSweep.prg` exercises all six joints, then an eight-segment
elliptical Cartesian loop computed at runtime. This is a polygonal Move path,
not a claim of native Arc/Circle support. The completion marker is byte9=53.
Actual RC+ USB Android compilation, pause/resume, final marker and return pose
passed on December30. See the general-runtime report for evidence and limits.
The runtime already supports calculated motion within loops; older restrictions
below are historical, not the current capability list. Full SPEL is not supported.

## Latest accepted subset — 2026-12-24

Atomic `Out port,value` / `Out(port)` and numeric/I/O `Do/Loop`, runtime
`For/Next`, `Exit Do/For` are accepted on Android through RC+ USB. Runtime
conditions and loop bounds can read `Sw`/`In`/`Out`; addresses and wait durations
remain static. Pause/resume was exercised from the native GUI. The new runtime
loop path currently rejects motion/configuration; this is not dynamic motion.

Native byte-batch reads are also verified on Android, with exact arrays checked
against individual bits. Whole-I/O snapshot support is implemented and verified
against the installed COM client on Windows; full Monitor UI acceptance is pending.
See [current acceptance evidence](../../docs/superpowers/reports/2026-12-24-runtime-completion.md).

Sections below are historical checkpoints; their narrower unsupported lists
describe their own increment rather than overriding the latest accepted subset.

## Numeric input snapshots — Android USB verified, 2026-12-24

`Sw(bit)` and `In(byteport)` can appear in numeric assignments and comparisons.
Sw returns0/1; In reads eight channels as0..255, lowest address as bit0.
Addresses must resolve to static whole numbers (bits0..4095, ports0..511 in the
simulator). Each expression reads one canonical I/O snapshot; assigning a value
stores it until reassignment. Reads cannot supply runtime motion targets,
configuration, Wait durations or loop bounds.

`examples/UsbInputSnapshot.prg` checks stored versus fresh sensor values across
two transfers; inputs66..71 must be Off in the prepared cell. Validation and
hardware status are recorded in
[the input snapshot report](../../docs/superpowers/reports/2026-12-24-spel-input-values.md).
RC+ GUI compiled and executed the full task and fresh empty-cell alternative on
Android; independent native readings confirmed success and error flags.
This does not add Out or native I/O Monitor batch protocol support.

## Runtime numeric locals — Android USB verified, 2026-12-24

The bounded increment retains local Integer/Real assignments for execution
and permits numeric comparisons inside If/ElseIf. `examples/UsbSensorCounter.prg`
uses two fixed loop iterations and sensor-verified counters to choose and confirm
station transfers. Software tests passed; the final APK was installed and RC+
compiled/executed both the two-transfer cycle and a fresh missing-part case in
Android over USB. Final success/error outputs were independently read back.
Android acceptance is tracked in
[the numeric report](../../docs/superpowers/reports/2026-12-24-spel-runtime-variables.md).
Integer remains signed16 and integral; Real uses finite Float32 assignment.
Comparisons support =, <>, <, <=, >, >=. Each inlined function call starts its
locals at zero (explicit simulator subset policy). Both Boolean operands evaluate;
arithmetic failure aborts the task, with detailed reason currently internal only.
Motion/configuration, I/O addresses, Wait values and loop bounds must remain
statically known. This historical increment did not add globals, arrays, dynamic
loop VM or numeric Sw reads; the latter are covered by the later section above.
Acceptance covers this bounded subset, not all SPEL programs. Historical limits
below describe the preceding completed increment.

## Compound input conditions — implementation increment 2026-12-24

`examples/UsbSensorRoundTrip.prg` moves the part to the destination and back,
with live sensor preflight and post-placement checks. Outputs76/77 confirm the
outbound/return stages;74 is final success,75 error,78 destination occupied,
79 no part,80 both stations occupied. Its Android acceptance is tracked in
[the current report](../../docs/superpowers/reports/2026-12-24-spel-conditions-usb.md).

The new subset supports If/ElseIf/Else/EndIf over `Sw(expression) = On/Off`,
parenthesized conditions, `And`, `Or`, and `Not (condition)`. Mixed And/Or at the
same level must be explicitly grouped. `Not` accepts a complete Boolean condition,
not an arbitrary integer expression. Wait remains single-input or timed.
Conditions are limited to1024 source characters,64 nodes and16 tree levels;
all operands read the same canonical I/O snapshot when the decision executes.
Both trajectories remain validated before start. Numeric variables still expand
before execution and cannot acquire different values from sensor-dependent arms.
This does not add general runtime arithmetic, unbounded loops or compiled .obj.

## Sensor-driven picking increment — 2026-12-24

`examples/UsbSensorPickPlace.prg` is the new acceptance task. Prepare the training
cell in Android without starting its local demonstration. Input64 detects the
source part; output0 closes the configured training gripper; input65 detects the
destination. Outputs73/74/75 indicate running/success/missing-part-or-destination.
The program selects `If Sw(n) = On/Off Then`, optional `Else`, `EndIf` branches at
execution time. Both arms and their continuations are planned before starting;
unsupported or invalid branches reject even when they would not be selected.
This remains bounded source execution, not a general SPEL VM.

Native single-bit I/O request/reply semantics were verified separately with an
isolated COM client. See [evidence and limits](../../docs/superpowers/reports/2026-12-24-native-bit-io.md).
This does not establish complete I/O Monitor batch/inventory support. Android
hardware acceptance for the new picking increment is tracked in
[the active plan](../../docs/superpowers/plans/2026-12-24-spel-sensor-pick-place.md);
older sections below describe earlier stages and their then-current limits.

`UsbSensorStateProbe.cs` is a read-only acceptance helper. Compile x86 against
the installed Epson interop assembly; do not distribute that assembly. Before
running, finish/stop the task, disconnect the RC+ GUI, verify that the only present
Epson USB device is the owned USB/IP simulator, and create a fresh virtual USB
session. Run with `--isolated-usb-lab` and an external20-second timeout. It validates
simulator model/serial before reading inputs64/65 and outputs0/73/74/75. Reads are
sequential, not atomic. It does not upload, start programs, write I/O or move the
robot. Compilation alone does not constitute Android acceptance.

## Three-station inspection example

`examples/UsbWarehouseFiveCycles.prg` wraps the inspection in a five-iteration
For/Next loop: 50 moves and 15 inspection intervals, approximately five minutes
on the simulator. It starts once explicitly and does not replay after a loss.

`examples/UsbWarehouseInspection.prg` visits left, upper and right inspection
poses, changes wrist orientation at each station and returns to its waiting pose.
It contains ten joint moves using all six axes and three subroutine calls.
Output 73 marks an inspection interval; output 74 marks completion. These are
simulated markers, not physical sensors or object pickup. Run only in the isolated
simulator laboratory project. The runtime regression checks completion, all three
intervals, final joints and absence of a collision stop.

Import SPEL files into RC+ with CRLF line endings. RC+ 7.5.3 rejected this example
with LF-only endings as syntax error 3100 on line 1; the identical source with
CRLF compiled successfully. Git attributes preserve CRLF for checked-out examples.
If replacing an already compiled file externally, use Project / Rebuild.

`run_jvm_program_probe.py` verifies the installed Epson COM client against the
same Kotlin controller/runtime used by Android. This is not a full RC+ GUI test.

Build the Kotlin main and unit-test classes, then compile
`LoopbackNegotiationProbe.cs` as x86 with `/link:<Interop.WBProxy70Lib.dll>`.
For file-only mode also compile `JvmProtocolProbe.java`.

Run from the repository with:

```text
python tools/protocol/run_jvm_program_probe.py --java <java.exe> --classpath <main-classes;test-classes;kotlin-stdlib.jar> --probe <LoopbackNegotiationProbe.exe> --mode program --output <evidence.json>
```

The script generates its own `.work/NativeProgramProbe.prg`, including padding
to exercise multiple transfer blocks. It runs only on loopback ports 11001 and
11003, with bounded lifetimes. It does not launch the user's RC+ GUI or project.
The program switches simulated output 73 on, calls a waiting function, then
switches it off. The native client opens, starts, halts, resumes, observes actual
completion, starts again and aborts. The host separately verifies exact received
bytes and real runtime I/O/task transitions. Any missing proof fails the script.

## Implemented scope

- Atomic in-memory file imports: at most 1 MiB/file, 64 files and 4 MiB total.
  No controller path is resolved on Windows or Android's filesystem. Files are
  volatile for the app session. Disconnect discards incomplete transfers.
- An independent source subset: `Function`/`Fend`, `Call` without arguments,
  `Wait`, `Wait Sw(n) = On/Off`, `Speed 1..100`, `On`/`Off`, local Integer/Real,
  arithmetic, bounded For/Next and six-axis `Go JA(...)` / `Go XY(...)`.
  Speed changes carry through no-argument calls,
  including helpers containing only Speed. Configuration-only entry points reject.
- The controller validates all `.prg` sources before opening; unsupported syntax,
  recursive calls, invalid joint values and excessive expansion reject the open.
- Motion uses the existing runtime's trajectories, ownership and collision checks.
  Native start success means accepted start; actual status indicates completion.
- Halt/resume/abort apply only to the requesting session's task. Disconnect stops
  that task without clearing a latched collision. Abort does not reset outputs.

This does not implement compiled `.obj` execution, general runtime numeric
expressions, motor/power commands, or complete controller configuration. Later
increments added sensor branches, imported point tables and Local frames as
described above and below. Source files must
be supplied; a compiled-only project cannot run. Do not treat this test as proof
that arbitrary existing SPEL+ programs or the full RC+ interface work.

## USB runtime verification

`EpsonUsbRuntimeFixture` on the test classpath hosts the real runtime on loopback
11002 for the signed USB/IP exporter. Its optional argument is lifetime in seconds
(1..3600, default 900). It prints actual joint values and motion ownership; runtime
tick failures terminate the fixture. RC+ selects its USB profile. GUI literal
`Print 123` and `Go JA(5,-5,10,5,5,10)` have been verified through this path.

`UsbSourceProgramProbe.cs` is a separate x86 native USB lifecycle probe. Before
running, verify the only present Epson USB controller is the owned USB/IP device,
disconnect the GUI, and detach/reimport that virtual port for a fresh session.
Never run it with a physical controller attached. Compile with the installed Epson
interop and run `--isolated-usb-lab` with a 20-second external timeout. It checks
the simulator model/serial before writing its own `.work/UsbProgramProbe.prg` and
transferring it. It finds the source task by name because earlier manual motions
can occupy preceding task slots. Successful native execution does not verify the
GUI Run window or compiled-project downloads by itself. The Android-backed path remains
unverified while ADB is unavailable.

The separate GUI `RAUsbLab` test now completes build/project download and starts
`main` from the Run window with actual joint motion on the Windows fixture.
8C returns 82-byte 8D metadata only for committed files (1103 when absent),
preserving uploaded attributes, size, checksum and timestamps across sessions.
193 parameter 0 maps to source `main`; other numbered entries are rejected.
The GUI transfers .obj files but execution still requires supported .prg source.
GUI task notifications, speed/power and pause/stop behavior remain unverified.

The same GUI build/download/main sequence is now verified on SM-T970 Android 13,
with RC+ on USB and the adapter forwarding through ADB to the Android server.
Android displayed the exact target [5,-5,10,5,5,10] after main started from RC+.
An Android-only three-second idle cutoff was reproduced and fixed by configuring
a bounded five-minute wait before RC+ connects. All four Epson connection
instrumentation tests pass on-device. This does not expand the source subset.

## RC+ GUI controls on Android (latest: 2026-12-20)

The source scope above now includes Speed and input waits. RC+ Pause, Continue,
Stop and the pre-run speed factor were exercised through its USB profile on
SM-T970, using the signed Windows USB/IP adapter and ADB cable to Android.
No Windows runtime executed the acceptance program.

Use [UsbMultiDestination.prg](examples/UsbMultiDestination.prg) in an isolated C4
project. It calls a subroutine, checks input 7 is off, changes all six joints
through two distinct destinations, waits and returns to zero at a different
speed. Outputs 73/74 mark running/completed. In Android, input waits use the
shared simulated input state; Epson I/O monitor writes are not implemented.

Pause froze all six displayed joint values; Continue resumed and finished at
zero. The first Stop test exposed a missing AbortAll(1) mode. After correction,
Stop left the first destination unchanged beyond the remaining cycle duration,
did not execute the second/return destinations, and RC+ enabled Start again.

Speed is an approximate simulator motion-duration scale, not Epson servo timing:
the source Speed and GUI factor multiply, each 1..100, on the baseline 2-second
joint move (subject to runtime trajectory limits). Waits are not scaled. GUI
factor changes are accepted only with no active task, matching the tested Run
window. Direct command-window Go retains its existing duration. The later grid
and linear increments below extend source expressions and Cartesian motion.
Motor/power and compiled-only programs remain unsupported.

Details: [acceptance report](../../docs/superpowers/reports/2026-12-20-android-task-controls.md).

## Variables, loops and Cartesian grid

[UsbInspectionGrid.prg](examples/UsbInspectionGrid.prg) was compiled, transferred
and started from the RC+ GUI USB connection on Android. Two nested loops calculate
six 10 mm-spaced inspection destinations, preserving tool orientation. Output 73
is pulsed at each destination and 74 marks completion in the simulated runtime.
This is an inspection-position sequence, not object pickup or a physical sensor.

Supported deterministic source subset:

- Function-local Integer and Real declarations at the beginning of the function;
  assignment, numeric literals, parentheses, unary signs and `+ - * /` precedence.
  Names are case-insensitive; locals initialize to zero on each invocation.
- Integer values must be integral and within -32768..32767; implicit fractional
  conversion is deliberately rejected. Real assignments narrow to finite Float.
  No global variables, arrays, parameters or input-dependent arithmetic.
- Integer `For counter = start To end [Step step]` / `Next [counter]`, including
  nested and descending loops. End and step are evaluated once; zero step rejects.
  Source expansion is bounded to 16384 visits and 4096 emitted instructions.
  All original call graphs are validated, including zero-iteration loop bodies.
- `Go XY(x,y,z,u,v,w)` requires six coordinates in the simulator Z-up base frame,
  millimetres and degrees, with rotation Rz(u)*Ry(v)*Rx(w). It uses the currently
  mounted simulator tool. It is joint-interpolated point-to-point positioning,
  **not linear Move**, and is not calibrated to physical Epson base/tool frames.
- At start, at most 32 Cartesian endpoints are solved from the current pose and
  preceding targets. Failed IK rejects before task/I/O mutation. Collision checks
  still run during motion; no endpoint solver guarantees a collision-free path.

Locals and loops are expanded before execution; this is not a general SPEL VM.
The GUI still transfers .obj files, but Android executes supported .prg source.
See [grid acceptance](../../docs/superpowers/reports/2026-12-20-android-grid.md).

## Linear Move and source-defined points/tools

[UsbLinearInspection.prg](examples/UsbLinearInspection.prg) compiled in RC+ and
executed on Android through USB: approach 15 mm, trace a 30 x 20 mm rectangle,
then withdraw to its original position. A setup subroutine defines the TCP and
five points. No Windows runtime executes the acceptance program.

- `Pn = XY(x,y,z,u,v,w)` defines source points P0..P999. `Go Pn` and `Move Pn`
  resolve these definitions in program/call order. `Move XY(...)` also works.
- `TLSet n, XY(...)` defines TCP frames 1..15; `Tool n` selects one. Redefining
  the selected frame immediately affects following motion. `Tool 0` selects
  the flange. Until an explicit Tool instruction, the mounted simulator TCP
  remains the default for compatibility with earlier examples.
- TCP selection changes coordinate interpretation; the CAD gripper and its
  collision geometry remain physically mounted. It does not exchange tools.
- `SpeedS 0.1..2000` sets requested linear mm/s, default 100. GUI speed factor
  scales duration; joint speed limits can lengthen it. Source Speed applies to
  Go, not Move. Acceleration profiles, blending/CP and SpeedR are not implemented.
- Move linearly interpolates TCP position and uses shortest relative rotation.
  Adaptive joint subdivisions bound bowing to 0.02 mm plus IK endpoint error;
  tests sample the complete interpolation with a 0.04 mm line-error threshold.
  Each Move is limited to 500 mm, 512 segments and 1024 solves, with at most
  32 Cartesian instructions and 4096 final task actions per start. All planning
  occurs before task/I/O mutation; runtime collision checks still apply.
- Point and TCP definitions reset on each start. They are independent source
  semantics, not persistent controller memory. The following increment adds
  `.pts` tables, labels and Local. Dynamic `P(expr)` and alternate arm/posture
  flags remain unsupported; six XY coordinates are required.

See [linear acceptance](../../docs/superpowers/reports/2026-12-20-android-linear.md).

## Imported point tables and Local frames

Verified from the RC+ GUI USB profile on Android: compilation, native robot1.pts
transfer and execution of a triangular inspection in a tilted Local frame. The
cycle completed and returned to its starting TCP pose. No Windows runtime or
user project was used for this acceptance.

The Android source controller snapshots uploaded `.pts` files when opening the
project. `robot1.pts` supplies the initial point table on each start. Native text
version 2.0.0 is supported: Point1..PointN are record ordinals; `nNumber` identifies
P0..P999. XYZUVW, Local index and labels are preserved. Source `Pn = XY(...)`
updates coordinates/local while retaining an imported label.

- `LoadPoints "name.pts"` replaces the active table. `, Merge` retains other
  points and overwrites matching numbers. Only uploaded project filenames are
  allowed, never host paths. Missing tables or duplicate merged labels reject.
- `Local n, XY(x,y,z,u,v,w)` defines base-relative frames 1..15. `/0` is base;
  `/n` on source points or Go/Move overrides the local attribute. Motion composes
  Local * point, including orientation, before the tool/IK calculation.
- `Go Label` / `Move Label` resolve imported labels case-insensitively. Undefined
  points/locals reject the entire start before any task or I/O changes. Point
  writes, locals and TCP definitions are per-start, not persistent calibration.
- Parser limits: 1 MiB/table, 1000 records, ASCII, finite coordinates within
  +/-2000 mm and +/-360 degrees, Local 0..15, exact fields/counts and unique IDs.
  Currently accepted native flags are nUndefined=448, nHand/nElbow/nWrist in 1..2,
  nJ4Flag/nJ6Flag in 0..127 and zero R/S/T. Other posture/external-axis variants fail
  explicitly instead of being silently reinterpreted. Labels are ASCII
  identifiers up to 64 characters, excluding reserved numeric Pn names.
- Persistent points/locals, SavePoints, general SPEL/.obj execution and physical
  calibration are not added. Local calibration and clearing are covered below.

The new example is [UsbLocalTriangle.prg](examples/UsbLocalTriangle.prg), with
[its readable point data](examples/UsbLocalTriangle.pts.txt). The text fixture
is not directly loadable by native RC+: its file envelope contains machine
metadata and an integrity field. Generate a native robot1.pts using
[CreateLocalTrianglePoints.prg](examples/CreateLocalTrianglePoints.prg) in an
isolated native virtual C4 project, then use it with UsbLocalTriangle.prg. The
helper only defines/saves points; Android does not implement SavePoints. The
actual triangle source contains no point assignments.
See [validation status](../../docs/superpowers/reports/2026-12-20-android-point-tables.md).
Syntax: [official SPEL+ reference](https://download.epson.biz/robots/ww/data/pdf/en/SPEL%2BRef75.pdf), LoadPoints and Local.


## Point arithmetic and explicit C4 configurations (2026-12-30)

Source assignment and Go/Move accept Pn, P(expression), imported labels and XY
literals (four to six components), one point addition/subtraction, and XYZUVW
adjustments such as +Z(height), -X(distance) and :Y(value). Expressions preserve
the base point's metadata and do not mutate their source points. As measured on
the native reference, modifiers after the right operand apply to that operand
before addition/subtraction; the result retains the left operand's metadata.

/R /L, /A /B and /NF /F constrain the C4 arm, elbow and wrist respectively.
Go selects a matching bounded IK solution. Move follows the continuous seed
posture and checks the complete planned path before motion begins. Imported .pts flags are
retained, including J4Flag/J6Flag winding constraints. Explicit
configurations at singularities are conservatively rejected. XY source constructors now use native R/A/NF and zero winding defaults.
Point products and extra axes remain unsupported. Here, tool-relative offsets,
Local conversion and winding are described below.

The isolated acceptance task is [UsbPointStaircase.prg](examples/UsbPointStaircase.prg).
It combines Tool/Local, copied and calculated points, explicit configurations and
an elevated staircase. See the dated report for actual Android acceptance.


## Here, tool offsets and native defaults

`P0=Here`, `Go Here`, and `Move Here+TLZ(distance)` evaluate the current TCP at
execution time, after preceding motion completes. Captures use the selected
Tool and return Local0 coordinates with the current arm/elbow/wrist posture.
`Here` assignment without a movement also uses the coordinator observation
boundary; it does not move the robot. J4/J6 winding is captured from current
joints. Ambiguous singular captures reject; the measured zero-joint capture has native flags.
Cartesian motion at a singular configuration remains conservatively limited.

Relative `+/-TLX`, `TLY`, `TLZ`, `TLU`, `TLV`, `TLW` are supported on point
expressions. Translation uses the point's axes; rotation uses local Z/Y/X for
U/V/W respectively. Multiple offsets compose in written order. A saved point
is not transformed again merely because Tool selection changes. Absolute
`:TLX(...)` and analogous forms are rejected.

Native XY defaults R/A/NF/J4F0/J6F0 now apply to both static and runtime source.
Programs that intend Flip must specify `/F`; examples were updated accordingly.
This change intentionally rejects linear moves requesting a different posture
instead of keeping the prior nearest-seed behavior.

[UsbToolFrameInspection.prg](examples/UsbToolFrameInspection.prg) captures a
start point, travels a tool-frame rectangle, rotates locally and returns to the
captured TCP. Acceptance evidence is in the 2026-12-30 Here/tool inspection report.

## Local conversion and joint winding

Point expressions accept `@0` through `@15`. For example, `P1=Here@1` stores
the current active TCP expressed in Local1, and `Move P1@0` converts that point
back to the base frame. Conversion preserves physical pose and posture flags;
`/n` instead relabels unchanged coordinates. Source and destination frames must
be defined. A failed runtime conversion aborts the task without overwriting its
destination point or starting that motion; earlier successful statements remain.

Modifiers apply in source order: `P1@1+X(10)` offsets the converted Local1 X,
whereas `P1+X(10)@1` converts the already offset source point. In `P1+P2@1`,
only P2 is converted before addition, and the result keeps P1 metadata.

`/J4F0` through `/J4F127` and `/J6F0` through `/J6F127` override the respective
attribute on source point expressions. The same fields are preserved from .pts
and Here. Native half-turn boundaries are asymmetric: -360 maps to 2, -180 to 1,
180 to 0 and 360 to 1. Metadata acceptance does not enlarge the C4 limits
(J4 -200..200 degrees; J6 -360..360 degrees). Go must find a valid equivalent;
unreachable requests fail. Move permits continuous winding-shell crossings and
ignores target elbow/wrist/winding flags, while retaining actual continuous posture.
An explicit incompatible hand is conservatively rejected.

The example [UsbTiltedFixtureInspection.prg](examples/UsbTiltedFixtureInspection.prg)
combines two tilted Locals, execution-time Here, winding selection and TLV/TLW
rotations. See the [native measurements](../../docs/superpowers/reports/2026-12-30-local-winding-reference.md)
and the [hardware acceptance report](../../docs/superpowers/reports/2026-12-30-local-winding-acceptance.md)
for tested coverage of that earlier increment. The extension below adds Local
administration and least-joint motion; its hardware gate is tracked separately.

## Local administration and least-joint motion - accepted on Android via RC+ USB

`Local n,point` (including numeric runtime n), direct coordinates, two labelled
pairs `Local n,(pLocal1:pBase1),(pLocal2:pBase2)[,L|R][,BaseU]` and three-point
`Local n,origin,xPoint,yPoint[,X|Y]` are supported. Pair slots require unmodified
stored point references and local-side points must carry destination n. Base-side
and 3D points are converted to base before calibration. Degenerate frames reject
atomically. `Local(n)` returns stored metadata/coordinates; `LocalDef(n)` returns
-1/0; `LocalClr n` removes the frame and succeeds if already undefined. These
selectors truncate numeric values toward zero and require1..15.

BaseU retains an independent arithmetic U offset and applies it only to planar
input V=W=0, matching the native reference. Direct redefinition clears that
correction. Existing coordinate bounds remain enforced.

`J4Flag`/`J6Flag` numeric functions accept bare Here, empty parentheses, or a
point argument. Setters `J4Flag Pn,value` and `J6Flag Pn,value` also accept indexed
points/labels and evaluated values; values truncate,0..127 are stored,-1 resets0.
Invalid flags leave prior data unchanged. `JA(...)` can construct stored points.

`LJM(target[,reference[,mode]])` returns a point with flags chosen relative to
reference (default Here), preserving target coordinates/Local. Modes1..4 follow
the measured priority and reference-posture behavior. Empty middle arguments
reject. `AutoLJM On/Off` enables selection for supported Go/Move, with bare numeric
`AutoLJM` returning1/0. Configuration is per task/start. Exact180-degree tie
selection is deterministic but full native tie parity is not established.

Move uses continuous joints, including half-turn shell crossings; destination
wrist/elbow/winding metadata does not force a branch jump. Existing path,
physical-limit and collision checks remain active. Ambiguous singular reference
poses remain conservative except the verified exact-current-pose case.
Display-only forms (`Local n`, flag statements without a value) remain outside
source execution; use the functions for reads.

[UsbCalibratedWindingInspection.prg](examples/UsbCalibratedWindingInspection.prg)
passes the guarded runtime tests and completed on the actual Android tablet
from RC+ USB22:32:38-22:33:06 UTC-6. The GUI compiled without errors, changing
joints crossed180 continuously, final J4/J6 returned to170, and the native I/O
Monitor confirmed bytes9/10/11=58/11/11. Horizontal lock remained unchanged.
This completes the requested increment, not full controller parity. See the
[acceptance record](../../docs/superpowers/reports/2026-12-30-local-admin-acceptance.md)
and [native measurements](../../docs/superpowers/reports/2026-12-30-local-admin-reference.md).
